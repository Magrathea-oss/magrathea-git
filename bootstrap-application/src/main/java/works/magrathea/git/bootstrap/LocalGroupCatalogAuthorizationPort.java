package works.magrathea.git.bootstrap;

import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.repository.application.LocalBearerPrincipalRepository;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;

/**
 * LOCAL-mode authorization ACL for the namespace-catalog REST surface.
 *
 * <p>Delegates to the identity ACL to identify the single immutable local
 * administrator: only that principal holds root-group/subgroup creation
 * authorization and {@code READ_GROUP}, while any authenticated principal may
 * {@code LIST_GROUPS}. A non-administrator is NOT granted {@code READ_GROUP}: no
 * private-group/permission ACL exists yet, so the system cannot distinguish
 * readable from unreadable groups for a non-administrator; withholding
 * {@code READ_GROUP} keeps absent and unreadable group fetches behind the same
 * concealed RFC 9457 404 (REQ-WEB-017). This is a typed authorization ACL and
 * contains no domain decisions or adapter policy.</p>
 */
public final class LocalGroupCatalogAuthorizationPort
        implements GroupCatalogAuthorizationPort {

    private static final String CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    private static final String CREATE_SUBGROUP = "CREATE_SUBGROUP";
    private static final String LIST_GROUPS = "LIST_GROUPS";
    private static final String READ_GROUP = "READ_GROUP";

    private final LocalBearerPrincipalRepository principalRepository;

    public LocalGroupCatalogAuthorizationPort(
            LocalBearerPrincipalRepository principalRepository) {
        this.principalRepository = principalRepository;
    }

    @Override
    public Mono<Set<String>> resolveCurrentPrincipalCapabilities(
            String principalId, GroupId groupId) {
        UUID claimed;
        try {
            claimed = UUID.fromString(principalId);
        } catch (IllegalArgumentException failure) {
            return Mono.just(Set.of());
        }
        return principalRepository.findActiveImmutableAdministrator(claimed)
                .map(admin -> {
                    if (admin.isPresent()) {
                        return Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                                LIST_GROUPS, READ_GROUP);
                    }
                    // Authenticated non-administrator: may list root groups, but
                    // is NOT granted READ_GROUP. No private-group/permission ACL
                    // exists yet, so the system cannot distinguish readable from
                    // unreadable groups for a non-administrator; withholding
                    // READ_GROUP keeps absent and unreadable group fetches behind
                    // the same concealed RFC 9457 404 (REQ-WEB-017).
                    return Set.of(LIST_GROUPS);
                });
    }
}
