package works.magrathea.git.bootstrap;

import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RefProtectionPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.governance.application.ReadRefProtection;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;

/** Translates Repository Governance rules to the Git ref inventories' read contract. */
final class GovernanceRefProtectionAcl implements RefProtectionPort, AutoCloseable {
    private final LocalBareGovernanceGitStore authority;
    private final ReadRefProtection policies;

    GovernanceRefProtectionAcl(Path authorityPath, GroupCatalogService catalog) {
        authority = new LocalBareGovernanceGitStore(authorityPath);
        policies = new ReadRefProtection((principal, id) -> catalog.findRepositoryDetail(principal, id)
                .map(detail -> new ReadRefProtection.RepositoryContext(detail.repositoryId(),
                        detail.repositoryKind().map(kind -> switch (kind) {
                            case VANILLA -> ReadRefProtection.Mode.VANILLA;
                            case GOVERNED -> ReadRefProtection.Mode.GOVERNED;
                        }).orElse(ReadRefProtection.Mode.UNCLASSIFIED)))
                .onErrorResume(GroupCatalogResourceNotFoundException.class, failure -> Mono.empty())
                .onErrorResume(GroupCatalogAuthorizationDeniedException.class, failure -> Mono.empty()),
                authority, new StrictPolicyYamlValidator());
    }

    @Override
    public Mono<RefPolicy> read(String principalId, UUID repositoryId, Namespace namespace, Set<String> exactRefs) {
        return policies.read(principalId, repositoryId, ReadRefProtection.Namespace.valueOf(namespace.name()), exactRefs)
                .map(snapshot -> new RefPolicy(snapshot.repositoryId(), Namespace.valueOf(snapshot.namespace().name()),
                        Status.valueOf(snapshot.status().name()),
                        snapshot.refs().entrySet().stream().collect(Collectors.toUnmodifiableMap(
                                java.util.Map.Entry::getKey, entry -> translate(entry.getValue())))))
                .onErrorMap(ReadRefProtection.Denied.class, failure -> new RepositoryBrowsingException(
                        RepositoryBrowsingException.Reason.ACCESS_DENIED, "Repository is absent or current read permission is denied"));
    }

    private static Rules translate(ReadRefProtection.Rules rules) {
        return new Rules(rules.directPushPermitted(), rules.pullRequestMerge()
                .map(merge -> new MergeRequirements(merge.requiredApprovals(), merge.requiredChecks(),
                        merge.strategies().stream().map(strategy -> MergeStrategy.valueOf(strategy.name())).toList())));
    }

    @Override
    public void close() { authority.close(); }
}
