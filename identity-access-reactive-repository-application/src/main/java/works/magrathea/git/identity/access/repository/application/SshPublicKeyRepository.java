package works.magrathea.git.identity.access.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;

public interface SshPublicKeyRepository {

    Mono<Void> initialize();

    Mono<Void> save(
            SshPublicKey key,
            SshPublicKeyFingerprint fingerprint,
            String principal,
            boolean active);

    /** Enrolls an unbound key or confirms its exact active binding. An existing different or revoked binding is refused. */
    Mono<Boolean> enrollActive(SshPublicKey key, UUID principalId);

    Mono<String> findPrincipalByFingerprint(SshPublicKeyFingerprint fingerprint);

    Mono<Boolean> isRevoked(SshPublicKeyFingerprint fingerprint);

    void close();
}
