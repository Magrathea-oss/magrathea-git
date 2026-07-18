package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;

/**
 * REQ-GOV-001 failure-safe orchestration across catalog SQLite and private Governance Git.
 *
 * <p>The sequence intentionally is not represented as cross-store atomic: authorize, resolve the
 * installed immutable profile, create non-writable catalog metadata, then create authoritative
 * binding revision one. A failure after catalog creation leaves an observable pending repository;
 * no path in this use case marks it writable.</p>
 */
public final class CreateGovernedRepositoryUseCase {

    public static final String GOVERNANCE_BOOTSTRAP_PENDING = "GOVERNANCE_BOOTSTRAP_PENDING";

    private final AuthorizeRepositoryCreationPort authorization;
    private final NamespaceCatalogService namespaceCatalog;
    private final InstalledGovernanceProfileAuthority installedProfileAuthority;
    private final CreateRepositoryGovernanceBindingAuthority bindings;

    public CreateGovernedRepositoryUseCase(
            AuthorizeRepositoryCreationPort authorization,
            NamespaceCatalogService namespaceCatalog,
            InstalledGovernanceProfileAuthority installedProfileAuthority,
            CreateRepositoryGovernanceBindingAuthority bindings) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.namespaceCatalog = Objects.requireNonNull(namespaceCatalog, "namespaceCatalog");
        this.installedProfileAuthority = Objects.requireNonNull(
                installedProfileAuthority, "installedProfileAuthority");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
    }

    public Mono<GovernedRepositoryCreation> create(CreateGovernedRepositoryCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> authorization.mayCreate(
                        command.principalId(), command.groupPath(), command.repositoryName()))
                .flatMap(authorized -> {
                    if (!Boolean.TRUE.equals(authorized)) {
                        return Mono.error(new SecurityException(
                                "Repository creation is not authorized"));
                    }
                    return installedProfileAuthority.resolve(
                                    command.profileFamily(), command.profileVersion())
                            .map(profile -> requireExactSelection(command, profile))
                            .flatMap(profile -> namespaceCatalog.createGovernedRepositoryPending(
                                    new CreateRepositoryCommand(
                                            command.groupPath(), command.repositoryName()),
                                    profile.family(),
                                    GOVERNANCE_BOOTSTRAP_PENDING))
                            .flatMap(metadata -> bindings.create(new ExactRepositoryBinding(
                                            metadata.repositoryId().toString(),
                                            1,
                                            command.profileFamily(),
                                            command.profileVersion(),
                                            command.semanticHash()))
                                    .map(binding -> new GovernedRepositoryCreation(
                                            metadata.repositoryId(),
                                            metadata.canonicalPath(),
                                            metadata.writeState())));
                });
    }

    private static ExactInstalledProfile requireExactSelection(
            CreateGovernedRepositoryCommand selection,
            ExactInstalledProfile installed) {
        if (!selection.profileFamily().equals(installed.family())
                || !selection.profileVersion().equals(installed.version())
                || !selection.semanticHash().equals(installed.semanticHash())) {
            throw new IllegalArgumentException(
                    "Exact selected profile family, version, and semantic hash are not installed");
        }
        return installed;
    }
}
