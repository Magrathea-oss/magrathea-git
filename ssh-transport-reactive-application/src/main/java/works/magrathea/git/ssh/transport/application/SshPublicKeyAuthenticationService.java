package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;
import works.magrathea.git.identity.access.domain.TransportUsername;
import works.magrathea.git.identity.access.repository.application.SshPublicKeyRepository;

public final class SshPublicKeyAuthenticationService {

    private final SshPublicKeyRepository repository;

    public SshPublicKeyAuthenticationService(SshPublicKeyRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Mono<String> authenticate(SshPublicKey key, String username) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(username, "username");
        if (!TransportUsername.git().value().equals(username)) {
            return Mono.empty();
        }
        SshPublicKeyFingerprint fingerprint = key.fingerprint();
        return repository.findPrincipalByFingerprint(fingerprint)
                .flatMap(principal -> repository.isRevoked(fingerprint)
                        .map(revoked -> revoked ? null : principal))
                .filter(Objects::nonNull);
    }
}
