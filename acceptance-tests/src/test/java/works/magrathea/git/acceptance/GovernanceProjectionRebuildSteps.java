package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ProjectionRebuildReceipt;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

public final class GovernanceProjectionRebuildSteps {

    private static final String PUBLISHER = "authorized-governance-publisher";
    private static final String ROAD_RUNNER = "engineering/platform/road-runner";
    private static final String COYOTE = "engineering/platform/coyote";
    private static final String FAMILY = "magrathea:git-flow";

    private Path bareGit;
    private Path projectionsDirectory;
    private LocalBareGovernanceGitStore governanceStore;
    private LocalFilesystemGovernanceProjectionStore projections;
    private List<PublishedProfileVersion> authoritativeProfiles;
    private List<RepositoryProfileBinding> authoritativeBindings;
    private ProjectionRebuildReceipt initialReceipt;
    private ProjectionRebuildReceipt restartReceipt;

    @Before("@REQ-GOV-018")
    public void prepareGovernanceSubsystem() {
        Path scenario = Path.of("target", "req-gov-018", UUID.randomUUID().toString());
        bareGit = scenario.resolve("private-authority.git");
        projectionsDirectory = scenario.resolve("disposable-projections");
        governanceStore = new LocalBareGovernanceGitStore(bareGit);
        projections = new LocalFilesystemGovernanceProjectionStore(projectionsDirectory);
    }

    @After("@REQ-GOV-018")
    public void closeGovernanceSubsystem() {
        if (projections != null) {
            projections.close();
        }
        if (governanceStore != null) {
            governanceStore.close();
        }
    }

    @Given("immutable profile versions and repository binding revisions are committed through the governance semantic ports")
    public void commitAuthoritativeProfilesAndBindings() {
        var publication = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceStore);
        PublishedProfileVersion versionOne = publication.publish(new PublishProfileVersionCommand(
                PUBLISHER, FAMILY, "1.0.0", yaml("1.0.0", "deny", "main"))).block();
        PublishedProfileVersion versionTwo = publication.publish(new PublishProfileVersionCommand(
                PUBLISHER, FAMILY, "1.1.0", yaml("1.1.0", "allow", "release"))).block();
        RepositoryProfileBinding roadRunner = governanceStore.create(new RepositoryProfileBinding(
                ROAD_RUNNER, 1, FAMILY, versionOne.version(), versionOne.semanticHash())).block();
        RepositoryProfileBinding coyote = governanceStore.create(new RepositoryProfileBinding(
                COYOTE, 1, FAMILY, versionTwo.version(), versionTwo.semanticHash())).block();
        authoritativeProfiles = List.of(versionOne, versionTwo);
        authoritativeBindings = List.of(roadRunner, coyote);

        initialReceipt = new RebuildGovernanceProjectionsUseCase(governanceStore, projections)
                .rebuild().block();
        require(Files.isRegularFile(projectionsDirectory.resolve("projection.manifest")),
                "initial disposable projection manifest");
    }

    @Given("compiled snapshots, catalog views, and binding lookups are discarded")
    public void discardAllProjections() throws IOException {
        deleteRecursively(projectionsDirectory);
        require(!Files.exists(projectionsDirectory), "discarded projection directory");
        require(Files.isDirectory(bareGit), "intact private Governance Git directory");
    }

    @When("the application restarts with an intact private Governance Git store")
    public void restartAndRebuild() {
        projections.close();
        governanceStore.close();
        governanceStore = new LocalBareGovernanceGitStore(bareGit);
        projections = new LocalFilesystemGovernanceProjectionStore(projectionsDirectory);
        restartReceipt = new RebuildGovernanceProjectionsUseCase(governanceStore, projections)
                .rebuild().block();
    }

    @Then("it verifies the authoritative revisions, content hashes, schema, and compiler compatibility")
    public void verifyAuthorityBeforeProjectionReplacement() {
        requireEqual(2, restartReceipt.profileCount(), "verified profile count");
        requireEqual(2, restartReceipt.bindingRevisionCount(), "verified binding revision count");
        requireEqual(initialReceipt.manifestHash(), restartReceipt.manifestHash(),
                "manifest after compatibility and semantic-hash verification");
    }

    @Then("it deterministically rebuilds the projections from the authoritative records")
    public void rebuildDeterministically() throws IOException {
        String firstRestartHash = projections.projectionManifestHash().block();
        requireEqual(restartReceipt.manifestHash(), firstRestartHash, "installed projection manifest hash");
        deleteRecursively(projectionsDirectory);
        ProjectionRebuildReceipt repeated = new RebuildGovernanceProjectionsUseCase(
                governanceStore, projections).rebuild().block();
        requireEqual(restartReceipt, repeated, "repeatable rebuild receipt");
        requireEqual(firstRestartHash, projections.projectionManifestHash().block(),
                "repeatable projection bytes");
    }

    @Then("repositories retain their exact profile versions, hashes, and binding revisions")
    public void retainExactAuthorityInProjections() {
        for (PublishedProfileVersion expected : authoritativeProfiles) {
            requireEqual(expected, projections.resolveProjectedProfile(
                    expected.family(), expected.version()).block(), "exact projected profile");
        }
        for (RepositoryProfileBinding expected : authoritativeBindings) {
            requireEqual(expected, projections.resolveProjectedBinding(
                    expected.repositoryId()).block(), "exact projected binding");
        }
    }

    private static String yaml(String version, String effect, String branch) {
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: git-flow
                  family: %s
                  version: %s
                policy:
                  rules:
                    - effect: %s
                      matcher:
                        branch: %s
                        path: refs/heads
                """.formatted(FAMILY, version, effect, branch);
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
