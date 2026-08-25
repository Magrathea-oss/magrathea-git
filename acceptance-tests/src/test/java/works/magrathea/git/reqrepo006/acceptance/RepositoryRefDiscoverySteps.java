package works.magrathea.git.reqrepo006.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-006 bounded Git-authoritative ref discovery. */
public final class RepositoryRefDiscoverySteps {

    private final RepositoryRefDiscoveryAcceptanceHarness harness =
            new RepositoryRefDiscoveryAcceptanceHarness();

    @After("@REQ-REPO-006")
    public void closeResources() {
        harness.close();
    }

    @Given("the catalogue currently resolves route {string} to stable RepositoryId {string}")
    public void catalogueCurrentlyResolvesRoute(String canonicalRoute, String repositoryId) {
        harness.resolveCanonicalRoute(canonicalRoute, repositoryId);
    }

    @Given("current {string} permission allows principal {string} for that RepositoryId")
    public void currentPermissionAllowsPrincipal(
            String permission,
            String principalId) {
        harness.allowCurrentRead(permission, principalId);
    }

    @Given("that RepositoryId addresses one real server-managed reftable repository admitted under configured profile {string}")
    public void repositoryUsesConfiguredProfile(String profile) {
        harness.addressManagedReftableRepository(profile);
    }

    @Given("that profile has these exact inclusive ceilings")
    public void profileHasExactCeilings(DataTable ceilings) {
        harness.configureProfileCeilings(ceilings);
    }

    @Given("distinct labels {string}, {string}, {string}, {string}, {string}, and {string} identify the fixtures' full exact Git object IDs")
    public void labelsIdentifyFullObjectIds(
            String first,
            String second,
            String third,
            String fourth,
            String fifth,
            String sixth) {
        harness.recordObjectLabels(String.join(",", first, second, third, fourth, fifth, sixth));
    }

    @Given("the Git-authoritative reference state is exactly")
    public void gitAuthoritativeReferenceState(DataTable referenceState) {
        harness.establishAuthoritativeRefState(referenceState);
    }

    @When("{string} requests one repository-reference snapshot for route {string} with these windows")
    public void principalRequestsSnapshot(
            String principalId,
            String canonicalRoute,
            DataTable windows) {
        harness.requestSnapshot(principalId, canonicalRoute, windows);
    }

    @Then("current {string} authorization resolves that route to RepositoryId {string} before Git is accessed")
    public void currentAuthorizationPrecedesGit(
            String permission,
            String repositoryId) {
        harness.requireAuthorizationBeforeGit(permission, repositoryId);
    }

    @Then("only that RepositoryId crosses the UUID-only Git port")
    public void onlyRepositoryIdCrossesGitPort() {
        harness.requireUuidOnlyPort();
    }

    @Then("no route, principal, permission, or catalogue fact enters hosted storage")
    public void noNamespaceFactEntersHostedStorage() {
        harness.requireNoNamespaceFactsInHostedStorage();
    }

    @Then("exactly one Mono emits one combined immutable snapshot whose nested default-branch, branch, and tag values are also immutable")
    public void oneMonoEmitsImmutableSnapshot() {
        harness.requireOneImmutableMonoSnapshot();
    }

    @Then("the default branch is {string}, discovered from symbolic {string} rather than hardcoded {string}")
    public void defaultBranchComesFromSymbolicHead(
            String exactRef,
            String head,
            String rejectedHardcode) {
        harness.requireDefaultBranch(exactRef, head, rejectedHardcode);
    }

    @Then("the branch window is exactly this full-ref-ascending sequence")
    public void branchWindowIsExact(DataTable expected) {
        harness.requireBranchWindow(expected);
    }

    @Then("the branch window hasMore value is true even though the default branch is marked within that bounded window")
    public void branchWindowHasMore() {
        harness.requireBranchHasMore();
    }

    @Then("the tag window is exactly this ascending sequence")
    public void tagWindowIsExact(DataTable expected) {
        harness.requireTagWindow(expected);
    }

    @Then("the tag window hasMore value is false")
    public void tagWindowIsComplete() {
        harness.requireTagComplete();
    }

    @Then("every returned object ID is its fixture label's full exact OID without abbreviation")
    public void objectIdsAreFull() {
        harness.requireFullObjectIds();
    }

    @Then("the snapshot exposes no total branch, tag, or ref counts")
    public void snapshotExposesNoTotals() {
        harness.requireNoTotals();
    }

    @Then("before materialization and immediately before emission the Git adapter captures and recaptures every response-determining HEAD and ref name, symbolic target, full direct and peeled OID, and reftable update index")
    public void adapterCapturesAndRecaptures() {
        harness.requireCaptureAndRecapture();
    }

    @Then("those captures match exactly")
    public void capturesMatch() {
        harness.requireMatchingCaptures();
    }

    @Then("only after all Git resources close does the unchanged capture permit exactly one snapshot emission")
    public void resourcesCloseBeforeEmission() {
        harness.requireResourcesClosedBeforeEmission();
    }

    @Then("every repository ref, ref target, update index, and Git object remains unchanged by discovery")
    public void discoveryDoesNotMutateGit() {
        harness.requireDiscoveryDoesNotMutateGit();
    }

    @Then("configured limits reject each condition below without emitting a snapshot or either partial window")
    public void configuredLimitsRejectIndependently(DataTable rejectedConditions) {
        harness.requireIndependentRejectMatrix(rejectedConditions);
    }

    @Then("exhaustive boundary and competing-mutation matrices and the owner-level tamper hard-allocation guarantee remain later requirements")
    public void ownerTamperHardAllocationRemainsExcluded() {
        harness.requireOwnerTamperCaveat();
    }

    @Then("REST, HAL, UI, ref mutation, ahead-behind calculation, branch protection, releases, and signature verification are outside this requirement")
    public void unrelatedCapabilitiesRemainExcluded() {
        harness.requireExcludedCapabilities();
    }
}
