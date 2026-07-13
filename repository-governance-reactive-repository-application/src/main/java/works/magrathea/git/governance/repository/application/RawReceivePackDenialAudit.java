package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** Durable command-level policy evidence for a receive-pack command set denied as a whole. */
public record RawReceivePackDenialAudit(
        String repositoryId,
        String actorId,
        String principalId,
        RawReceivePackInvocationKind invocationKind,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        long bindingRevision,
        String refName,
        String oldObjectId,
        String newObjectId,
        Decision decision,
        String diagnosticCode,
        String diagnosticMessage) {

    public RawReceivePackDenialAudit {
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        requireText(principalId, "principalId");
        Objects.requireNonNull(invocationKind, "invocationKind");
        requireText(profileFamily, "profileFamily");
        requireText(profileVersion, "profileVersion");
        requireText(semanticHash, "semanticHash");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        requireText(refName, "refName");
        requireText(oldObjectId, "oldObjectId");
        requireText(newObjectId, "newObjectId");
        Objects.requireNonNull(decision, "decision");
        requireText(diagnosticCode, "diagnosticCode");
        requireText(diagnosticMessage, "diagnosticMessage");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
