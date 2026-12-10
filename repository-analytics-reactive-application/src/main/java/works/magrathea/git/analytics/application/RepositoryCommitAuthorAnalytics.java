package works.magrathea.git.analytics.application;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.GitCommitAuthors;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;

/** Projects the authorized Git author observation as a dated Analytics report. */
public final class RepositoryCommitAuthorAnalytics {
    private final StableRepositoryBrowsingUseCases git;
    private final Clock clock;

    public RepositoryCommitAuthorAnalytics(StableRepositoryBrowsingUseCases git, Clock clock) {
        this.git = Objects.requireNonNull(git);
        this.clock = Objects.requireNonNull(clock);
    }

    public Mono<Report> measure(String principal, UUID repository, String commitId) {
        return git.commitAuthors(principal, repository, commitId).map(read -> {
            var gitWindow = read.snapshot();
            int attributed = gitWindow.authors().stream().mapToInt(GitCommitAuthors.Author::commits).sum();
            return new Report(gitWindow.repositoryId(), gitWindow.commitId(), clock.instant().toString(),
                    gitWindow.sampledCommits(), GitCommitAuthors.WINDOW_LIMIT, gitWindow.moreHistory(),
                    gitWindow.sampledCommits() - attributed, gitWindow.authors(), WeeklyCommitActivity.from(gitWindow));
        });
    }

    public record Report(UUID repositoryId, String commitId, String computedAt, int sampledCommits,
            int windowLimit, boolean moreHistory, int unattributedCommits, List<GitCommitAuthors.Author> authors,
            WeeklyCommitActivity activity) {
        public Report { authors = List.copyOf(authors); }
    }
}
