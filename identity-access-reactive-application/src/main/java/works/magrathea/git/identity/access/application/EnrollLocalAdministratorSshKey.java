package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorPrincipalRepository;
import works.magrathea.git.identity.access.repository.application.SshPublicKeyRepository;

/** Identifies the existing LOCAL administrator and enrolls a key without assigning repository access. */
public final class EnrollLocalAdministratorSshKey {
    private final LocalAdministratorPrincipalRepository principals;
    private final SshPublicKeyRepository keys;

    public EnrollLocalAdministratorSshKey(LocalAdministratorPrincipalRepository principals, SshPublicKeyRepository keys) {
        this.principals = Objects.requireNonNull(principals, "principals");
        this.keys = Objects.requireNonNull(keys, "keys");
    }

    public Mono<UUID> enroll(SshPublicKey key) {
        Objects.requireNonNull(key, "key");
        return Mono.defer(principals::findActiveSingletonAdministrator)
                .flatMap(principal -> keys.enrollActive(key, principal).filter(Boolean::booleanValue).map(accepted -> principal));
    }
}
