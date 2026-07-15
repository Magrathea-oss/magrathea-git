package works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;

public record CanonicalExplanationText(String value) implements Comparable<CanonicalExplanationText> {
    public CanonicalExplanationText {
        if (value == null || !isWellFormedUtf16(value)) {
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

    private static boolean isWellFormedUtf16(String value) {
        for (int index = 0; index < value.length(); index++) {
            char codeUnit = value.charAt(index);
            if (Character.isHighSurrogate(codeUnit)) {
                if (++index == value.length() || !Character.isLowSurrogate(value.charAt(index))) {
                    return false;
                }
            } else if (Character.isLowSurrogate(codeUnit)) {
                return false;
            }
        }
        return true;
    }

    public static final class InvalidText extends IllegalArgumentException {
        public InvalidText() {
            super("Canonical explanation text must be non-null and contain only well-formed UTF-16.");
        }
    }
}
