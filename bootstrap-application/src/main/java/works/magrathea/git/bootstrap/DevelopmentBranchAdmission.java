package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.PolicyBinding;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mutation;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.GovernedChoices;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.GovernedPreviewChoices;
import works.magrathea.git.governance.application.GovernedBranchPolicy;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryWriteAdmission;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryWriteAdmission;

/** Translates Catalog and Governance decisions before publishing an exact Git branch command. */
final class DevelopmentBranchAdmission implements RepositoryBranchCreation.Admission, RepositoryFileEdit.GovernedAdmission, AutoCloseable {
    private final VanillaRepositoryWriteAdmission vanillaCatalog;
    private final GovernedRepositoryWriteAdmission governedCatalog;
    private final LocalBareGovernanceGitStore authority;
    private final GovernedBranchPolicy policy;

    DevelopmentBranchAdmission(VanillaRepositoryWriteAdmission vanillaCatalog,
            GovernedRepositoryWriteAdmission governedCatalog, Path authorityPath) {
        this.vanillaCatalog = vanillaCatalog;
        this.governedCatalog = governedCatalog;
        authority = new LocalBareGovernanceGitStore(authorityPath);
        policy = new GovernedBranchPolicy(authority, new StrictPolicyYamlValidator());
    }

    @Override
    public Mono<Boolean> vanillaAvailable(String principal, UUID repository) {
        return vanillaCatalog.mayWriteReadyVanilla(principal, repository);
    }

    @Override
    public Mono<Set<String>> permittedGovernedNames(String principal, UUID repository) {
        return governedCatalog.whileWritableGoverned(principal, repository, () -> true)
                .then(policy.permittedNames(repository))
                .map(names -> names.stream().filter(RepositoryBranchCreation::isBranchName)
                        .filter(name -> Repository.isValidRefName(Constants.R_HEADS + name))
                        .collect(Collectors.toUnmodifiableSet()));
    }

    @Override
    public Mono<Boolean> available(String principal, UUID repository) {
        return governedCatalog.whileWritableGoverned(principal, repository, () -> true);
    }

    @Override
    public Mono<GovernedChoices> choices(UUID repository, List<String> atCommit, String path, boolean directory) {
        return policy.fileChoices(repository, atCommit, path, directory).map(DevelopmentBranchAdmission::gitChoices);
    }

    @Override
    public Mono<GovernedPreviewChoices> previewChoices(UUID repository, List<String> atCommit, String path) {
        return policy.filePreviewChoices(repository, atCommit, path)
                .map(choices -> new GovernedPreviewChoices(gitChoices(choices.changes()), gitChoices(choices.copies())));
    }

    private static GovernedChoices gitChoices(GovernedBranchPolicy.FileChoices choices) {
        return new GovernedChoices(choices.existingRefs(), choices.newBranchNames().stream()
                .filter(RepositoryBranchCreation::isBranchName)
                .filter(name -> Repository.isValidRefName(Constants.R_HEADS + name))
                .collect(Collectors.toUnmodifiableSet()));
    }

    @Override
    public <T> Mono<T> publish(String principal, UUID repository, String exactRef, List<String> affectedPaths,
            boolean createsBranch, Mutation<T> effect) {
        var decision = policy.authorizeFiles(repository, exactRef, affectedPaths, createsBranch);
        return mapFailures(reserveGoverned(principal, repository, decision, effect));
    }

    @Override
    public <T> Mono<T> mutate(String principal, UUID repository, Mode mode, String exactRef, Mutation<T> write) {
        return mapFailures(switch (mode) {
            case VANILLA -> vanillaCatalog.whileWritableVanilla(principal, repository, () -> write.apply(Optional.empty()));
            case GOVERNED -> reserveGoverned(principal, repository, policy.authorize(repository, exactRef), write);
        });
    }

    private <T> Mono<T> reserveGoverned(String principal, UUID repository, Mono<VerifiedGovernanceAuthority> authorization,
            Mutation<T> write) {
        return available(principal, repository).then(authorization).flatMap(verified -> {
            var binding = verified.binding();
            var provenance = new PolicyBinding(binding.family(), binding.version(), binding.revision(), binding.semanticHash());
            return governedCatalog.whileWritableGoverned(principal, repository,
                    () -> authority.whileCurrentProfile(verified, () -> write.apply(Optional.of(provenance))));
        });
    }

    private static <T> Mono<T> mapFailures(Mono<T> publication) {
        return publication
                .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new RepositoryBranchCreation.NotFound())
                .onErrorMap(failure -> failure instanceof GroupCatalogAuthorizationDeniedException
                        || failure instanceof GovernedBranchPolicy.Denied, denied -> new RepositoryBranchCreation.Denied())
                .onErrorMap(failure -> failure instanceof SQLException || failure instanceof IOException
                        || failure instanceof GovernedBranchPolicy.Unavailable
                        || failure instanceof LocalBareGovernanceGitStore.BindingUnavailable
                        || failure instanceof GovernanceAuthorityIntegrityFailure
                        || failure instanceof OverlappingFileLockException, RepositoryBranchCreation.StorageUnavailable::new);
    }

    @Override
    public void close() { authority.close(); }
}
