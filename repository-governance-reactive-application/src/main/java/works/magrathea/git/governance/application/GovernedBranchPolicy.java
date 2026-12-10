package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.rules.InputFacts;

/** Evaluates branch commands against the verified branch rules used for direct push. */
public final class GovernedBranchPolicy {
    private static final String HEADS = "refs/heads/";
    private final VerifyRepositoryGovernanceAuthorityPort authority;
    private final PolicyYamlValidator validator;

    public GovernedBranchPolicy(VerifyRepositoryGovernanceAuthorityPort authority, PolicyYamlValidator validator) {
        this.authority = authority;
        this.validator = validator;
    }

    public Mono<Set<String>> permittedNames(UUID repository) {
        return current(repository).map(context -> {
            var candidates = context.policy().snapshot().canonicalRules().stream()
                    .map(rule -> rule.matcher().branch())
                    .filter(GovernedBranchPolicy::branchMatcher)
                    .collect(Collectors.toUnmodifiableSet());
            return context.policy().permittedWithoutPath(candidates);
        });
    }

    public Mono<VerifiedGovernanceAuthority> authorize(UUID repository, String exactRef) {
        if (!exactRef.startsWith(HEADS) || !branchMatcher(exactRef.substring(HEADS.length()))) {
            return Mono.error(new Denied());
        }
        return current(repository).flatMap(context -> permits(context.policy(), exactRef)
                ? Mono.just(context.authority()) : Mono.error(new Denied()));
    }

    public Mono<FileChoices> fileChoices(UUID repository, List<String> liveBranches, String path, boolean directory) {
        return current(repository).map(context -> choices(context.policy(), liveBranches,
                branchNames(context.policy()), path, directory));
    }

    public Mono<FilePreviewChoices> filePreviewChoices(UUID repository, List<String> liveBranches, String path) {
        return current(repository).map(context -> {
            var policy = context.policy();
            var names = branchNames(policy);
            return new FilePreviewChoices(choices(policy, liveBranches, names, path, false),
                    choices(policy, liveBranches, names, "", true));
        });
    }

    private static Set<String> branchNames(CompiledPolicy policy) {
        var candidates = policy.snapshot().canonicalRules().stream()
                .map(rule -> rule.matcher().branch())
                .filter(GovernedBranchPolicy::branchMatcher)
                .collect(Collectors.toUnmodifiableSet());
        return policy.permittedWithoutPath(candidates);
    }

    private static FileChoices choices(CompiledPolicy policy, List<String> liveBranches, Set<String> newBranchNames,
            String path, boolean directory) {
        var existing = liveBranches.stream()
                .filter(ref -> ref.startsWith(HEADS))
                .filter(ref -> permitsFileLocation(policy, ref.substring(HEADS.length()), path, directory))
                .collect(Collectors.toUnmodifiableSet());
        var newBranches = newBranchNames.stream()
                .filter(name -> permitsFileLocation(policy, name, path, directory))
                .collect(Collectors.toUnmodifiableSet());
        return new FileChoices(existing, newBranches);
    }

    public Mono<VerifiedGovernanceAuthority> authorizeFiles(UUID repository, String exactRef, List<String> affectedPaths,
            boolean createsBranch) {
        var paths = List.copyOf(affectedPaths);
        if (paths.isEmpty() || !exactRef.startsWith(HEADS) || !branchMatcher(exactRef.substring(HEADS.length()))) {
            return Mono.error(new Denied());
        }
        String name = exactRef.substring(HEADS.length());
        return current(repository).flatMap(context -> (!createsBranch || permits(context.policy(), exactRef))
                && paths.stream().allMatch(path -> permitsFile(context.policy(), name, path))
                        ? Mono.just(context.authority()) : Mono.error(new Denied()));
    }

    private static boolean permitsFileLocation(CompiledPolicy policy, String branch, String path, boolean directory) {
        if (!directory) return permitsFile(policy, branch, path);
        if (policy.evaluate(new InputFacts(branch, Optional.empty())).decision() == Decision.ALLOW) return true;
        String prefix = path.isEmpty() ? "" : path + "/";
        return policy.snapshot().canonicalRules().stream()
                .filter(rule -> rule.matcher().branch().equals(branch))
                .flatMap(rule -> rule.matcher().path().stream())
                .filter(candidate -> candidate.startsWith(prefix))
                .anyMatch(candidate -> permitsFile(policy, branch, candidate));
    }

    private static boolean permitsFile(CompiledPolicy policy, String branch, String path) {
        return policy.evaluate(new InputFacts(branch, Optional.of(path))).decision() == Decision.ALLOW;
    }

    public record FileChoices(Set<String> existingRefs, Set<String> newBranchNames) {
        public FileChoices {
            existingRefs = Set.copyOf(existingRefs);
            newBranchNames = Set.copyOf(newBranchNames);
        }
    }

    public record FilePreviewChoices(FileChoices changes, FileChoices copies) {}

    private Mono<Current> current(UUID repository) {
        String id = repository.toString();
        return authority.verify(id)
                .filter(verified -> id.equals(verified.binding().repositoryId()))
                .flatMap(verified -> VerifiedProfilePolicy.compile(validator, verified.profile())
                        .map(compiled -> new Current(verified, compiled)))
                .switchIfEmpty(Mono.error(new Unavailable()))
                .onErrorMap(failure -> !(failure instanceof Unavailable), Unavailable::new);
    }

    private static boolean permits(CompiledPolicy policy, String exactRef) {
        return DirectPushPolicy.evaluate(policy, exactRef).decision() == Decision.ALLOW;
    }

    private static boolean branchMatcher(String matcher) {
        return !matcher.isBlank() && !matcher.startsWith("refs/");
    }

    private record Current(VerifiedGovernanceAuthority authority, CompiledPolicy policy) {}

    public static final class Denied extends RuntimeException {}

    public static final class Unavailable extends RuntimeException {
        Unavailable() {}
        Unavailable(Throwable cause) { super(cause); }
    }
}
