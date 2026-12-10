package works.magrathea.git.bootstrap;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.EnableLocalReviewAccess;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.CreateGovernedRepositoryCommand;
import works.magrathea.git.governance.application.CreateGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.ExactRepositoryBinding;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.VerifiedGovernedRepositoryAdmission;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.rules.InputFacts;

/** Coordinates the fixed development sample across the catalog, Governance, Hosted Git and Code Review. */
record DevelopmentReviewSample(Catalog catalog, LocalBareGovernanceGitStore governance,
        SqliteBootstrapProvenanceStore provenance, LocalBareHostedRepositoryBootstrapAdapter bootstrap,
        LocalBarePullRequestMergeAdapter git, EnableLocalReviewAccess reviewAccess) {

    record Catalog(GroupCatalogService groups, NamespaceCatalogService namespaces,
            CurrentGroupPermissionQueryRepository groupPermissions, CurrentRepositoryPermissionCommandRepository repositoryPermissions,
            VerifiedGovernedRepositoryAdmission admissions) {}

    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String VERSION = "1.1.0";
    private static final String NAME = "review-sample";
    private static final String SOURCE = "feature/navigation";
    private static final String MAIN = "refs/heads/main";
    private static final String README = "# Review sample\n\nThis repository demonstrates review of a protected branch.\n";

    Mono<UUID> prepare(LocalAdministratorPrincipalResolutionService operator, String yaml) {
        var publish = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governance);
        return operator.resolve().flatMap(actor -> catalog.groups().createRootGroup(actor.toString(), new GroupSlug("development"))
                .flatMap(group -> publish.publish(new PublishProfileVersionCommand(actor.toString(), FAMILY, VERSION, yaml))
                        .flatMap(profile -> createRepository(actor.toString(), group.group(), profile)))
                .flatMap(id -> catalog.repositoryPermissions().saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                                actor.toString(), id, RepositoryPermission.REPOSITORY_READ))
                        .then(reviewAccess.execute(id)).thenReturn(id)))
                .switchIfEmpty(Mono.error(new IllegalStateException("Missing development sample receipt")));
    }

    private Mono<UUID> createRepository(String actor, Group parent, PublishedProfileVersion profile) {
        var namespace = catalog.namespaces();
        var path = new NamespacePath(parent.route().segments());
        var creation = new CreateGovernedRepositoryUseCase((principal, requestedPath, name) ->
                catalog.groupPermissions().findNearestCurrentGroupPermission(principal, parent.id(), RepositoryPermission.REPOSITORY_CREATE)
                        .hasElement().map(granted -> granted && actor.equals(principal) && path.equals(requestedPath) && NAME.equals(name)),
                namespace, (family, version) -> governance.resolve(family, version)
                        .map(p -> new ExactInstalledProfile(p.family(), p.version(), p.semanticHash())),
                binding -> governance.create(new RepositoryProfileBinding(binding.repositoryId(), binding.revision(),
                                binding.family(), binding.version(), binding.semanticHash()))
                        .map(b -> new ExactRepositoryBinding(b.repositoryId(), b.revision(), b.family(), b.version(), b.semanticHash())));
        var request = new CreateGovernedRepositoryCommand(actor, path, NAME, FAMILY, VERSION, profile.semanticHash());
        // The governed creation store retains a compatibility foreign key to the namespace path.
        return namespace.createHierarchy(path).then(creation.create(request)).flatMap(created -> {
            var id = created.repositoryId();
            var verification = new RepositoryReadinessVerification(new RepositoryId(id), parent.id(),
                    new RepositoryName(NAME), RepositoryKind.GOVERNED);
            return initializeGit(actor, id.toString(), profile)
                    .then(catalog.admissions().admitVerifiedGoverned(actor, verification, FAMILY)).map(repository -> repository.id().value());
        });
    }

    private Mono<Void> initializeGit(String actor, String id, PublishedProfileVersion profile) {
        var initializer = new InitializeGovernedRepositoryUseCase(
                (principal, repository) -> actor.equals(principal) && id.equals(repository), governance, governance, bootstrap, provenance);
        return provenance.initialize().then(bootstrap.capabilities(id))
                .flatMap(capabilities -> git.createCommitWithFiles(id, List.of(), "Initialize review sample", Map.of("README.md", README)))
                .flatMap(seed -> initializer.initialize(new InitializeGovernedRepositoryCommand(
                                id, actor, 1, FAMILY, VERSION, profile.semanticHash(), seed, "development-review-sample"))
                        .flatMap(receipt -> {
                            if (!receipt.writable() || !id.equals(receipt.repositoryId()) || !seed.equals(receipt.seedCommitId())
                                    || !Map.of(MAIN, seed).equals(receipt.resultingRefs())) {
                                return Mono.error(new IllegalStateException("Governed bootstrap receipt does not match sample"));
                            }
                            return createContribution(id, seed, profile);
                        })).switchIfEmpty(Mono.error(new IllegalStateException("Missing verified sample refs"))).then();
    }

    private Mono<String> createContribution(String id, String seed, PublishedProfileVersion profile) {
        return governance.verify(id).zipWith(git.ref(id, MAIN)).flatMap(evidence -> {
            var authority = evidence.getT1();
            var binding = new RepositoryProfileBinding(id, 1, FAMILY, VERSION, profile.semanticHash());
            var policy = CompiledPolicyPersistenceFields.decode(authority.profile().normalizedSemanticFields());
            if (!binding.equals(authority.binding()) || !seed.equals(evidence.getT2())
                    || policy.evaluate(new InputFacts(SOURCE, Optional.empty())).decision() != Decision.ALLOW) {
                return Mono.error(new IllegalStateException("Hosted target or bound contribution policy differs"));
            }
            return git.createCommitWithFiles(id, List.of(seed), "Add navigation example",
                            Map.of("README.md", README + "\nOpen the navigation guide in this branch.\n",
                                    "navigation.md", "# Navigation\n\nOpen Files changed to review this contribution.\n"))
                    .flatMap(commit -> git.compareAndSetRef(id, "refs/heads/" + SOURCE, Optional.empty(), commit));
        });
    }
}
