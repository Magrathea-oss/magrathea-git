package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;

/** Outbound safety-validation boundary for untrusted policy YAML. */
@FunctionalInterface
public interface PolicyYamlValidator {

    Mono<PolicyYamlValidation> validate(String yaml);
}
