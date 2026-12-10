package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

/** Current-state catalog boundary for inspecting and admitting historical repositories. */
public interface LegacyRepositoryMigration {
    record Candidate(RepositoryId id, GroupId parentId, RepositoryName name, String route,
                     RepositoryKind kind, Optional<String> governanceFamily) {}

    enum Effect { ADMITTED, REPLAYED }

    record Result(RepositoryId repositoryId, RepositoryKind kind, Effect effect) {}

    record Assessment(Candidate candidate, boolean alreadyAdmitted) {}

    record InventoryWindow(List<RepositoryId> repositoryIds, boolean hasMore) {
        public InventoryWindow {
            repositoryIds = List.copyOf(repositoryIds);
        }
    }

    Mono<InventoryWindow> listLegacyIds(Optional<RepositoryId> after, int limit);

    Mono<Assessment> assess(RepositoryId id);

    Mono<Candidate> inspect(RepositoryId id);

    Mono<Result> admit(Candidate candidate, RepositoryReadinessVerification verification);
}
