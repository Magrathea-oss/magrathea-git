package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.Attempt;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.Outcome;

/** Reads a bounded audit window using the same current repository admission as the tag commands. */
public final class ReadRepositoryTagAudit {
    public static final int PAGE_SIZE = 16;

    private final RepositoryTagMutations.Admission admission;
    private final Reader evidence;

    public ReadRepositoryTagAudit(RepositoryTagMutations.Admission admission, Reader evidence) {
        this.admission = Objects.requireNonNull(admission);
        this.evidence = Objects.requireNonNull(evidence);
    }

    public Mono<Page> read(String principal, UUID repository, Optional<UUID> before) {
        return Mono.defer(() -> admission.execute(principal, repository, () -> evidence.page(repository, before)));
    }

    @FunctionalInterface
    public interface Reader {
        Page page(UUID repositoryId, Optional<UUID> before) throws IOException;
    }

    public record Page(UUID repositoryId, Optional<UUID> before, List<Evidence> entries, Optional<UUID> nextBefore) {
        public Page { entries = List.copyOf(entries); }
    }

    public record Evidence(Attempt attempt, Optional<Observation> observation) {}

    public record Observation(Outcome outcome, Instant observedAt) {}

    public static final class CursorUnavailable extends RuntimeException {}
}
