package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.InspectCurrentDisposableGitStatePort;

/**
 * Hosted bare-JGit adapter for disposable ref rebuild: single-ref compare-and-swap
 * that resets a disposable ref to a pre-existing reviewed replacement tip.
 * <p>No BatchRefUpdate, no commit synthesis. Single ref CAS only.
 * Reachability check via isMergedInto with gov-limits-v1 semantics.</p>
 */
public final class LocalBareDisposableRebuildAdapter implements
        InspectCurrentDisposableGitStatePort, ExecuteValidatedDisposableRebuildPort, AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Object repositoryCreationLock = new Object();

    public LocalBareDisposableRebuildAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "governance-disposable-rebuild-git");
    }

    @Override
    public Mono<Result> execute(Command command) {
        return blocking(() -> executeSynchronously(command));
    }

    /** Acceptance/setup boundary for creating a real commit object without moving a ref. */
    public Mono<String> createCommit(String repositoryId, List<String> parentObjectIds, String message) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId);
                    RevWalk walk = new RevWalk(repository);
                    ObjectInserter inserter = repository.newObjectInserter()) {
                List<RevCommit> parents = parentObjectIds.stream()
                        .map(ObjectId::fromString)
                        .map(id -> parseCommit(walk, id))
                        .toList();
                ObjectId tree = parents.isEmpty()
                        ? inserter.insert(Constants.OBJ_TREE, new byte[0])
                        : parents.getFirst().getTree().getId();
                ObjectId commitId = inserter.insert(commitBuilder(
                        tree, parents.stream().map(RevCommit::getId).toList(),
                        "acceptance", message));
                inserter.flush();
                return commitId.name();
            }
        });
    }

    /** Acceptance/setup boundary for an exact ref compare-and-set. */
    public Mono<String> compareAndSetRef(
            String repositoryId,
            String refName,
            String expectedOldObjectId,
            String newObjectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                updateRef(repository, refName,
                        ObjectId.fromString(expectedOldObjectId),
                        ObjectId.fromString(newObjectId), "acceptance setup");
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
                return List.of(commit.getParents()).stream()
                        .map(parent -> parent.getId().name()).toList();
            }
        });
    }

    /** Acceptance-visible real Git ancestry (isMergedInto). */
    public Mono<Boolean> isAncestor(String repositoryId, String ancestorId, String descendantId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.isMergedInto(
                        walk.parseCommit(ObjectId.fromString(ancestorId)),
                        walk.parseCommit(ObjectId.fromString(descendantId)));
            }
        });
    }

    @Override
    public Mono<InspectCurrentDisposableGitStatePort.Snapshot> inspect(
            String repositoryId,
            String disposableRef,
            String expectedDisposableObjectId,
            String baseRef,
            String expectedBaseObjectId) {
        return blocking(() -> inspectSynchronously(
                repositoryId, disposableRef, expectedDisposableObjectId,
                baseRef, expectedBaseObjectId));
    }

    private InspectCurrentDisposableGitStatePort.Snapshot inspectSynchronously(
            String repositoryId,
            String disposableRef,
            String expectedDisposableObjectId,
            String baseRef,
            String expectedBaseObjectId) throws Exception {
        try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
            ObjectId currentDisposable = requiredRef(repository, disposableRef);
            ObjectId currentBase = requiredRef(repository, baseRef);
            boolean atomicSupported = true; // bare JGit always supports single-ref CAS
            return new InspectCurrentDisposableGitStatePort.Snapshot(
                    disposableRef, currentDisposable.name(),
                    baseRef, currentBase.name(),
                    atomicSupported);
        }
    }

    private Result executeSynchronously(Command command) throws Exception {
        try (Repository repository = open(command.repositoryId());
                RevWalk walk = new RevWalk(repository)) {
            ObjectId expectedOld = ObjectId.fromString(command.expectedOldObjectId());
            ObjectId replacementTip = ObjectId.fromString(command.replacementTip());

            // Verify current state matches expected
            ObjectId currentDisposable = requiredRef(repository, command.disposableRef());
            if (!currentDisposable.equals(expectedOld)) {
                throw new IllegalStateException(
                        "Hosted disposable ref is not at its expected current object ID");
            }

            // Reachability check: replacement tip must be reachable from base ref
            // Using isMergedInto semantics (gov-limits-v1)
            ObjectId baseRef = requiredRef(repository, command.exactBaseRef());
            if (!replacementTip.equals(ObjectId.zeroId())) {
                RevCommit replacementCommit = walk.parseCommit(replacementTip);
                RevCommit baseCommit = walk.parseCommit(baseRef);
                if (!walk.isMergedInto(baseCommit, replacementCommit)) {
                    throw new IllegalStateException(
                            "Replacement tip is not reachable from the base ref within gov-limits-v1");
                }
            }

            // Single-ref compare-and-swap
            RefUpdate update = repository.updateRef(command.disposableRef());
            update.setExpectedOldObjectId(expectedOld);
            update.setNewObjectId(replacementTip);
            update.setForceUpdate(true);
            update.setRefLogMessage("Disposable ref rebuild by " + command.principalId(), false);
            RefUpdate.Result casResult = update.update();

            if (casResult != RefUpdate.Result.NEW && casResult != RefUpdate.Result.FAST_FORWARD
                    && casResult != RefUpdate.Result.FORCED) {
                throw new IllegalStateException(
                        "Hosted disposable ref CAS failed: " + casResult);
            }

            // Verify post-state
            ObjectId resultingTip = requiredRef(repository, command.disposableRef());
            if (!resultingTip.equals(replacementTip)) {
                throw new IllegalStateException(
                        "Hosted disposable ref did not converge to the replacement tip");
            }

            return new Result(
                    command.disposableRef(),
                    expectedOld.name(),
                    replacementTip.name(),
                    true,
                    true);
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree, List<ObjectId> parents, String principalId, String message) {
        PersonIdent identity = new PersonIdent(principalId, "lifecycle@localhost", Instant.EPOCH, ZoneOffset.UTC);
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

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        var ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            return ObjectId.zeroId();
        }
        return ref.getObjectId();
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
        update.setForceUpdate(true);
        update.setRefLogMessage(reflogMessage, false);
        RefUpdate.Result result = update.update();
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD
                && result != RefUpdate.Result.FORCED) {
            throw new IllegalStateException("Hosted ref update CAS failed: " + result);
        }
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
