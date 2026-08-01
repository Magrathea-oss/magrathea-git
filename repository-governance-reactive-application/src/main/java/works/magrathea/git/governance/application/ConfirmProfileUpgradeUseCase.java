package works.magrathea.git.governance.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.AppendCompatibleUpgradeBindingPort;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditCompletion;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditIntent;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeConformanceRequest;
import works.magrathea.git.governance.repository.application.InspectCompatibleUpgradeConformancePort;
import works.magrathea.git.governance.repository.application.PersistCompatibleUpgradeAuditPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReauthorizeConfirmProfileUpgradePort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.RequestBindingRepositoryMetadata;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.governance.repository.application.ResolveRequestBindingRepositoryMetadataPort;
import works.magrathea.git.governance.repository.application.ResolveSemanticDiffAcknowledgementPort;
import works.magrathea.git.governance.repository.application.SemanticDiffAcknowledgement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAcknowledgement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

/**
 * Task use case for {@code @REQ-GOV-007}. It resolves immutable exact authority, reauthorizes,
 * binds acknowledgement and real hosted-ref evidence to the same inputs, asks the compiled policy,
 * writes a durable intent, appends by logical CAS, and durably completes the audit.
 */
public final class ConfirmProfileUpgradeUseCase {

    private final ResolveRequestBindingRepositoryMetadataPort metadata;
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final ReauthorizeConfirmProfileUpgradePort authorization;
    private final ResolveSemanticDiffAcknowledgementPort acknowledgements;
    private final InspectCompatibleUpgradeConformancePort conformance;
    private final PersistCompatibleUpgradeAuditPort audits;
    private final AppendCompatibleUpgradeBindingPort appends;

    public ConfirmProfileUpgradeUseCase(
            ResolveRequestBindingRepositoryMetadataPort metadata,
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            ReauthorizeConfirmProfileUpgradePort authorization,
            ResolveSemanticDiffAcknowledgementPort acknowledgements,
            InspectCompatibleUpgradeConformancePort conformance,
            PersistCompatibleUpgradeAuditPort audits,
            AppendCompatibleUpgradeBindingPort appends) {
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.acknowledgements = Objects.requireNonNull(acknowledgements, "acknowledgements");
        this.conformance = Objects.requireNonNull(conformance, "conformance");
        this.audits = Objects.requireNonNull(audits, "audits");
        this.appends = Objects.requireNonNull(appends, "appends");
    }

    /** Confirms one exact direct upgrade; aliases, ordering, and transitive compatibility are absent. */
    public Mono<ConfirmedProfileUpgrade> confirm(ConfirmProfileUpgradeCommand command) {
        Objects.requireNonNull(command, "command");
        return metadata.resolveRequestBindingMetadata(command.repositoryCanonicalPath())
                .switchIfEmpty(Mono.error(new IllegalArgumentException(
                        "Repository governance metadata not found")))
                .flatMap(repository -> Mono.zip(
                                bindings.resolve(repository.repositoryId()),
                                profiles.resolve(command.candidateFamily(), command.candidateVersion()))
                        .map(authority -> exactContext(
                                command, repository, authority.getT1(), authority.getT2())))
                .flatMap(context -> authorization.mayConfirmProfileUpgrade(
                                command.actorId(), context.repository().repositoryId())
                        .flatMap(allowed -> allowed
                                ? resolveEvidenceAndDecide(command, context)
                                : Mono.error(new SecurityException(
                                        "Profile upgrade is not currently authorized"))));
    }

    private Mono<ConfirmedProfileUpgrade> resolveEvidenceAndDecide(
            ConfirmProfileUpgradeCommand command,
            Context context) {
        CompiledPolicy policy = context.policy();
        var requiredRefs = policy.snapshot().compatibleUpgradeDeclarations().stream()
                .flatMap(declaration -> declaration.requiredRefs().stream())
                .sorted()
                .distinct()
                .toList();
        Mono<SemanticDiffAcknowledgement> acknowledgement = acknowledgements
                .resolveSemanticDiffAcknowledgement(
                        command.actorId(),
                        context.repository().repositoryId(),
                        command.expectedBindingRevision(),
                        command.expectedCurrentSemanticHash(),
                        command.expectedCandidateSemanticHash())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Exact semantic-diff acknowledgement not found")));
        Mono<CompatibleUpgradeConformanceEvidence> evidence = conformance
                .inspectCompatibleUpgradeConformance(new CompatibleUpgradeConformanceRequest(
                        context.repository().repositoryId(),
                        command.expectedBindingRevision(),
                        command.expectedCurrentSemanticHash(),
                        command.expectedCandidateSemanticHash(),
                        requiredRefs));
        return Mono.zip(acknowledgement, evidence)
                .flatMap(exactEvidence -> authorizeAndApply(
                        command, context, exactEvidence.getT1(), exactEvidence.getT2()));
    }

    private Mono<ConfirmedProfileUpgrade> authorizeAndApply(
            ConfirmProfileUpgradeCommand command,
            Context context,
            SemanticDiffAcknowledgement acknowledgement,
            CompatibleUpgradeConformanceEvidence evidence) {
        CompatibleUpgradeAuthorization authorization = context.policy().authorizeCompatibleUpgrade(
                new CompatibleUpgradeFacts(
                        context.repository().lifetimeFamily(),
                        selection(context.binding()),
                        context.binding().revision(),
                        selection(context.candidate()),
                        new CompatibleUpgradeAcknowledgement(
                                acknowledgement.expectedBindingRevision(),
                                acknowledgement.currentSemanticHash(),
                                acknowledgement.candidateSemanticHash()),
                        evidence));
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostic = authorization.diagnostics().isEmpty()
                    ? "GOV-UPGRADE-DENIED"
                    : authorization.diagnostics().getFirst().code();
            return Mono.error(new IllegalStateException(
                    "Compatible upgrade denied: " + diagnostic));
        }
        var effect = authorization.effectPlan().bindings().getFirst();
        RepositoryProfileBinding next = new RepositoryProfileBinding(
                context.repository().repositoryId(),
                effect.revision(),
                effect.selection().family(),
                effect.selection().version(),
                effect.selection().semanticHash());
        String decisionCode = authorization.diagnostics().getFirst().code();
        String auditId = UUID.randomUUID().toString();
        CompatibleUpgradeAuditIntent intent = new CompatibleUpgradeAuditIntent(
                auditId,
                context.repository().repositoryId(),
                context.repository().canonicalPath(),
                command.actorId(),
                command.expectedBindingRevision(),
                command.expectedCurrentSemanticHash(),
                context.candidate().family(),
                context.candidate().version(),
                command.expectedCandidateSemanticHash());
        return audits.beginCompatibleUpgrade(intent)
                .then(appends.appendCompatibleUpgrade(
                        context.repository().repositoryId(),
                        command.expectedBindingRevision(),
                        command.expectedCurrentSemanticHash(),
                        next))
                .flatMap(appended -> audits.completeCompatibleUpgrade(
                                new CompatibleUpgradeAuditCompletion(auditId, appended, decisionCode))
                        .thenReturn(new ConfirmedProfileUpgrade(appended, decisionCode, auditId)));
    }

    private static Context exactContext(
            ConfirmProfileUpgradeCommand command,
            RequestBindingRepositoryMetadata repository,
            RepositoryProfileBinding binding,
            PublishedProfileVersion candidate) {
        if (!binding.repositoryId().equals(repository.repositoryId())
                || !binding.family().equals(repository.lifetimeFamily())) {
            throw new IllegalStateException(
                    "Authoritative binding conflicts with immutable repository lifetime metadata");
        }
        if (binding.revision() != command.expectedBindingRevision()
                || !binding.semanticHash().equals(command.expectedCurrentSemanticHash())) {
            throw new IllegalStateException("Expected current binding revision or hash is stale");
        }
        if (!candidate.family().equals(command.candidateFamily())
                || !candidate.version().equals(command.candidateVersion())
                || !candidate.semanticHash().equals(command.expectedCandidateSemanticHash())) {
            throw new IllegalStateException("Governance Git returned a different exact candidate");
        }
        if (!candidate.storageSchema().equals(command.acceptedStorageSchema())
                || !candidate.compilerVersion().equals(command.acceptedCompilerVersion())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(candidate.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(candidate.compilerVersion())) {
            throw new IllegalStateException("Candidate compiler or storage schema is not accepted");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(candidate.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(candidate.semanticHash())
                || !policy.snapshot().compatibleUpgradeDeclarations()
                        .equals(candidate.compatibleUpgradeDeclarations())) {
            throw new IllegalStateException("Persisted candidate semantics do not reproduce its exact hash");
        }
        return new Context(repository, binding, candidate, policy);
    }

    private static ProfileSelection selection(RepositoryProfileBinding binding) {
        return new ProfileSelection(binding.family(), binding.version(), binding.semanticHash());
    }

    private static ProfileSelection selection(PublishedProfileVersion profile) {
        return new ProfileSelection(profile.family(), profile.version(), profile.semanticHash());
    }

    private record Context(
            RequestBindingRepositoryMetadata repository,
            RepositoryProfileBinding binding,
            PublishedProfileVersion candidate,
            CompiledPolicy policy) {
    }
}
