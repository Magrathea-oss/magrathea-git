package works.magrathea.git.governance.application;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.signing.TagSigningMode;

/** Evaluates exact tag refs against the verified direct-push policy. */
public final class GovernedTagPolicy {
    private static final String TAG_NAMESPACE = "refs/tags/";
    private final VerifyRepositoryGovernanceAuthorityPort authority;
    private final PolicyYamlValidator validator;

    public GovernedTagPolicy(VerifyRepositoryGovernanceAuthorityPort authority, PolicyYamlValidator validator) {
        this.authority = authority;
        this.validator = validator;
    }

    public Mono<Set<String>> permittedRefs(UUID repository) {
        return current(repository).map(context -> {
            var candidates = context.policy().snapshot().canonicalRules().stream()
                    .map(rule -> rule.matcher().branch()).filter(GovernedTagPolicy::isTag)
                    .collect(Collectors.toUnmodifiableSet());
            return context.policy().permittedWithoutPath(candidates);
        });
    }

    public Mono<VerifiedGovernanceAuthority> authorize(UUID repository, String exactRef) {
        if (!isTag(exactRef)) return Mono.error(new Denied());
        return current(repository).flatMap(context -> DirectPushPolicy.evaluate(context.policy(), exactRef).decision() == Decision.ALLOW
                ? Mono.just(context.authority()) : Mono.error(new Denied()));
    }

    private Mono<Current> current(UUID repository) {
        String id = repository.toString();
        return authority.verify(id)
                .filter(verified -> id.equals(verified.binding().repositoryId()))
                .flatMap(verified -> VerifiedProfilePolicy.compile(validator, verified.profile())
                        .filter(compiled -> compiled.snapshot().tagSigningMode() == TagSigningMode.UNSIGNED)
                        .map(compiled -> new Current(verified, compiled)))
                .switchIfEmpty(Mono.error(new Unavailable()))
                .onErrorMap(failure -> !(failure instanceof Unavailable), Unavailable::new);
    }

    private static boolean isTag(String value) {
        return value.startsWith(TAG_NAMESPACE) && value.length() > TAG_NAMESPACE.length();
    }

    private record Current(VerifiedGovernanceAuthority authority, CompiledPolicy policy) {}

    public static final class Denied extends RuntimeException {}

    public static final class Unavailable extends RuntimeException {
        Unavailable() {}
        Unavailable(Throwable cause) { super(cause); }
    }
}
