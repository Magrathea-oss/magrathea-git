package works.magrathea.git.reqsqlite013.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the stable-GroupId current-grant migration. */
public final class SqliteGroupPermissionGrantMigrationSteps {

    private final SqliteGroupPermissionGrantMigrationHarness harness =
            new SqliteGroupPermissionGrantMigrationHarness();

    @After("@REQ-SQLITE-013")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("Identity and Access owns each current positive Group permission grant as the tuple \\(principal_id, stable GroupId, permission\\)")
    public void identityAndAccessOwnsCurrentGroupGrants() {
        harness.declareIdentityAndAccessOwnership();
    }

    @Given("Namespace Catalog publishes stable GroupId, current parent ancestry, canonical-route projection, and exact route-to-ID resolution through the bounded-context ACL")
    public void namespaceCatalogPublishesStableGroupFacts() {
        harness.declareNamespaceCatalogPublication();
    }

    @Given("their co-location in one SQLite file transfers neither grant ownership nor the Group aggregate to the other bounded context")
    public void sqliteColocationDoesNotTransferOwnership() {
        harness.declareColocationBoundary();
    }

    @Given("a real file-backed pre-migration SQLite catalog has foreign-key enforcement enabled and contains current_group_permission_grant with exactly these ordered columns")
    public void createExactLegacyGrantTable(DataTable columns) throws Exception {
        harness.createPreMigrationDatabase(columns);
    }

    @Given("its permission CHECK is closed to exactly {string} and {string} and its primary key is exactly \\(principal_id, permission_scope, permission\\)")
    public void requireLegacyCheckAndPrimaryKey(String create, String read) throws Exception {
        harness.requireLegacyCheckAndPrimaryKey(create, read);
    }

    @Given("it has exactly one foreign key from permission_scope to namespace_group\\(path\\) with default NO ACTION update and delete behavior")
    public void requireLegacyForeignKey() throws Exception {
        harness.requireLegacyForeignKey();
    }

    @Given("its sole grant lookup index is non-unique current_group_permission_scope_lookup ordered exactly \\(permission_scope, permission, principal_id\\)")
    public void requireLegacyLookupIndex() throws Exception {
        harness.requireLegacyLookupIndex();
    }

    @Given("its Namespace Catalog and matching legacy Group paths contain exactly this stable hierarchy")
    public void createExactStableAndLegacyHierarchy(DataTable hierarchy) throws Exception {
        harness.createExactGroupHierarchy(hierarchy);
    }

    @Given("the legacy grant table contains exactly these five tuples inserted in this deliberately different order")
    public void insertExactLegacyGrants(DataTable grants) throws Exception {
        harness.insertLegacyGrants(grants);
    }

    @Given("these unrelated authorities are captured independently before migration")
    public void createAndCaptureUnrelatedAuthorities(DataTable authorities) throws Exception {
        harness.createAndCaptureUnrelatedAuthorities(authorities);
    }

    @Given("byte-for-byte sqlite_master SQL, ordered grant tuples, table metadata, foreign keys, primary key, index metadata, Group rows, and every unrelated authority snapshot are retained as the rollback oracle")
    public void captureRollbackOracle() throws Exception {
        harness.captureRollbackOracle();
    }

    @When("the production current Group permission-grant migration is applied")
    public void applyProductionMigration() {
        harness.applyProductionMigration();
    }

    @Then("exactly one SQLite transaction validates, maps, rebuilds, proves, swaps, checks, and commits the migration")
    public void requireAtomicProductionMigration() throws Exception {
        harness.requireAtomicProductionMigration();
    }

    @Then("each distinct permission_scope is compared byte-for-byte without case folding, normalization, or prefix matching and resolves to exactly one existing namespace_group_catalog GroupId")
    public void requireBinaryExactMappings() throws Exception {
        harness.requireBinaryExactMappings();
    }

    @Then("no GroupId is generated, parsed, hashed, or otherwise derived from route text")
    public void requireMappedGroupIdsOnly() throws Exception {
        harness.requireMappedGroupIdsOnly();
    }

    @Then("before the legacy table is removed the migration proves source count {int} equals target count {int} and both source-minus-mapped-target and mapped-target-minus-source sets are empty")
    public void requireExactCopyProof(int sourceCount, int targetCount) throws Exception {
        harness.requireExactCopyProof(sourceCount, targetCount);
    }

    @Then("current_group_permission_grant contains exactly these stable tuples once each and no other tuple")
    public void requireExactStableTuples(DataTable tuples) throws Exception {
        harness.requireExactStableTuples(tuples);
    }

    @Then("the rebuilt table contains exactly these ordered columns")
    public void requireExactStableColumns(DataTable columns) throws Exception {
        harness.requireExactStableColumns(columns);
    }

    @Then("its permission CHECK remains closed to exactly {string} and {string} and its primary key is exactly \\(principal_id, group_id, permission\\)")
    public void requireStableCheckAndPrimaryKey(String create, String read) throws Exception {
        harness.requireStableCheckAndPrimaryKey(create, read);
    }

    @Then("the grant table carries exactly one permission constraint: the exact closed predicate admitting both {string} and {string}; no additional column or table constraint can reject either admitted value for any valid principal and GroupId, and an independent acceptance oracle behaviorally probes both admitted permissions without reusing production's SQL-text predicate")
    public void requireExactPermissionConstraint(
            String create, String read) throws Exception {
        harness.requireExactPermissionConstraint(create, read);
    }

    @Then("it has zero foreign keys, including none to namespace_group, namespace_group_catalog, or any other table")
    public void requireNoStableForeignKeys() throws Exception {
        harness.requireNoStableForeignKeys();
    }

    @Then("its sole grant lookup index is non-unique current_group_permission_group_lookup ordered exactly \\(group_id, permission, principal_id\\)")
    public void requireStableLookupIndex() throws Exception {
        harness.requireStableLookupIndex();
    }

    @Then("SQLite metadata reports every primary-key and lookup-index key term with {string} collation and ascending order, reports no expression key, and reports the explicit lookup index as non-partial")
    public void requireBinaryAscendingIndexMetadata(String collation)
            throws Exception {
        harness.requireBinaryAscendingIndexMetadata(collation);
    }

    @Then("current_group_permission_scope_lookup, every migration-only table or index, and every old or temporary grant schema object are absent")
    public void requireNoMigrationResidue() throws Exception {
        harness.requireNoMigrationResidue();
    }

    @Then("PRAGMA foreign_keys returns {int}, PRAGMA foreign_key_check returns no row, and PRAGMA integrity_check returns exactly {string}")
    public void requireSqliteIntegrity(int enabled, String integrity) throws Exception {
        harness.requireSqliteIntegrity(enabled, integrity);
    }

    @Then("the three namespace_group rows, three namespace_group_catalog rows, and every unrelated authority remain exactly equal to their pre-migration snapshots with zero migration DML or external mutation")
    public void requireUnrelatedAuthoritiesUnchanged() throws Exception {
        harness.requireUnrelatedAuthoritiesUnchanged();
    }

    @Then("the migration emits no domain event, migration WAL, audit evidence, outbox item, queue message, authorization decision, or route-history fact")
    public void requireNoMigrationSideEffects() throws Exception {
        harness.requireNoMigrationSideEffects();
    }

    @Given("Namespace Catalog then adds this fourth current stable Group without adding a namespace_group row")
    public void addAuthoritativeOnlyGroup(DataTable group) throws Exception {
        harness.addAuthoritativeOnlyGroup(group);
    }

    @When("the production current Group-permission command writes these grants using only the supplied stable GroupId")
    public void writeStableGroupGrants(DataTable grants) throws Exception {
        harness.writeStableGroupGrants(grants);
    }

    @Then("the production exact current Group-permission query by that same GroupId returns exactly those two tuples")
    public void queryStableGroupGrants() throws Exception {
        harness.requireExactStableQueryResult();
    }

    @Then("independent Java command construction and direct database insertion of {string} are both rejected and leave Dana's exact READ and CREATE tuples unchanged")
    public void rejectPushInJavaAndSqlite(String permission) throws Exception {
        harness.requireJavaAndDatabasePermissionRejection(permission);
    }

    @Then("no namespace_group row, permission_scope tuple, canonical-route grant, or compatibility fallback is fabricated for the fourth Group")
    public void requireNoLegacyFallbackForAuthoritativeGroup() throws Exception {
        harness.requireNoLegacyFallbackForAuthoritativeGroup();
    }

    @When("the production nearest inherited READ query receives principal {string} and target GroupId {string}")
    public void queryNearestInheritedRead(String principalId, String targetGroupId) throws Exception {
        harness.queryNearestInheritedRead(principalId, targetGroupId);
    }

    @Then("it recursively follows only current parent_group_id values, joins grants only by group_id, and returns the nearer GroupId {string} rather than the root GroupId")
    public void requireNearestInheritedGroup(String expectedGroupId) {
        harness.requireNearestInheritedGroup(expectedGroupId);
    }

    @Then("the same query for principal {string} emits empty without route fallback or authorization provenance")
    public void requireMissingInheritedGrantIsEmpty(String principalId) throws Exception {
        harness.requireMissingInheritedGrantIsEmpty(principalId);
    }

    @When("the compatibility repository-creation boundary receives exact canonical route {string} for principal {string}")
    public void authorizeCreationThroughCompatibilityRoute(String route, String principalId) throws Exception {
        harness.authorizeCreationThroughCompatibilityRoute(route, principalId);
    }

    @Then("Namespace Catalog resolves that route exactly once to target GroupId {string} before the Identity and Access CREATE query")
    public void requireSingleRouteResolution(String targetGroupId) {
        harness.requireSingleRouteResolution(targetGroupId);
    }

    @Then("that query receives only principal {string}, that target GroupId, and {string} and returns nearest granted ancestor GroupId {string}")
    public void requireStableCreationQuery(
            String principalId, String permission, String ancestorGroupId) {
        harness.requireStableCreationQuery(principalId, permission, ancestorGroupId);
    }

    @When("repository detail for RepositoryId {string} is authorized for {string}")
    public void authorizeRepositoryDetail(String repositoryId, String principalId) {
        harness.authorizeRepositoryDetail(repositoryId, principalId);
    }

    @Then("one coherent SQLite snapshot checks her direct Repository READ before her nearest inherited Group READ and selects the direct Repository grant")
    public void requireDirectRepositoryGrantPrecedence() {
        harness.requireDirectRepositoryGrantPrecedence();
    }

    @Then("stable GroupId provenance remains internal and no grant identity, route, permission scope, or authorization basis is exposed by the repository detail")
    public void requireInternalAuthorizationProvenance() {
        harness.requireInternalAuthorizationProvenance();
    }

    @When("schema initialization is replayed against the stable database containing all seven current Group-grant tuples")
    public void replayStableSchema() throws Exception {
        harness.replayStableSchema();
    }

    @Then("it performs zero tuple-changing DML and leaves the exact stable table SQL, seven tuples, CHECK, primary key, no-foreign-key shape, and current_group_permission_group_lookup unchanged")
    public void requireStableReplayUnchanged() throws Exception {
        harness.requireStableReplayUnchanged();
    }

    @When("production schema initialization opens a fresh empty database")
    public void initializeFreshDatabase() throws Exception {
        harness.initializeFreshDatabase();
    }

    @Then("it creates current_group_permission_grant directly in the exact empty stable form and never creates permission_scope or current_group_permission_scope_lookup as intermediate authority")
    public void requireFreshStableSchema() throws Exception {
        harness.requireFreshStableSchema();
    }

    @When("a separate fresh database with the exact legacy table, CHECK, primary key, foreign key, and non-unique ordered legacy index contains zero grant tuples and is migrated")
    public void migrateEmptyLegacyDatabase() throws Exception {
        harness.migrateEmptyLegacyDatabase();
    }

    @Then("it commits the exact empty stable form, stable lookup index, passing foreign-key and integrity checks, and no migration residue")
    public void requireEmptyLegacyMigration() throws Exception {
        harness.requireEmptyLegacyMigration();
    }

    @Given("each rejection fixture below is prepared independently from a fresh copy of the pre-migration file and differs only by the stated source condition")
    public void prepareIndependentRejectionFixtures(DataTable fixtures) throws Exception {
        harness.prepareIndependentRejectionFixtures(fixtures);
    }

    @Given("each fresh rejection copy retains its complete pre-attempt sqlite_master SQL, ordered tuples, foreign-key and primary-key metadata, index definitions, legacy and stable Group rows, and unrelated-authority snapshot")
    public void captureRejectionOracles() {
        harness.requireRejectionOraclesCaptured();
    }

    @When("the production migration is attempted independently against every rejection fixture")
    public void attemptEveryRejectedMigration() throws Exception {
        harness.attemptEveryRejectedMigration();
    }

    @Then("every attempt terminates with typed category {string} and exact safe message {string}")
    public void requireTypedSafeFailures(String category, String message) {
        harness.requireTypedSafeFailures(category, message);
    }

    @Then("every failure cause chain contains no principal, route, GroupId, permission tuple, SQL, schema text, JDBC URL, database path, authorization reasoning, or source-condition detail")
    public void requireSanitizedFailureChains() {
        harness.requireSanitizedFailureChains();
    }

    @Then("every attempt completely restores that copy's pre-attempt legacy table SQL, tuples, foreign key, primary key, lookup-index presence, uniqueness, order and definition, Group rows, and unrelated authorities")
    public void requireCompleteRollback() throws Exception {
        harness.requireCompleteRollback();
    }

    @Then("no attempt retains a temporary table, old table, stable partial copy, stable lookup index, generated or derived GroupId, fallback mapping, retry, compensating write, or external effect")
    public void requireRejectedAttemptsLeaveNoEffects() throws Exception {
        harness.requireRejectedAttemptsLeaveNoEffects();
    }

    @Then("every table shape other than absent, the exact legacy form, or the exact stable form is treated as an unexpected fourth shape and fails closed without guessed repair")
    public void requireFourthShapesRejected() {
        harness.requireFourthShapesRejected();
    }

    @Then("after replacement permission_scope remains only in the production migrator's exact legacy-source branch and pre-migration fixtures, never in a current grant fact, port, command, writer, point query, nearest-ancestor query, repository-creation authorization query, or repository-detail authorization SQL")
    public void requireStableOnlyCurrentContracts() throws Exception {
        harness.requireStableOnlyCurrentContracts();
    }

    @Then("migration, stable writes, and stable queries use short JDBC work on the existing bounded SQLite scheduler while production reactive chains call no block, blockLast, internal subscribe, Future.get, or unbounded materialization")
    public void requireBoundedReactiveBoundary() throws Exception {
        harness.requireBoundedReactiveBoundary();
    }

    @Then("this requirement introduces no deny or override semantics, role, permission cache, route history, legacy-table removal beyond replacement of the grant shape, event sourcing, event store, migration WAL, outbox, queue, public API or browser behavior, packaged or deployed migration claim, release claim, or ADR-0017 completion claim")
    public void requireNoExcludedCapabilities() throws Exception {
        harness.requireNoExcludedCapabilities();
    }

    @Then("status advancement from @not-implemented requires this ordered evidence")
    public void requireOrderedEvidencePreconditions(DataTable preconditions) {
        harness.requireOrderedEvidencePreconditions(preconditions);
    }

    @Then("this Gherkin authoring, official parser and inventory result, and bounded Cucumber dry-run are requirement evidence only, request no dataset recording, cannot substitute for the meaningful production RED, and cannot upgrade implementation status")
    public void requireStoryEvidenceBoundary() {
        harness.requireStoryEvidenceBoundary();
    }
}
