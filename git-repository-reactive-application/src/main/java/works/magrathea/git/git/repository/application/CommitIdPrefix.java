package works.magrathea.git.git.repository.application;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** An abbreviated SHA-1 object ID submitted for one hosted repository lookup. */
public record CommitIdPrefix(String value) {
    private static final Pattern HEX = Pattern.compile("[0-9a-fA-F]{4,39}");

    public CommitIdPrefix {
        if (!HEX.matcher(Objects.requireNonNull(value, "value")).matches()) {
            throw new IllegalArgumentException("Expected 4 to 39 hexadecimal object ID characters");
        }
        value = value.toLowerCase(Locale.ROOT);
    }

    public boolean matches(String fullObjectId) {
        return fullObjectId.startsWith(value);
    }
}
