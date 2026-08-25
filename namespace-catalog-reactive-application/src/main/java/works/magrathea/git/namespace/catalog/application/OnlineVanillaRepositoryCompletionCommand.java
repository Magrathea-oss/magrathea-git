package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;

/** Canonical key-only command for one {@code REQ-REPO-005} completion attempt. */
public record OnlineVanillaRepositoryCompletionCommand(UUID idempotencyKey) {

    public OnlineVanillaRepositoryCompletionCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
    }
}
