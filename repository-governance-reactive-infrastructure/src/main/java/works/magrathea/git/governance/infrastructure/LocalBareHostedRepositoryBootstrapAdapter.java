package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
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
import works.magrathea.git.governance.repository.application.HostedRepositoryBootstrapPort;
import works.magrathea.git.governance.repository.application.HostedRepositoryBootstrapPort.Capabilities;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.bootstrap.CandidateBootstrapRefSnapshot;

/** Local bare hosted-repository JGit adapter with expected-zero atomic ref creation. */
public final class LocalBareHostedRepositoryBootstrapAdapter
        implements HostedRepositoryBootstrapPort, AutoCloseable {

    private static final PersonIdent SEED_AUTHOR = new PersonIdent(
            "Magrathea Bootstrap", "bootstrap@localhost", Instant.EPOCH, ZoneOffset.UTC);
    private static final String REFTABLE_CONFIG = """
            [core]
            \trepositoryFormatVersion = 1
            \tbare = true
            [extensions]
            \trefStorage = reftable
            """;

    private final Path root;
    private final Scheduler scheduler;
    private final Object creationLock = new Object();

    public LocalBareHostedRepositoryBootstrapAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "hosted-repository-git");
    }

    /** Creates a deterministic real commit object without changing refs. */
    public Mono<String> createSeedCommit(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId);
                    ObjectInserter inserter = repository.newObjectInserter()) {
                ObjectId tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setAuthor(SEED_AUTHOR);
                commit.setCommitter(SEED_AUTHOR);
                commit.setMessage("Initialize repository\n");
                ObjectId commitId = inserter.insert(commit);
                inserter.flush();
                return commitId.name();
            }
        });
    }

    @Override
    public Mono<Capabilities> capabilities(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return new Capabilities(supportsAtomicRefTransactions(repository));
            }
        });
    }

    @Override
    public Mono<CandidateBootstrapRefSnapshot> initialize(
            String repositoryId,
            BootstrapDeclaration declaration,
            String exactSeedCommitId) {
        return blocking(() -> initializeSynchronously(repositoryId, declaration, exactSeedCommitId));
    }

    /** Acceptance-visible complete hosted ref snapshot. */
    public Mono<Map<String, String>> refs(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return currentRefs(repository);
            }
        });
    }

    /** Acceptance-visible proof that the exact object is a real commit. */
    public Mono<Boolean> isCommit(String repositoryId, String objectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                walk.parseCommit(ObjectId.fromString(objectId));
                return true;
            }
        });
    }

    private CandidateBootstrapRefSnapshot initializeSynchronously(
            String repositoryId,
            BootstrapDeclaration declaration,
            String exactSeedCommitId) throws Exception {
        ObjectId seed = ObjectId.fromString(exactSeedCommitId);
        try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
            if (!supportsAtomicRefTransactions(repository)) {
                throw new IllegalStateException(
                        "Hosted Git repository cannot guarantee atomic ref transactions");
            }
            walk.parseCommit(seed);
            Map<String, String> before = currentRefs(repository);
            Map<String, String> expectedResult = declaration.exactRefs().stream().collect(
                    java.util.stream.Collectors.toUnmodifiableMap(ref -> ref, ignored -> seed.name()));
            if (before.equals(expectedResult)) {
                return declaration.candidate(seed.name(), true);
            }
            if (!before.isEmpty()) {
                throw new IllegalStateException("Hosted repository is not in the expected uninitialized state");
            }
            List<ReceiveCommand> commands = declaration.exactRefs().stream()
                    .map(ref -> new ReceiveCommand(ObjectId.zeroId(), seed, ref))
                    .toList();
            BatchRefUpdate update = repository.getRefDatabase().newBatchUpdate();
            update.setAtomic(true);
            if (!update.isAtomic()) {
                throw new IllegalStateException("JGit batch did not retain the atomic transaction request");
            }
            update.addCommand(commands);
            update.execute(walk, NullProgressMonitor.INSTANCE);
            if (commands.stream().anyMatch(command -> command.getResult() != ReceiveCommand.Result.OK)) {
                throw new IllegalStateException("Atomic expected-zero ref creation failed: " + commands);
            }
            Map<String, String> after = currentRefs(repository);
            if (!after.equals(expectedResult)) {
                throw new IllegalStateException("Complete hosted ref snapshot verification failed");
            }
            return declaration.candidate(seed.name(), true);
        }
    }

    private Map<String, String> currentRefs(Repository repository) throws IOException {
        List<Ref> refs = repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS);
        return refs.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Ref::getName, ref -> ref.getObjectId().name()));
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        Files.createDirectories(root);
        ensureReftableRepository(gitDirectory);
        Repository repository = build(gitDirectory);
        if (!repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted Git object database was not initialized");
        }
        return repository;
    }

    private void ensureReftableRepository(Path gitDirectory) throws IOException {
        synchronized (creationLock) {
            Path config = gitDirectory.resolve("config");
            if (Files.exists(config)) {
                return;
            }
            Files.createDirectories(gitDirectory);
            // Native Git discovers a reftable repository through these format markers.
            // The actual symbolic HEAD and branch tips live in the reftable.
            Path refs = Files.createDirectories(gitDirectory.resolve("refs"));
            if (!Files.isDirectory(refs, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid refs directory");
            ensureFormatMarker(refs.resolve("heads"), "this repository uses the reftable format\n");
            ensureFormatMarker(gitDirectory.resolve(Constants.HEAD), "ref: refs/heads/.invalid\n");
            Files.writeString(config, REFTABLE_CONFIG, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            try (Repository repository = build(gitDirectory)) {
                if (!supportsAtomicRefTransactions(repository)) {
                    throw new IOException("Configured JGit reftable repository is not atomic");
                }
                repository.getRefDatabase().create();
                repository.getObjectDatabase().create();
                Files.createDirectories(gitDirectory.resolve("branches"));
                Files.createDirectories(gitDirectory.resolve("hooks"));
                var head = repository.updateRef(Constants.HEAD);
                head.disableRefLog();
                var result = head.link(Constants.R_HEADS + "main");
                if (result != org.eclipse.jgit.lib.RefUpdate.Result.NEW
                        && result != org.eclipse.jgit.lib.RefUpdate.Result.NO_CHANGE) {
                    throw new IOException("Cannot initialize hosted repository HEAD: " + result);
                }
            }
        }
    }

    private static void ensureFormatMarker(Path path, String content) throws IOException {
        try {
            Files.writeString(path, content, StandardCharsets.US_ASCII, StandardOpenOption.CREATE_NEW);
        } catch (FileAlreadyExistsException existing) {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) != content.length()
                    || !Files.readString(path, StandardCharsets.US_ASCII).equals(content)) {
                throw new IOException("Unexpected file in the new reftable layout", existing);
            }
        }
    }

    private Repository build(Path gitDirectory) throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private boolean supportsAtomicRefTransactions(Repository repository) {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
        return repository.isBare()
                && format == 1
                && "reftable".equalsIgnoreCase(refStorage)
                && repository.getRefDatabase().performsAtomicTransactions();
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
