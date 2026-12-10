package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.function.BiFunction;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.application.AdmitVerifiedLegacyRepository.VerifyExistingAuthority;
import works.magrathea.git.namespace.catalog.application.LegacyRepositoryMigration;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteLegacyRepositoryMigration;

/** Wires the same stopped-installation authorities for legacy inventory and admission. */
final class StoppedLegacyRepositoryEvidence {
    private StoppedLegacyRepositoryEvidence() {}

    static <T> T withAuthorities(Path directory, BiFunction<LegacyRepositoryMigration, VerifyExistingAuthority, Mono<T>> useCase)
            throws IOException {
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            return invoke(lock.dataDirectory(), useCase);
        }
    }

    private static <T> T invoke(Path directory, BiFunction<LegacyRepositoryMigration, VerifyExistingAuthority, Mono<T>> useCase)
            throws IOException {
        var catalog = directory.resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
        LocalReviewAccessCommand.verifyDatabase(catalog, true);
        var policy = directory.resolve("governance.git");
        verifyPolicyStore(policy);
        try (var state = new SqliteLegacyRepositoryMigration(catalog);
                var current = new LocalBareHostedRepositoryProvisioningAdapter(
                        directory.resolve(OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY), 1, 1);
                var former = new LocalBareHostedRepositoryProvisioningAdapter(
                        directory.resolve(OwnerOnlyProvisioningDataLayout.FORMER_REPOSITORIES_DIRECTORY), 1, 1);
                var governance = new LocalBareGovernanceGitStore(policy)) {
            var authority = new LegacyRepositoryAuthorityAcl(id -> {
                boolean currentAbsent = Files.notExists(current.repositoryDirectory(id), LinkOption.NOFOLLOW_LINKS);
                boolean formerAbsent = Files.notExists(former.repositoryDirectory(id), LinkOption.NOFOLLOW_LINKS);
                if (currentAbsent == formerAbsent) return Mono.error(new IllegalStateException("Expected a single hosted storage location"));
                return (currentAbsent ? former : current).verifyExisting(id);
            }, governance, governance);
            // This OS-local command owns the installation lock through the terminal result.
            return useCase.apply(state, authority).toFuture().join();
        }
    }

    private static void verifyPolicyStore(Path policy) throws IOException {
        if (Files.notExists(policy, LinkOption.NOFOLLOW_LINKS)) return;
        OwnerOnlySshGitRuntimeLayout.validateTree(policy);
        for (String external : new String[] {"commondir", "objects/info/alternates", "objects/info/http-alternates"}) {
            if (!Files.notExists(policy.resolve(external), LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Private governance authority has an external location");
            }
        }
    }
}
