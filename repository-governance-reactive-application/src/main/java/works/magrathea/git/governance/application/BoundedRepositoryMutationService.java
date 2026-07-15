package works.magrathea.git.governance.application;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.LimitInput;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.RepositoryFactCounterPort;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.RepositoryPreflight;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Result;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Operation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;

/** Revalidating repository-decision orchestration which never delegates a partial-facts mutation. */
public final class BoundedRepositoryMutationService {

    private final GovernanceLimitSet limits;
    private final GovernanceResourceBoundary resources;

    public BoundedRepositoryMutationService(
            GovernanceLimitSet limits, GovernanceResourceBoundary resources) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public Mono<MutationResult> decideAndMutate(
            LimitInput input,
            RepositoryFactCounterPort counters,
            PureEvaluationPort evaluation,
            ReauthorizationPort reauthorization,
            MutationPort mutation) {
        Objects.requireNonNull(input, "input").requireMatches(limits);
        Objects.requireNonNull(counters, "counters");
        Objects.requireNonNull(evaluation, "evaluation");
        Objects.requireNonNull(reauthorization, "reauthorization");
        Objects.requireNonNull(mutation, "mutation");
        return resources.repositoryPreflight(counters)
                .flatMap(preflight -> switch (preflight) {
                    case RepositoryPreflight.ResourceLimited limited ->
                            Mono.just(new MutationResult.ResourceLimited(limited.result()));
                    case RepositoryPreflight.Complete complete -> evaluateAndRevalidate(
                            input, counters, complete, evaluation, reauthorization, mutation);
                });
    }

    private Mono<MutationResult> evaluateAndRevalidate(
            LimitInput input,
            RepositoryFactCounterPort counters,
            RepositoryPreflight.Complete complete,
            PureEvaluationPort evaluation,
            ReauthorizationPort reauthorization,
            MutationPort mutation) {
        Duration deadline = Duration.ofMillis(
                limits.maximum(Bound.PURE_EVALUATION_DEADLINE_MILLIS));
        return evaluation.evaluate(complete.completeFacts(), input)
                .timeout(deadline)
                .flatMap(decision -> decision == PolicyDecision.DENY
                        ? Mono.just(new MutationResult.PolicyDenied(input))
                        : reauthorization.reauthorize()
                                .flatMap(authorized -> authorized
                                        ? revalidateAndMutate(counters, mutation, input)
                                        : Mono.just(new MutationResult.PolicyDenied(input))))
                .onErrorResume(TimeoutException.class, ignored -> operational(
                        Unavailability.DEADLINE_EXPIRED))
                .onErrorResume(RejectedExecutionException.class, ignored -> operational(
                        Unavailability.SCHEDULER_SATURATION))
                .onErrorResume(CancellationException.class, ignored -> operational(
                        Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS));
    }

    private Mono<MutationResult> revalidateAndMutate(
            RepositoryFactCounterPort counters, MutationPort mutation, LimitInput input) {
        return resources.repositoryPreflight(counters)
                .flatMap(current -> switch (current) {
                    case RepositoryPreflight.ResourceLimited limited ->
                            Mono.just(new MutationResult.ResourceLimited(limited.result()));
                    case RepositoryPreflight.Complete ignored -> mutation.mutate()
                            .thenReturn(new MutationResult.Applied(input));
                });
    }

    private Mono<MutationResult> operational(Unavailability reason) {
        return resources.unavailable(Context.MUTATION, Operation.PURE_EVALUATION, reason)
                .map(MutationResult.ResourceLimited::new);
    }

    public enum PolicyDecision {
        ALLOW,
        DENY
    }

    @FunctionalInterface
    public interface PureEvaluationPort {
        Mono<PolicyDecision> evaluate(
                GovernanceResourceBoundary.Observation completeFacts, LimitInput input);
    }

    @FunctionalInterface
    public interface ReauthorizationPort {
        Mono<Boolean> reauthorize();
    }

    @FunctionalInterface
    public interface MutationPort {
        Mono<Void> mutate();
    }

    public sealed interface MutationResult {
        record Applied(LimitInput limitInput) implements MutationResult {
            public Applied {
                Objects.requireNonNull(limitInput, "limitInput");
            }
        }

        record PolicyDenied(LimitInput limitInput) implements MutationResult {
            public PolicyDenied {
                Objects.requireNonNull(limitInput, "limitInput");
            }
        }

        record ResourceLimited(Result result) implements MutationResult {
            public ResourceLimited {
                Objects.requireNonNull(result, "result");
                if (result.outcome() == Outcome.ALLOWED) {
                    throw new IllegalArgumentException("Resource-limited mutation cannot be allowed.");
                }
            }
        }
    }
}
