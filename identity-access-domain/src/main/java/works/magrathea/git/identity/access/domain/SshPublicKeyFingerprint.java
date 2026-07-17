package works.magrathea.git.identity.access.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

public record SshPublicKeyFingerprint(String hex) {

    public SshPublicKeyFingerprint {
        Objects.requireNonNull(hex, "hex");
        if (!hex.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException(
                    "SHA-256 fingerprint must be exactly 64 lowercase hex characters");
        }
    }

    public static SshPublicKeyFingerprint from(SshPublicKey key) {
        Objects.requireNonNull(key, "key");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(key.keyBytes());
            return new SshPublicKeyFingerprint(bytesToHex(hash));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
