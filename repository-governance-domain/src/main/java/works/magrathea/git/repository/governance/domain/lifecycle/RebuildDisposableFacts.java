package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record RebuildDisposableFacts(
        String disposableRef,
        String expectedDisposableObjectId,
        String currentDisposableObjectId,
        String exactBaseRef,
        String expectedBaseObjectId,
        String currentBaseObjectId,
        String replacementTip,
        String reviewEvidence) {
    public RebuildDisposableFacts {
        CompiledPolicyValidators.requireExactRef(disposableRef, "disposableRef");
        CompiledPolicyValidators.requireText(expectedDisposableObjectId, "expectedDisposableObjectId");
        CompiledPolicyValidators.requireText(currentDisposableObjectId, "currentDisposableObjectId");
        CompiledPolicyValidators.requireExactRef(exactBaseRef, "exactBaseRef");
        CompiledPolicyValidators.requireText(expectedBaseObjectId, "expectedBaseObjectId");
        CompiledPolicyValidators.requireText(currentBaseObjectId, "currentBaseObjectId");
        CompiledPolicyValidators.requireText(replacementTip, "replacementTip");
        CompiledPolicyValidators.requireText(reviewEvidence, "reviewEvidence");
    }
}
