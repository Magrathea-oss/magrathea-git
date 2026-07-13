package works.magrathea.git.governance.application;

import java.util.Objects;

/** Exact request to publish edited draft YAML under a new immutable identity or version. */
public record PublishProfileCustomizationCommand(
        String authorId,
        String draftId,
        String newFamily,
        String newVersion,
        String editedYaml,
        String idempotencyKey) {

    public PublishProfileCustomizationCommand {
        Objects.requireNonNull(authorId, "authorId");
        Objects.requireNonNull(draftId, "draftId");
        Objects.requireNonNull(newFamily, "newFamily");
        Objects.requireNonNull(newVersion, "newVersion");
        Objects.requireNonNull(editedYaml, "editedYaml");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
    }
}
