package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Optional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

/** Projects the stopped installation's legacy catalog and verifies one bounded page of Git and policy authority. */
public final class InventoryLegacyRepositories {
    public static final int MAX_PAGE_SIZE = 20;

    public enum Status { ADMISSIBLE, ALREADY_ADMITTED, CATALOG_UNVERIFIED, AUTHORITY_UNVERIFIED }

    public record Entry(RepositoryId repositoryId, Optional<RepositoryKind> kind, Status status) {}

    public record Page(List<Entry> entries, Optional<RepositoryId> nextAfterRepositoryId) {
        public Page {
            entries = List.copyOf(entries);
        }
    }

    private final LegacyRepositoryMigration catalog;
    private final AdmitVerifiedLegacyRepository.VerifyExistingAuthority authority;

    public InventoryLegacyRepositories(LegacyRepositoryMigration catalog,
            AdmitVerifiedLegacyRepository.VerifyExistingAuthority authority) {
        this.catalog = catalog;
        this.authority = authority;
    }

    public Mono<Page> execute(Optional<RepositoryId> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) return Mono.error(new IllegalArgumentException("Invalid inventory page size"));
        return catalog.listLegacyIds(after, limit).flatMap(window -> Flux.fromIterable(window.repositoryIds())
                .concatMap(this::assess)
                .collectList()
                .map(entries -> new Page(entries, window.hasMore() ? Optional.of(window.repositoryIds().getLast()) : Optional.empty())));
    }

    private Mono<Entry> assess(RepositoryId id) {
        var unverifiedCatalog = new Entry(id, Optional.empty(), Status.CATALOG_UNVERIFIED);
        return catalog.assess(id).onErrorResume(failure -> Mono.empty())
                .flatMap(assessment -> {
                    var candidate = assessment.candidate();
                    var kind = Optional.of(candidate.kind());
                    var verified = new Entry(id, kind, assessment.alreadyAdmitted() ? Status.ALREADY_ADMITTED : Status.ADMISSIBLE);
                    var unverified = new Entry(id, kind, Status.AUTHORITY_UNVERIFIED);
                    var expected = new RepositoryReadinessVerification(id, candidate.parentId(), candidate.name(), candidate.kind());
                    return Mono.defer(() -> authority.verify(candidate)).filter(expected::equals).map(proof -> verified)
                            .defaultIfEmpty(unverified)
                            .onErrorReturn(unverified);
                })
                .defaultIfEmpty(unverifiedCatalog);
    }
}
