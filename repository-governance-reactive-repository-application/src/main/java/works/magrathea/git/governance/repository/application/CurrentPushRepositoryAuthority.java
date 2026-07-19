package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Current application-storage authority required immediately before a governed push executes. */
public record CurrentPushRepositoryAuthority(
        String principalId,
        String repositoryId,
        String permission,
        String writeState) {

    public static final String REQUIRED_PERMISSION = "REPOSITORY_PUSH";
    public static final String REQUIRED_WRITE_STATE = "GOVERNANCE_WRITABLE";

    public CurrentPushRepositoryAuthority {
        requireText(principalId, "principalId");
        requireText(repositoryId, "repositoryId");
        requireText(permission, "permission");
        requireText(writeState, "writeState");
        UUID.fromString(repositoryId);
    }

    public boolean permitsPush() {
        return REQUIRED_PERMISSION.equals(permission)
                && REQUIRED_WRITE_STATE.equals(writeState);
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
