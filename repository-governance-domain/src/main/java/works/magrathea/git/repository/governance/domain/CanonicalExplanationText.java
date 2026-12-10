package works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;

public record CanonicalExplanationText(String value) implements Comparable<CanonicalExplanationText> {
    private static final long MAXIMUM_UTF_8_BYTES = GovernanceLimitSet.v1()
            .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES);

    public CanonicalExplanationText {
        if (value == null || !isWellFormedAndWithinScalarUtf8Limit(value)) {
            throw new InvalidText();
        }
    }

    @Override
    public int compareTo(CanonicalExplanationText other) {
        return value.compareTo(other.value);
    }

    public byte[] canonicalJsonBytes() {
        StringBuilder canonicalJson = new StringBuilder(value.length() + 2).append('"');
        for (int index = 0; index < value.length(); index++) {
            char codeUnit = value.charAt(index);
            switch (codeUnit) {
                case '"' -> canonicalJson.append("\\\"");
                case '\\' -> canonicalJson.append("\\\\");
                case '\b' -> canonicalJson.append("\\b");
                case '\t' -> canonicalJson.append("\\t");
                case '\n' -> canonicalJson.append("\\n");
                case '\f' -> canonicalJson.append("\\f");
                case '\r' -> canonicalJson.append("\\r");
                default -> {
                    if (codeUnit <= 0x1f) {
                        canonicalJson.append("\\u00")
                                .append(Character.forDigit(codeUnit >>> 4, 16))
                                .append(Character.forDigit(codeUnit & 0x0f, 16));
                    } else {
                        canonicalJson.append(codeUnit);
                    }
                }
            }
        }
        return canonicalJson.append('"').toString().getBytes(StandardCharsets.UTF_8);
    }

    private static boolean isWellFormedAndWithinScalarUtf8Limit(String value) {
        long utf8Bytes = 0L;
        for (int index = 0; index < value.length(); index++) {
            char codeUnit = value.charAt(index);
            if (Character.isHighSurrogate(codeUnit)) {
                if (++index == value.length() || !Character.isLowSurrogate(value.charAt(index))) {
                    return false;
                }
                utf8Bytes += 4;
            } else if (Character.isLowSurrogate(codeUnit)) {
                return false;
            } else if (codeUnit <= 0x7f) {
                utf8Bytes++;
            } else if (codeUnit <= 0x7ff) {
                utf8Bytes += 2;
            } else {
                utf8Bytes += 3;
            }
            if (utf8Bytes > MAXIMUM_UTF_8_BYTES) {
                return false;
            }
        }
        return true;
    }

    public static final class InvalidText extends IllegalArgumentException {
        public InvalidText() {
            super("Canonical explanation text must be non-null, well-formed UTF-16, and within the registered scalar UTF-8 byte limit.");
        }
    }
}
