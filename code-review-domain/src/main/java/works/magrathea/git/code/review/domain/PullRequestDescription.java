package works.magrathea.git.code.review.domain;

import java.util.Objects;

/** Optional plain-text context captured when a pull request opens. */
public record PullRequestDescription(String value) {
    public static final int MAX_LENGTH = 4_096;
    public static final PullRequestDescription EMPTY = new PullRequestDescription("");

    public PullRequestDescription {
        Objects.requireNonNull(value, "description");
        if (value.length() > MAX_LENGTH || value.codePoints().anyMatch(PullRequestDescription::unsupported)) {
            throw new IllegalArgumentException("Invalid pull request description");
        }
    }

    private static boolean unsupported(int codePoint) {
        return (codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE)
                || (Character.isISOControl(codePoint) && codePoint != '\n' && codePoint != '\r' && codePoint != '\t');
    }
}
