package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RequestProfileBindingCommand;
import works.magrathea.git.governance.application.RequestProfileBindingResult;
import works.magrathea.git.governance.application.RequestProfileBindingUseCase;
import works.magrathea.git.governance.infrastructure.GovernanceGitRequestProfileBindingAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.SqliteRequestProfileBindingStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.RequestProfileBindingDenialAudit;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

public final class ProfileFamilyContinuitySteps {

    private static final String SAME_FAMILY_UPGRADE_VERSION = "1.0.1";

    private SqliteNamespaceCatalogAdapter catalog;
    private SqliteRequestProfileBindingStore requestStore;
    private LocalBareGovernanceGitStore governanceGit;
    private PublishProfileVersionUseCase publication;
    private RequestProfileBindingUseCase requestBinding;
    private String jdbcUrl;
    private String repositoryId;
    private String canonicalPath;
    private String lifetimeFamily;
    private String actorId;
    private RepositoryProfileBinding originalBinding;
    private PublishedProfileVersion requestedCandidate;
    private RequestProfileBindingResult response;
    private int governanceCommitCount;

    @Before("@REQ-GOV-006")
    public void prepareRealAuthorityStores() throws IOException {
        Path root = Path.of("target", "req-gov-006", UUID.randomUUID().toString());
        Files.createDirectories(root);
        jdbcUrl = "jdbc:sqlite:" + root.resolve("application.sqlite");
        catalog = new SqliteNamespaceCatalogAdapter(jdbcUrl, 2, 64);
        catalog.initialize().block();
        requestStore = new SqliteRequestProfileBindingStore(jdbcUrl, 2, 64);
        requestStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
        publication = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        wireRequestUseCase();
    }

    @After("@REQ-GOV-006")
    public void closeRealAuthorityStores() {
        if (requestStore != null) {
            requestStore.close();
        }
        if (catalog != null) {
            catalog.close();
        }
        if (governanceGit != null) {
            governanceGit.close();
        }
    }

    @Given("repository {string} has lifetime family {string}")
    public void repositoryHasLifetimeFamily(String repository, String family) {
        canonicalPath = repository;
        lifetimeFamily = family;
        UUID id = UUID.randomUUID();
        repositoryId = id.toString();
        List<String> segments = List.of(repository.split("/"));
        if (segments.size() < 2) {
            throw new IllegalArgumentException("Repository path must include a group");
        }
        List<String> groupSegments = segments.subList(0, segments.size() - 1);
        createGroupHierarchy(groupSegments);
        NamespacePath groupPath = new NamespacePath(List.copyOf(groupSegments));
        NamespacePath repositoryPath = new NamespacePath(segments);
        catalog.createGovernedRepositoryPending(
                new RepositoryRow(
                        id,
                        groupPath,
                        segments.getLast(),
                        repositoryPath),
                new GovernedRepositoryMetadataRow(
                        id,
                        canonicalPath,
                        lifetimeFamily,
                        "GOVERNANCE_BOOTSTRAP_PENDING"))
                .block();

        PublishedProfileVersion activeProfile = publish(
                lifetimeFamily, "1.0.0", "deny", "main");
        publish(lifetimeFamily, SAME_FAMILY_UPGRADE_VERSION, "allow", "release");
        originalBinding = governanceGit.create(new RepositoryProfileBinding(
                repositoryId,
                1,
                lifetimeFamily,
                activeProfile.version(),
                activeProfile.semanticHash())).block();
    }

    @When("{string} requests binding to {string} version {string}")
    public void actorRequestsBindingToVersion(
            String actor,
            String candidateFamily,
            String candidateVersion) {
        actorId = actor;
        requestedCandidate = publish(
                candidateFamily, candidateVersion, "deny", "legacy");
        requestStore.grantRequester(actorId, repositoryId).block();
        governanceCommitCount = governanceGit.commitCount().block();
        response = requestBinding.request(new RequestProfileBindingCommand(
                actorId,
                canonicalPath,
                candidateFamily,
                candidateVersion)).block();
    }

    @Then("the request is rejected because R1 does not support family switching")
    public void requestIsRejectedBecauseR1DoesNotSupportFamilySwitching() {
        requireEqual(RequestProfileBindingResult.Status.REJECTED, response.status(), "response status");
        requireEqual("GOV-FAMILY-SWITCH-UNSUPPORTED", response.decisionCode(), "decision code");
        requireEqual(originalBinding, response.activeBinding(), "response active binding");
        requireEqual(requestedCandidate, response.candidate(), "resolved published candidate");
        requireFalse(response.activationPerformed(), "binding activation");

        List<RequestProfileBindingDenialAudit> denials =
                requestStore.findDenials(repositoryId).block();
        requireEqual(1, denials.size(), "durable denial count");
        RequestProfileBindingDenialAudit denial = denials.getFirst();
        requireEqual(repositoryId, denial.repositoryId(), "audit repository");
        requireEqual(actorId, denial.actorId(), "audit actor");
        requireEqual(lifetimeFamily, denial.lifetimeFamily(), "audit lifetime family");
        requireEqual(originalBinding.revision(), denial.activeBindingRevision(), "audit binding revision");
        requireEqual(originalBinding.semanticHash(), denial.activeSemanticHash(), "audit active hash");
        requireEqual(requestedCandidate.family(), denial.candidateFamily(), "audit candidate family");
        requireEqual(requestedCandidate.version(), denial.candidateVersion(), "audit candidate version");
        requireEqual(requestedCandidate.semanticHash(), denial.candidateSemanticHash(), "audit candidate hash");
        requireEqual(response.decisionCode(), denial.decisionCode(), "audit decision code");
        requireEqual(response.explanation(), denial.explanation(), "audit explanation");
    }

    @Then("the active binding remains unchanged")
    public void activeBindingRemainsUnchanged() {
        restartRequestStore();
        requireEqual(1, requestStore.findDenials(repositoryId).block().size(),
                "denial count after SQLite restart");
        assertNoGovernanceMutation("cross-family rejection");

        requestStore.revokeRequester(actorId, repositoryId).block();
        expectFailure(() -> requestBinding.request(new RequestProfileBindingCommand(
                actorId,
                canonicalPath,
                lifetimeFamily,
                SAME_FAMILY_UPGRADE_VERSION)).block(), "request after durable authorization revocation");
        assertNoGovernanceMutation("execution-time reauthorization rejection");

        requestStore.grantRequester(actorId, repositoryId).block();
        RequestProfileBindingResult sameFamily = requestBinding.request(new RequestProfileBindingCommand(
                actorId,
                canonicalPath,
                lifetimeFamily,
                SAME_FAMILY_UPGRADE_VERSION)).block();
        requireEqual(RequestProfileBindingResult.Status.AUTHORIZED_FOR_REQ007,
                sameFamily.status(), "same-family status");
        requireEqual("GOV-FAMILY-CONTINUITY", sameFamily.decisionCode(), "same-family domain decision");
        requireEqual(SAME_FAMILY_UPGRADE_VERSION,
                sameFamily.candidate().version(), "same-family exact candidate");
        requireFalse(sameFamily.activationPerformed(), "REQ-GOV-007 activation");
        assertNoGovernanceMutation("same-family authorization");
        requireEqual(1, requestStore.findDenials(repositoryId).block().size(),
                "same-family denial count");
    }

    @Then("the response explains that a different family requires a new repository and a separately conformant import")
    public void responseExplainsNewRepositoryAndConformantImport() {
        requireEqual(
                "R1 requires a new repository and a separately conformant import to use a different profile family.",
                response.explanation(),
                "stable family-switch explanation");
    }

    private void createGroupHierarchy(List<String> groupSegments) {
        List<String> current = new ArrayList<>();
        for (String segment : groupSegments) {
            NamespacePath parent = current.isEmpty()
                    ? null
                    : new NamespacePath(List.copyOf(current));
            current.add(segment);
            catalog.createGroup(new GroupRow(
                    new NamespacePath(List.copyOf(current)), parent)).block();
        }
    }

    private PublishedProfileVersion publish(
            String family,
            String version,
            String effect,
            String branch) {
        return publication.publish(new PublishProfileVersionCommand(
                "governance-publisher",
                family,
                version,
                yaml(family, version, effect, branch))).block();
    }

    private void restartRequestStore() {
        requestStore.close();
        requestStore = new SqliteRequestProfileBindingStore(jdbcUrl, 2, 64);
        requestStore.initialize().block();
        wireRequestUseCase();
    }

    private void wireRequestUseCase() {
        var governanceAuthority = new GovernanceGitRequestProfileBindingAdapter(governanceGit);
        requestBinding = new RequestProfileBindingUseCase(
                requestStore,
                governanceAuthority,
                governanceAuthority,
                requestStore,
                requestStore);
    }

    private void assertNoGovernanceMutation(String description) {
        requireEqual(originalBinding, governanceGit.resolve(repositoryId).block(),
                description + " active binding");
        requireEqual(governanceCommitCount, governanceGit.commitCount().block(),
                description + " Governance Git commit count");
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
                  name: family-continuity
                  family: %s
                  version: %s
                policy:
                  bootstrap:
                    operation: INITIALIZE
                    refs:
                      - refs/heads/main
                    atomicity: REQUIRED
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
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void requireFalse(boolean condition, String description) {
        if (condition) {
            throw new AssertionError(description + " was true");
        }
    }
}
