package works.magrathea.git.repository.governance.domain.policy;

import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record Diagnostic(String code, String message) {
    public Diagnostic {
        CompiledPolicyValidators.requireText(code, "code");
        CompiledPolicyValidators.requireText(message, "message");
    }
}
