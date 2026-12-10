package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

/** Verifies a stopped installation's existing storage and policy before admitting its catalog identity. */
public final class AdmitVerifiedLegacyRepository {
    @FunctionalInterface
    public interface VerifyExistingAuthority {
        Mono<RepositoryReadinessVerification> verify(LegacyRepositoryMigration.Candidate candidate);
    }

    private final LegacyRepositoryMigration catalog;
    private final VerifyExistingAuthority authority;

    public AdmitVerifiedLegacyRepository(LegacyRepositoryMigration catalog, VerifyExistingAuthority authority) {
        this.catalog = Objects.requireNonNull(catalog);
        this.authority = Objects.requireNonNull(authority);
    }

    public Mono<LegacyRepositoryMigration.Result> execute(RepositoryId id) {
        return catalog.inspect(id)
                .flatMap(candidate -> authority.verify(candidate)
                        .flatMap(verification -> catalog.admit(candidate, verification)))
                .switchIfEmpty(Mono.error(new IllegalStateException("Missing historical repository evidence")));
    }
}
