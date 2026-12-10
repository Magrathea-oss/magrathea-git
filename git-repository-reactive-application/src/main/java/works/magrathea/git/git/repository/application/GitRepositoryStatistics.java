package works.magrathea.git.git.repository.application;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Hosted ref and history counts with an independently dated storage observation. */
public record GitRepositoryStatistics(UUID repositoryId, String branch, Optional<String> commitId, Instant observedAt,
        Count branches, Count tags, Count defaultHistory, HostedRepositoryStorage hostedStorage) {
    public GitRepositoryStatistics(UUID repositoryId, String branch, Optional<String> commitId, Instant observedAt,
            Count branches, Count tags, Count defaultHistory) {
        this(repositoryId, branch, commitId, observedAt, branches, tags, defaultHistory,
                HostedRepositoryStorage.Unmeasured.UNAVAILABLE);
    }

    public GitRepositoryStatistics {
        Objects.requireNonNull(repositoryId);
        Objects.requireNonNull(branch);
        Objects.requireNonNull(observedAt);
        Objects.requireNonNull(branches);
        Objects.requireNonNull(tags);
        Objects.requireNonNull(defaultHistory);
        Objects.requireNonNull(hostedStorage);
        if (commitId.isEmpty() != (defaultHistory == Unmeasured.UNBORN)
                || branches == Unmeasured.UNBORN || tags == Unmeasured.UNBORN) {
            throw new IllegalArgumentException("Only the history of an unborn branch can lack a commit");
        }
    }

    public sealed interface Count permits Exact, Unmeasured {}
    public record Exact(int value) implements Count {
        public Exact {
            if (value < 0) throw new IllegalArgumentException("Negative Git count");
        }
    }
    public enum Unmeasured implements Count { UNBORN, LIMIT_REACHED }
}
