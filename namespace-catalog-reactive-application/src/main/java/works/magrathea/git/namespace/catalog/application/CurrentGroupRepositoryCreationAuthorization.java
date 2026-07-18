package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorizeRepositoryCreationPort;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * Production repository-creation authorization for {@code REQ-REPO-001}.
 *
 * <p>The durable query returns only current positive grants and selects the closest matching group
 * scope. Historical grants, deny rules, and override semantics are outside this authorization
 * boundary.</p>
 */
public final class CurrentGroupRepositoryCreationAuthorization
        implements AuthorizeRepositoryCreationPort {

    private static final RepositoryPermission REQUIRED_PERMISSION =
            RepositoryPermission.REPOSITORY_CREATE;

    private final CurrentGroupPermissionQueryRepository permissions;

    public CurrentGroupRepositoryCreationAuthorization(
            CurrentGroupPermissionQueryRepository permissions) {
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
        return Mono.defer(() -> permissions.findCurrentGroupPermissionScope(
                        principalId, groupPath, REQUIRED_PERMISSION))
                .hasElement();
    }
}
