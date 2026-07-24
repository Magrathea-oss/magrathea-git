package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Resolves whether a principal is currently authorized to perform a disposable ref rebuild. */
@FunctionalInterface
public interface ResolveDisposableRebuildAuthorizationPort {

    Mono<Boolean> isAuthorized(String repositoryId, String principalId);

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
