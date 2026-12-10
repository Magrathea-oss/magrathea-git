package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.policy.Decision;

/** Admits the current catalog context and projects its policy for exact branch or tag refs. */
public final class ReadRefProtection {
    private final RepositoryContexts contexts;
    private final VerifyRepositoryGovernanceAuthorityPort authority;
    private final PolicyYamlValidator validator;

    public ReadRefProtection(RepositoryContexts contexts, VerifyRepositoryGovernanceAuthorityPort authority,
            PolicyYamlValidator validator) {
        this.contexts = Objects.requireNonNull(contexts);
        this.authority = Objects.requireNonNull(authority);
        this.validator = Objects.requireNonNull(validator);
    }

    public Mono<RefPolicy> read(String principalId, UUID repositoryId, Namespace namespace, Set<String> exactRefs) {
        String prefix = Objects.requireNonNull(namespace).prefix;
        var refs = Set.copyOf(exactRefs);
        if (refs.stream().anyMatch(ref -> !ref.startsWith(prefix) || ref.length() == prefix.length())) {
            throw new IllegalArgumentException("Ref rules require exact names from the selected namespace");
        }
        return Mono.defer(() -> contexts.resolve(principalId, repositoryId))
                .switchIfEmpty(Mono.error(new Denied()))
                .flatMap(context -> {
                    if (!repositoryId.equals(context.repositoryId())) {
                        return Mono.error(new IllegalStateException("Catalog returned another repository"));
                    }
                    return switch (context.mode()) {
                        case VANILLA -> Mono.just(new RefPolicy(repositoryId, namespace, Status.NO_PROFILE, Map.of()));
                        case UNCLASSIFIED -> Mono.just(new RefPolicy(repositoryId, namespace, Status.UNAVAILABLE, Map.of()));
                        case GOVERNED -> readGovernedPolicy(repositoryId, namespace, refs);
                    };
                });
    }

    private Mono<RefPolicy> readGovernedPolicy(UUID repositoryId, Namespace namespace, Set<String> refs) {
        return Mono.defer(() -> authority.verify(repositoryId.toString()))
                .flatMap(verified -> {
                    if (!repositoryId.toString().equals(verified.binding().repositoryId())) {
                        return Mono.error(new IllegalStateException("Governance returned another repository binding"));
                    }
                    return VerifiedProfilePolicy.compile(validator, verified.profile());
                }).map(policy -> project(repositoryId, namespace, refs, policy))
                .onErrorResume(GovernanceAuthorityIntegrityFailure.class, failure -> Mono.empty())
                .onErrorResume(VerifiedProfilePolicy.Invalid.class, failure -> Mono.empty())
                .defaultIfEmpty(new RefPolicy(repositoryId, namespace, Status.UNAVAILABLE, Map.of()));
    }

    private static RefPolicy project(UUID repositoryId, Namespace namespace, Set<String> refs, CompiledPolicy profile) {
        var merge = profile.snapshot().pullRequestMergeDeclaration().filter(rule -> namespace == Namespace.BRANCHES);
        return new RefPolicy(repositoryId, namespace, Status.PROFILE_APPLIED, refs.stream().collect(Collectors.toUnmodifiableMap(ref -> ref,
                ref -> new Rules(DirectPushPolicy.evaluate(profile, ref).decision() == Decision.ALLOW,
                        merge.filter(rule -> rule.exactTargetRefs().contains(ref))
                                .map(rule -> new MergeRequirements(rule.minimumApprovals(), rule.requiredChecks().size(),
                                        rule.allowedStrategies()))))));
    }

    @FunctionalInterface
    public interface RepositoryContexts {
        /** Empty means the catalog no longer admits this principal and repository. */
        Mono<RepositoryContext> resolve(String principalId, UUID repositoryId);
    }

    public enum Mode { VANILLA, GOVERNED, UNCLASSIFIED }
    public enum Status { PROFILE_APPLIED, NO_PROFILE, UNAVAILABLE }
    public enum Namespace {
        BRANCHES("refs/heads/"), TAGS("refs/tags/");

        private final String prefix;

        Namespace(String prefix) { this.prefix = prefix; }
    }

    public record RepositoryContext(UUID repositoryId, Mode mode) {}

    public record RefPolicy(UUID repositoryId, Namespace namespace, Status status, Map<String, Rules> refs) {
        public RefPolicy { refs = Map.copyOf(refs); }
    }

    public record Rules(boolean directPushPermitted, Optional<MergeRequirements> pullRequestMerge) {}

    public record MergeRequirements(int requiredApprovals, int requiredChecks, List<MergeStrategy> strategies) {
        public MergeRequirements { strategies = List.copyOf(strategies); }
    }

    public static final class Denied extends RuntimeException {}
}
