package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorizeRepositoryCreationPort;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * Production repository-creation authorization for {@code REQ-REPO-001}.
 *
 * <p>Namespace Catalog resolves the compatibility route exactly once to stable Group identity.
 * The Identity and Access query then returns only the nearest current positive grant by
 * {@code GroupId}. Historical grants, deny rules, and override semantics are outside this
 * authorization boundary.</p>
 */
public final class CurrentGroupRepositoryCreationAuthorization
        implements AuthorizeRepositoryCreationPort {

    private static final RepositoryPermission REQUIRED_PERMISSION =
            RepositoryPermission.REPOSITORY_CREATE;

    private final NamespaceGroupCatalogQueryRepository groups;
    private final CurrentGroupPermissionQueryRepository permissions;

    public CurrentGroupRepositoryCreationAuthorization(
            NamespaceGroupCatalogQueryRepository groups,
            CurrentGroupPermissionQueryRepository permissions) {
        this.groups = Objects.requireNonNull(groups, "groups");
        this.permissions = Objects.requireNonNull(permissions, "permissions");
    }

    @Override
    public Mono<Boolean> mayCreate(
            String principalId,
            NamespacePath groupPath,
            String repositoryName) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupPath, "groupPath");
        Objects.requireNonNull(repositoryName, "repositoryName");
        return Mono.defer(() -> groups.findGroupByCanonicalPath(groupPath))
                .flatMap(group -> permissions.findNearestCurrentGroupPermission(
                        principalId, group.id(), REQUIRED_PERMISSION))
                .hasElement();
    }
}
