package works.magrathea.git.identity.access.repository.application;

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

    Mono<String> findPrincipalByFingerprint(SshPublicKeyFingerprint fingerprint);

    Mono<Boolean> isRevoked(SshPublicKeyFingerprint fingerprint);

    void close();
}
