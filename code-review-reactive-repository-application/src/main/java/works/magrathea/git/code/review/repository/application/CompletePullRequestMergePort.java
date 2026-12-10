package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Code Review's write-ahead and exact-result store for protected merges. */
public interface CompletePullRequestMergePort {
    /** An immutable snapshot of the admitted operation. Evidence becomes an audit only on completion. */
    record Publication(UUID id, PullRequestMergeAudit evidence, boolean completed) {
        public Publication {
            Objects.requireNonNull(id);
            Objects.requireNonNull(evidence);
            if (!evidence.resultParentObjectIds().equals(List.of(evidence.oldTargetObjectId(), evidence.sourceTip()))) {
                throw new IllegalArgumentException("Expected target and source as ordered merge parents");
            }
        }
    }

    Mono<Publication> find(String repository, String review);

    /** Elects one publisher per review. An existing reservation wins over later candidates. */
    Mono<Publication> reserve(Publication requested);

    /** Releases only a reservation for which Git definitively refused the atomic batch. */
    Mono<Void> discardRejected(Publication rejected);

    /** Commits the lifecycle, audit and exact result in one transaction. */
    Mono<Void> complete(Publication publication);
}
