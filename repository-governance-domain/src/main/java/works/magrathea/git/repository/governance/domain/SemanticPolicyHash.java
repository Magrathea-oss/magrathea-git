package works.magrathea.git.repository.governance.domain;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

public final class SemanticPolicyHash {
    private final String value;

    public SemanticPolicyHash(Map<String, String> normalizedFields) {
        MessageDigest digest = sha256();
        new TreeMap<>(normalizedFields).forEach((key, fieldValue) -> {
            update(digest, key);
            update(digest, fieldValue);
        });
        value = "sha256:" + HexFormat.of().formatHex(digest.digest());
    }

    public String value() {
        return value;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static void update(MessageDigest digest, String field) {
        byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES)
                .order(ByteOrder.BIG_ENDIAN)
                .putInt(bytes.length)
                .array());
        digest.update(bytes);
    }
}
