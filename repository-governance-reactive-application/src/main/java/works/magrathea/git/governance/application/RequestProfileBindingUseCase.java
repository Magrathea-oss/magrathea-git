package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.PersistRequestProfileBindingDenialAuditPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReauthorizeRequestProfileBindingPort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.RequestBindingRepositoryMetadata;
import works.magrathea.git.governance.repository.application.RequestProfileBindingDenialAudit;
import works.magrathea.git.governance.repository.application.ResolveCurrentRequestProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedRequestProfileCandidatePort;
import works.magrathea.git.governance.repository.application.ResolveRequestBindingRepositoryMetadataPort;
import works.magrathea.git.repository.governance.domain.ProfileFamilyContinuity;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

/** Application command handler for the R1 family-continuity boundary in {@code @REQ-GOV-006}. */
public final class RequestProfileBindingUseCase {

    private final ResolveRequestBindingRepositoryMetadataPort metadata;
    private final ResolveCurrentRequestProfileBindingPort bindings;
    private final ResolvePublishedRequestProfileCandidatePort candidates;
    private final ReauthorizeRequestProfileBindingPort authorization;
    private final PersistRequestProfileBindingDenialAuditPort denialAudits;

    public RequestProfileBindingUseCase(
            ResolveRequestBindingRepositoryMetadataPort metadata,
            ResolveCurrentRequestProfileBindingPort bindings,
            ResolvePublishedRequestProfileCandidatePort candidates,
            ReauthorizeRequestProfileBindingPort authorization,
            PersistRequestProfileBindingDenialAuditPort denialAudits) {
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.candidates = Objects.requireNonNull(candidates, "candidates");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.denialAudits = Objects.requireNonNull(denialAudits, "denialAudits");
    }

    /**
     * Resolves durable metadata and exact Governance Git authority, reauthorizes at execution,
     * invokes the domain continuity policy, and never mutates a binding. Same-family activation is
     * intentionally deferred to REQ-GOV-007.
     */
    public Mono<RequestProfileBindingResult> request(RequestProfileBindingCommand command) {
        Objects.requireNonNull(command, "command");
        return metadata.resolveRequestBindingMetadata(command.repositoryCanonicalPath())
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Repository governance metadata not found")))
                .flatMap(repository -> Mono.zip(
                                bindings.resolveCurrentRequestBinding(repository.repositoryId()),
                                candidates.resolvePublishedRequestCandidate(
                                        command.candidateFamily(), command.candidateVersion()))
                        .map(authority -> exactContext(
                                command, repository, authority.getT1(), authority.getT2())))
                .flatMap(context -> authorization.mayRequestProfileBinding(
                                command.actorId(), context.repository().repositoryId())
                        .flatMap(allowed -> allowed
                                ? decide(command, context)
                                : Mono.error(new SecurityException(
                                        "Profile binding request is not currently authorized"))));
    }

    private Mono<RequestProfileBindingResult> decide(
            RequestProfileBindingCommand command,
            Context context) {
        var candidateSelection = new ProfileSelection(
                context.candidate().family(),
                context.candidate().version(),
                context.candidate().semanticHash());
        var continuity = new ProfileFamilyContinuity(
                context.repository().lifetimeFamily(), candidateSelection);
        var result = new RequestProfileBindingResult(
                continuity.authorized()
                        ? RequestProfileBindingResult.Status.AUTHORIZED_FOR_REQ007
                        : RequestProfileBindingResult.Status.REJECTED,
                continuity.decisionCode(),
                continuity.explanation(),
                context.binding(),
                context.candidate(),
                false);
        if (continuity.authorized()) {
            return Mono.just(result);
        }
        return denialAudits.persistRequestProfileBindingDenial(new RequestProfileBindingDenialAudit(
                        context.repository().repositoryId(),
                        context.repository().canonicalPath(),
                        command.actorId(),
                        context.repository().lifetimeFamily(),
                        context.binding().revision(),
                        context.binding().family(),
                        context.binding().version(),
                        context.binding().semanticHash(),
                        context.candidate().family(),
                        context.candidate().version(),
                        context.candidate().semanticHash(),
                        continuity.decisionCode(),
                        continuity.explanation()))
                .thenReturn(result);
    }

    private static Context exactContext(
            RequestProfileBindingCommand command,
            RequestBindingRepositoryMetadata repository,
            RepositoryProfileBinding binding,
            PublishedProfileVersion candidate) {
        if (!binding.repositoryId().equals(repository.repositoryId())
                || !binding.family().equals(repository.lifetimeFamily())) {
            throw new IllegalStateException(
                    "Authoritative binding conflicts with immutable repository lifetime metadata");
        }
        if (!candidate.family().equals(command.candidateFamily())
                || !candidate.version().equals(command.candidateVersion())) {
            throw new IllegalStateException("Governance Git returned a different published candidate");
        }
        return new Context(repository, binding, candidate);
    }

    private record Context(
            RequestBindingRepositoryMetadata repository,
            RepositoryProfileBinding binding,
            PublishedProfileVersion candidate) {
    }
}
