package works.magrathea.git.identity.access.domain;

import java.security.PublicKey;
import java.util.Objects;

public record SshPublicKey(String algorithm, byte[] keyBytes) {

    public SshPublicKey {
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(keyBytes, "keyBytes");
        if (keyBytes.length == 0) {
            throw new IllegalArgumentException("keyBytes must not be empty");
        }
    }

    public static SshPublicKey from(PublicKey publicKey) {
        Objects.requireNonNull(publicKey, "publicKey");
        String algorithm = publicKey.getAlgorithm();
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Public key algorithm must not be blank");
        }
        String sshAlgorithm = mapToSshAlgorithm(algorithm);
        byte[] encoded = publicKey.getEncoded();
        if (encoded == null || encoded.length == 0) {
            throw new IllegalArgumentException("Public key encoding must not be empty");
        }
        return new SshPublicKey(sshAlgorithm, encoded);
    }

    public SshPublicKeyFingerprint fingerprint() {
        return SshPublicKeyFingerprint.from(this);
    }

    private static String mapToSshAlgorithm(String jcaAlgorithm) {
        return switch (jcaAlgorithm) {
            case "RSA" -> "ssh-rsa";
            case "EdDSA" -> "ssh-ed25519";
            case "EC" -> "ecdsa-sha2-nistp256";
            default -> jcaAlgorithm;
        };
    }
}
