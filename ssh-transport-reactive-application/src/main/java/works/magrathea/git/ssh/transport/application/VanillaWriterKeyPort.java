package works.magrathea.git.ssh.transport.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;

/** Conflict-safe accepted-key boundary for stopped-service vanilla provisioning. */
public interface VanillaWriterKeyPort {

    Mono<AcceptedSshPublicKey> find(SshPublicKeyFingerprint fingerprint);

    Mono<AcceptedSshPublicKey> registerActive(
            SshPublicKey key,
            SshPublicKeyFingerprint fingerprint,
            String principalId);
}
