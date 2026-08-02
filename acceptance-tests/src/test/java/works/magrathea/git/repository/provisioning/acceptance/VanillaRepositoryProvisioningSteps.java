package works.magrathea.git.repository.provisioning.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

public final class VanillaRepositoryProvisioningSteps {

    private final VanillaRepositoryProvisioningAcceptanceHarness harness =
            new VanillaRepositoryProvisioningAcceptanceHarness();

    @Before("@REQ-REPO-004")
    public void prepareStoppedServiceProvisioningJourney() throws Exception {
        harness.start();
    }

    @After("@REQ-REPO-004")
    public void closeStoppedServiceProvisioningJourney() throws Exception {
        harness.close();
    }

    @Given("the application service is stopped")
    public void applicationServiceIsStopped() {
        harness.serviceIsStopped();
    }

    @Given("a fresh installation data directory is readable, writable, and searchable only by its operating-system owner")
    public void freshOwnerOnlyInstallationDataDirectoryExists() throws Exception {
        harness.createFreshOwnerOnlyDataDirectory();
    }

    @Given("OpenSSH public-key file {string} contains one valid key for principal {string}")
    public void openSshPublicKeyFileContainsOneKey(String filename, String principal)
            throws Exception {
        harness.writeOpenSshPublicKey(filename, principal);
    }

    @When("the operator runs the OS-local provisioning command with:")
    public void operatorRunsProvisioningCommand(DataTable invocation) {
        harness.runInitialProvisioning(invocation.asMap(String.class, String.class));
    }

    @Then("the command succeeds and reports one stable repository UUID")
    public void commandSucceedsAndReportsStableRepositoryUuid() {
        harness.requireInitialSuccessAndStableUuid();
    }

    @Then("the catalog maps canonical path {string} to that exact repository UUID")
    public void catalogMapsCanonicalPathToRepositoryUuid(String canonicalPath) {
        harness.requireCatalogMapping(canonicalPath);
    }

    @Then("the current direct repository grants contain exactly:")
    public void currentDirectRepositoryGrantsContainExactly(DataTable grants) {
        harness.requireExactDirectGrants(grants.asMaps(String.class, String.class));
    }

    @Then("the exact public key from {string} is active and identifies principal {string}")
    public void exactPublicKeyIsActive(String filename, String principal) {
        harness.requireExactActiveKey(filename, principal);
    }

    @Then("one empty bare repository exists for that repository UUID with symbolic {string} targeting {string}")
    public void emptyBareRepositoryExists(String symbolicName, String symbolicTarget) {
        if (!"HEAD".equals(symbolicName)) {
            throw new AssertionError("Expected the symbolic name HEAD");
        }
        harness.requireEmptyBareRepository(symbolicTarget);
    }

    @Then("the installation data remains accessible only to its operating-system owner")
    public void installationDataRemainsOwnerOnly() throws Exception {
        harness.requireInstallationDataOwnerOnly();
    }

    @Then("no governance profile is selected or bound and no governance metadata exists for that repository UUID")
    public void noGovernanceStateExists() throws Exception {
        harness.requireNoGovernanceState();
    }

    @Given("a different valid OpenSSH public-key file {string} is available only for the conflict check")
    public void differentPublicKeyIsAvailable(String filename) throws Exception {
        harness.writeOpenSshPublicKey(filename, "conflict-only");
    }

    @When("the operator attempts these replays against the provisioned data:")
    public void operatorAttemptsReplayMatrix(DataTable replays) {
        harness.runReplayMatrix(replays.asMaps(String.class, String.class));
    }

    @Then("the exact replay returns the originally reported repository UUID")
    public void exactReplayReturnsOriginalRepositoryUuid() {
        harness.requireExactReplayReturnedOriginalUuid();
    }

    @Then("each conflicting invocation is rejected")
    public void conflictingInvocationsAreRejected() {
        harness.requireConflictingInvocationsRejected();
    }

    @Then("there remains exactly one catalog mapping, one writer principal, one active key, two direct grants, and one bare repository for that repository UUID")
    public void finalProvisioningCardinalitiesRemainExact() {
        harness.requireFinalCardinalities();
    }

    @Then("the complete catalog, principal, key, grant, governance, repository-ref, and repository-object state is unchanged after every replay")
    public void completeStateIsUnchangedAfterEveryReplay() {
        harness.requireCompleteStateUnchangedAfterEveryReplay();
    }
}
