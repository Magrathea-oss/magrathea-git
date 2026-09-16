package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.But;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Thin Cucumber glue for the REQ-GOV-017 public validation and fail-closed boundary. */
public final class NextSchemaCompletenessSteps {

    private NextSchemaCompletenessAcceptanceHarness harness;

    @Before("@REQ-GOV-017")
    public void prepareHarness() {
        harness = new NextSchemaCompletenessAcceptanceHarness();
        harness.prepare();
    }

    @After("@REQ-GOV-017")
    public void closeHarness() {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("accepted schema-v1 profiles remain valid and cannot express the next-version capabilities")
    public void acceptedSchemaV1ProfilesRemainValid() {
        harness.verifySchemaV1Boundary();
    }

    @Given("the next schema and compiler require exact production and development refs and one exact default branch")
    public void nextSchemaRequiresExactRefs() {
        harness.verifyExactRefValidation();
    }

    @Given("the next first-party Git Flow version declares {string} as that default branch")
    public void firstPartyDefaultBranch(String branch) {
        harness.verifyFirstPartyDefaultBranch(branch);
    }

    @Given("lifecycle classes are decided in this exact order:")
    public void lifecycleClassesAreOrdered(DataTable expectedOrder) {
        harness.verifyLifecycleOrder(expectedOrder);
    }

    @Given("each enabled operation declares every applicable exact origin, check, topology, disposition, tag or trust, interaction, and cross-repository choice in schema order")
    public void enabledOperationsDeclareEveryChoice() {
        harness.verifyEnabledOperationChoices();
    }

    @Given("a disabled class has no child choices and every invocation of it is denied with {string}")
    public void disabledClassesHaveNoChildren(String decisionCode) {
        harness.verifyDisabledCapabilityBoundary(decisionCode);
    }

    @Given("the candidate explicitly decides these global capabilities in order:")
    public void globalCapabilitiesAreOrdered(DataTable expectedOrder) {
        harness.verifyGlobalCapabilityOrder(expectedOrder);
    }

    @Given("migration may be DISABLED without declaring a migration edge")
    public void disabledMigrationNeedsNoEdge() {
        harness.verifyDisabledMigrationCompleteness();
    }

    @But("the candidate has one or more completeness errors")
    public void candidateHasCompletenessErrors() {
        harness.selectIncompleteCandidate();
    }

    @When("an authorized publisher validates the candidate")
    public void authorizedPublisherValidatesCandidate() {
        harness.validateThroughAuthorizedPublicationBoundary();
    }

    @Then("validation collects every omission up to the complete finite catalogue of 48 and reports:")
    public void validationCollectsFiniteCatalogue(DataTable diagnosticMeanings) {
        harness.verifyCompleteDiagnosticCatalogue(diagnosticMeanings);
    }

    @Then("diagnostics are ordered by production ref, development ref, default branch, lifecycle class in the table order, operation in start-finish-abandon order, schema-defined operation field, and then the global capabilities")
    public void diagnosticsUseSchemaOrder() {
        harness.verifyCanonicalDiagnosticOrder();
    }

    @Then("diagnostic ties are ordered by canonical semantic path and then diagnostic code")
    public void diagnosticTiesUseCanonicalOrder() {
        harness.verifyDiagnosticTieOrder();
    }

    @Then("the 64-diagnostic resource cap cannot truncate the 48-item completeness catalogue")
    public void resourceCapDoesNotTruncateCatalogue() {
        harness.verifyDiagnosticResourceCap();
    }

    @Then("diagnostics expose canonical paths and codes rather than submitted text or parser details")
    public void diagnosticsAreSanitized() {
        harness.verifySanitizedDiagnostics();
    }

    @Then("publication and binding are rejected until the next-version candidate is complete")
    public void publicationAndBindingAreRejected() {
        harness.verifyFailClosedPersistenceBoundaries();
    }

    @Then("no fixed schema used by REQ-GOV-014 through REQ-GOV-016 is treated as already implementing these general capabilities")
    public void schemaV1IsNotReinterpreted() {
        harness.verifyNoSchemaV1Reinterpretation();
    }
}
