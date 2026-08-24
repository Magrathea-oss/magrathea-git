package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the current-state Repository row constraints in REQ-SQLITE-006. */
public final class SqliteRepositoryAggregateRowSteps {

    private final SqliteRepositoryAggregateRowHarness harness =
            new SqliteRepositoryAggregateRowHarness();

    @After("@REQ-SQLITE-006")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real file-backed SQLite catalog has applied the production additive repository-catalog migration and contains stable parent GroupId {string}")
    public void migratedCatalogContainsStableParent(String parentGroupId) throws Exception {
        harness.createMigratedCatalog(parentGroupId);
    }

    @Given("another Group has stable GroupId {string}")
    public void catalogContainsAnotherGroup(String otherGroupId) throws Exception {
        harness.addOtherGroup(otherGroupId);
    }

    @When("these complete authoritative Repository aggregate rows are inserted under that stable parent")
    public void insertCompleteAuthoritativeRows(DataTable rows) throws Exception {
        harness.insertCompleteRows(rows);
    }

    @Then("namespace_repository_catalog contains exactly those rows under that parent GroupId with every value preserved")
    public void authoritativeRowsArePreserved() throws Exception {
        harness.evaluateCompleteRowsPreserved();
    }

    @When("each insert below is attempted independently with fresh valid, complete, parent-bound, and non-colliding values for every catalog column except the one shown")
    public void attemptInvalidInserts(DataTable attempts) throws Exception {
        harness.attemptInvalidInserts(attempts);
    }

    @Then("each invalid or incomplete insert is rejected")
    public void invalidInsertsAreRejected() {
        harness.evaluateInvalidInsertsRejected();
    }

    @Then("after each rejection the complete authoritative row set is identical to its immediately preceding snapshot")
    public void invalidInsertsLeaveRowsUnchanged() {
        harness.evaluateInvalidInsertSnapshotsUnchanged();
    }

    @When("RepositoryState updates for RepositoryId {string} are attempted in order")
    public void attemptStateUpdates(String repositoryId, DataTable updates) throws Exception {
        harness.attemptStateUpdates(repositoryId, updates);
    }

    @Then("that Repository aggregate row is READY with its RepositoryId, parent GroupId, exact RepositoryName, and RepositoryKind unchanged")
    public void repositoryIsReadyWithImmutableFacts() throws Exception {
        harness.evaluateReadyRowWithImmutableFacts();
    }

    @When("each forbidden operation below is attempted independently against that READY Repository aggregate row")
    public void attemptForbiddenOperations(DataTable operations) throws Exception {
        harness.attemptForbiddenOperations(operations);
    }

    @Then("each forbidden operation is rejected")
    public void forbiddenOperationsAreRejected() {
        harness.evaluateForbiddenOperationsRejected();
    }

    @Then("after each rejection the complete authoritative row set is identical to the immediately preceding READY snapshot")
    public void forbiddenOperationsLeaveReadySnapshotUnchanged() {
        harness.evaluateForbiddenOperationSnapshotsUnchanged();
        harness.requireAllSemanticExpectations();
    }
}
