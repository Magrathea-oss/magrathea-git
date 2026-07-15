package works.magrathea.git.governance.application;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.LimitInput;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Observation;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Result;
import works.magrathea.git.governance.repository.application.ProfileVersionPublicationPort;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Operation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;

/** Public parse, compile, and immutable-publication path guarded by one explicit limit-set input. */
public final class BoundedPolicyPublicationService {

    private final GovernanceLimitSet limits;
    private final GovernanceResourceBoundary resources;
    private final CompilationInspectionPort inspection;
    private final PolicyYamlValidator validator;
    private final ProfileVersionPublicationPort publication;

    public BoundedPolicyPublicationService(
            GovernanceLimitSet limits,
            GovernanceResourceBoundary resources,
            CompilationInspectionPort inspection,
            PolicyYamlValidator validator,
            ProfileVersionPublicationPort publication) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.inspection = Objects.requireNonNull(inspection, "inspection");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.publication = Objects.requireNonNull(publication, "publication");
    }

    /**
     * Publishes only after bounded inspection and semantic validation. The limit-set identity is
     * separate from the existing compiled-policy semantic hash and immutable version identity.
     */
    public Mono<PublicationResult> publish(AuthorPolicyProfileCommand command, LimitInput input) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(input, "input");
        input.requireMatches(limits);
        Duration deadline = Duration.ofMillis(limits.maximum(Bound.PARSE_COMPILE_DEADLINE_MILLIS));
        return inspection.inspect(command.yaml(), input)
                .timeout(deadline)
                .flatMap(result -> switch (result) {
                    case CompilationInspection.Complete complete -> resources
                            .assess(Context.PUBLICATION, complete.observation())
                            .flatMap(assessment -> assessment.outcome() == Outcome.ALLOWED
                                    ? validateAndPublish(command, input, deadline)
                                    : Mono.just(new PublicationResult.ResourceLimited(assessment)));
                    case CompilationInspection.Unavailable unavailable -> resources.unavailable(
                                    Context.PUBLICATION, Operation.PARSE_COMPILE, unavailable.reason())
                            .map(PublicationResult.ResourceLimited::new);
                })
                .onErrorResume(TimeoutException.class, ignored -> operational(
                        Unavailability.DEADLINE_EXPIRED))
                .onErrorResume(RejectedExecutionException.class, ignored -> operational(
                        Unavailability.SCHEDULER_SATURATION))
                .onErrorResume(CancellationException.class, ignored -> operational(
                        Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS));
    }

    private Mono<PublicationResult> validateAndPublish(
            AuthorPolicyProfileCommand command, LimitInput input, Duration deadline) {
        return validator.validate(command.yaml())
                .timeout(deadline)
                .flatMap(validation -> switch (validation) {
                    case PolicyYamlValidation.Rejected rejected -> Mono.just(
                            new PublicationResult.PolicyRejected(
                                    rejected.reason().code(), rejected.reason().sanitizedMessage(), input));
                    case PolicyYamlValidation.Passed passed -> publication.publish(
                                    command.authorizedAuthorId(),
                                    command.profileFamily(),
                                    command.repositoryId(),
                                    passed.profile().yaml())
                            .map(version -> new PublicationResult.Published(
                                    version,
                                    passed.profile().compiledPolicy().snapshot().semanticHash(),
                                    input));
                });
    }

    private Mono<PublicationResult> operational(Unavailability reason) {
        return resources.unavailable(Context.PUBLICATION, Operation.PARSE_COMPILE, reason)
                .map(PublicationResult.ResourceLimited::new);
    }

    @FunctionalInterface
    public interface CompilationInspectionPort {
        Mono<CompilationInspection> inspect(String yaml, LimitInput input);
    }

    public sealed interface CompilationInspection {
        record Complete(Observation observation) implements CompilationInspection {
            public Complete {
                Objects.requireNonNull(observation, "observation");
            }
        }

        record Unavailable(Unavailability reason) implements CompilationInspection {
            public Unavailable {
                Objects.requireNonNull(reason, "reason");
            }
        }
    }

    public sealed interface PublicationResult {
        record Published(String immutableVersionId, String policySemanticHash, LimitInput limitInput)
                implements PublicationResult {
            public Published {
                Objects.requireNonNull(immutableVersionId, "immutableVersionId");
                Objects.requireNonNull(policySemanticHash, "policySemanticHash");
                Objects.requireNonNull(limitInput, "limitInput");
            }
        }

        record PolicyRejected(String reasonCode, String sanitizedMessage, LimitInput limitInput)
                implements PublicationResult {
            public PolicyRejected {
                Objects.requireNonNull(reasonCode, "reasonCode");
                Objects.requireNonNull(sanitizedMessage, "sanitizedMessage");
                Objects.requireNonNull(limitInput, "limitInput");
            }
        }

        record ResourceLimited(Result result) implements PublicationResult {
            public ResourceLimited {
                Objects.requireNonNull(result, "result");
                if (result.outcome() == Outcome.ALLOWED) {
                    throw new IllegalArgumentException("Resource-limited publication cannot be allowed.");
                }
            }
        }
    }
}
