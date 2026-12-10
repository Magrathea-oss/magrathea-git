package works.magrathea.git.git.repository.application;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Named Git author counts in a bounded history window at one captured commit. */
public record GitCommitAuthors(UUID repositoryId, String commitId, int sampledCommits, boolean moreHistory,
        List<Author> authors, Optional<List<DatedCommit>> datedCommits) {
    public static final int WINDOW_LIMIT = 128;

    public GitCommitAuthors {
        Objects.requireNonNull(repositoryId);
        Objects.requireNonNull(commitId);
        authors = List.copyOf(authors);
        datedCommits = datedCommits.map(List::copyOf);
        if (sampledCommits < 1 || sampledCommits > WINDOW_LIMIT || (moreHistory && sampledCommits != WINDOW_LIMIT)) {
            throw new IllegalArgumentException("Invalid Git author window");
        }
        var namedCounts = new HashMap<String, Integer>();
        int attributed = 0;
        for (var author : authors) {
            attributed += author.commits();
            if (attributed > sampledCommits || namedCounts.putIfAbsent(author.name(), author.commits()) != null) {
                throw new IllegalArgumentException("Invalid Git author counts");
            }
        }
        if (datedCommits.isPresent()) {
            var dates = datedCommits.orElseThrow();
            var datedCounts = new HashMap<String, Integer>();
            for (var commit : dates) {
                commit.authorName().ifPresent(name -> datedCounts.merge(name, 1, Integer::sum));
            }
            if (dates.size() != sampledCommits || !datedCounts.equals(namedCounts)) {
                throw new IllegalArgumentException("Git dates and author counts disagree");
            }
        }
    }

    public record Author(String name, int commits) {
        public Author {
            Objects.requireNonNull(name);
            if (name.isBlank() || name.codePoints().anyMatch(Character::isISOControl) || commits < 1 || commits > WINDOW_LIMIT) {
                throw new IllegalArgumentException("Invalid Git author row");
            }
        }
    }

    /** An attribution and recorded committer time in Git's tip-first order. */
    public record DatedCommit(Instant committedAt, Optional<String> authorName) {
        public DatedCommit {
            Objects.requireNonNull(committedAt);
            Objects.requireNonNull(authorName);
        }
    }
}
