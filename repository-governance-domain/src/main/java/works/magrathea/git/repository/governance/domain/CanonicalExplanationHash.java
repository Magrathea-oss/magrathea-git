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

    private CanonicalExplanationHash(CanonicalExplanationText canonicalHash) {
        value = canonicalHash.value();
    }

    public static CanonicalExplanationHash fromCanonicalText(CanonicalExplanationText canonicalHash) {
        if (canonicalHash == null || !canonicalHash.value().matches("sha256:[0-9a-f]{64}")) {
            throw new InvalidCanonicalHash();
        }
        return new CanonicalExplanationHash(canonicalHash);
    }

    public String value() {
        return value;
    }

    public CanonicalExplanationValue canonicalValue() {
        return CanonicalExplanationValue.text(new CanonicalExplanationText(value));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public static final class InvalidCanonicalHash extends IllegalArgumentException {
        public InvalidCanonicalHash() {
            super("Canonical explanation hash must be sha256: followed by exactly 64 lowercase ASCII hexadecimal digits.");
        }
    }

    public static final class InvalidCanonicalBytes extends IllegalArgumentException {
        public InvalidCanonicalBytes() {
            super("Canonical explanation bytes must not be null.");
        }
    }
}
