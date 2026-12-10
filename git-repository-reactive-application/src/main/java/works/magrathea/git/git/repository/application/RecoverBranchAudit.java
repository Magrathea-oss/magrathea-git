package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Reconciles bounded audit windows using exact Git publication evidence. */
public final class RecoverBranchAudit {
    public static final int WINDOW_SIZE = 16;
    private final PendingAttempts audit;
    private final PublicationEvidence git;
    private final Clock clock;

    public RecoverBranchAudit(PendingAttempts audit, PublicationEvidence git, Clock clock) {
        this.audit = Objects.requireNonNull(audit);
        this.git = Objects.requireNonNull(git);
        this.clock = Objects.requireNonNull(clock);
    }

    public Cycle reconcile(long afterSequence) throws IOException {
        var window = audit.after(afterSequence, WINDOW_SIZE + 1);
        int recovered = 0;
        int unavailable = 0;
        var candidates = window.subList(0, Math.min(window.size(), WINDOW_SIZE));
        for (var candidate : candidates) {
            try {
                if (git.observed(candidate) && audit.confirm(candidate, clock.instant())) recovered++;
            } catch (IOException failure) {
                unavailable++;
            }
        }
        long next = window.size() > WINDOW_SIZE ? candidates.getLast().sequence() : 0;
        return new Cycle(next, recovered, unavailable);
    }

    public interface PendingAttempts {
        List<Candidate> after(long sequence, int limit) throws IOException;
        boolean confirm(Candidate candidate, Instant observedAt) throws IOException;
    }

    @FunctionalInterface
    public interface PublicationEvidence {
        boolean observed(Candidate candidate) throws IOException;
    }

    public record Candidate(long sequence, UUID attemptId, UUID repositoryId, String ref,
            String expectedObjectId, String replacementObjectId) {}

    public record Cycle(long nextSequence, int recovered, int unavailable) {}
}
