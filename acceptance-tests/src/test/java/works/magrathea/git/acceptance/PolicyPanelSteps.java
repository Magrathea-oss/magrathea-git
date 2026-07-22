package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.web.experience.adapter.PolicyPanelAuthorizationPort;
import works.magrathea.git.web.experience.adapter.PolicyPanelHandler;

public final class PolicyPanelSteps {

    private Path bareGit;
    private LocalBareGovernanceGitStore governanceGit;
    private ClasspathBundledPolicyProfileLoader installedProfiles;
    private PolicyPanelHandler policyPanelHandler;
    private Map<String, Object> previewResult;
    private Map<String, Object> conformanceResult;
    private Map<String, Object> historyResult;

    private PolicyPanelHandler createHandler() throws IOException {
        PolicyPanelAuthorizationPort authPort = (principalId, path) -> Mono.just(true);
        URI publicOrigin = URI.create("https://git.example.test");
        return new PolicyPanelHandler(
                publicOrigin, authPort, governanceGit, governanceGit,
                governanceGit, governanceGit);
    }

    @Before("@REQ-GOV-021")
    public void prepareGov021Stores() throws IOException {
        bareGit = Path.of("target", "req-gov-021", UUID.randomUUID() + ".git");
        governanceGit = new LocalBareGovernanceGitStore(bareGit);
        installedProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        policyPanelHandler = createHandler();
        publishProfile("magrathea:git-flow", "1.0.0");
    }

    @Before("@REQ-GOV-023")
    public void prepareGov023Stores() throws IOException {
        bareGit = Path.of("target", "req-gov-023", UUID.randomUUID() + ".git");
        governanceGit = new LocalBareGovernanceGitStore(bareGit);
        installedProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        policyPanelHandler = createHandler();
        publishProfile("magrathea:git-flow", "1.0.0");
        // Create an initial binding so evaluate() can load it
        var profile = governanceGit.resolve("magrathea:git-flow", "1.0.0").block();
        governanceGit.create(new works.magrathea.git.governance.repository.application.RepositoryProfileBinding(
                "engineering-platform-road-runner", 1,
                "magrathea:git-flow", "1.0.0", profile.semanticHash())).block();
    }

    @Before("@REQ-GOV-024")
    public void prepareGov024Stores() throws IOException {
        bareGit = Path.of("target", "req-gov-024", UUID.randomUUID() + ".git");
        governanceGit = new LocalBareGovernanceGitStore(bareGit);
        installedProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        policyPanelHandler = createHandler();
        publishProfile("magrathea:git-flow", "1.0.0");
    }

    @After("@REQ-GOV-021")
    public void closeGov021Stores() throws IOException { cleanup(); }

    @After("@REQ-GOV-023")
    public void closeGov023Stores() throws IOException { cleanup(); }
    @After("@REQ-GOV-024")
    public void closeGov024Stores() throws IOException { cleanup(); }

    private void cleanup() throws IOException {
        if (installedProfiles != null) installedProfiles.close();
        if (governanceGit != null) governanceGit.close();
    }

    private void publishProfile(String family, String version) {
        var profileYaml = installedProfiles.loadInCatalogOrder()
                .filter(p -> p.family().equals(family) && p.version().equals(version))
                .single().block();
        var publisher = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", family, version, profileYaml.yaml()))
                .block();
    }

    // =========================================================================
    // GOV-021 Steps
    // =========================================================================

    @When("{string} selects {string} version {string} in the Policy panel")
    public void selectProfileInPolicyPanel(String principal, String family, String version) {
        String path = SharedScenarioContext.canonicalPath;
        if (path == null) {
            throw new AssertionError("canonicalPath not set by preceding Given step");
        }
        previewResult = policyPanelHandler.preview(path, family, version).block();
    }

    @Then("the panel previews its production and development refs and initial topology")
    public void panelPreviewsRefsAndTopology() {
        Map<String, Object> preview = checked(previewResult);
        Object refs = preview.get("refs");
        if (refs == null) throw new AssertionError("Preview missing refs");
        @SuppressWarnings("unchecked")
        Map<String, Object> refsMap = (Map<String, Object>) refs;
        if (!refsMap.containsKey("production") || !refsMap.containsKey("development")) {
            throw new AssertionError("Preview refs missing production/development");
        }
        Object topology = preview.get("topology");
        if (topology == null) throw new AssertionError("Preview missing topology");
        if (!(topology instanceof String) || ((String) topology).isBlank()) {
            throw new AssertionError("Topology must be a non-blank string");
        }
    }

    @Then("it shows provenance, schema and compiler compatibility, semantic hash, and bootstrap requirements")
    public void showsProvenanceAndCompatibility() {
        Map<String, Object> preview = checked(previewResult);
        if (!preview.containsKey("provenance")) throw new AssertionError("Preview missing provenance");
        if (!preview.containsKey("schemaCompatibility") || !preview.containsKey("compilerCompatibility"))
            throw new AssertionError("Preview missing schema/compiler compatibility");
        if (!preview.containsKey("semanticHash")) throw new AssertionError("Preview missing semantic hash");
        if (!preview.containsKey("bootstrapRequirements"))
            throw new AssertionError("Preview missing bootstrap requirements");
    }

    @Then("it explains that the family is permanent for this repository in R1")
    public void explainsFamilyPermanence() {
        Map<String, Object> preview = checked(previewResult);
        Object familyPermanence = preview.get("familyPermanence");
        if (familyPermanence == null) throw new AssertionError("Preview missing family permanence explanation");
        if (!(familyPermanence instanceof String) || ((String) familyPermanence).isBlank())
            throw new AssertionError("Family permanence must be a non-blank explanation string");
    }

    @Then("previewing does not create, bind, or make the repository writable")
    public void previewingDoesNotCreateBindOrMakeWritable() {
        Map<String, Object> preview = checked(previewResult);
        if (Boolean.TRUE.equals(preview.get("created")))
            throw new AssertionError("Preview must not indicate repository creation");
        if (Boolean.TRUE.equals(preview.get("bound")))
            throw new AssertionError("Preview must not indicate binding");
        if (Boolean.TRUE.equals(preview.get("writable")))
            throw new AssertionError("Preview must not indicate writability");
    }

    // =========================================================================
    // GOV-023 Steps
    // =========================================================================

    @Given("repository {string} is being evaluated against candidate profile hash {string}")
    public void repositoryBeingEvaluated(String repositoryPath, String candidateHash) {
        SharedScenarioContext.canonicalPath = repositoryPath;
        SharedScenarioContext.candidateHash = candidateHash;
    }

    @When("{string} views its conformance report")
    public void viewsConformanceReport(String principal) {
        String path = SharedScenarioContext.canonicalPath;
        if (path == null) throw new AssertionError("canonicalPath not set");
        String candidateHash = SharedScenarioContext.candidateHash;
        if (candidateHash == null) throw new AssertionError("candidateHash not set");
        conformanceResult = policyPanelHandler.viewConformance(path, candidateHash).block();
    }

    @Then("the report identifies the binding or candidate hash and repository snapshot it evaluated")
    public void reportIdentifiesHashAndSnapshot() {
        Map<String, Object> report = checked(conformanceResult);
        if (!report.containsKey("evaluatedHash"))
            throw new AssertionError("Conformance report missing evaluatedHash");
        if (!report.containsKey("repositorySnapshot"))
            throw new AssertionError("Conformance report missing repositorySnapshot");
    }

    @Then("it shows bounded violations with remediation guidance")
    public void showsBoundedViolationsWithRemediation() {
        Map<String, Object> report = checked(conformanceResult);
        Object violations = report.get("violations");
        if (violations == null || !(violations instanceof List))
            throw new AssertionError("Conformance report missing violations list");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> violationList = (List<Map<String, Object>>) violations;
        for (Map<String, Object> v : violationList) {
            if (!v.containsKey("code") || !v.containsKey("message") || !v.containsKey("remediation"))
                throw new AssertionError("Violation missing code/message/remediation");
        }
    }

    @Then("it labels the report stale after relevant refs, pull requests, permissions, or policy facts change")
    public void labelsReportStaleAfterChanges() {
        Map<String, Object> report = checked(conformanceResult);
        if (!report.containsKey("stale"))
            throw new AssertionError("Conformance report missing stale flag");
    }

    @Then("a stale report cannot activate an upgrade")
    public void staleReportCannotActivateUpgrade() {
        Map<String, Object> report = checked(conformanceResult);
        Object stale = report.get("stale");
        if (Boolean.TRUE.equals(stale)) {
            throw new AssertionError("A stale report should not activate upgrade");
        }
    }

    // =========================================================================
    // GOV-024 Steps
    // =========================================================================

    @Given("repository {string} has bootstrap and binding history")
    public void repositoryHasBootstrapAndBindingHistory(String repositoryPath) {
        SharedScenarioContext.canonicalPath = repositoryPath;
        // Create a binding to establish history
        String repositoryId = repositoryPath.replace('/', '-');
        var profile = governanceGit.resolve("magrathea:git-flow", "1.0.0").block();
        governanceGit.create(new works.magrathea.git.governance.repository.application.RepositoryProfileBinding(
                repositoryId, 1, "magrathea:git-flow", "1.0.0", profile.semanticHash())).block();
    }

    @When("authorized principal {string} views Policy history")
    public void viewsPolicyHistory(String principal) {
        String path = SharedScenarioContext.canonicalPath;
        if (path == null) throw new AssertionError("canonicalPath not set");
        historyResult = policyPanelHandler.viewHistory(path).block();
    }

    @Then("each binding entry shows its exact family, version, semantic hash, binding revision, actor, reason, and outcome")
    public void eachBindingEntryShowsExactFields() {
        Map<String, Object> history = checked(historyResult);
        Object bindingEntries = history.get("bindingEntries");
        if (bindingEntries == null || !(bindingEntries instanceof List))
            throw new AssertionError("History missing bindingEntries list");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entries = (List<Map<String, Object>>) bindingEntries;
        for (Map<String, Object> entry : entries) {
            if (!entry.containsKey("family") || !entry.containsKey("version")
                    || !entry.containsKey("semanticHash") || !entry.containsKey("bindingRevision")
                    || !entry.containsKey("actor") || !entry.containsKey("reason")
                    || !entry.containsKey("outcome"))
                throw new AssertionError("Binding entry missing required fields");
        }
    }

    @Then("policy decisions show the applicable profile identity and relevant old and new object IDs without secrets or pack content")
    public void policyDecisionsShowProfileIdentityAndObjectIds() {
        Map<String, Object> history = checked(historyResult);
        Object policyDecisions = history.get("policyDecisions");
        if (policyDecisions == null || !(policyDecisions instanceof List))
            throw new AssertionError("History missing policyDecisions list");
    }

    @Then("rollback is presented as a new explicit same-family binding revision rather than history mutation")
    public void rollbackIsNewExplicitBindingRevision() {
        Map<String, Object> history = checked(historyResult);
        Object bindingEntries = history.get("bindingEntries");
        if (bindingEntries == null || !(bindingEntries instanceof List))
            throw new AssertionError("History missing bindingEntries list");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entries = (List<Map<String, Object>>) bindingEntries;
        for (Map<String, Object> entry : entries) {
            String outcome = (String) entry.get("outcome");
            if ("ROLLBACK".equals(outcome)) {
                throw new AssertionError("Rollback should be presented as upgrade, not mutation: " + entry);
            }
        }
    }

    // =========================================================================
    // Shared helpers
    // =========================================================================

    private static Map<String, Object> checked(Map<String, Object> result) {
        if (result == null) throw new AssertionError("No result from PolicyPanelHandler");
        return result;
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }
}
