package works.magrathea.git.analytics.application;

import static java.time.DayOfWeek.MONDAY;
import static java.time.temporal.TemporalAdjusters.previousOrSame;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import works.magrathea.git.git.repository.application.GitCommitAuthors;

/** Calendar projection of one immutable Git author window. Author counts follow the report's row order. */
public record WeeklyCommitActivity(List<Week> weeks, Counts outside) {
    private static final int WEEKS = 12;

    public WeeklyCommitActivity {
        weeks = List.copyOf(weeks);
    }

    static WeeklyCommitActivity from(GitCommitAuthors sample) {
        var dates = sample.datedCommits();
        if (dates.isEmpty()) return null;
        try {
            return project(sample.authors(), dates.orElseThrow());
        } catch (DateTimeException outsideCalendar) {
            return null;
        }
    }

    private static WeeklyCommitActivity project(List<GitCommitAuthors.Author> authors, List<GitCommitAuthors.DatedCommit> dates) {
        LocalDate start = weekOf(dates.getFirst().committedAt()).minusWeeks(WEEKS - 1);
        var authorColumns = new HashMap<String, Integer>();
        for (int index = 0; index < authors.size(); index++) {
            authorColumns.put(authors.get(index).name(), index + 1);
        }
        int[][] counts = new int[WEEKS + 1][authorColumns.size() + 1];
        for (var commit : dates) {
            long week = ChronoUnit.WEEKS.between(start, weekOf(commit.committedAt()));
            int[] bucket = counts[0 <= week && week < WEEKS ? (int) week : WEEKS];
            bucket[0]++;
            commit.authorName().ifPresent(author -> bucket[authorColumns.get(author)]++);
        }
        var weeks = new ArrayList<Week>(WEEKS);
        for (int index = 0; index < WEEKS; index++) {
            weeks.add(new Week(start.plusWeeks(index).toString(), counts[index][0], namedCommits(counts[index])));
        }
        return new WeeklyCommitActivity(weeks, new Counts(counts[WEEKS][0], namedCommits(counts[WEEKS])));
    }

    private static LocalDate weekOf(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC).toLocalDate().with(previousOrSame(MONDAY));
    }

    private static List<Integer> namedCommits(int[] counts) {
        return Arrays.stream(counts, 1, counts.length).boxed().toList();
    }

    public record Week(String weekStart, int totalCommits, List<Integer> authorCommits) {
        public Week { authorCommits = List.copyOf(authorCommits); }
    }

    public record Counts(int totalCommits, List<Integer> authorCommits) {
        public Counts { authorCommits = List.copyOf(authorCommits); }
    }
}
