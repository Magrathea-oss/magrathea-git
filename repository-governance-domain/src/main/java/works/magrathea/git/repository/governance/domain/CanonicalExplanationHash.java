package works.magrathea.git.repository.governance.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class CanonicalExplanationHash {
    private final String value;

    public CanonicalExplanationHash(byte[] canonicalBytes) {
        if (canonicalBytes == null) {
            throw new InvalidCanonicalBytes();
        }
        value = "sha256:" + HexFormat.of().formatHex(sha256().digest(canonicalBytes));
    }

    public String value() {
        return value;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public static final class InvalidCanonicalBytes extends IllegalArgumentException {
        public InvalidCanonicalBytes() {
            super("Canonical explanation bytes must not be null.");
        }
    }
}
