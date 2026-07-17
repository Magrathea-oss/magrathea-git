package works.magrathea.git.identity.access.infrastructure;

import java.nio.file.Path;
import java.util.Objects;
import works.magrathea.git.identity.access.application.LocalAdministratorRecoveryFailpoint;
import works.magrathea.git.identity.access.application.LocalAdministratorRecoveryService;
import works.magrathea.git.identity.access.application.RecoverLocalAdministratorUseCase;

/** Held-lock production assembly for one stopped-service recovery operation. */
public final class OfflineLocalAdministratorRecoverySession implements AutoCloseable {

    private static final int WORKER_THREADS = 1;
    private static final int WORKER_QUEUE = 4;

    private final OwnerOnlyInstallationLock installationLock;
    private final Argon2idLocalCredentialHasher credentialHasher;
    private final Argon2idLocalCredentialVerifier credentialVerifier;
    private final CrashSafeLocalAdministratorRecoveryRepository repository;
    private final RecoverLocalAdministratorUseCase useCase;

    private OfflineLocalAdministratorRecoverySession(
            OwnerOnlyInstallationLock installationLock,
            Argon2idLocalCredentialHasher credentialHasher,
            Argon2idLocalCredentialVerifier credentialVerifier,
            CrashSafeLocalAdministratorRecoveryRepository repository,
            LocalAdministratorRecoveryFailpoint failpoint) {
        this.installationLock = installationLock;
        this.credentialHasher = credentialHasher;
        this.credentialVerifier = credentialVerifier;
        this.repository = repository;
        useCase = new LocalAdministratorRecoveryService(
                credentialHasher, credentialVerifier, repository, failpoint);
    }

    public static OfflineLocalAdministratorRecoverySession open(Path dataDirectory) {
        return open(dataDirectory, LocalAdministratorRecoveryFailpoint.NONE);
    }

    /** Opens the production session with an optional deterministic Story-BDD interruption seam. */
    public static OfflineLocalAdministratorRecoverySession open(
            Path dataDirectory, LocalAdministratorRecoveryFailpoint failpoint) {
        Objects.requireNonNull(failpoint, "failpoint");
        OwnerOnlyInstallationLock lock = OwnerOnlyInstallationLock.acquire(dataDirectory);
        Argon2idLocalCredentialHasher hasher = null;
        Argon2idLocalCredentialVerifier verifier = null;
        CrashSafeLocalAdministratorRecoveryRepository repository = null;
        try {
            hasher = new Argon2idLocalCredentialHasher(WORKER_THREADS, WORKER_QUEUE);
            verifier = new Argon2idLocalCredentialVerifier(WORKER_THREADS, WORKER_QUEUE);
            repository = new CrashSafeLocalAdministratorRecoveryRepository(
                    lock, WORKER_THREADS, WORKER_QUEUE, failpoint);
            return new OfflineLocalAdministratorRecoverySession(
                    lock, hasher, verifier, repository, failpoint);
        } catch (RuntimeException failure) {
            closeAfterOpenFailure(repository, verifier, hasher, lock, failure);
            throw failure;
        }
    }

    public RecoverLocalAdministratorUseCase useCase() {
        return useCase;
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        failure = close(repository, failure);
        failure = close(credentialVerifier, failure);
        failure = close(credentialHasher, failure);
        failure = close(installationLock, failure);
        if (failure != null) {
            throw failure;
        }
    }

    private static void closeAfterOpenFailure(
            AutoCloseable repository,
            AutoCloseable verifier,
            AutoCloseable hasher,
            AutoCloseable lock,
            RuntimeException original) {
        for (AutoCloseable resource : new AutoCloseable[] {
                repository, verifier, hasher, lock}) {
            if (resource == null) {
                continue;
            }
            try {
                resource.close();
            } catch (Exception closeFailure) {
                original.addSuppressed(closeFailure);
            }
        }
    }

    private static RuntimeException close(
            AutoCloseable resource, RuntimeException current) {
        try {
            resource.close();
            return current;
        } catch (Exception closeFailure) {
            RuntimeException failure = closeFailure instanceof RuntimeException runtime
                    ? runtime
                    : new LocalAdministratorInfrastructureException(closeFailure);
            if (current == null) {
                return failure;
            }
            current.addSuppressed(failure);
            return current;
        }
    }
}
