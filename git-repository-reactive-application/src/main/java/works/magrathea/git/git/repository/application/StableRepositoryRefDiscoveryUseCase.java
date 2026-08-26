package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Denied;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort.RepositoryContext;

/**
 * Stable-identity reference-discovery orchestration for {@code REQ-WEB-030}.
 *
 * <p>This focused application use case preserves the route-based
 * {@link RepositoryBrowsingUseCases#discoverRefs(RepositoryBrowsingUseCases.DiscoverRefsQuery)}
 * protocol used by {@code REQ-REPO-006}. It first resolves the response-only canonical-path
 * projection through the current catalog-detail ACL, verifies that projection retains the requested
 * stable UUID, then evaluates a separate fresh stable-ID authorization lazily and immediately before
 * the unchanged UUID-only {@link HostedRepositoryReadPort#discoverRefs(UUID, int, int)} boundary.
 * No namespace route is reconstructed or used to locate hosted Git.</p>
 */
public final class StableRepositoryRefDiscoveryUseCase {

    private static final Denied DENIED = new Denied();

    private final StableRepositoryRefDiscoveryContextPort context;
    private final StableRepositoryRefDiscoveryAuthorizationPort authorization;
    private final HostedRepositoryReadPort hostedRepository;

    public StableRepositoryRefDiscoveryUseCase(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            HostedRepositoryReadPort hostedRepository) {
        this.context = Objects.requireNonNull(context, "context");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.hostedRepository = Objects.requireNonNull(hostedRepository, "hostedRepository");
    }

    /** Returns one immutable application result after both current ACL decisions. */
    public Mono<RepositoryRefDiscoveryResult> discover(DiscoverRefsByIdQuery query) {
        Objects.requireNonNull(query, "query");
        return Mono.defer(() -> context.resolveAuthorizedContext(
                        query.principalId(), query.repositoryId()))
                .switchIfEmpty(Mono.defer(() -> Mono.error(accessDenied())))
                .flatMap(resolved -> authorizeAndDiscover(resolved, query));
    }

    private Mono<RepositoryRefDiscoveryResult> authorizeAndDiscover(
            RepositoryContext resolved, DiscoverRefsByIdQuery query) {
        if (!query.repositoryId().equals(resolved.repositoryId())) {
            return Mono.error(new IllegalStateException(
                    "Catalog context and requested repository identities differ"));
        }
        return Mono.defer(() -> authorization.authorize(
                        query.principalId(), query.repositoryId()))
                .defaultIfEmpty(DENIED)
                .flatMap(decision -> invokeAllowed(decision, resolved, query));
    }

    private Mono<RepositoryRefDiscoveryResult> invokeAllowed(
            Decision decision,
            RepositoryContext resolved,
            DiscoverRefsByIdQuery query) {
        if (decision instanceof Allowed) {
            return Mono.defer(() -> hostedRepository.discoverRefs(
                            query.repositoryId(), query.branchLimit(), query.tagLimit()))
                    .map(snapshot -> result(resolved, query, snapshot));
        }
        return Mono.error(accessDenied());
    }

    private static RepositoryRefDiscoveryResult result(
            RepositoryContext resolved,
            DiscoverRefsByIdQuery query,
            RepositoryRefSnapshot snapshot) {
        if (!query.repositoryId().equals(snapshot.repositoryId())) {
            throw new IllegalStateException(
                    "Hosted repository and requested repository identities differ");
        }
        return new RepositoryRefDiscoveryResult(resolved.canonicalPath(), snapshot);
    }

    private static RepositoryBrowsingException accessDenied() {
        return new RepositoryBrowsingException(
                Reason.ACCESS_DENIED,
                "Repository is absent or current read permission is denied");
    }

    /** Immutable response projection combining catalog context with the hosted ref snapshot. */
    public record RepositoryRefDiscoveryResult(
            String canonicalPath, RepositoryRefSnapshot snapshot) {
        public RepositoryRefDiscoveryResult {
            canonicalPath = requireText(canonicalPath, "canonicalPath");
            Objects.requireNonNull(snapshot, "snapshot");
        }
    }

    /** Transport-neutral application query; limits are positive and enforced again by hosted Git. */
    public record DiscoverRefsByIdQuery(
            String principalId,
            UUID repositoryId,
            int branchLimit,
            int tagLimit) {

        public DiscoverRefsByIdQuery {
            principalId = requireText(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            if (branchLimit < 1 || tagLimit < 1) {
                throw new IllegalArgumentException("Reference window limits must be positive");
            }
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
