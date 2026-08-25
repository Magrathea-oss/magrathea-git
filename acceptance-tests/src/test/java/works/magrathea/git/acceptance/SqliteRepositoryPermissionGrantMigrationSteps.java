package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the stable-RepositoryId direct-grant migration. */
public final class SqliteRepositoryPermissionGrantMigrationSteps {

    private final SqliteRepositoryPermissionGrantMigrationHarness harness =
            new SqliteRepositoryPermissionGrantMigrationHarness();

    @After("@REQ-SQLITE-010")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real file-backed pre-migration SQLite catalog contains exactly this legacy catalog_repository path-projection row")
    public void preMigrationCatalogContainsLegacyRepository(DataTable row) throws Exception {
        harness.createPreMigrationCatalog(row);
    }

    @Given("current_repository_permission_grant has a repository_id foreign key to catalog_repository and contains exactly these direct grants")
    public void legacyGrantTableContainsDirectGrants(DataTable grants) throws Exception {
        harness.createLegacyGrantTable(grants);
    }

    @When("the production additive current-state Identity-and-Access grant migration is applied")
    public void applyProductionGrantMigration() {
        harness.applyProductionMigration();
    }

    @Then("current_repository_permission_grant contains each pre-migration principal_id, repository_id, and permission tuple unchanged exactly once and no other grant")
    public void migratedGrantsRemainExact() throws Exception {
        harness.requirePreMigrationGrantsPreservedExactly();
    }

    @Then("current_repository_permission_grant has no foreign key to the legacy cross-context catalog_repository path projection")
    public void grantTableHasNoLegacyForeignKey() throws Exception {
        harness.requireNoLegacyForeignKeyAndTransactionalMigrationEvidence();
    }

    @Then("its principal_id, repository_id, and permission columns remain NOT NULL")
    public void grantColumnsRemainNotNull() throws Exception {
        harness.requireGrantColumnsNotNull();
    }

    @Then("its permission check remains closed to exactly {string} and {string}")
    public void permissionCheckRemainsClosed(String read, String push) throws Exception {
        harness.requireExactPermissionCheck(read, push);
    }

    @Then("its primary key remains exactly \\(principal_id, repository_id, permission\\)")
    public void primaryKeyRemainsExact() throws Exception {
        harness.requireExactPrimaryKey();
    }

    @When("catalog setup in the migrated database creates stable parent GroupId {string} at current canonical route {string}")
    public void createStableParent(String parentGroupId, String canonicalRoute)
            throws Exception {
        harness.createStableParent(parentGroupId, canonicalRoute);
    }

    @When("creates exactly this complete authoritative Repository row in namespace_repository_catalog without a catalog_repository row for its RepositoryId")
    public void createAuthoritativeRepository(DataTable facts) {
        harness.createAuthoritativeRepository(facts);
    }

    @When("the production current Repository-permission command saves for creator principal {string} first {string} and then {string} by stable RepositoryId {string}")
    public void saveAuthoritativeRepositoryGrants(
            String principalId,
            String firstPermission,
            String secondPermission,
            String repositoryId) {
        harness.saveAuthoritativeRepositoryGrants(
                principalId, firstPermission, secondPermission, repositoryId);
    }

    @When("the production current Repository-permission query reads both permissions for that creator by the same stable RepositoryId")
    public void queryAuthoritativeRepositoryGrants() {
        harness.queryAuthoritativeRepositoryGrants();
    }

    @Then("it returns exactly these two direct grants")
    public void queryReturnsExactDirectGrants(DataTable grants) {
        harness.requireQueriedGrants(grants);
    }

    @Then("current_repository_permission_grant contains the two unchanged migrated grants plus those two authoritative-only grants, each exactly once")
    public void tableContainsMigratedAndAuthoritativeGrants() throws Exception {
        harness.requireAllFourGrantsExactlyOnce();
    }

    @Then("catalog_repository still contains exactly the unchanged pre-migration path-projection row and no row for RepositoryId {string}")
    public void legacyCatalogRemainsUnchanged(String authoritativeRepositoryId)
            throws Exception {
        harness.requireLegacyCatalogUnchanged(authoritativeRepositoryId);
    }
}
