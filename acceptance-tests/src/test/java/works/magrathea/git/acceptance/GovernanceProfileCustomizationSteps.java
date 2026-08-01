package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import works.magrathea.git.governance.application.ProfileCustomizationPublicationReceipt;
import works.magrathea.git.governance.application.PublishProfileCustomizationCommand;
import works.magrathea.git.governance.application.PublishProfileCustomizationUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.StartProfileCustomizationCommand;
import works.magrathea.git.governance.application.StartProfileCustomizationUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.SqliteProfileCustomizationStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ProfileCustomizationDraft;
import works.magrathea.git.governance.repository.application.ProfileCustomizationSource;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

public final class GovernanceProfileCustomizationSteps {

    private static final String START_KEY = "start-road-runner-customization";
    private static final String PUBLISH_KEY = "publish-road-runner-customization-1.0.1";

    private LocalBareGovernanceGitStore governanceGit;
    private SqliteProfileCustomizationStore drafts;
    private PublishProfileVersionUseCase immutablePublication;
    private StartProfileCustomizationUseCase startCustomization;
    private PublishProfileCustomizationUseCase publishCustomization;
    private String jdbcUrl;
    private String repositoryId;
    private String authorId;
    private String family;
    private String version;
    private PublishedProfileVersion originalProfile;
    private RepositoryProfileBinding originalBinding;
    private ProfileCustomizationSource originalSource;
    private StartProfileCustomizationCommand startCommand;
    private ProfileCustomizationDraft draft;
    private PublishProfileCustomizationCommand publishCommand;
    private ProfileCustomizationPublicationReceipt publicationReceipt;

    @Before("@REQ-GOV-005")
    public void prepareRealAuthoringStores() throws IOException {
        String testId = UUID.randomUUID().toString();
        Path root = Path.of("target", "req-gov-005", testId);
        Files.createDirectories(root);
        governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
        jdbcUrl = "jdbc:sqlite:" + root.resolve("authoring.sqlite");
        drafts = new SqliteProfileCustomizationStore(jdbcUrl, 2, 64);
        drafts.initialize().block();
        immutablePublication = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        wireUseCases();
    }

    @After("@REQ-GOV-005")
    public void closeRealAuthoringStores() {
        if (drafts != null) {
            drafts.close();
        }
        if (governanceGit != null) {
            governanceGit.close();
        }
    }

    @Given("repository {string} is bound to {string} version {string}")
    public void repositoryIsBoundToVersion(
            String repository,
            String profileFamily,
            String profileVersion) {
        repositoryId = repository;
        family = profileFamily;
        version = profileVersion;
        SharedScenarioContext.canonicalPath = repository;
        SharedScenarioContext.boundFamily = profileFamily;
        SharedScenarioContext.boundVersion = profileVersion;
        if (immutablePublication != null) {
            originalProfile = immutablePublication.publish(new PublishProfileVersionCommand(
                    "governance-publisher",
                    family,
                    version,
                    yaml(family, version, "deny", "main"))).block();
            originalSource = governanceGit.resolveCustomizationSource(family, version).block();
            originalBinding = governanceGit.create(new RepositoryProfileBinding(
                    repositoryId,
                    1,
                    family,
                    version,
                    originalProfile.semanticHash())).block();
        }
    }

    @When("authorized profile author {string} starts a customization from that version")
    public void authorizedAuthorStartsCustomization(String author) {
        authorId = author;
        drafts.grantAuthor(authorId, repositoryId, family, version).block();
        startCommand = new StartProfileCustomizationCommand(
                authorId, repositoryId, family, version, START_KEY);
        draft = startCustomization.start(startCommand).block();
        ProfileCustomizationDraft replay = startCustomization.start(startCommand).block();
        requireEqual(draft, replay, "same-key customization start replay");
        requireEqual(draft.draftId(), replay.draftId(), "stable draft identifier");
    }

    @Then("a draft records its lineage from {string} version {string}")
    public void draftRecordsLineage(String expectedFamily, String expectedVersion) {
        requireEqual(expectedFamily, draft.lineageFamily(), "lineage family");
        requireEqual(expectedVersion, draft.lineageVersion(), "lineage version");
        requireEqual(originalProfile.semanticHash(), draft.lineageSemanticHash(), "lineage hash");
        requireEqual(originalSource.sourceRevision(), draft.lineageSourceRevision(),
                "lineage source revision");
        requireEqual(originalProfile.sourceYaml(), draft.sourceYaml(), "immutable lineage source");
        requireEqual(ProfileCustomizationDraft.Status.DRAFT, draft.status(), "draft status");
        requireFalse(draft.enforcing(), "draft enforcement");
        requireTrue(draft.publication().isEmpty(), "unpublished draft state");

        restartDraftStore();
        ProfileCustomizationDraft durable = drafts.resolveDraft(draft.draftId()).block();
        requireEqual(draft, durable, "durable SQLite draft lineage");
        requireEqual(draft, startCustomization.start(startCommand).block(),
                "same-key replay after SQLite restart");
    }

    @Then("the published profile and active repository binding remain unchanged")
    public void publishedProfileAndBindingRemainUnchanged() {
        requireEqual(originalProfile, governanceGit.resolve(family, version).block(),
                "published source/version/hash");
        requireEqual(originalBinding, governanceGit.resolve(repositoryId).block(),
                "active repository binding");
        requireEqual(2, governanceGit.commitCount().block(),
                "publication and binding history before customization publication");
        requireFalse(drafts.resolveDraft(draft.draftId()).block().enforcing(),
                "durable draft enforcement");
    }

    @Then("publishing the customization creates a new profile identity or new immutable version rather than mutating its source")
    public void publishingCreatesNewImmutableVersion() {
        String editedYaml = yaml(family, "1.0.1", "allow", "release");
        expectFailure(() -> publishCustomization.publish(new PublishProfileCustomizationCommand(
                authorId,
                draft.draftId(),
                family,
                version,
                originalProfile.sourceYaml(),
                "attempt-source-overwrite")).block(), "lineage source replacement");

        publishCommand = new PublishProfileCustomizationCommand(
                authorId,
                draft.draftId(),
                family,
                "1.0.1",
                editedYaml,
                PUBLISH_KEY);
        publicationReceipt = publishCustomization.publish(publishCommand).block();
        ProfileCustomizationPublicationReceipt replay = publishCustomization.publish(publishCommand).block();

        requireFalse(publicationReceipt.replay(), "first publication replay marker");
        requireTrue(replay.replay(), "same-key publication replay marker");
        requireEqual(publicationReceipt.publishedProfile(), replay.publishedProfile(),
                "same-key immutable publication replay");
        requireEqual("1.0.1", publicationReceipt.publishedProfile().version(),
                "explicit new immutable version");
        requireNotEqual(originalProfile.semanticHash(),
                publicationReceipt.publishedProfile().semanticHash(), "new semantic hash");
        requireEqual(publicationReceipt.publishedProfile(),
                governanceGit.resolve(family, "1.0.1").block(), "new Governance Git publication");
        requireEqual(originalProfile, governanceGit.resolve(family, version).block(),
                "unchanged lineage publication");
        requireEqual(originalSource,
                governanceGit.resolveCustomizationSource(family, version).block(),
                "unchanged lineage source revision");
        requireEqual(originalBinding, governanceGit.resolve(repositoryId).block(),
                "binding remains on 1.0.0");
        requireEqual(3, governanceGit.commitCount().block(),
                "one additional immutable publication without rebinding");

        ProfileCustomizationDraft completed = drafts.resolveDraft(draft.draftId()).block();
        requireEqual(ProfileCustomizationDraft.Status.PUBLISHED, completed.status(),
                "published draft status");
        requireFalse(completed.enforcing(), "published draft enforcement");
        requireEqual(originalProfile.sourceYaml(), completed.sourceYaml(),
                "preserved lineage source YAML");
        requireEqual(originalSource.sourceRevision(), completed.lineageSourceRevision(),
                "preserved lineage source revision");
        requireEqual(editedYaml, completed.editedYaml(), "durable edited YAML");
        requireEqual(publicationReceipt.publishedProfile().semanticHash(),
                completed.publication().orElseThrow().semanticHash().orElseThrow(),
                "durable publication hash");

        restartDraftStore();
        requireEqual(completed, drafts.resolveDraft(draft.draftId()).block(),
                "published lineage after SQLite restart");
        expectFailure(() -> publishCustomization.publish(new PublishProfileCustomizationCommand(
                authorId,
                draft.draftId(),
                family,
                "1.0.1",
                editedYaml.replace("release", "other"),
                PUBLISH_KEY)).block(), "same-key publication with different edited YAML");
    }

    private void restartDraftStore() {
        drafts.close();
        drafts = new SqliteProfileCustomizationStore(jdbcUrl, 2, 64);
        drafts.initialize().block();
        wireUseCases();
    }

    private void wireUseCases() {
        startCustomization = new StartProfileCustomizationUseCase(
                drafts, governanceGit, governanceGit, drafts);
        publishCustomization = new PublishProfileCustomizationUseCase(
                drafts, drafts, drafts, governanceGit, immutablePublication);
    }

    private static String yaml(
            String profileFamily,
            String profileVersion,
            String effect,
            String branch) {
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: git-flow
                  family: %s
                  version: %s
                policy:
                  bootstrap:
                    operation: INITIALIZE
                    refs:
                      - refs/heads/main
                      - refs/heads/develop
                    atomicity: REQUIRED
                  rules:
                    - effect: %s
                      matcher:
                        branch: %s
                        path: refs/heads
                """.formatted(profileFamily, profileVersion, effect, branch);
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

    private static void requireTrue(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description + " was false");
        }
    }

    private static void requireFalse(boolean condition, String description) {
        if (condition) {
            throw new AssertionError(description + " was true");
        }
    }
}
