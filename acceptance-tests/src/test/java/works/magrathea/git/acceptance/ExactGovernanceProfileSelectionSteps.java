package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.CreateGovernedRepositoryCommand;
import works.magrathea.git.governance.application.CreateGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.ExactRepositoryBinding;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.governance.application.RepositoryGovernanceView;
import works.magrathea.git.governance.application.ViewRepositoryGovernanceUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class ExactGovernanceProfileSelectionSteps {

    private Path database;
    private Path bareGit;
    private SqliteNamespaceCatalogAdapter sqlite;
    private LocalBareGovernanceGitStore governanceGit;
    private ClasspathBundledPolicyProfileLoader installedProfiles;
    private NamespaceCatalogService namespaceCatalog;
    private CreateGovernedRepositoryUseCase createRepository;
    private ViewRepositoryGovernanceUseCase viewGovernance;
    private boolean authorized;
    private String selectedFamily;
    private String selectedVersion;
    private String selectedHash;
    private String canonicalPath;
    private RepositoryGovernanceView view;
    private boolean installedAuthorityResolutionObserved;
    private boolean pendingObservedBeforeBinding;

    @Before("@REQ-GOV-001")
    public void prepareRealStores() throws IOException {
        database = Files.createTempFile("req-gov-001-", ".sqlite");
        bareGit = Path.of("target", "req-gov-001", UUID.randomUUID() + ".git");
        sqlite = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        sqlite.initialize().block();
        namespaceCatalog = new NamespaceCatalogService(sqlite, sqlite);
        namespaceCatalog.createHierarchy(path("engineering/platform")).block();
        governanceGit = new LocalBareGovernanceGitStore(bareGit);
        installedProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        createRepository = new CreateGovernedRepositoryUseCase(
                (principal, groupPath, repositoryName) -> Mono.just(authorized),
                namespaceCatalog,
                (family, version) -> governanceGit.resolve(family, version)
                        .doOnNext(profile -> installedAuthorityResolutionObserved = true)
                        .map(profile -> new ExactInstalledProfile(
                                profile.family(), profile.version(), profile.semanticHash())),
                binding -> sqlite.findGovernanceByCanonicalPath(canonicalPath)
                        .switchIfEmpty(Mono.error(new AssertionError(
                                "Pending catalog metadata must exist before Governance Git binding")))
                        .doOnNext(metadata -> {
                            requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", metadata.writeState(),
                                    "state observed before authoritative binding");
                            pendingObservedBeforeBinding = true;
                        })
                        .then(governanceGit.create(toStoredBinding(binding)))
                        .map(ExactGovernanceProfileSelectionSteps::toExactBinding));
        viewGovernance = new ViewRepositoryGovernanceUseCase(
                sqlite,
                repositoryId -> governanceGit.resolve(repositoryId)
                        .map(ExactGovernanceProfileSelectionSteps::toExactBinding));
    }

    @After("@REQ-GOV-001")
    public void closeRealStores() throws IOException {
        if (installedProfiles != null) installedProfiles.close();
        if (governanceGit != null) governanceGit.close();
        if (sqlite != null) sqlite.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("principal {string} may create repository {string}")
    public void principalMayCreateRepository(String principal, String repositoryPath) {
        authorized = "alice".equals(principal);
        canonicalPath = repositoryPath;
        SharedScenarioContext.canonicalPath = repositoryPath;
    }

    @Given("the visible catalog contains profile {string} version {string} with semantic hash {string}")
    public void visibleCatalogContainsExactProfile(String family, String version, String illustrativeHash) {
        var installed = installedProfiles.loadInCatalogOrder()
                .filter(profile -> profile.family().equals(family) && profile.version().equals(version))
                .single().block();
        var published = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", family, version, installed.yaml()))
                .block();
        selectedFamily = family;
        selectedVersion = version;
        selectedHash = published.semanticHash();
        if (!illustrativeHash.startsWith("sha256:")) {
            throw new AssertionError("Expected a semantic hash label");
        }
    }

    @When("{string} creates the repository with that exact profile selection")
    public void createWithExactSelection(String principal) {
        String group = canonicalPath.substring(0, canonicalPath.lastIndexOf('/'));
        String name = canonicalPath.substring(canonicalPath.lastIndexOf('/') + 1);
        createRepository.create(new CreateGovernedRepositoryCommand(
                        principal, path(group), name, selectedFamily, selectedVersion, selectedHash))
                .block();
        view = viewGovernance.view(canonicalPath).block();
    }

    @Then("the repository records lifetime family {string}")
    public void repositoryRecordsLifetimeFamily(String family) {
        requireEqual(family, view.lifetimeFamily(), "lifetime family");
    }

    @Then("binding revision {string} exposes version {string} and semantic hash {string}")
    public void bindingExposesExactSelection(String revision, String version, String illustrativeHash) {
        requireEqual(Long.parseLong(revision), view.bindingRevision(), "binding revision");
        requireEqual(version, view.version(), "binding version");
        requireEqual(selectedHash, view.semanticHash(), "authoritative semantic hash");
    }

    @Then("the repository remains non-writable until that binding's bootstrap completes")
    public void repositoryRemainsNonWritable() {
        requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", view.writeState(), "write state");
        if (view.writable()) {
            throw new AssertionError("Repository must not be writable before bootstrap completion");
        }
        if (!installedAuthorityResolutionObserved) {
            throw new AssertionError("Selection must resolve from the installed profile authority");
        }
        if (!pendingObservedBeforeBinding) {
            throw new AssertionError("Catalog must be pending before authoritative binding creation");
        }
        requireEqual(2, governanceGit.commitCount().block(),
                "profile publication plus authoritative binding commits");

        String failedPath = "engineering/platform/partial-failure";
        var failingSaga = new CreateGovernedRepositoryUseCase(
                (principal, groupPath, repositoryName) -> Mono.just(true),
                namespaceCatalog,
                (family, version) -> governanceGit.resolve(family, version)
                        .map(profile -> new ExactInstalledProfile(
                                profile.family(), profile.version(), profile.semanticHash())),
                binding -> Mono.error(new IOException("simulated Governance Git write failure")));
        try {
            failingSaga.create(new CreateGovernedRepositoryCommand(
                            "alice",
                            path("engineering/platform"),
                            "partial-failure",
                            selectedFamily,
                            selectedVersion,
                            selectedHash))
                    .block();
            throw new AssertionError("Expected authoritative binding failure");
        } catch (RuntimeException expected) {
            var partial = sqlite.findGovernanceByCanonicalPath(failedPath).block();
            requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", partial.writeState(),
                    "partial-failure write state");
            try {
                governanceGit.resolve(partial.repositoryId().toString()).block();
                throw new AssertionError("Failed saga must not invent an authoritative binding");
            } catch (RuntimeException bindingAbsent) {
                // Expected: SQLite remains pending and Governance Git has no binding.
            }
        }
    }

    private static RepositoryProfileBinding toStoredBinding(ExactRepositoryBinding binding) {
        return new RepositoryProfileBinding(
                binding.repositoryId(),
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash());
    }

    private static ExactRepositoryBinding toExactBinding(RepositoryProfileBinding binding) {
        return new ExactRepositoryBinding(
                binding.repositoryId(),
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash());
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
