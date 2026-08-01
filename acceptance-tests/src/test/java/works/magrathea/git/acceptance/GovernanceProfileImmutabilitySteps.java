package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

public final class GovernanceProfileImmutabilitySteps {

    private static final String PUBLISHER = "authorized-governance-publisher";
    private static final String REPOSITORY = "engineering/platform/road-runner";

    private final Map<String, String> illustrativeHashes = new HashMap<>();
    private LocalBareGovernanceGitStore store;
    private PublishProfileVersionUseCase publication;
    private String family;
    private PublishedProfileVersion original;
    private PublishedProfileVersion created;
    private RepositoryProfileBinding originalBinding;
    private PublishProfileVersionCommand changedCommand;

    @Before("@REQ-GOV-004")
    public void preparePrivateGovernanceStore() {
        Path bareGit = Path.of("target", "req-gov-004", UUID.randomUUID() + ".git");
        store = new LocalBareGovernanceGitStore(bareGit);
        publication = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), store);
    }

    @After("@REQ-GOV-004")
    public void closePrivateGovernanceStore() {
        if (store != null) {
            store.close();
        }
    }

    @Given("profile {string} version {string} has semantic hash {string}")
    public void publishedProfileExists(String profileFamily, String version, String illustrativeHash) {
        family = profileFamily;
        var command = new PublishProfileVersionCommand(
                PUBLISHER, family, version, yaml(family, version, "deny", "main"));
        original = publication.publish(command).block();
        illustrativeHashes.put(illustrativeHash, original.semanticHash());
        originalBinding = store.create(new RepositoryProfileBinding(
                REPOSITORY, 1, family, version, original.semanticHash())).block();
    }

    @When("an authorized publisher publishes changed semantics for that profile family")
    public void publishChangedSemantics() {
        String explicitNewVersion = "1.1.0";
        changedCommand = new PublishProfileVersionCommand(
                PUBLISHER,
                family,
                explicitNewVersion,
                yaml(family, explicitNewVersion, "allow", "release"));
        created = publication.publish(changedCommand).block();
    }

    @Then("a new immutable version and semantic hash are created")
    public void newImmutableVersionAndHashAreCreated() {
        requireNotEqual(original.version(), created.version(), "explicit immutable version");
        requireNotEqual(original.semanticHash(), created.semanticHash(), "semantic hash");
        PublishedProfileVersion resolved = store.resolve(family, created.version()).block();
        requireEqual(created, resolved, "new persisted profile");
        expectFailure(() -> publication.publish(changedCommand).block(), "profile overwrite");
        requireEqual(3, store.commitCount().block(), "preserved governance history depth");
    }

    @Then("version {string} still resolves to semantic hash {string}")
    public void existingVersionStillResolves(String version, String expectedHash) {
        PublishedProfileVersion resolved = store.resolve(family, version).block();
        requireEqual(illustrativeHashes.getOrDefault(expectedHash, expectedHash),
                resolved.semanticHash(), "original semantic hash");
        requireEqual(original.sourceYaml(), resolved.sourceYaml(), "original profile source");
    }

    @Then("repositories bound to version {string} remain bound to the same semantics")
    public void boundRepositoriesRemainUnchanged(String version) {
        RepositoryProfileBinding resolved = store.resolve(REPOSITORY).block();
        requireEqual(originalBinding, resolved, "existing binding revision");
        requireEqual(version, resolved.version(), "existing binding version");
        requireEqual(original.semanticHash(), resolved.semanticHash(), "existing binding semantics");
        expectFailure(() -> store.create(new RepositoryProfileBinding(
                REPOSITORY, 1, family, created.version(), created.semanticHash())).block(),
                "repository rebinding");
        requireEqual(originalBinding, store.resolve(REPOSITORY).block(),
                "binding after rejected rebinding");
    }

    private static String yaml(
            String family,
            String version,
            String effect,
            String branch) {
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: protected-main
                  family: %s
                  version: %s
                policy:
                  rules:
                    - effect: %s
                      matcher:
                        branch: %s
                        path: refs/heads
                """.formatted(family, version, effect, branch);
    }

    private static void expectFailure(Runnable operation, String description) {
        try {
            operation.run();
        } catch (RuntimeException expected) {
            return;
        }
        throw new AssertionError("Expected rejection of " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void requireNotEqual(Object first, Object second, String description) {
        if (first.equals(second)) {
            throw new AssertionError(description + " unexpectedly remained <" + first + ">");
        }
    }
}
