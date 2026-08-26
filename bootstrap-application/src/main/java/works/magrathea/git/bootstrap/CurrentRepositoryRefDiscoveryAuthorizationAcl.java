package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.CurrentRepositoryReadAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/**
 * Bootstrap anti-corruption layer from the namespace RepositoryId ACL to Git application protocol.
 *
 * <p>Only principal plus UUID enter this adapter. It constructs the downstream namespace value,
 * delegates once to the current-read ACL, and translates only Allowed or Denied. Grant provenance
 * remains inside the namespace context and errors propagate unchanged.</p>
 */
public final class CurrentRepositoryRefDiscoveryAuthorizationAcl
        implements StableRepositoryRefDiscoveryAuthorizationPort {

    private final CurrentRepositoryReadAuthorizationPort currentRepositoryReadAuthorization;

    public CurrentRepositoryRefDiscoveryAuthorizationAcl(
            CurrentRepositoryReadAuthorizationPort currentRepositoryReadAuthorization) {
        this.currentRepositoryReadAuthorization = Objects.requireNonNull(
                currentRepositoryReadAuthorization, "currentRepositoryReadAuthorization");
    }

    @Override
    public Mono<Decision> authorize(String principalId, UUID repositoryId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        return currentRepositoryReadAuthorization.authorizeRepositoryRead(
                        principalId, new RepositoryId(repositoryId))
                .map(CurrentRepositoryRefDiscoveryAuthorizationAcl::translate)
                .defaultIfEmpty(new Denied());
    }

    private static Decision translate(RepositoryReadDecision decision) {
        return decision instanceof RepositoryReadDecision.Allowed
                ? new Allowed()
                : new Denied();
    }
}
