package works.magrathea.git.repository.governance.domain.signing;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record TagEvidencePayload(
        String tagRef,
        String tagName,
        String directCommitTarget,
        String tagger,
        String message,
        String operationFingerprint) {
    public TagEvidencePayload {
        CompiledPolicyValidators.requireExactRef(tagRef, "tagRef");
        CompiledPolicyValidators.requireText(tagName, "tagName");
        CompiledPolicyValidators.requireExactRef(directCommitTarget, "directCommitTarget");
        CompiledPolicyValidators.requireText(tagger, "tagger");
        CompiledPolicyValidators.requireText(message, "message");
        CompiledPolicyValidators.requireText(operationFingerprint, "operationFingerprint");
    }
}
