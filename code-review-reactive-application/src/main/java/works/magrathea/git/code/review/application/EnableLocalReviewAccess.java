package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;

/** Explicit installation-owner command granting review access to the installation's active operator. */
public final class EnableLocalReviewAccess {
    public enum Result { ENABLED, ALREADY_ENABLED }

    @FunctionalInterface
    public interface AdmittedGrant {
        Mono<Result> enable(UUID operator, UUID repository);
    }

    private final Supplier<Mono<UUID>> activeOperator;
    private final AdmittedGrant grants;

    public EnableLocalReviewAccess(Supplier<Mono<UUID>> activeOperator, AdmittedGrant grants) {
        this.activeOperator = Objects.requireNonNull(activeOperator);
        this.grants = Objects.requireNonNull(grants);
    }

    public Mono<Result> execute(UUID repository) {
        Objects.requireNonNull(repository);
        return Mono.defer(activeOperator)
                .switchIfEmpty(Mono.error(new IllegalStateException("Local operator unavailable")))
                .flatMap(operator -> grants.enable(operator, repository))
                .switchIfEmpty(Mono.error(new IllegalStateException("Missing review grant result")));
    }
}
