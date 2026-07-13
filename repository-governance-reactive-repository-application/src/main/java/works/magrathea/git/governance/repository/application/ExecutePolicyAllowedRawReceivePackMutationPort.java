package works.magrathea.git.governance.repository.application;

import java.util.Map;
import reactor.core.publisher.Mono;

/** Executes one entirely policy-allowed command set using each exact expected-old object ID. */
@FunctionalInterface
public interface ExecutePolicyAllowedRawReceivePackMutationPort {

    Mono<Map<String, String>> execute(PolicyAllowedRawReceivePackCommandSet commandSet);
}
