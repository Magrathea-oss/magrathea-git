package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.PolicyBinding;
import works.magrathea.git.git.repository.application.RepositoryFileAudit.Attempt;
import works.magrathea.git.git.repository.application.RepositoryFileAudit.Change;
import works.magrathea.git.git.repository.application.RepositoryFileAudit.Outcome;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.PreparedPublication;

/** Records the exact intent and observation while the admitted publication holds its reservations. */
public final class RecordFileMutation {
    private final RepositoryFileAudit audit;
    private final Clock clock;

    public RecordFileMutation(RepositoryFileAudit audit, Clock clock) {
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    PreparedPublication record(String principal, UUID repository, Change change, Optional<PolicyBinding> binding) {
        return (expected, replacement, effect) -> {
            var id = UUID.randomUUID();
            audit.begin(new Attempt(id, UUID.fromString(principal), repository, change, expected, replacement, binding, clock.instant()));
            try {
                effect.execute(id);
            } catch (RepositoryBranchCreation.Conflict | RepositoryFileEdit.BranchChanged conflict) {
                audit.finish(id, Outcome.CONFLICT, clock.instant());
                throw conflict;
            }
            audit.finish(id, Outcome.APPLIED, clock.instant());
        };
    }
}
