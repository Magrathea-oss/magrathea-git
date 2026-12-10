package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewRepositoryContextPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;

/** Translates the Namespace Catalog read contract and its distinct concealment and denial outcomes. */
public final class CatalogReviewRepositoryContext implements ReviewRepositoryContextPort {
    private final GroupCatalogService catalog;

    public CatalogReviewRepositoryContext(GroupCatalogService catalog) { this.catalog = Objects.requireNonNull(catalog); }

    @Override
    public Mono<Context> resolve(String principal, UUID repositoryId) {
        return catalog.findRepositoryDetail(principal, repositoryId)
                .map(detail -> new Context(detail.repositoryId(), detail.canonicalPath(),
                        detail.repositoryKind().map(kind -> switch (kind) {
                            case VANILLA -> PolicyMode.VANILLA;
                            case GOVERNED -> PolicyMode.GOVERNED;
                        }).orElse(PolicyMode.UNCLASSIFIED)))
                .onErrorMap(GroupCatalogResourceNotFoundException.class, ignored -> new PullRequestReadService.NotFound())
                .onErrorMap(GroupCatalogAuthorizationDeniedException.class, ignored -> new PullRequestReadService.Denied());
    }
}
