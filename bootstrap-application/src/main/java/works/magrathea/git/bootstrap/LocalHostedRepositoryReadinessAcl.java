package works.magrathea.git.bootstrap;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.HostedRepositoryReadinessPort;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;

/**
 * Bootstrap-owned ACL translating Namespace stable identity to Git Repository Service readiness.
 *
 * <p>Only {@link RepositoryId} crosses from Namespace Catalog. The configured JGit adapter never
 * receives a route, principal, grant, or governance-profile fact.</p>
 */
public final class LocalHostedRepositoryReadinessAcl
        implements OnlineVanillaHostedRepositoryReadinessPort {

    private final HostedRepositoryReadinessPort hostedRepositories;

    public LocalHostedRepositoryReadinessAcl(
            LocalBareHostedRepositoryProvisioningAdapter hostedRepositories) {
        this.hostedRepositories = Objects.requireNonNull(
                hostedRepositories, "hostedRepositories");
    }

    @Override
    public Mono<Verification> provisionAndVerifyEmpty(RepositoryId repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return hostedRepositories.provisionAndVerifyEmpty(repositoryId.value())
                .map(gitVerification -> translate(repositoryId, gitVerification));
    }

    private static Verification translate(
            RepositoryId requested,
            HostedRepositoryReadinessPort.Verification gitVerification) {
        if (!requested.value().equals(gitVerification.repositoryId())) {
            throw new IllegalStateException(
                    "Git readiness verification returned a different RepositoryId");
        }
        return new Verification(
                requested,
                StorageAddress.URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY,
                PathSafety.NON_SYMBOLIC_LINK,
                RepositoryShape.BARE_FORMAT_1_REFTABLE,
                gitVerification.symbolicHeadTarget(),
                TenantContent.EMPTY,
                TenantContent.EMPTY);
    }
}
