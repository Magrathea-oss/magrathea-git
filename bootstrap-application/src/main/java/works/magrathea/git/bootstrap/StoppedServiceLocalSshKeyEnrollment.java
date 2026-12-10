package works.magrathea.git.bootstrap;

import java.nio.file.Path;
import java.util.UUID;
import works.magrathea.git.identity.access.application.EnrollLocalAdministratorSshKey;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;

/** Holds the installation lock while composing LOCAL identity, key enrollment and SSH runtime initialization. */
final class StoppedServiceLocalSshKeyEnrollment {
    private StoppedServiceLocalSshKeyEnrollment() {}

    static UUID enroll(Path directory, SshPublicKey key) {
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            var root = lock.dataDirectory();
            LocalAdministratorRecoveryState.requireCompleteForRuntime(root);
            try (var identity = new SqliteLocalCredentialExchangeRepository(root, 1, 8)) {
                var layout = OwnerOnlyProvisioningDataLayout.prepare(root);
                UUID administrator;
                try (var keys = new SqliteSshPublicKeyRepository(OwnerOnlyProvisioningDataLayout.sqliteUrl(layout.keyDatabase()), 1, 8);
                        var catalog = SqliteNamespaceCatalogAdapter.forFile(layout.catalogDatabase(), 1, 8)) {
                    var enrollment = new EnrollLocalAdministratorSshKey(identity, keys);
                    administrator = keys.initialize().then(enrollment.enroll(key))
                            .delayUntil(ignored -> catalog.initialize()).toFuture().join();
                } finally {
                    layout.secureAndVerify();
                }
                return administrator;
            }
        }
    }
}
