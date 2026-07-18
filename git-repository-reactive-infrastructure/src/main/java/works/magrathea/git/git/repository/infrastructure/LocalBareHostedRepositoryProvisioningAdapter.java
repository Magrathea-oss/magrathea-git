package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.HostedRepositoryProvisioningPort;
import works.magrathea.git.git.repository.application.ProvisionedHostedRepository;

/**
 * Provisions existing-compatible bare JGit storage by stable repository UUID.
 *
 * <p>All filesystem and JGit work is scheduled on an explicitly bounded scheduler. Namespace paths
 * never enter this adapter; the URL-safe Base64-without-padding directory name derives only from
 * the stable UUID.</p>
 */
public final class LocalBareHostedRepositoryProvisioningAdapter
        implements HostedRepositoryProvisioningPort, AutoCloseable {

    private static final String REFTABLE_CONFIG = """
            [core]
            \trepositoryFormatVersion = 1
            \tbare = true
            [extensions]
            \trefStorage = reftable
            """;

    private final Path root;
    private final Scheduler scheduler;
    private final Object provisioningLock = new Object();

    public LocalBareHostedRepositoryProvisioningAdapter(Path root) {
        this(root, 4, 128);
    }

    public LocalBareHostedRepositoryProvisioningAdapter(
            Path root,
            int threadCap,
            int queueCap) {
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "git-repository-provisioning");
    }

    @Override
    public Mono<ProvisionedHostedRepository> provision(UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return Mono.fromCallable(() -> provisionSynchronously(repositoryId))
                .subscribeOn(scheduler);
    }

    /** Filesystem location derived by the same stable-ID mapping used by hosted SSH adapters. */
    public Path repositoryDirectory(UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return root.resolve(safe(repositoryId.toString()) + ".git");
    }

    private ProvisionedHostedRepository provisionSynchronously(UUID repositoryId)
            throws IOException {
        Path gitDirectory = repositoryDirectory(repositoryId);
        synchronized (provisioningLock) {
            Files.createDirectories(root);
            if (Files.isSymbolicLink(gitDirectory)) {
                throw new IOException("Hosted repository directory must not be a symbolic link");
            }
            ensureConfigured(gitDirectory);
            try (Repository repository = build(gitDirectory)) {
                ensureStorageDatabases(repository, gitDirectory);
                ensureSymbolicMainHead(repository);
                requireCompatible(repository);
            }
        }
        return new ProvisionedHostedRepository(repositoryId);
    }

    private static void ensureConfigured(Path gitDirectory) throws IOException {
        Path config = gitDirectory.resolve("config");
        if (Files.exists(config)) {
            return;
        }
        Files.createDirectories(gitDirectory);
        Files.writeString(
                config,
                REFTABLE_CONFIG,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE);
    }

    private static void ensureStorageDatabases(
            Repository repository,
            Path gitDirectory) throws IOException {
        repository.getRefDatabase().create();
        if (!repository.getObjectDatabase().exists()) {
            repository.getObjectDatabase().create();
        }
        Files.createDirectories(gitDirectory.resolve("branches"));
        Files.createDirectories(gitDirectory.resolve("hooks"));
    }

    private static void ensureSymbolicMainHead(Repository repository) throws IOException {
        Ref existingHead = repository.exactRef(Constants.HEAD);
        if (existingHead != null) {
            if (!existingHead.isSymbolic()
                    || !(Constants.R_HEADS + "main").equals(
                            existingHead.getTarget().getName())) {
                throw new IOException("Hosted repository HEAD must target refs/heads/main");
            }
            return;
        }

        RefUpdate head = repository.updateRef(Constants.HEAD);
        head.disableRefLog();
        RefUpdate.Result result = head.link(Constants.R_HEADS + "main");
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.NO_CHANGE) {
            throw new IOException("Cannot initialize hosted repository HEAD: " + result);
        }
    }

    private static void requireCompatible(Repository repository) throws IOException {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong(
                "core", null, "repositoryFormatVersion", 0);
        if (!repository.isBare()
                || format != 1
                || !"reftable".equalsIgnoreCase(refStorage)
                || !repository.getRefDatabase().performsAtomicTransactions()) {
            throw new IOException(
                    "Hosted repository must be bare repository-format-v1 reftable storage");
        }
        if (!(repository.exactRef(Constants.HEAD) != null
                && repository.exactRef(Constants.HEAD).isSymbolic()
                && (Constants.R_HEADS + "main").equals(
                        repository.exactRef(Constants.HEAD).getTarget().getName()))) {
            throw new IOException("Hosted repository HEAD must target refs/heads/main");
        }
    }

    private static Repository build(Path gitDirectory) throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private static String safe(String stableId) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(stableId.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
