package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Authorized repository-fetch/creation outcome produced by the application
 * orchestrator for the repository REST surface.
 *
 * <p>Carries the stable repository identity, its admitted name, its derived
 * canonical namespace path, the stable {@link GroupId} of the parent group (used
 * only to advertise HATEOAS navigation links), and the current principal's
 * resolved capability set. {@code parentGroupId} may be {@code null} only when
 * the repository's parent group has no namespace-group-catalog row; the thin
 * adapter then omits the parent-group navigation link.</p>
 *
 * @param repositoryId  the stable repository identity (UUID)
 * @param name          the admitted repository name
 * @param canonicalPath the derived canonical namespace path
 * @param parentGroupId the stable parent {@link GroupId}, or {@code null} when unavailable
 * @param capabilities  the current principal's resolved capability set
 */
public record RepositoryCatalogDetail(
        UUID repositoryId,
        String name,
        String canonicalPath,
        GroupId parentGroupId,
        Set<String> capabilities) {

    public RepositoryCatalogDetail {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(capabilities, "capabilities");
        // parentGroupId may be null only when the repository's parent group has
        // no namespace-group-catalog row; the adapter then omits navigation links.
    }
}
