package works.magrathea.git.git.repository.application;

import java.util.Objects;

/** Exact repository collaboration request for {@code REQ-REPO-001}. */
public record CreateRepositoryCollaborationCommand(
        String principalId,
        String groupPath,
        String repositoryName,
        String profileFamily,
        String profileVersion,
        String semanticHash) {

    public CreateRepositoryCollaborationCommand {
        requireText(principalId, "principalId");
        requireText(groupPath, "groupPath");
        requireText(repositoryName, "repositoryName");
        requireText(profileFamily, "profileFamily");
        requireText(profileVersion, "profileVersion");
        requireText(semanticHash, "semanticHash");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
