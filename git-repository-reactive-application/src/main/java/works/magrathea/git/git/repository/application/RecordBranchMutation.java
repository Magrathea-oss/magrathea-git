package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.Attempt;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.Change;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.Outcome;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.PolicyBinding;

/** Records intent and observations on the same bounded worker as the admitted Git operation. */
public final class RecordBranchMutation {
    private final RepositoryBranchAudit audit;
    private final Clock clock;

    public RecordBranchMutation(RepositoryBranchAudit audit, Clock clock) {
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    void publish(String principal, UUID repository, Change change, Optional<PolicyBinding> binding,
            Publication publication) throws IOException {
        var attempt = UUID.randomUUID();
        audit.begin(new Attempt(attempt, UUID.fromString(principal), repository, change, binding, clock.instant()));
        try {
            publication.execute(attempt);
        } catch (RuntimeException failure) {
            var outcome = switch (failure) {
                case RepositoryBranchCreation.Conflict conflict -> Outcome.CONFLICT;
                case RepositoryBranchCreation.StartUnavailable unavailable -> Outcome.START_UNAVAILABLE;
                case RepositoryBranchDeletion.NotIntegrated unproven -> Outcome.NOT_INTEGRATED;
                default -> throw failure;
            };
            audit.finish(attempt, outcome, clock.instant());
            throw failure;
        }
        audit.finish(attempt, Outcome.APPLIED, clock.instant());
    }

    @FunctionalInterface
    public interface Publication {
        void execute(UUID attempt) throws IOException;
    }
}
