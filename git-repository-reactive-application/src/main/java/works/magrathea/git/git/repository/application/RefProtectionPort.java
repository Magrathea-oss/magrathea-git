package works.magrathea.git.git.repository.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Reads one current Repository Governance observation for a bounded branch or tag inventory. */
@FunctionalInterface
public interface RefProtectionPort {
    /** Resolves current governance context for an admitted principal and the captured window. */
    Mono<RefPolicy> read(String principalId, UUID repositoryId, Namespace namespace, Set<String> exactRefs);

    enum Status { PROFILE_APPLIED, NO_PROFILE, UNAVAILABLE }
    enum MergeStrategy { MERGE_COMMIT, SQUASH, REBASE, FAST_FORWARD_ONLY }
    enum Namespace { BRANCHES, TAGS }

    record RefPolicy(UUID repositoryId, Namespace namespace, Status status, Map<String, Rules> refs) {
        public RefPolicy {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(namespace);
            Objects.requireNonNull(status);
            refs = Map.copyOf(refs);
            if (status != Status.PROFILE_APPLIED && !refs.isEmpty()) {
                throw new IllegalArgumentException("Only verified policy may disclose exact ref rules");
            }
        }
    }

    record Rules(boolean directPushPermitted, Optional<MergeRequirements> pullRequestMerge) {
        public Rules { Objects.requireNonNull(pullRequestMerge); }
    }

    record MergeRequirements(int requiredApprovals, int requiredChecks, List<MergeStrategy> strategies) {
        public MergeRequirements {
            strategies = List.copyOf(strategies);
            if (requiredApprovals < 0 || requiredChecks < 0 || strategies.isEmpty()) {
                throw new IllegalArgumentException("Invalid verified pull request merge requirements");
            }
        }
    }
}
