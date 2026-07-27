package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record DisposableRefResetEffect(
        String disposableRef,
        String expectedOldObjectId,
        String newTip) {
    public DisposableRefResetEffect {
        CompiledPolicyValidators.requireExactRef(disposableRef, "disposableRef");
        CompiledPolicyValidators.requireText(expectedOldObjectId, "expectedOldObjectId");
        CompiledPolicyValidators.requireText(newTip, "newTip");
    }
}
