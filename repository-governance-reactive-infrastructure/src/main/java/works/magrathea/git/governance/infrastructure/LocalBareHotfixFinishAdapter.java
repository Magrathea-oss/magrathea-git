package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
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
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.merge.ResolveMerger;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTag;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedHotfixFinishPort;
import works.magrathea.git.governance.repository.application.InspectCurrentHotfixGitStatePort;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;


/** Local bare-JGit/reftable adapter for the exact atomic hotfix transaction (2-3 integrations). */
public final class LocalBareHotfixFinishAdapter implements
        InspectCurrentHotfixGitStatePort, ExecuteValidatedHotfixFinishPort, AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;

    public LocalBareHotfixFinishAdapter(Path root) {
        this.root = root;
        scheduler = Schedulers.newBoundedElastic(4, 128, "governance-hotfix-hosted-git");
    }

    @Override
    public Mono<Snapshot> inspect(
            String repositoryId, String sourceRef, String recordedOriginObjectId,
            String mainRef, String developRef, Optional<String> declaredActiveReleaseRef,
            String tagRef) {
        return blocking(() -> inspectSynchronously(repositoryId, sourceRef, recordedOriginObjectId,
                mainRef, developRef, declaredActiveReleaseRef, tagRef));
    }

    @Override
    public Mono<Result> execute(Command command) {
        return blocking(() -> executeSynchronously(command));
    }

    /** Acceptance/setup boundary for a real commit without moving refs. */
    public Mono<String> createCommit(String repositoryId, List<String> parentIds, String message) {
        return blocking(() -> createCommitSynchronously(
                repositoryId, parentIds, message, Optional.empty()));
    }

    /** Acceptance/setup boundary for a commit with an exact text-file tree. */
    public Mono<String> createCommitWithFiles(
            String repositoryId,
            List<String> parentIds,
            String message,
            Map<String, String> files) {
        return blocking(() -> createCommitSynchronously(
                repositoryId, parentIds, message, Optional.of(Map.copyOf(files))));
    }

    private String createCommitSynchronously(
            String repositoryId,
            List<String> parentIds,
            String message,
            Optional<Map<String, String>> exactFiles) throws Exception {
        try (Repository repository = open(repositoryId);
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            List<RevCommit> parents = parentIds.stream().map(ObjectId::fromString)
                    .map(id -> parseCommit(walk, id)).toList();
            ObjectId tree = exactFiles.isPresent()
                    ? writeTextTree(exactFiles.orElseThrow(), inserter)
                    : parents.isEmpty()
                            ? inserter.insert(Constants.OBJ_TREE, new byte[0])
                            : parents.getFirst().getTree().getId();
            ObjectId commit = inserter.insert(commitBuilder(tree,
                    parents.stream().map(RevCommit::getId).toList(),
                    "acceptance", message));
            inserter.flush();
            return commit.name();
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

    /** Acceptance/setup boundary for one exact ref CAS. */
    public Mono<String> compareAndSetRef(
            String repositoryId, String refName, Optional<String> expectedOld, String nextObjectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                RefUpdate update = repository.updateRef(refName);
                update.setExpectedOldObjectId(expectedOld.map(ObjectId::fromString).orElse(ObjectId.zeroId()));
                update.setNewObjectId(ObjectId.fromString(nextObjectId));
                update.setForceUpdate(false);
                update.setRefLogMessage("acceptance hotfix setup", false);
                RefUpdate.Result result = update.update();
                if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
                    throw new IllegalStateException("Hotfix setup compare-and-set failed: " + result);
                }
                return requiredRef(repository, refName).name();
            }
        });
    }

    public Mono<Optional<String>> ref(String repositoryId, String refName) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                Ref ref = repository.exactRef(refName);
                return ref == null || ref.getObjectId() == null
                        ? Optional.empty() : Optional.of(ref.getObjectId().name());
            }
        });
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

    public Mono<List<String>> parentObjectIds(String repositoryId, String commitId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return List.of(walk.parseCommit(ObjectId.fromString(commitId)).getParents()).stream()
                        .map(parent -> parent.getId().name()).toList();
            }
        });
    }

    public Mono<String> annotatedTagTarget(String repositoryId, String tagRef) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevTag tag = walk.parseTag(requiredRef(repository, tagRef));
                return tag.getObject().getId().name();
            }
        });
    }

    public Mono<Boolean> isAncestor(String repositoryId, String ancestor, String descendant) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.isMergedInto(walk.parseCommit(ObjectId.fromString(ancestor)),
                        walk.parseCommit(ObjectId.fromString(descendant)));
            }
        });
    }

    private Snapshot inspectSynchronously(
            String repositoryId, String sourceRef, String recordedOriginObjectId,
            String mainRef, String developRef, Optional<String> activeRef, String tagRef)
            throws Exception {
        try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
            ObjectId source = requiredRef(repository, sourceRef);
            RevCommit sourceCommit = walk.parseCommit(source);
            RevCommit origin = walk.parseCommit(ObjectId.fromString(recordedOriginObjectId));
            LinkedHashSet<String> targetRefs = new LinkedHashSet<>(List.of(mainRef, developRef));
            activeRef.ifPresent(targetRefs::add);
            Map<String, String> present = new HashMap<>();
            for (String refName : targetRefs) {
                Ref ref = repository.exactRef(refName);
                if (ref != null && ref.getObjectId() != null) present.put(refName, ref.getObjectId().name());
            }
            Ref tag = repository.exactRef(tagRef);
            return new Snapshot(sourceRef, source.name(), walk.isMergedInto(origin, sourceCommit),
                    present, tagRef, tag == null || tag.getObjectId() == null,
                    supportsAtomicTransactions(repository));
        }
    }

    private Result executeSynchronously(Command command) throws Exception {
        validateSupported(command);
        try (Repository repository = open(command.repositoryId());
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            if (!supportsAtomicTransactions(repository)) {
                throw new IllegalStateException("GOV-HOTFIX-ATOMICITY-UNAVAILABLE");
            }
            ObjectId expectedSource = ObjectId.fromString(command.expectedSourceObjectId());
            if (!requiredRef(repository, command.sourceRef()).equals(expectedSource)) {
                throw new IllegalStateException("GOV-HOTFIX-SOURCE-CHANGED-BEFORE-BATCH");
            }
            if (repository.exactRef(command.tagRef()) != null) {
                throw new IllegalStateException("GOV-HOTFIX-TAG-NOT-ABSENT-BEFORE-BATCH");
            }
            RevCommit source = walk.parseCommit(expectedSource);
            Map<String, Integration> byId = command.integrations().stream()
                    .collect(Collectors.toUnmodifiableMap(Integration::id, Function.identity()));
            Map<String, ObjectId> results = new HashMap<>();
            for (Integration integration : command.integrations()) {
                ObjectId expectedTarget = ObjectId.fromString(integration.expectedTargetObjectId());
                if (!requiredRef(repository, integration.targetRef()).equals(expectedTarget)) {
                    throw new IllegalStateException("GOV-HOTFIX-TARGET-CHANGED-BEFORE-BATCH");
                }
                RevCommit target = walk.parseCommit(expectedTarget);
                ResolveMerger merger = (ResolveMerger) org.eclipse.jgit.merge.MergeStrategy.RESOLVE
                        .newMerger(repository, true);
                merger.setCommitNames(new String[] { "target", "source" });
                boolean merged = merger.merge(expectedTarget, expectedSource);
                ObjectId resultTree = merger.getResultTreeId();
                if (!merged || resultTree == null) {
                    throw new IllegalStateException(
                            "GOV-HOTFIX-CLEAN-MERGE-RESULT-UNAVAILABLE-BEFORE-BATCH: "
                                    + integration.targetRef());
                }
                ObjectId merge = inserter.insert(commitBuilder(resultTree,
                        List.of(target.getId(), source.getId()), command.principalId(),
                        "Finish hotfix " + command.sourceRef() + " into " + integration.targetRef()));
                results.put(integration.id(), merge);
            }
            if (!byId.containsKey(command.tagTargetIntegrationId())) {
                throw new IllegalStateException("GOV-HOTFIX-TAG-TARGET-MISSING");
            }
            ObjectId tagTarget = results.get(command.tagTargetIntegrationId());
            TagBuilder tag = new TagBuilder();
            tag.setObjectId(tagTarget, Constants.OBJ_COMMIT);
            tag.setTag(shortTagName(command.tagRef()));
            tag.setTagger(identity(command.principalId()));
            tag.setMessage("Hotfix " + shortTagName(command.tagRef()) + "\n");
            ObjectId tagObject = inserter.insert(tag);
            inserter.flush();

            List<ReceiveCommand> commands = new ArrayList<>();
            command.integrations().forEach(integration -> commands.add(new ReceiveCommand(
                    ObjectId.fromString(integration.expectedTargetObjectId()),
                    results.get(integration.id()), integration.targetRef())));
            commands.add(new ReceiveCommand(ObjectId.zeroId(), tagObject, command.tagRef()));
            commands.add(new ReceiveCommand(expectedSource, ObjectId.zeroId(), command.sourceRef()));
            BatchRefUpdate batch = repository.getRefDatabase().newBatchUpdate();
            batch.setAtomic(true);
            batch.setAllowNonFastForwards(true);
            if (!batch.isAtomic()) throw new IllegalStateException("GOV-HOTFIX-ATOMICITY-NOT-RETAINED");
            batch.addCommand(commands);
            batch.execute(walk, NullProgressMonitor.INSTANCE);
            if (commands.stream().anyMatch(value -> value.getResult() != ReceiveCommand.Result.OK)) {
                throw new IllegalStateException("GOV-HOTFIX-ATOMIC-FOUR-REF-BATCH-FAILED");
            }

            List<IntegrationResult> integrationResults = command.integrations().stream()
                    .map(integration -> integrationResult(walk, source, integration,
                            results.get(integration.id()))).toList();
            verifyRefs(repository, command, results, tagObject);
            RevTag persistedTag = walk.parseTag(tagObject);
            if (!persistedTag.getObject().getId().equals(tagTarget)) {
                throw new IllegalStateException("GOV-HOTFIX-TAG-POST-STATE-MISMATCH");
            }
            return new Result(command.sourceRef(), expectedSource.name(), integrationResults,
                    command.tagRef(), tagObject.name(), tagTarget.name(), true, true);
        }
    }

    private static IntegrationResult integrationResult(
            RevWalk walk, RevCommit source, Integration integration, ObjectId resultId) {
        try {
            RevCommit target = walk.parseCommit(ObjectId.fromString(integration.expectedTargetObjectId()));
            RevCommit result = walk.parseCommit(resultId);
            List<String> parents = List.of(result.getParents()).stream()
                    .map(parent -> parent.getId().name()).toList();
            boolean sourceAncestor = walk.isMergedInto(source, result);
            boolean targetAncestor = walk.isMergedInto(target, result);
            if (!parents.equals(List.of(target.getId().name(), source.getId().name()))
                    || !sourceAncestor || !targetAncestor) {
                throw new IllegalStateException("GOV-HOTFIX-MERGE-TOPOLOGY-MISMATCH");
            }
            return new IntegrationResult(integration.id(), integration.targetRef(),
                    target.getId().name(), resultId.name(), parents, sourceAncestor, targetAncestor);
        } catch (IOException failure) {
            throw new IllegalStateException("GOV-HOTFIX-MERGE-VERIFY-FAILED", failure);
        }
    }

    private static void validateSupported(Command command) {
        int integrationCount = command.integrations().size();
        boolean supported = (integrationCount == 2 || integrationCount == 3)
                && command.integrations().stream().map(Integration::targetRef).distinct().count() == integrationCount
                && command.integrations().stream().allMatch(value ->
                        value.strategy() == MergeStrategy.MERGE_COMMIT
                                && value.parentOrder() == LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND)
                && command.tagForm() == LifecycleTagForm.ANNOTATED
                && command.tagSigning() == LifecycleTagSigning.UNSIGNED
                && command.sourceDisposition() == SourceDisposition.DELETE
                && command.atomicity() == AtomicityRequirement.REQUIRED;
        if (!supported) throw new IllegalArgumentException("GOV-HOTFIX-UNSUPPORTED-EFFECT-PLAN");
    }

    private static void verifyRefs(
            Repository repository, Command command, Map<String, ObjectId> results, ObjectId tagObject)
            throws IOException {
        for (Integration integration : command.integrations()) {
            if (!requiredRef(repository, integration.targetRef()).equals(results.get(integration.id()))) {
                throw new IllegalStateException("GOV-HOTFIX-TARGET-POST-STATE-MISMATCH");
            }
        }
        if (!requiredRef(repository, command.tagRef()).equals(tagObject)
                || repository.exactRef(command.sourceRef()) != null) {
            throw new IllegalStateException("GOV-HOTFIX-TAG-OR-SOURCE-POST-STATE-MISMATCH");
        }
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        Repository repository = new FileRepositoryBuilder().setGitDir(gitDirectory.toFile())
                .setBare().build();
        if (!Files.exists(gitDirectory.resolve("config")) || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted Git repository is not initialized");
        }
        return repository;
    }

    private static boolean supportsAtomicTransactions(Repository repository) {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
        return repository.isBare() && format == 1 && "reftable".equalsIgnoreCase(refStorage)
                && repository.getRefDatabase().performsAtomicTransactions();
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        Ref ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            throw new IllegalStateException("Required hotfix ref is unavailable: " + refName);
        }
        return ref.getObjectId();
    }

    private static RevCommit parseCommit(RevWalk walk, ObjectId id) {
        try {
            return walk.parseCommit(id);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Parent object is not a commit", failure);
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree, List<ObjectId> parents, String principalId, String message) {
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        commit.setParentIds(parents);
        commit.setAuthor(identity(principalId));
        commit.setCommitter(identity(principalId));
        commit.setMessage(message + "\n");
        return commit;
    }

    private static PersonIdent identity(String principalId) {
        return new PersonIdent(principalId, "hotfix@localhost", Instant.EPOCH, ZoneOffset.UTC);
    }

    private static String shortTagName(String tagRef) {
        if (!tagRef.startsWith(Constants.R_TAGS) || tagRef.length() == Constants.R_TAGS.length()) {
            throw new IllegalArgumentException("Annotated tag must use refs/tags/");
        }
        return tagRef.substring(Constants.R_TAGS.length());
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
