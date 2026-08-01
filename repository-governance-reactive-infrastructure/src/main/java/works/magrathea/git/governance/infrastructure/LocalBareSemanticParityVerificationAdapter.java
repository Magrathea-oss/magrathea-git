package works.magrathea.git.governance.infrastructure;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.parity.PublicPrimitive;
import works.magrathea.git.repository.governance.domain.parity.SemanticEquivalenceVerifier;
import works.magrathea.git.repository.governance.domain.parity.SemanticParityResult;
import works.magrathea.git.governance.repository.application.ExecuteSemanticParityVerificationPort;

/**
 * Local bare-bones adapter that delegates semantic parity verification
 * directly to the domain {@link SemanticEquivalenceVerifier}.
 * No Git, network, or filesystem I/O is involved.
 */
public final class LocalBareSemanticParityVerificationAdapter
        implements ExecuteSemanticParityVerificationPort {

    private final SemanticEquivalenceVerifier verifier;

    public LocalBareSemanticParityVerificationAdapter(SemanticEquivalenceVerifier verifier) {
        this.verifier = Objects.requireNonNull(verifier, "verifier");
    }

    @Override
    public Mono<SemanticParityResult> verify(
            CompiledPolicy bundledPolicy,
            CompiledPolicy customPolicy,
            PublicPrimitive primitive) {
        Objects.requireNonNull(bundledPolicy, "bundledPolicy");
        Objects.requireNonNull(customPolicy, "customPolicy");
        Objects.requireNonNull(primitive, "primitive");
        return Mono.fromCallable(() ->
                verifier.verify(bundledPolicy, customPolicy, primitive));
    }
}
