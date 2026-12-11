package works.magrathea.git.web.experience.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.PullRequestReadService.CollectionUnavailable;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryCatalogDetail;

/** Composes authorized Catalog detail with the current Code Review navigation affordance. */
public final class ReadRepositoryWebDetail {
    private final GroupCatalogService catalog;
    private final ReviewNavigation reviews;

    public ReadRepositoryWebDetail(GroupCatalogService catalog, ReviewNavigation reviews) {
        this.catalog = Objects.requireNonNull(catalog);
        this.reviews = Objects.requireNonNull(reviews);
    }

    public Mono<Detail> read(String principal, UUID repositoryId) {
        return catalog.findRepositoryDetail(principal, repositoryId)
                .flatMap(repository -> reviews.mayNavigate(principal, repository.repositoryId())
                        .map(available -> new Detail(repository, available, false, !available))
                        .defaultIfEmpty(new Detail(repository, false, false, false))
                        .onErrorResume(CollectionUnavailable.class,
                                unavailable -> Mono.just(new Detail(repository, false, true, false))));
    }

    @FunctionalInterface
    public interface ReviewNavigation {
        Mono<Boolean> mayNavigate(String principal, UUID admittedRepositoryId);
    }

    public record Detail(RepositoryCatalogDetail repository, boolean reviewNavigationAvailable,
                         boolean reviewNavigationTemporarilyUnavailable, boolean reviewNavigationDenied) {}
}
