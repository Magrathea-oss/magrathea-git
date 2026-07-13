package works.magrathea.git.governance.infrastructure;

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
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecutePolicyAllowedRawReceivePackMutationPort;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;

/**
 * JGit reftable adapter for one policy-allowed complete ref transaction.
 * Blocking object and ref operations run only on a dedicated bounded scheduler.
 */
public final class LocalBareHostedRawReceivePackMutationAdapter
        implements ExecutePolicyAllowedRawReceivePackMutationPort, AutoCloseable {

    private static final PersonIdent OBJECT_AUTHOR = new PersonIdent(
            "Magrathea Receive Pack", "receive-pack@localhost", Instant.EPOCH, ZoneOffset.UTC);

    private final Path root;
    private final Scheduler scheduler;

    public LocalBareHostedRawReceivePackMutationAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "hosted-receive-pack-git");
    }

    @Override
    public Mono<Map<String, String>> execute(PolicyAllowedRawReceivePackCommandSet commandSet) {
        return blocking(() -> executeSynchronously(commandSet));
    }

    /** Stores a real commit graph node as if accepted quarantine objects had already been promoted. */
    public Mono<String> storeCommit(
            String repositoryId,
            Optional<String> parentObjectId,
            String message) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId);
                    RevWalk walk = new RevWalk(repository);
                    ObjectInserter inserter = repository.newObjectInserter()) {
                ObjectId tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                if (parentObjectId.isPresent()) {
                    commit.setParentId(walk.parseCommit(ObjectId.fromString(parentObjectId.orElseThrow())));
                }
                commit.setAuthor(OBJECT_AUTHOR);
                commit.setCommitter(OBJECT_AUTHOR);
                commit.setMessage(message + "\n");
                ObjectId commitId = inserter.insert(commit);
                inserter.flush();
                return commitId.name();
            }
        });
    }

    /** Acceptance-visible complete ref snapshot. */
    public Mono<Map<String, String>> refs(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return currentRefs(repository);
            }
        });
    }

    /** Acceptance-visible real graph relationship check. */
    public Mono<Boolean> isAncestor(String repositoryId, String ancestor, String descendant) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.isMergedInto(
                        walk.parseCommit(ObjectId.fromString(ancestor)),
                        walk.parseCommit(ObjectId.fromString(descendant)));
            }
        });
    }

    private Map<String, String> executeSynchronously(
            PolicyAllowedRawReceivePackCommandSet commandSet) throws Exception {
        try (Repository repository = open(commandSet.repositoryId());
                RevWalk walk = new RevWalk(repository)) {
            requireAtomicReftable(repository);
            Map<String, String> before = currentRefs(repository);
            for (RawReceivePackRefCommand command : commandSet.commands()) {
                String actualOld = before.getOrDefault(
                        command.refName(), RawReceivePackRefCommand.ZERO_OBJECT_ID);
                if (!actualOld.equals(command.oldObjectId())) {
                    throw new IllegalStateException(
                            "Expected-old object ID no longer matches " + command.refName());
                }
                if (!RawReceivePackRefCommand.ZERO_OBJECT_ID.equals(command.newObjectId())) {
                    walk.parseAny(ObjectId.fromString(command.newObjectId()));
                }
            }

            List<ReceiveCommand> commands = commandSet.commands().stream()
                    .map(command -> new ReceiveCommand(
                            ObjectId.fromString(command.oldObjectId()),
                            ObjectId.fromString(command.newObjectId()),
                            command.refName()))
                    .toList();
            BatchRefUpdate update = repository.getRefDatabase().newBatchUpdate();
            update.setAtomic(true);
            update.setAllowNonFastForwards(true);
            if (!update.isAtomic()) {
                throw new IllegalStateException("JGit did not retain the atomic ref transaction request");
            }
            update.addCommand(commands);
            update.execute(walk, NullProgressMonitor.INSTANCE);
            if (commands.stream().anyMatch(command -> command.getResult() != ReceiveCommand.Result.OK)) {
                throw new IllegalStateException("Expected-old atomic ref transaction failed: " + commands);
            }

            Map<String, String> after = currentRefs(repository);
            for (RawReceivePackRefCommand command : commandSet.commands()) {
                String actualNew = after.getOrDefault(
                        command.refName(), RawReceivePackRefCommand.ZERO_OBJECT_ID);
                if (!actualNew.equals(command.newObjectId())) {
                    throw new IllegalStateException("Post-transaction ref verification failed");
                }
            }
            return after;
        }
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
        if (!Files.exists(gitDirectory.resolve("config"))
                || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted Git repository is not initialized");
        }
        return repository;
    }

    private static void requireAtomicReftable(Repository repository) {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
        if (!repository.isBare() || format != 1 || !"reftable".equalsIgnoreCase(refStorage)
                || !repository.getRefDatabase().performsAtomicTransactions()) {
            throw new IllegalStateException("Raw receive-pack mutation requires atomic JGit reftable");
        }
    }

    private static Map<String, String> currentRefs(Repository repository) throws IOException {
        List<Ref> refs = repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS);
        return refs.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Ref::getName, ref -> ref.getObjectId().name()));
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
