package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;

/** Checks the exact source and persisted semantics of an admitted published profile. */
final class VerifiedProfilePolicy {
    private VerifiedProfilePolicy() {}

    static Mono<CompiledPolicy> compile(PolicyYamlValidator validator, PublishedProfileVersion profile) {
        return validator.validate(profile.sourceYaml()).flatMap(validation -> switch (validation) {
            case PolicyYamlValidation.Rejected ignored -> Mono.error(new Invalid(
                    "Exact immutable published profile source failed validation"));
            case PolicyYamlValidation.Passed passed -> {
                ValidatedPolicyProfile validated = passed.profile();
                CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
                if (!validated.family().equals(profile.family())
                        || !validated.version().equals(profile.version())
                        || !validated.normalizedSemanticFields().equals(profile.normalizedSemanticFields())
                        || !validated.compiledPolicy().snapshot().semanticHash().equals(profile.semanticHash())
                        || !policy.snapshot().semanticHash().equals(profile.semanticHash())) {
                    yield Mono.error(new Invalid("Exact immutable published profile integrity verification failed"));
                }
                yield Mono.just(policy);
            }
        });
    }

    static final class Invalid extends IllegalStateException {
        Invalid(String message) { super(message); }
    }
}
