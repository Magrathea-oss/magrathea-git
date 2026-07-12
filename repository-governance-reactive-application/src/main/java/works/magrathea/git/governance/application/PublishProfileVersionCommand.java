package works.magrathea.git.governance.application;

import java.util.Objects;

/** Authorized command naming the exact immutable version to create. */
public record PublishProfileVersionCommand(
        String authorizedPublisherId,
        String profileFamily,
        String newVersion,
        String yaml) {

    public PublishProfileVersionCommand {
        Objects.requireNonNull(authorizedPublisherId, "authorizedPublisherId");
        Objects.requireNonNull(profileFamily, "profileFamily");
        Objects.requireNonNull(newVersion, "newVersion");
        Objects.requireNonNull(yaml, "yaml");
    }
}
