package works.magrathea.git.namespace.catalog.domain;

import java.util.regex.Pattern;

/**
 * Immutable slug for a {@link Group}, validating the admitted grammar
 * {@code [A-Za-z0-9][A-Za-z0-9._-]{0,63}}.
 */
public record GroupSlug(String value) {

    private static final Pattern GRAMMAR =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

    public GroupSlug {
        if (value == null || !GRAMMAR.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Group slug must match [A-Za-z0-9][A-Za-z0-9._-]{0,63}");
        }
    }

    public static GroupSlug of(String value) {
        return new GroupSlug(value);
    }
}
