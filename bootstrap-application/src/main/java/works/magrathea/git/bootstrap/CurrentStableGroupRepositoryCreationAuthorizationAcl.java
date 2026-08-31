package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.Set;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * Stable-identity ACL for online VANILLA Repository creation and completion.
 *
 * <p>The downstream {@code CREATE_REPOSITORY} capability translates only to the current positive
 * Identity and Access tuple {@code (principal, GroupId, REPOSITORY_CREATE)}. The exact point query
 * deliberately has no LOCAL-administrator, route, inherited-grant, prior-capability, direct
 * Repository-grant, legacy-table, or storage fallback. An absent tuple therefore emits an empty
 * capability set and lets the existing application process manager raise its typed denial before
 * Git or catalog completion work.</p>
 *
 * <p>This ACL is the production correction exercised by {@code REQ-REPO-012}; root/subgroup/list
 * and read capabilities remain delegated to the separate LOCAL REST-surface ACL.</p>
 */
public final class CurrentStableGroupRepositoryCreationAuthorizationAcl
        implements GroupCatalogAuthorizationPort {

    private static final String CREATE_REPOSITORY = "CREATE_REPOSITORY";
    private static final RepositoryPermission REQUIRED_PERMISSION =
            RepositoryPermission.REPOSITORY_CREATE;

    private final CurrentGroupPermissionQueryRepository currentGroupPermissions;

    public CurrentStableGroupRepositoryCreationAuthorizationAcl(
            CurrentGroupPermissionQueryRepository currentGroupPermissions) {
        this.currentGroupPermissions = Objects.requireNonNull(
                currentGroupPermissions, "currentGroupPermissions");
    }

    @Override
    public Mono<Set<String>> resolveCurrentPrincipalCapabilities(
            String principalId, GroupId groupId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        if (principalId.isBlank()) {
            return Mono.just(Set.of());
        }
        return Mono.defer(() -> currentGroupPermissions.findCurrentGroupPermission(
                        principalId, groupId, REQUIRED_PERMISSION))
                .map(ignored -> Set.of(CREATE_REPOSITORY))
                .defaultIfEmpty(Set.of());
    }
}
