package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Key-only 0..1 query port for one pending online VANILLA startup reconciliation. */
@FunctionalInterface
public interface PendingOnlineVanillaRepositoryReconciliationPort {

    /** Returns a cold Mono containing at most one deterministic revision-1 candidate. */
    Mono<Candidate> findNextCandidate();

    /** Immutable operation identity; retained intent and authority are reloaded by completion. */
    record Candidate(UUID idempotencyKey) {

        public Candidate {
            Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        }
    }
}
