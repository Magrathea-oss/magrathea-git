package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;

/** Changes one repository merge permission for the active local operator. */
public final class ManageLocalMergePermission {
    @FunctionalInterface
    public interface GovernedAdmission {
        Mono<Boolean> whileReadyAndReadable(UUID operator, UUID repository, Callable<Boolean> grant);
    }

    public interface Permissions {
        boolean grantUnderAdmission(UUID operator, UUID repository) throws Exception;
        Mono<Boolean> revoke(UUID operator, UUID repository);
    }

    private final Supplier<Mono<UUID>> activeOperator;
    private final GovernedAdmission catalog;
    private final Permissions permissions;

    public ManageLocalMergePermission(Supplier<Mono<UUID>> activeOperator, GovernedAdmission catalog, Permissions permissions) {
        this.activeOperator = Objects.requireNonNull(activeOperator);
        this.catalog = Objects.requireNonNull(catalog);
        this.permissions = Objects.requireNonNull(permissions);
    }

    public Mono<Boolean> change(UUID repository, boolean enable) {
        Objects.requireNonNull(repository);
        return Mono.defer(activeOperator)
                .switchIfEmpty(Mono.error(new IllegalStateException("Local operator unavailable")))
                .flatMap(operator -> enable
                        ? catalog.whileReadyAndReadable(operator, repository, () -> permissions.grantUnderAdmission(operator, repository))
                        : permissions.revoke(operator, repository))
                .switchIfEmpty(Mono.error(new IllegalStateException("Missing permission change result")));
    }
}
