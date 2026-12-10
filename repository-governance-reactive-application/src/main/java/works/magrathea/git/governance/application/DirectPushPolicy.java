package works.magrathea.git.governance.application;

import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.rules.Evaluation;
import works.magrathea.git.repository.governance.domain.rules.InputFacts;

/** Adapts a full receive-pack ref to the facts understood by the compiled profile. */
final class DirectPushPolicy {
    private static final String HEADS_PREFIX = "refs/heads/";

    private DirectPushPolicy() {}

    static Evaluation evaluate(CompiledPolicy policy, String ref) {
        String branch = ref.startsWith(HEADS_PREFIX) ? ref.substring(HEADS_PREFIX.length()) : ref;
        return policy.evaluate(new InputFacts(branch, Optional.empty()));
    }
}
