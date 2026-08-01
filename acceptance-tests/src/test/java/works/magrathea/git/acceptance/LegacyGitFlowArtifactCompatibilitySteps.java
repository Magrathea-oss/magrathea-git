package works.magrathea.git.acceptance;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Thin Cucumber delegation for the REQ-GOV-041 raw artifact compatibility check. */
public final class LegacyGitFlowArtifactCompatibilitySteps {

    private LegacyGitFlowArtifactCompatibilityHarness harness;

    @Before("@REQ-GOV-041")
    public void prepareCompatibilityCheck() {
        harness = new LegacyGitFlowArtifactCompatibilityHarness();
    }

    @Given("the packaged legacy artifact has identity {string}")
    public void packagedLegacyArtifactHasIdentity(String identity) {
        harness.selectIdentity(identity);
    }

    @When("its compatibility is checked from its raw source bytes")
    public void compatibilityIsCheckedFromRawSourceBytes() {
        harness.checkRawSourceBytes();
    }

    @Then("its raw SHA-256 is {string}")
    public void rawSha256Is(String expectedDigest) {
        harness.verifyRawDigest(expectedDigest);
    }

    @Then("its size is exactly {int} bytes")
    public void sizeIsExactly(int expectedSize) {
        harness.verifyRawSize(expectedSize);
    }

    @Then("it loads through the frozen v1 schema and compiler path")
    public void loadsThroughFrozenV1SchemaAndCompiler() {
        harness.verifyFrozenV1SchemaAndCompiler();
    }

    @Then("that exact existing identity cannot silently acquire v2, v3, or new primitive fields or different source bytes")
    public void exactIdentityCannotAcquireNewSemanticsOrBytes() {
        harness.verifyFrozenIdentityFirewall();
    }

    @Then("the check requires no binding, publication, or profile-family dispatch")
    public void checkRequiresNoBindingPublicationOrFamilyDispatch() {
        harness.verifyDirectCompatibilityBoundary();
    }
}
