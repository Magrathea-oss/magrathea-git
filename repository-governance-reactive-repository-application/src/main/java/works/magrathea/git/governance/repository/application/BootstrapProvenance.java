package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Objects;

/** Durable identity, evidence, and outcome of one typed repository bootstrap request. */
public record BootstrapProvenance(
        String repositoryId,
        String actorId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String seedCommitId,
        Map<String, String> resultingRefs,
        String idempotencyKey,
        Outcome outcome) {

    public BootstrapProvenance {
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        requireText(profileFamily, "profileFamily");
        requireText(profileVersion, "profileVersion");
        requireText(semanticHash, "semanticHash");
        requireText(seedCommitId, "seedCommitId");
        resultingRefs = Map.copyOf(Objects.requireNonNull(resultingRefs, "resultingRefs"));
        requireText(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(outcome, "outcome");
    }

    public enum Outcome { VERIFIED_WRITABLE, FAILED_CLOSED }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
