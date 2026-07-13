package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.regex.Pattern;

/** One exact receive-pack ref proposal carrying immutable expected-old and proposed-new IDs. */
public record RawReceivePackRefCommand(String refName, String oldObjectId, String newObjectId) {

    public static final String ZERO_OBJECT_ID = "0000000000000000000000000000000000000000";
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");

    public RawReceivePackRefCommand {
        requireText(refName, "refName");
        if (!refName.startsWith("refs/") || refName.contains("..") || refName.endsWith("/")) {
            throw new IllegalArgumentException("refName must be a canonical full ref");
        }
        requireObjectId(oldObjectId, "oldObjectId");
        requireObjectId(newObjectId, "newObjectId");
        if (oldObjectId.equals(newObjectId)) {
            throw new IllegalArgumentException("oldObjectId and newObjectId must differ");
        }
    }

    private static void requireObjectId(String value, String name) {
        Objects.requireNonNull(value, name);
        if (!OBJECT_ID.matcher(value).matches()) {
            throw new IllegalArgumentException(name + " must be an exact lowercase SHA-1 object ID");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
