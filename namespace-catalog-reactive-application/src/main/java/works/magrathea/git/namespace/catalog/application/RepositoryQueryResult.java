package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Objects;

/** Side-effect-free repository query result with explicit commit visibility. */
public record RepositoryQueryResult(
        List<RepositoryListItem> repositories,
        ProjectionLagStatus projectionLagStatus) {

    public RepositoryQueryResult {
        repositories = List.copyOf(repositories);
        Objects.requireNonNull(projectionLagStatus, "projectionLagStatus");
    }
}
