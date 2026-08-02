package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;

/** Current accepted-key state used by stopped-service vanilla provisioning. */
public record AcceptedSshPublicKey(
        SshPublicKey key,
        SshPublicKeyFingerprint fingerprint,
        String principalId,
        boolean active) {

    public AcceptedSshPublicKey {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(principalId, "principalId");
        if (principalId.isBlank()) {
            throw new IllegalArgumentException("principalId must not be blank");
        }
        if (!key.fingerprint().equals(fingerprint)) {
            throw new IllegalArgumentException("Public key and fingerprint must match");
        }
    }
}
