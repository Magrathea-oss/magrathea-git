package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the authoritative Repository dual-read scenarios. */
public final class SqliteAuthoritativeRepositoryRoundTripSteps {

    private final SqliteAuthoritativeRepositoryRoundTripHarness harness =
            new SqliteAuthoritativeRepositoryRoundTripHarness();
    private final SqliteRepositoryOverlapMismatchHarness overlapMismatchHarness =
            new SqliteRepositoryOverlapMismatchHarness();
    private boolean overlapMismatchScenario;

    @Before("@REQ-SQLITE-008")
    public void selectOverlapMismatchScenario() {
        overlapMismatchScenario = true;
    }

    @After("@REQ-SQLITE-007")
    public void closeResources() throws Exception {
        harness.close();
    }

    @After("@REQ-SQLITE-008")
    public void closeOverlapMismatchResources() throws Exception {
        overlapMismatchHarness.close();
    }

    @Given("a real migrated file-backed SQLite catalog contains stable parent GroupId {string} at current canonical route {string}")
    public void migratedCatalogContainsStableParent(String parentGroupId, String parentRoute)
            throws Exception {
        if (overlapMismatchScenario) {
            overlapMismatchHarness.defineStableParent(parentGroupId, parentRoute);
            return;
        }
        harness.createMigratedCatalog(parentGroupId, parentRoute);
    }

    @Given("no legacy catalog_repository row exists for RepositoryId {string}")
    public void noLegacyRepositoryRowExists(String repositoryId) throws Exception {
        harness.requireNoLegacyRepository(repositoryId);
    }

    @Given("the domain has admitted one complete Repository with these exact facts")
    public void domainAdmitsRepository(DataTable facts) {
        harness.admitRepository(facts);
    }

    @When("the application current-state command persists that Repository")
    public void persistRepositoryCurrentState() {
        harness.persistRepository();
    }

    @Then("exactly one authoritative row and exactly one shared sibling reservation under that parent are committed atomically")
    public void authoritativeRowAndReservationAreCommittedAtomically() throws Exception {
        harness.requireAtomicAuthoritativeState();
    }

    @Then("the command emits exactly one committed result only after both rows have committed")
    public void commandEmitsOnceAfterCommit() {
        harness.requireOnePostCommitResult();
    }

    @When("the application current-state query reloads RepositoryId {string}")
    public void reloadRepositoryCurrentState(String repositoryId) {
        harness.reloadRepository(repositoryId);
    }

    @Then("it emits exactly one Repository through approved domain reconstruction with every exact fact unchanged")
    public void reloadedRepositoryPreservesEveryFact() {
        harness.requireExactReloadedRepository();
    }

    @When("the bounded route projection is queried for parent GroupId {string}")
    public void queryBoundedRouteProjection(String parentGroupId) {
        harness.queryRouteProjection(parentGroupId);
    }

    @Then("it derives canonical route {string} from current parent route {string} and exact RepositoryName {string}")
    public void projectionDerivesCurrentRoute(
            String canonicalRoute, String parentRoute, String repositoryName) {
        harness.requireDerivedRoute(canonicalRoute, parentRoute, repositoryName);
    }

    @Then("it returns that RepositoryId exactly once while no legacy catalog_repository row exists for it")
    public void authoritativeProjectionAppearsOnceWithoutLegacy() throws Exception {
        harness.requireOneAuthoritativeProjectionWithoutLegacy();
    }

    @When("an exactly matching legacy catalog_repository row is added only as a migration test fixture")
    public void addMatchingLegacyFixture(DataTable rows) throws Exception {
        harness.addMatchingLegacyFixture(rows);
    }

    @When("the bounded route projection is queried again for the same parent GroupId")
    public void queryBoundedRouteProjectionAgain() {
        harness.queryRouteProjectionAgain();
    }

    @Then("it returns one item identical to the first projection and never a duplicate")
    public void matchingOverlapIsDeduplicated() {
        harness.requireMatchingOverlapDeduplicated();
    }

    @Then("the matching legacy catalog_repository row remains unchanged")
    public void matchingLegacyFixtureRemainsUnchanged() throws Exception {
        harness.requireMatchingLegacyFixtureUnchanged();
    }

    @Given("it contains this one complete authoritative Repository row and its coherent stable sibling reservation")
    public void containsAuthoritativeRepositoryAndReservation(DataTable facts) {
        overlapMismatchHarness.defineAuthoritativeRepository(facts);
    }

    @Given("each overlap mismatch below is evaluated independently by adding exactly the shown legacy catalog_repository test fixture to a fresh catalog with that same parent, authoritative row, and reservation")
    public void createIndependentLegacyMismatchFixtures(DataTable mismatches) throws Exception {
        overlapMismatchHarness.createIndependentMismatchCatalogs(mismatches);
    }

    @When("the bounded route projection for parent GroupId {string} is subscribed for each overlap mismatch")
    public void subscribeToBoundedProjectionForEachMismatch(String parentGroupId)
            throws Exception {
        overlapMismatchHarness.subscribeToEveryBoundedProjection(parentGroupId);
    }

    @Then("each subscription terminates with typed RepositoryCatalogIntegrityException reason {string}")
    public void eachSubscriptionTerminatesWithTypedIntegrityError(String reason) {
        overlapMismatchHarness.requireTypedLegacyOverlapMismatch(reason);
    }

    @Then("each subscription emits zero projection items before termination")
    public void eachSubscriptionEmitsZeroProjectionItems() {
        overlapMismatchHarness.requireZeroProjectionItems();
    }

    @Then("no subscription performs legacy fallback")
    public void noSubscriptionPerformsLegacyFallback() {
        overlapMismatchHarness.requireNoLegacyFallback();
    }

    @Then("after each termination the complete authoritative row, stable sibling reservation, and legacy fixture remain unchanged")
    public void catalogSnapshotsRemainUnchanged() throws Exception {
        overlapMismatchHarness.requireCatalogSnapshotsUnchanged();
    }

    @Then("each error exposes only stable RepositoryId {string} and reason {string}, with no route, SQL text, or database path")
    public void eachErrorIsSanitized(String repositoryId, String reason) {
        overlapMismatchHarness.requireSanitizedErrors(repositoryId, reason);
    }
}
