package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the bounded legacy-admission behavior in REQ-SQLITE-005. */
public final class SqliteLegacyRepositoryMutationSteps {

    private final SqliteLegacyRepositoryMutationHarness harness =
            new SqliteLegacyRepositoryMutationHarness();

    @After("@REQ-SQLITE-005")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real file-backed legacy SQLite catalog contains exactly one legacy repository with stable RepositoryId {string} and exact admitted-compatible name {string}")
    public void legacyCatalogContainsRepository(String repositoryId, String repositoryName)
            throws Exception {
        harness.createLegacyCatalog(repositoryId, repositoryName);
    }

    @Given("its legacy parent route {string} resolves to exactly one stable parent GroupId {string}")
    public void legacyParentRouteResolvesToStableGroup(
            String parentRoute, String parentGroupId) throws Exception {
        harness.requireStableParent(parentRoute, parentGroupId);
    }

    @Given("its canonical route is exactly {string}")
    public void canonicalRouteIsExact(String canonicalRoute) throws Exception {
        harness.requireCanonicalRoute(canonicalRoute);
    }

    @Given("its sibling reservation under that parent GroupId coherently reserves exact name {string} for RepositoryId {string}")
    public void siblingReservationIsCoherent(String repositoryName, String repositoryId)
            throws Exception {
        harness.requireCoherentSiblingReservation(repositoryName, repositoryId);
    }

    @Given("neither valid VANILLA provisioning evidence nor valid GOVERNED evidence exists for that RepositoryId")
    public void noKindEvidenceExists() throws Exception {
        harness.requireNoKindEvidence();
    }

    @When("the production additive repository-catalog migration is applied")
    public void applyAdditiveMigration() {
        harness.applyProductionMigration();
    }

    @When("the existing compatibility query is executed")
    public void executeCompatibilityQuery() {
        harness.executeCompatibilityQuery();
    }

    @Then("it returns exactly one unchanged legacy route projection with RepositoryId {string}, exact name {string}, and canonical route {string}")
    public void compatibilityProjectionIsUnchanged(
            String repositoryId, String repositoryName, String canonicalRoute) {
        harness.requireUnchangedCompatibilityProjection(
                repositoryId, repositoryName, canonicalRoute);
    }

    @When("command-side aggregate mutation resolution is requested by stable RepositoryId {string}")
    public void resolveForAggregateMutation(String repositoryId) {
        harness.resolveForMutation(repositoryId);
    }

    @Then("it returns typed LegacyRepositoryMutationBlocked for that RepositoryId with reason {string}")
    public void legacyMutationIsBlocked(String reason) {
        harness.requireTypedLegacyMutationBlock(reason);
    }

    @Then("no complete authoritative namespace_repository_catalog row is created for that RepositoryId")
    public void noAuthoritativeRepositoryRowIsCreated() throws Exception {
        harness.requireNoAuthoritativeRepositoryRow();
    }

    @Then("no legacy repository, reservation, provisioning, governance, grant, or Git state is changed")
    public void noSourceOrExternalStateChanges() throws Exception {
        harness.requireSourceAndExternalStateUnchanged();
    }
}
