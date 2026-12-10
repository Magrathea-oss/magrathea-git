package works.magrathea.git.reqsshsvc008.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused glue for fail-closed hosted-storage root collision behavior. */
public final class ConflictingHostedRepositoryRootsSteps {

    private ConflictingHostedRepositoryRootsAcceptanceHarness harness;

    @Before("@REQ-SSH-SVC-010")
    public void createConflictFixture() {
        harness = new ConflictingHostedRepositoryRootsAcceptanceHarness();
    }

    @After("@REQ-SSH-SVC-010")
    public void closeConflictFixture() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("the isolated production SSH runtime has different owner-only bare trees with the same RepositoryId in both storage roots and one unrelated later-sorted legacy repository")
    public void prepareConflictingRepositoryTrees() throws Exception {
        harness.prepareConflictingRepositoryTrees();
    }

    @When("the production SSH runtime starts against those conflicting storage roots")
    public void refuseConflictingStorageAtStartup() {
        harness.startAgainstConflictingRoots();
    }

    @Then("startup refuses the exact storage conflict before binding and preserves both roots and both conflicting trees for a safe retry")
    public void requireConflictRefusalAndPreservedTrees() throws Exception {
        harness.requireConflictRejectedAndTreesPreserved();
    }
}
