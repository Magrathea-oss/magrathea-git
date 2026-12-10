package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.GovernedTagControls;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.PolicyBinding;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;
import works.magrathea.git.governance.application.GovernedTagPolicy;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryWriteAdmission;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;

/** Translates Catalog and Governance decisions into one admitted Git tag operation. */
final class GovernedTagAdmission implements RepositoryTagMutations.Admission, GovernedTagControls, AutoCloseable {
    private final GovernedRepositoryWriteAdmission catalog;
    private final LocalBareGovernanceGitStore authority;
    private final GovernedTagPolicy policy;

    GovernedTagAdmission(GovernedRepositoryWriteAdmission catalog, Path path) {
        this.catalog = catalog;
        authority = new LocalBareGovernanceGitStore(path);
        policy = new GovernedTagPolicy(authority, new StrictPolicyYamlValidator());
    }

    @Override
    public Mono<Boolean> available(String principal, UUID repository) { return execute(principal, repository, () -> true); }

    @Override
    public Mono<Set<String>> allowedTagNames(String principal, UUID repository) {
        return available(principal, repository).then(policy.permittedRefs(repository))
                .onErrorReturn(GovernedTagPolicy.Unavailable.class, Set.of())
                .map(refs -> refs.stream().filter(Repository::isValidRefName)
                        .map(ref -> ref.substring(Constants.R_TAGS.length()))
                        .collect(Collectors.toUnmodifiableSet()))
                .onErrorResume(failure -> Mono.empty());
    }

    @Override
    public <T> Mono<T> execute(String principal, UUID repository, Callable<T> admittedRead) {
        return catalog.whileWritableGoverned(principal, repository, admittedRead)
                .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new RepositoryTagMutations.NotFound())
                .onErrorMap(GroupCatalogAuthorizationDeniedException.class, denied -> new RepositoryTagMutations.Denied())
                .onErrorMap(failure -> failure instanceof SQLException || failure instanceof IOException
                                || failure instanceof LocalBareGovernanceGitStore.BindingUnavailable
                                || failure instanceof GovernanceAuthorityIntegrityFailure || failure instanceof OverlappingFileLockException,
                        RepositoryTagMutations.StorageUnavailable::new);
    }

    @Override
    public <T> Mono<T> mutate(String principal, UUID repository, String exactRef, RepositoryTagMutations.Mutation<T> effect) {
        return available(principal, repository).then(policy.authorize(repository, exactRef))
                .onErrorMap(GovernedTagPolicy.Denied.class, denied -> new RepositoryTagMutations.Denied())
                .onErrorMap(GovernedTagPolicy.Unavailable.class, RepositoryTagMutations.StorageUnavailable::new)
                .flatMap(verified -> {
                    var binding = verified.binding();
                    var witness = new PolicyBinding(binding.family(), binding.version(), binding.revision(), binding.semanticHash());
                    return execute(principal, repository, () ->
                            authority.whileCurrentProfile(verified, () -> effect.apply(Optional.of(witness))));
                });
    }

    @Override public void close() { authority.close(); }
}
