package works.magrathea.git.code.review.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.merge.ResolveMerger;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Local bare hosted-Git adapter that creates a real two-parent merge commit and CAS-updates its target ref. */
public final class LocalBarePullRequestMergeAdapter
        implements ExecuteValidatedPullRequestMergePort, AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Object repositoryCreationLock = new Object();

    public LocalBarePullRequestMergeAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "code-review-hosted-git");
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
            CommitBuilder commit = commitBuilder(
                    tree, parents.stream().map(RevCommit::getId).toList(), "acceptance", message);
            ObjectId commitId = inserter.insert(commit);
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
            String repositoryId, String refName, Optional<String> expectedOldObjectId, String newObjectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                ObjectId expected = expectedOldObjectId.map(ObjectId::fromString).orElse(ObjectId.zeroId());
                ObjectId next = ObjectId.fromString(newObjectId);
                updateRef(repository, refName, expected, next);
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

    /** Acceptance-visible real commit parent topology. */
    public Mono<List<String>> parentObjectIds(String repositoryId, String commitId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevCommit commit = walk.parseCommit(ObjectId.fromString(commitId));
                return List.of(commit.getParents()).stream().map(parent -> parent.getId().name()).toList();
            }
        });
    }

    private Result executeSynchronously(Command command) throws Exception {
        if (command.strategy() != MergeStrategy.MERGE_COMMIT) {
            throw new IllegalArgumentException("Hosted adapter supports only an explicit merge-commit effect");
        }
        try (Repository repository = open(command.repositoryId());
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId expectedSource = ObjectId.fromString(command.expectedSourceTip());
            ObjectId expectedTarget = ObjectId.fromString(command.expectedTargetTip());
            ObjectId currentSource = requiredRef(repository, command.sourceRef());
            ObjectId currentTarget = requiredRef(repository, command.targetRef());
            if (!currentSource.equals(expectedSource) || !currentTarget.equals(expectedTarget)) {
                throw new IllegalStateException("Hosted source or target ref changed before merge execution");
            }
            RevCommit source = walk.parseCommit(currentSource);
            RevCommit target = walk.parseCommit(currentTarget);
            ResolveMerger merger = (ResolveMerger) org.eclipse.jgit.merge.MergeStrategy.RESOLVE
                    .newMerger(repository, true);
            merger.setCommitNames(new String[] { "target", "source" });
            boolean merged = merger.merge(expectedTarget, expectedSource);
            ObjectId resultTree = merger.getResultTreeId();
            if (!merged || resultTree == null) {
                throw new IllegalStateException(
                        "Three-way merge for pull-request merge commit failed");
            }
            CommitBuilder merge = commitBuilder(
                    resultTree, List.of(target.getId(), source.getId()),
                    command.principalId(), "Merge pull request " + command.pullRequestId());
            ObjectId resultId = inserter.insert(merge);
            inserter.flush();

            RevCommit persisted = walk.parseCommit(resultId);
            List<String> parents = List.of(persisted.getParents()).stream()
                    .map(parent -> parent.getId().name())
                    .toList();
            if (!parents.equals(List.of(expectedTarget.name(), expectedSource.name()))) {
                throw new IllegalStateException("Persisted merge result does not have the validated topology");
            }
            updateRef(repository, command.targetRef(), expectedTarget, resultId);
            if (!requiredRef(repository, command.targetRef()).equals(resultId)) {
                throw new IllegalStateException("Target ref verification failed after compare-and-set");
            }
            return new Result(command.targetRef(), expectedTarget.name(), resultId.name(), parents);
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree,
            List<ObjectId> parents,
            String principalId,
            String message) {
        PersonIdent identity = new PersonIdent(
                principalId, "merge@localhost", Instant.EPOCH, ZoneOffset.UTC);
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
            Repository repository, String refName, ObjectId expectedOld, ObjectId next) throws IOException {
        RefUpdate update = repository.updateRef(refName);
        update.setExpectedOldObjectId(expectedOld);
        update.setNewObjectId(next);
        update.setRefLogMessage("typed pull-request compare-and-set", false);
        RefUpdate.Result result = update.update();
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
            throw new IllegalStateException("Hosted target compare-and-set failed: " + result);
        }
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        var ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            throw new IllegalStateException("Required hosted ref is unavailable: " + refName);
        }
        return ref.getObjectId();
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        synchronized (repositoryCreationLock) {
            Files.createDirectories(root);
            try (Repository candidate = new FileRepositoryBuilder()
                    .setGitDir(gitDirectory.toFile()).setBare().build()) {
                if (!candidate.getObjectDatabase().exists()) {
                    candidate.create(true);
                }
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
