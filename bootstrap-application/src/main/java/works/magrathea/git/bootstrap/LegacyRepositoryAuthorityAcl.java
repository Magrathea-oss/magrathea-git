package works.magrathea.git.bootstrap;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.ExistingHostedRepositoryVerificationPort;
import works.magrathea.git.governance.repository.application.RequireNoLegacyGovernanceBindingPort;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;
import works.magrathea.git.namespace.catalog.application.AdmitVerifiedLegacyRepository;
import works.magrathea.git.namespace.catalog.application.LegacyRepositoryMigration.Candidate;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

/** Translates the existing hosted storage and verified governance contracts to catalog readiness. */
final class LegacyRepositoryAuthorityAcl implements AdmitVerifiedLegacyRepository.VerifyExistingAuthority {
    private final ExistingHostedRepositoryVerificationPort hosted;
    private final VerifyRepositoryGovernanceAuthorityPort governed;
    private final RequireNoLegacyGovernanceBindingPort bindingAbsence;

    LegacyRepositoryAuthorityAcl(ExistingHostedRepositoryVerificationPort hosted,
            VerifyRepositoryGovernanceAuthorityPort governed, RequireNoLegacyGovernanceBindingPort bindingAbsence) {
        this.hosted = hosted;
        this.governed = governed;
        this.bindingAbsence = bindingAbsence;
    }

    @Override
    public Mono<RepositoryReadinessVerification> verify(Candidate candidate) {
        UUID id = candidate.id().value();
        return hosted.verifyExisting(id).flatMap(verifiedId -> {
            if (!id.equals(verifiedId)) return Mono.error(new IllegalStateException("Hosted repository identity changed"));
            return verifyKind(candidate, id.toString()).thenReturn(new RepositoryReadinessVerification(
                    candidate.id(), candidate.parentId(), candidate.name(), candidate.kind()));
        });
    }

    private Mono<Void> verifyKind(Candidate candidate, String repositoryId) {
        return switch (candidate.kind()) {
            case VANILLA -> bindingAbsence.requireUnbound(repositoryId);
            case GOVERNED -> governed.verify(repositoryId).switchIfEmpty(Mono.error(new IllegalStateException("Missing private governance authority")))
                    .flatMap(authority -> {
                        var binding = authority.binding();
                        if (!repositoryId.equals(binding.repositoryId()) || !candidate.governanceFamily().orElseThrow().equals(binding.family())) {
                            return Mono.error(new IllegalStateException("Binding differs from the retained lifetime family"));
                        }
                        return Mono.empty();
                    });
        };
    }
}
