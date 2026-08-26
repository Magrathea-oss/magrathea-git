package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

/**
 * Purpose-specific inbound application protocol for one READY online VANILLA
 * Repository creation or its exact completed replay ({@code REQ-WEB-022}).
 */
@FunctionalInterface
public interface OnlineVanillaRepositoryReadyCreationPort {

    /** Emits exactly one READY result after all required durable work or read-only replay. */
    Mono<Result> createReady(OnlineVanillaRepositoryCreationCommand command);

    /** Transport-neutral READY result consumed by inbound adapters. */
    record Result(
            RepositoryId repositoryId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind,
            RepositoryState repositoryState,
            String canonicalRoute) {

        public Result {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(repositoryName, "repositoryName");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            Objects.requireNonNull(repositoryState, "repositoryState");
            Objects.requireNonNull(canonicalRoute, "canonicalRoute");
            if (repositoryKind != RepositoryKind.VANILLA
                    || repositoryState != RepositoryState.READY
                    || canonicalRoute.isBlank()) {
                throw new IllegalArgumentException(
                        "A ready-creation result must be a routed READY VANILLA Repository");
            }
        }
    }
}
