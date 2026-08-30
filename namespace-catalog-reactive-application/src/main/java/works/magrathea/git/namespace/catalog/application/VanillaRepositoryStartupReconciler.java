package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;

/**
 * Cold reconciliation application service for {@code REQ-REPO-008/010/011}.
 *
 * <p>The unchanged single-candidate operation delegates only the discovered operation key to the
 * existing online completion use case. Explicit batch mode serially composes fresh subscriptions
 * to that same operation without retaining candidates or results. Bootstrap owns subscription and
 * cadence; this service owns no begin policy, durable state, timer, or recovery queue.</p>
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

    /**
     * Emits at most the supplied number of READY results from fresh serial reconciliation.
     *
     * <p>Zero-result discovery terminates the batch immediately. The no-prefetch concat operator
     * generates and subscribes each next cold Mono only after the preceding Mono completes; an
     * error or cancellation therefore prevents any later lookup.</p>
     */
    public Flux<OnlineVanillaRepositoryCompletionUseCase.Result> reconcileBatch(
            int maximumCandidates) {
        if (maximumCandidates < 2 || maximumCandidates > 32) {
            throw new IllegalArgumentException(
                    "Batch reconciliation maximum candidates must be between 2 and 32");
        }
        return Flux.range(0, maximumCandidates)
                .concatMap(
                        ignored -> Mono.defer(this::reconcileOnce)
                                .<BatchStep>map(ReadyStep::new)
                                .defaultIfEmpty(EmptyStep.INSTANCE),
                        0)
                .takeUntil(EmptyStep.INSTANCE::equals)
                .<OnlineVanillaRepositoryCompletionUseCase.Result>handle((step, sink) -> {
                    if (step instanceof ReadyStep ready) {
                        sink.next(ready.result());
                    }
                });
    }

    private sealed interface BatchStep permits ReadyStep, EmptyStep {
    }

    private record ReadyStep(OnlineVanillaRepositoryCompletionUseCase.Result result)
            implements BatchStep {
        private ReadyStep {
            Objects.requireNonNull(result, "result");
        }
    }

    private enum EmptyStep implements BatchStep {
        INSTANCE
    }
}
