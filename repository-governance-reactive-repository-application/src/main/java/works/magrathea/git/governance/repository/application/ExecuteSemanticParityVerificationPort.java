package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.parity.PublicPrimitive;
import works.magrathea.git.repository.governance.domain.parity.SemanticParityResult;

/**
 * Port for executing semantic parity verification between a bundled and a
 * custom compiled policy for a given public governance primitive.
 * Implementations delegate to {@code SemanticEquivalenceVerifier} from the domain.
 */
@FunctionalInterface
public interface ExecuteSemanticParityVerificationPort {

    Mono<SemanticParityResult> verify(
            CompiledPolicy bundledPolicy,
            CompiledPolicy customPolicy,
            PublicPrimitive primitive);
}
