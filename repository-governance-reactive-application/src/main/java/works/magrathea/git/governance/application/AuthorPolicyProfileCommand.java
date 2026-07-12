package works.magrathea.git.governance.application;

import java.util.Objects;

/**
 * Public authoring command for validating, publishing, and binding one policy profile candidate.
 * Authorization is established by the inbound adapter before this command is created.
 */
public record AuthorPolicyProfileCommand(
        String authorizedAuthorId,
        String profileFamily,
        String repositoryId,
        String yaml) {

    public AuthorPolicyProfileCommand {
        Objects.requireNonNull(authorizedAuthorId, "authorizedAuthorId");
        Objects.requireNonNull(profileFamily, "profileFamily");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(yaml, "yaml");
    }
}
