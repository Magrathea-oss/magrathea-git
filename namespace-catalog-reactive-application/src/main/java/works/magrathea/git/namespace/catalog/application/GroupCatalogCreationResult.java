package works.magrathea.git.namespace.catalog.application;

import java.util.Set;
import works.magrathea.git.namespace.catalog.domain.Group;

/**
 * Authorized group-creation outcome produced by the application orchestrator.
 *
 * <p>Carries the admitted {@link Group} and the current principal's resolved
 * capability set so the thin adapter can map authorization-filtered HATEOAS
 * affordances for the freshly created group.</p>
 *
 * @param group        the admitted and persisted {@link Group}
 * @param capabilities the current principal's resolved capability set
 */
public record GroupCatalogCreationResult(Group group, Set<String> capabilities) {
    public GroupCatalogCreationResult {
        java.util.Objects.requireNonNull(group, "group");
        java.util.Objects.requireNonNull(capabilities, "capabilities");
    }
}
