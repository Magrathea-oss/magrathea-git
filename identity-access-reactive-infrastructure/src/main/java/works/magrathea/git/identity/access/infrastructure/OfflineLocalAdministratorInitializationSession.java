package works.magrathea.git.identity.access.infrastructure;

import java.nio.file.Path;
import works.magrathea.git.identity.access.application.InitializeLocalAdministratorUseCase;
import works.magrathea.git.identity.access.application.LocalAdministratorInitializationService;

/** Held-lock production assembly for one stopped-service local-administrator operation. */
public final class OfflineLocalAdministratorInitializationSession implements AutoCloseable {

    private static final int WORKER_THREADS = 1;
    private static final int WORKER_QUEUE = 4;

    private final OwnerOnlyInstallationLock installationLock;
    private final Argon2idLocalCredentialHasher credentialHasher;
    private final SqliteLocalAdministratorRepository repository;
    private final InitializeLocalAdministratorUseCase useCase;

    private OfflineLocalAdministratorInitializationSession(
            OwnerOnlyInstallationLock installationLock,
            Argon2idLocalCredentialHasher credentialHasher,
            SqliteLocalAdministratorRepository repository) {
        this.installationLock = installationLock;
        this.credentialHasher = credentialHasher;
        this.repository = repository;
        useCase = new LocalAdministratorInitializationService(credentialHasher, repository);
    }

    public static OfflineLocalAdministratorInitializationSession open(Path dataDirectory) {
        OwnerOnlyInstallationLock lock = OwnerOnlyInstallationLock.acquire(dataDirectory);
        Argon2idLocalCredentialHasher hasher = null;
        SqliteLocalAdministratorRepository repository = null;
        try {
            hasher = new Argon2idLocalCredentialHasher(WORKER_THREADS, WORKER_QUEUE);
            repository = new SqliteLocalAdministratorRepository(
                    dataDirectory, WORKER_THREADS, WORKER_QUEUE);
            return new OfflineLocalAdministratorInitializationSession(lock, hasher, repository);
        } catch (RuntimeException failure) {
            if (repository != null) {
                repository.close();
            }
            if (hasher != null) {
                hasher.close();
            }
            try {
                lock.close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    public InitializeLocalAdministratorUseCase useCase() {
        return useCase;
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        try {
            repository.close();
        } catch (RuntimeException closeFailure) {
            failure = closeFailure;
        }
        try {
            credentialHasher.close();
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

    private static RuntimeException append(
            RuntimeException current, RuntimeException additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }
}
