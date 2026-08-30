package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;

/**
 * Cold, single-candidate reconciliation cycle for {@code REQ-REPO-008/010}.
 *
 * <p>The process delegates only the discovered operation key to the existing online completion
 * use case. Bootstrap may subscribe once per serial cycle; this application service owns no
 * subscription, cadence, begin policy, durable state, or recovery queue.</p>
 */
public final class VanillaRepositoryStartupReconciler {

    private final PendingOnlineVanillaRepositoryReconciliationPort pendingReconciliation;
    private final OnlineVanillaRepositoryCompletionUseCase completion;

    public VanillaRepositoryStartupReconciler(
            PendingOnlineVanillaRepositoryReconciliationPort pendingReconciliation,
            OnlineVanillaRepositoryCompletionUseCase completion) {
        this.pendingReconciliation = Objects.requireNonNull(
                pendingReconciliation, "pendingReconciliation");
        this.completion = Objects.requireNonNull(completion, "completion");
    }

    /** Completes empty or emits the one READY result produced by existing completion. */
    public Mono<OnlineVanillaRepositoryCompletionUseCase.Result> reconcileOnce() {
        return Mono.defer(pendingReconciliation::findNextCandidate)
                .flatMap(candidate -> completion.execute(
                        new OnlineVanillaRepositoryCompletionCommand(
                                candidate.idempotencyKey())));
    }
}
