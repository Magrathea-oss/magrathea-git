package works.magrathea.git.acceptance.sshsvc007;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused glue for the runner-neutral REQ-SSH-SVC-007 authoritative-route scenario. */
public final class ReqSshSvc007Steps {

    private AuthoritativeSshRouteResolutionAcceptanceHarness harness;

    @Before("@REQ-SSH-SVC-007")
    public void createAuthoritativeResolutionEnvironment() {
        harness = new AuthoritativeSshRouteResolutionAcceptanceHarness();
    }

    @After("@REQ-SSH-SVC-007")
    public void closeAuthoritativeResolutionEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("REQ-REPO-005 has committed its exact READY result to a real migrated file-backed SQLite catalog")
    public void commitReadyResult() throws Exception {
        harness.commitReadyResult();
    }

    @Given("that catalog contains exactly one complete authoritative Repository row")
    public void requireAuthoritativeRepository(DataTable table) throws Exception {
        harness.requireAuthoritativeRepository(table);
    }

    @Given("current parent GroupId {string} has exact canonical route {string}")
    public void requireCurrentParentRoute(String parentGroupId, String canonicalRoute)
            throws Exception {
        harness.requireCurrentParentRoute(parentGroupId, canonicalRoute);
    }

    @Given("canonical Repository route {string} is derived only from that exact parent route and exact RepositoryName {string}")
    public void requireDerivedCanonicalRoute(String canonicalRoute, String repositoryName) {
        harness.requireDerivedCanonicalRoute(canonicalRoute, repositoryName);
    }

    @Given("vanilla_repository_creation_wal contains exactly this corroborating completion record")
    public void requireCompletionWal(DataTable table) throws Exception {
        harness.requireCompletionWal(table);
    }

    @Given("accepted-key identity has identified principal ID {string} for restricted SSH request admission")
    public void identifyPrincipal(String principalId) {
        harness.identifyPrincipal(principalId);
    }

    @Given("current_repository_permission_grant contains exactly one row matching these direct READ facts")
    public void requireDirectReadGrant(DataTable table) throws Exception {
        harness.requireDirectReadGrant(table);
    }

    @Given("catalog_repository contains neither a row for RepositoryId {string} nor a row for canonical route {string}")
    public void requireNoLegacyCatalogRow(String repositoryId, String canonicalRoute)
            throws Exception {
        harness.requireNoLegacyCatalogRow(repositoryId, canonicalRoute);
    }

    @When("restricted SSH command validation accepts {string} for that principal")
    public void authorizeRestrictedCommand(String command) {
        harness.authorizeRestrictedCommand(command);
    }

    @Then("one short query-only SQLite route snapshot resolves the validated canonical route from the current parent route and exact RepositoryName")
    public void requireOneQueryOnlyResolutionSnapshot() {
        harness.requireOneQueryOnlyResolutionSnapshot();
    }

    @Then("that route snapshot uses the complete authoritative Repository row as current-state evidence and the exact WAL row only as corroboration of completed readiness")
    public void requireAuthoritativeCurrentStateAndCorroboratingWal() throws Exception {
        harness.requireAuthoritativeCurrentStateAndCorroboratingWal();
    }

    @Then("the same route snapshot discovers and reads the retained catalog_repository and vanilla_repository_provisioning only as bounded overlap evidence for the requested RepositoryId and canonical route")
    public void requireRetainedOverlapSourcesObserved() {
        harness.requireRetainedOverlapSourcesObserved();
    }

    @Then("it finds zero route or identity claims in those retained tables for this authoritative no-legacy case")
    public void requireNoLegacyOverlapClaims() {
        harness.requireNoLegacyOverlapClaims();
    }

    @Then("it selects source {string} and never selects or falls back to source {string}")
    public void requireSelectedSourceWithoutLegacyFallback(
            String selectedSource, String forbiddenSource) {
        harness.requireSelectedSourceWithoutLegacyFallback(selectedSource, forbiddenSource);
    }

    @Then("it returns exactly one canonical RepositoryId {string}")
    public void requireCanonicalRepositoryId(String repositoryId) {
        harness.requireCanonicalRepositoryId(repositoryId);
    }

    @Then("only after that unique resolution a fresh query-only current-permission lookup authorizes principal ID {string} for direct {string} by that exact RepositoryId")
    public void requireFreshDirectReadAuthorization(String principalId, String permission) {
        harness.requireFreshDirectReadAuthorization(principalId, permission);
    }

    @Then("that separate permission query reads only current_repository_permission_grant")
    public void requirePermissionQueryReadsOnlyCurrentGrant() {
        harness.requirePermissionQueryReadsOnlyCurrentGrant();
    }

    @Then("the restricted SSH admission result carries that canonical RepositoryId for upload-pack")
    public void requireUploadPackAdmissionRepositoryId() {
        harness.requireUploadPackAdmissionRepositoryId();
    }

    @Then("neither query reads any governance profile, binding, metadata, or state or performs any SQLite write")
    public void requireQueryOnlyNoGovernanceOrWrite() throws Exception {
        harness.requireQueryOnlyNoGovernanceOrWrite();
    }

    @Then("neither authorization nor hosted-storage access uses the route or any filesystem path")
    public void requireStableIdentityOnlyAuthorizationAndStorage() {
        harness.requireStableIdentityOnlyAuthorizationAndStorage();
    }

    @Then("no hosted-Git storage adapter or real SSH listener is invoked, and the complete durable SQLite state remains unchanged")
    public void requireNoStorageOrListenerAndUnchangedState() throws Exception {
        harness.requireNoStorageOrListenerAndUnchangedState();
    }

    @Then("the legacy catalog_repository-backed data provisioned while the service is stopped remains regression-covered by existing REQ-SSH-SVC-005 and REQ-SSH-SVC-006")
    public void requireLegacyRegressionBoundaryPreserved() throws Exception {
        harness.requireLegacyRegressionBoundaryPreserved();
    }

    @Then("RECOVERY_REQUIRED repositories, creation-WAL mismatch, authoritative-and-legacy overlap, GOVERNED repositories, direct-grant revocation, and full SSH-listener end-to-end behavior remain separate requirement scenarios")
    public void requireSeparateNegativeAndEndToEndBoundaries() throws Exception {
        harness.requireSeparateNegativeAndEndToEndBoundaries();
    }
}
