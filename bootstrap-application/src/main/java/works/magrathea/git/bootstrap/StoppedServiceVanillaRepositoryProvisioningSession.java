package works.magrathea.git.bootstrap;

import java.nio.file.Path;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.ssh.transport.application.ProvisionVanillaRepositoryCommand;
import works.magrathea.git.ssh.transport.application.ProvisionVanillaRepositoryUseCase;
import works.magrathea.git.ssh.transport.application.VanillaRepositoryProvisioningResult;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;

/** Held-lock production assembly for one stopped-service {@code REQ-REPO-004} command. */
final class StoppedServiceVanillaRepositoryProvisioningSession implements AutoCloseable {

    private static final int WORKER_THREADS = 1;
    private static final int WORKER_QUEUE = 16;

    private final OwnerOnlyInstallationLock installationLock;
    private final OwnerOnlyProvisioningDataLayout layout;
    private final SqliteNamespaceCatalogAdapter catalog;
    private final SqliteSshPublicKeyRepository acceptedKeys;
    private final LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private final ProvisionVanillaRepositoryUseCase useCase;

    private StoppedServiceVanillaRepositoryProvisioningSession(
            OwnerOnlyInstallationLock installationLock,
            OwnerOnlyProvisioningDataLayout layout,
            SqliteNamespaceCatalogAdapter catalog,
            SqliteSshPublicKeyRepository acceptedKeys,
            LocalBareHostedRepositoryProvisioningAdapter hostedRepositories) {
        this.installationLock = installationLock;
        this.layout = layout;
        this.catalog = catalog;
        this.acceptedKeys = acceptedKeys;
        this.hostedRepositories = hostedRepositories;
        useCase = new ProvisionVanillaRepositoryUseCase(
                catalog, acceptedKeys, hostedRepositories);
    }

    static StoppedServiceVanillaRepositoryProvisioningSession open(Path dataDirectory) {
        OwnerOnlyInstallationLock lock = OwnerOnlyInstallationLock.acquire(dataDirectory);
        SqliteNamespaceCatalogAdapter catalog = null;
        SqliteSshPublicKeyRepository acceptedKeys = null;
        LocalBareHostedRepositoryProvisioningAdapter hosted = null;
        try {
            OwnerOnlyProvisioningDataLayout layout =
                    OwnerOnlyProvisioningDataLayout.prepare(lock.dataDirectory());
            catalog = new SqliteNamespaceCatalogAdapter(
                    "jdbc:sqlite:" + layout.catalogDatabase(),
                    WORKER_THREADS,
                    WORKER_QUEUE);
            acceptedKeys = new SqliteSshPublicKeyRepository(
                    "jdbc:sqlite:" + layout.keyDatabase(),
                    WORKER_THREADS,
                    WORKER_QUEUE);
            hosted = new LocalBareHostedRepositoryProvisioningAdapter(
                    layout.hostedRepositories(), WORKER_THREADS, WORKER_QUEUE);
            return new StoppedServiceVanillaRepositoryProvisioningSession(
                    lock, layout, catalog, acceptedKeys, hosted);
        } catch (RuntimeException failure) {
            closeAfterOpenFailure(hosted, acceptedKeys, catalog, lock, failure);
            throw failure;
        }
    }

    Mono<VanillaRepositoryProvisioningResult> provision(
            ProvisionVanillaRepositoryCommand command) {
        return catalog.initialize()
                .then(acceptedKeys.initialize())
                .then(useCase.provision(command));
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        try {
            hostedRepositories.close();
        } catch (RuntimeException closeFailure) {
            failure = closeFailure;
        }
        try {
            acceptedKeys.close();
        } catch (RuntimeException closeFailure) {
            failure = append(failure, closeFailure);
        }
        try {
            catalog.close();
        } catch (RuntimeException closeFailure) {
            failure = append(failure, closeFailure);
        }
        try {
            layout.secureAndVerify();
        } catch (RuntimeException closeFailure) {
            failure = append(failure, closeFailure);
        }
        try {
            installationLock.close();
        } catch (RuntimeException closeFailure) {
            failure = append(failure, closeFailure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static void closeAfterOpenFailure(
            LocalBareHostedRepositoryProvisioningAdapter hosted,
            SqliteSshPublicKeyRepository acceptedKeys,
            SqliteNamespaceCatalogAdapter catalog,
            OwnerOnlyInstallationLock lock,
            RuntimeException originalFailure) {
        for (AutoCloseable resource : new AutoCloseable[] {
            hosted, acceptedKeys, catalog, lock
        }) {
            if (resource == null) {
                continue;
            }
            try {
                resource.close();
            } catch (Exception closeFailure) {
                originalFailure.addSuppressed(closeFailure);
            }
        }
    }

    private static RuntimeException append(
            RuntimeException current,
            RuntimeException additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }
}
