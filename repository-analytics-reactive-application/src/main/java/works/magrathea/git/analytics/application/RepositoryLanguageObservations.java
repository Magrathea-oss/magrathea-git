package works.magrathea.git.analytics.application;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.analytics.application.RepositoryLanguageAnalytics.Report;
import works.magrathea.git.analytics.application.RepositoryLanguageAnalytics.Status;
import works.magrathea.git.git.repository.application.GitSourceInventory.Selection;

/** Bounded, disposable projection of recently read default-branch measurements. */
final class RepositoryLanguageObservations {
    private static final int CAPACITY = 32;
    private static final int BATCH_SIZE = 4;
    private static final Duration RETENTION = Duration.ofMinutes(5);
    private final LinkedHashMap<UUID, ObservedRepository> repositories = new LinkedHashMap<>();

    synchronized ObservedRepository current(UUID repositoryId) {
        return repositories.get(repositoryId);
    }

    synchronized Optional<Report> matching(Selection selection, Status status, Instant now) {
        var entry = repositories.get(selection.repositoryId());
        if (entry == null || expired(entry, now)) return Optional.empty();
        var report = entry.report();
        return report.status() == status && report.describes(selection) ? Optional.of(report) : Optional.empty();
    }

    synchronized Report recordRead(String principal, ObservedRepository before, Report report, Instant now) {
        UUID id = report.repositoryId();
        var current = repositories.get(id);
        if (current != null && !expired(current, now)) {
            boolean sameSource = current.report().status() == report.status()
                    && current.report().describes(new Selection(id, report.branch(), report.commitId()));
            if (sameSource) report = current.report();
            else if (current != before) return report;
        }
        repositories.put(id, new ObservedRepository(principal, now.plus(RETENTION), report));
        if (repositories.size() > CAPACITY) repositories.pollFirstEntry();
        return report;
    }

    synchronized List<ObservedRepository> nextBatch(Instant now) {
        repositories.values().removeIf(entry -> expired(entry, now));
        var batch = repositories.values().stream().limit(BATCH_SIZE).toList();
        for (var entry : batch) repositories.putLast(entry.report().repositoryId(), entry);
        return batch;
    }

    synchronized void publish(ObservedRepository expected, Report report, Instant now) {
        if (repositories.get(report.repositoryId()) == expected && !expired(expected, now)) {
            repositories.put(report.repositoryId(), new ObservedRepository(expected.principal(), expected.expiresAt(), report));
        }
    }

    synchronized void forget(ObservedRepository entry) {
        UUID id = entry.report().repositoryId();
        if (repositories.get(id) == entry) repositories.remove(id);
    }

    private static boolean expired(ObservedRepository entry, Instant now) {
        return !now.isBefore(entry.expiresAt());
    }

    record ObservedRepository(String principal, Instant expiresAt, Report report) {}
}
