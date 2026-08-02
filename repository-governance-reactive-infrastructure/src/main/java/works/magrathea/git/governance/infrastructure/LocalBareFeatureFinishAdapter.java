package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.merge.ResolveMerger;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedFeatureFinishPort;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Hosted bare-JGit adapter for ancestry-checked merge/CAS with atomic ref group support for KEEP and DELETE disposition. */
public final class LocalBareFeatureFinishAdapter
        implements ExecuteValidatedFeatureFinishPort, AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Object repositoryCreationLock = new Object();

    public LocalBareFeatureFinishAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "governance-lifecycle-hosted-git");
    }

    @Override
    public Mono<Result> execute(Command command) {
        return blocking(() -> executeSynchronously(command));
    }

    /** Acceptance/setup boundary for creating a real commit object without moving a ref. */
    public Mono<String> createCommit(String repositoryId, List<String> parentObjectIds, String message) {
        return blocking(() -> createCommitSynchronously(
                repositoryId, parentObjectIds, message, Optional.empty()));
    }

    /** Acceptance/setup boundary for creating a commit with an exact text-file tree. */
    public Mono<String> createCommitWithFiles(
            String repositoryId,
            List<String> parentObjectIds,
            String message,
            Map<String, String> files) {
        return blocking(() -> createCommitSynchronously(
                repositoryId, parentObjectIds, message, Optional.of(Map.copyOf(files))));
    }

    /** Acceptance-visible bounded text file lookup at an exact commit. */
    public Mono<Optional<String>> readTextFile(
            String repositoryId, String commitId, String path) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevCommit commit = walk.parseCommit(ObjectId.fromString(commitId));
                TreeWalk entry = TreeWalk.forPath(repository, path, commit.getTree());
                if (entry == null) return Optional.empty();
                try (entry) {
                    byte[] content = repository.open(
                            entry.getObjectId(0), Constants.OBJ_BLOB).getBytes(16_384);
                    return Optional.of(new String(content, StandardCharsets.UTF_8));
                }
            }
        });
    }

    /** Acceptance-visible exact tree object ID at a commit. */
    public Mono<String> treeObjectId(String repositoryId, String commitId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.parseCommit(ObjectId.fromString(commitId)).getTree().getId().name();
            }
        });
    }

    private String createCommitSynchronously(
            String repositoryId,
            List<String> parentObjectIds,
            String message,
            Optional<Map<String, String>> exactFiles) throws Exception {
        try (Repository repository = open(repositoryId);
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            List<RevCommit> parents = parentObjectIds.stream()
                    .map(ObjectId::fromString)
                    .map(id -> parseCommit(walk, id))
                    .toList();
            ObjectId tree = exactFiles.isPresent()
                    ? writeTextTree(exactFiles.orElseThrow(), inserter)
                    : parents.isEmpty()
                            ? inserter.insert(Constants.OBJ_TREE, new byte[0])
                            : parents.getFirst().getTree().getId();
            ObjectId commitId = inserter.insert(commitBuilder(
                    tree, parents.stream().map(RevCommit::getId).toList(),
                    "acceptance", message));
            inserter.flush();
            return commitId.name();
        }
    }

    private static ObjectId writeTextTree(
            Map<String, String> files, ObjectInserter inserter) throws IOException {
        DirCache cache = DirCache.newInCore();
        DirCacheBuilder builder = cache.builder();
        for (var file : new TreeMap<>(files).entrySet()) {
            DirCacheEntry entry = new DirCacheEntry(file.getKey());
            entry.setFileMode(FileMode.REGULAR_FILE);
            entry.setObjectId(inserter.insert(
                    Constants.OBJ_BLOB, file.getValue().getBytes(StandardCharsets.UTF_8)));
            builder.add(entry);
        }
        builder.finish();
        return cache.writeTree(inserter);
    }

    /** Acceptance/setup boundary for an exact ref compare-and-set. */
    public Mono<String> compareAndSetRef(
            String repositoryId,
            String refName,
            Optional<String> expectedOldObjectId,
            String newObjectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                ObjectId expected = expectedOldObjectId.map(ObjectId::fromString).orElse(ObjectId.zeroId());
                updateRef(repository, refName, expected, ObjectId.fromString(newObjectId), "acceptance setup");
                return requiredRef(repository, refName).name();
            }
        });
    }

    /** Acceptance-visible exact ref value. */
    public Mono<String> ref(String repositoryId, String refName) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return requiredRef(repository, refName).name();
            }
        });
    }

    /** Acceptance-visible persisted commit parents. */
    public Mono<List<String>> parentObjectIds(String repositoryId, String commitId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevCommit commit = walk.parseCommit(ObjectId.fromString(commitId));
                return List.of(commit.getParents()).stream().map(parent -> parent.getId().name()).toList();
            }
        });
    }

    /** Acceptance-visible real Git ancestry. */
    public Mono<Boolean> isAncestor(String repositoryId, String ancestorId, String descendantId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.isMergedInto(
                        walk.parseCommit(ObjectId.fromString(ancestorId)),
                        walk.parseCommit(ObjectId.fromString(descendantId)));
            }
        });
    }

    private Result executeSynchronously(Command command) throws Exception {
        SourceDisposition disposition = command.sourceDisposition();
        boolean atomicRequired = command.atomicity() == AtomicityRequirement.REQUIRED;

        try (Repository repository = open(command.repositoryId());
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId expectedSource = ObjectId.fromString(command.expectedSourceTip());
            ObjectId expectedTarget = ObjectId.fromString(command.expectedTargetTip());
            ObjectId recordedOrigin = ObjectId.fromString(command.recordedOriginTip());
            ObjectId currentSource = requiredRef(repository, command.sourceRef());
            ObjectId currentTarget = requiredRef(repository, command.targetRef());
            if (!currentSource.equals(expectedSource) || !currentTarget.equals(expectedTarget)) {
                throw new IllegalStateException(
                        "Hosted lifecycle source or target ref changed before merge execution");
            }
            RevCommit origin = walk.parseCommit(recordedOrigin);
            RevCommit source = walk.parseCommit(currentSource);
            RevCommit target = walk.parseCommit(currentTarget);
            boolean originIsAncestorOfSource = walk.isMergedInto(origin, source);
            boolean originIsAncestorOfTarget = walk.isMergedInto(origin, target);
            if (!originIsAncestorOfSource || !originIsAncestorOfTarget) {
                throw new IllegalStateException(
                        "Recorded feature origin is not an ancestor of current source and target tips");
            }

            // Strategy-specific execution (common for both KEEP and DELETE)
            ObjectId resultId;
            List<String> parents;
            boolean sourceIsAncestorOfResult;
            boolean targetIsAncestorOfResult;

            switch (command.strategy()) {
                case MERGE_COMMIT -> {
                    ResolveMerger merger = (ResolveMerger) org.eclipse.jgit.merge.MergeStrategy.RESOLVE
                            .newMerger(repository, true);
                    merger.setCommitNames(new String[] { "target", "source" });
                    boolean merged = merger.merge(expectedTarget, expectedSource);
                    if (!merged || merger.getResultTreeId() == null) {
                        throw new IllegalStateException(
                                "Three-way merge for merge commit failed — conflict detected");
                    }
                    resultId = inserter.insert(commitBuilder(
                            merger.getResultTreeId(), List.of(target.getId(), source.getId()),
                            command.principalId(), "Finish feature " + command.sourceRef()));
                    inserter.flush();
                    RevCommit result = walk.parseCommit(resultId);
                    parents = List.of(result.getParents()).stream()
                            .map(parent -> parent.getId().name()).toList();
                    sourceIsAncestorOfResult = walk.isMergedInto(source, result);
                    targetIsAncestorOfResult = walk.isMergedInto(target, result);
                    if (!parents.equals(List.of(expectedTarget.name(), expectedSource.name()))
                            || !sourceIsAncestorOfResult || !targetIsAncestorOfResult) {
                        throw new IllegalStateException(
                                "Persisted lifecycle result does not have the validated merge topology");
                    }
                }
                case SQUASH -> {
                    ResolveMerger merger = (ResolveMerger) org.eclipse.jgit.merge.MergeStrategy.RESOLVE.newMerger(repository, true);
                    merger.setCommitNames(new String[] { "target", "source" });
                    boolean merged = merger.merge(target.getId(), source.getId());
                    if (!merged) {
                        throw new IllegalStateException(
                                "Three-way merge for squash failed — conflict detected");
                    }
                    ObjectId mergedTree = merger.getResultTreeId();
                    resultId = inserter.insert(commitBuilder(
                            mergedTree, List.of(target.getId()),
                            command.principalId(), "Squash feature " + command.sourceRef()));
                    inserter.flush();
                    RevCommit result = walk.parseCommit(resultId);
                    parents = List.of(result.getParents()).stream()
                            .map(parent -> parent.getId().name()).toList();
                    sourceIsAncestorOfResult = walk.isMergedInto(source, result);
                    targetIsAncestorOfResult = walk.isMergedInto(target, result);
                    if (!parents.equals(List.of(expectedTarget.name()))
                            || !targetIsAncestorOfResult) {
                        throw new IllegalStateException(
                                "Persisted lifecycle squash result does not have single-target-parent topology");
                    }
                }
                case FAST_FORWARD_ONLY -> {
                    boolean sourceIsDescendant = walk.isMergedInto(target, source);
                    if (!sourceIsDescendant) {
                        throw new IllegalStateException(
                                "Current target tip is not an ancestor of source tip — fast-forward rejected");
                    }
                    resultId = currentSource;
                    parents = List.of();
                    sourceIsAncestorOfResult = true;
                    targetIsAncestorOfResult = sourceIsDescendant;
                }
                default -> throw new IllegalArgumentException(
                        "Unsupported merge strategy: " + command.strategy());
            }

            boolean sourceDeleted;
            boolean atomicRefUpdate;
            ObjectId resultingTarget;
            ObjectId resultingSource;

            if (disposition == SourceDisposition.DELETE) {
                // DELETE: atomic batch with source deletion (expected OID → zero)
                List<ReceiveCommand> refCommands = new ArrayList<>();
                refCommands.add(new ReceiveCommand(
                        expectedTarget, resultId, command.targetRef()));
                refCommands.add(new ReceiveCommand(
                        expectedSource, ObjectId.zeroId(), command.sourceRef()));

                BatchRefUpdate batch = repository.getRefDatabase().newBatchUpdate();
                batch.setAtomic(true);
                batch.setAllowNonFastForwards(true);
                if (!batch.isAtomic()) {
                    throw new IllegalStateException(
                            "JGit did not retain required atomicity for DELETE disposition");
                }
                batch.addCommand(refCommands);
                batch.execute(walk, NullProgressMonitor.INSTANCE);
                if (refCommands.stream().anyMatch(
                        ref -> ref.getResult() != ReceiveCommand.Result.OK)) {
                    throw new IllegalStateException(
                            "Atomic 2-ref batch for DELETE disposition failed");
                }
                resultingTarget = requiredRef(repository, command.targetRef());
                resultingSource = requiredRef(repository, command.sourceRef());
                if (!resultingTarget.equals(resultId)) {
                    throw new IllegalStateException(
                            "Target ref update did not converge to the merge result");
                }
                if (!resultingSource.equals(ObjectId.zeroId())) {
                    throw new IllegalStateException(
                            "Source ref was not deleted in atomic batch");
                }
                sourceDeleted = true;
                atomicRefUpdate = true;
            } else {
                // KEEP: atomic batch with source OID verification (expected OID join)
                List<ReceiveCommand> refCommands = new ArrayList<>();
                refCommands.add(new ReceiveCommand(
                        expectedTarget, resultId, command.targetRef()));
                refCommands.add(new ReceiveCommand(
                        expectedSource, expectedSource, command.sourceRef()));

                BatchRefUpdate batch = repository.getRefDatabase().newBatchUpdate();
                batch.setAtomic(true);
                batch.setAllowNonFastForwards(true);
                if (!batch.isAtomic()) {
                    throw new IllegalStateException(
                            "JGit did not retain required atomicity for KEEP disposition");
                }
                batch.addCommand(refCommands);
                batch.execute(walk, NullProgressMonitor.INSTANCE);
                if (refCommands.stream().anyMatch(
                        ref -> ref.getResult() != ReceiveCommand.Result.OK)) {
                    throw new IllegalStateException(
                            "Atomic 2-ref batch for KEEP disposition failed");
                }
                resultingTarget = requiredRef(repository, command.targetRef());
                resultingSource = requiredRef(repository, command.sourceRef());
                if (!resultingTarget.equals(resultId)) {
                    throw new IllegalStateException(
                            "Target ref update did not converge to the merge result");
                }
                if (!resultingSource.equals(expectedSource)) {
                    throw new IllegalStateException(
                            "Source ref was not retained at expected OID in atomic batch");
                }
                sourceDeleted = false;
                atomicRefUpdate = true;
            }

            return new Result(
                    command.sourceRef(), resultingSource.name(), command.targetRef(),
                    expectedTarget.name(), resultId.name(), parents,
                    (disposition == SourceDisposition.KEEP),
                    originIsAncestorOfSource, sourceIsAncestorOfResult, targetIsAncestorOfResult,
                    sourceDeleted, atomicRefUpdate);
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree, List<ObjectId> parents, String principalId, String message) {
        PersonIdent identity = new PersonIdent(
                principalId, "lifecycle@localhost", Instant.EPOCH, ZoneOffset.UTC);
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        commit.setParentIds(parents);
        commit.setAuthor(identity);
        commit.setCommitter(identity);
        commit.setMessage(message + "\n");
        return commit;
    }

    private static RevCommit parseCommit(RevWalk walk, ObjectId id) {
        try {
            return walk.parseCommit(id);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Parent object is not a commit", failure);
        }
    }

    private static void updateRef(
            Repository repository,
            String refName,
            ObjectId expectedOld,
            ObjectId next,
            String reflogMessage) throws IOException {
        RefUpdate update = repository.updateRef(refName);
        update.setExpectedOldObjectId(expectedOld);
        update.setNewObjectId(next);
        update.setRefLogMessage(reflogMessage, false);
        RefUpdate.Result result = update.update();
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
            throw new IllegalStateException("Hosted lifecycle compare-and-set failed: " + result);
        }
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        var ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            return ObjectId.zeroId(); // deleted refs resolve to zero
        }
        return ref.getObjectId();
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        synchronized (repositoryCreationLock) {
            Files.createDirectories(root);
            try (Repository candidate = new FileRepositoryBuilder()
                    .setGitDir(gitDirectory.toFile()).setBare().build()) {
                if (!candidate.getObjectDatabase().exists()) candidate.create(true);
            }
        }
        return new FileRepositoryBuilder().setGitDir(gitDirectory.toFile()).setBare().build();
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> work) {
        return Mono.fromCallable(work::get).subscribeOn(scheduler);
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> { T get() throws Exception; }
}
