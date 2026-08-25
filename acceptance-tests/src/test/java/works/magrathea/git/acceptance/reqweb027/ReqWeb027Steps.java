package works.magrathea.git.acceptance.reqweb027;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Isolated Cucumber bindings for the refreshed REQ-WEB-027 scenario. */
public final class ReqWeb027Steps {

    private final ReqWeb027AcceptanceHarness harness = new ReqWeb027AcceptanceHarness();

    @Before("@REQ-WEB-027")
    public void startHarness() throws Exception {
        harness.start();
    }

    @After("@REQ-WEB-027")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("an inbound canonical route, stable-identity route, or prior link resolves to one stable RepositoryId before read authorization and no route or storage path is authorization identity")
    public void inboundRoutesResolveStableIdentityBeforeAuthorization() {
        harness.declareIdentityContract();
    }

    @Given("parent route {string} currently resolves to stable GroupId {string} below ancestor GroupIds {string} and {string}")
    public void parentRouteResolvesStableHierarchy(
            String route,
            String parentGroupId,
            String nearerAncestorGroupId,
            String rootAncestorGroupId) throws Exception {
        harness.seedHierarchy(
                route, parentGroupId, nearerAncestorGroupId, rootAncestorGroupId);
    }

    @Given("the current SQLite catalog contains these fixed repository candidates:")
    public void sqliteContainsFixedCandidates(DataTable candidates) throws Exception {
        harness.seedCandidates(candidates);
    }

    @Given("one separately authorized overlap-mismatch fixture is selected from the existing REQ-SQLITE-{word} matrix without repeating that matrix here")
    public void selectOverlapMismatch(String requirementNumber) throws Exception {
        harness.seedMismatchFixture(Integer.parseInt(requirementNumber));
    }

    @Given("for every fixed repository candidate the Repository-read ACL accepts only the authenticated principal and RepositoryId and evaluates this direct-first matrix from one coherent current SQLite snapshot per GET:")
    public void installAuthorizationMatrix(DataTable matrix) throws Exception {
        harness.seedAuthorizationMatrix(matrix);
    }

    @Given("{string} retains a previously advertised repository link, the LOCAL-administrator designation, and a legacy group-level {string} capability after revocation, but none is a current Repository read grant")
    public void retainRevokedLegacyEvidence(String principal, String capability) {
        harness.retainRevokedLegacyEvidence(principal, capability);
    }

    @Given("{string} has a current direct Repository read grant for the overlap-mismatch fixture so denial cannot mask its integrity failure")
    public void grantMismatchFixture(String principal) throws Exception {
        harness.grantMismatch(principal);
    }

    @When("each fixed principal performs a fresh repository-detail GET for every fixed RepositoryId, with {string} following the previously advertised link")
    public void eachPrincipalFetchesEveryFixedRepository(String linkFollower) {
        harness.fetchMatrix(linkFollower);
    }

    @When("{string} performs the same GET for absent RepositoryId {string}")
    public void fetchAbsentRepository(String principal, String repositoryId) {
        harness.fetchAbsent(principal, repositoryId);
    }

    @When("{string} performs the same GET for the overlap-mismatch fixture")
    public void fetchMismatchRepository(String principal) {
        harness.fetchMismatch(principal);
    }

    @Then("every existing request resolves exactly one stable RepositoryId before authorization and the absent request resolves no repository identity")
    public void requireStableIdentityResolution() {
        harness.requireStableIdentityResolution();
    }

    @Then("every existing candidate invokes the current Repository-read ACL exactly once with only authenticated principal plus RepositoryId")
    public void requireRepositoryAclInvocationShape() {
        harness.requireRepositoryAclInvocationShape();
    }

    @Then("each ACL snapshot checks current direct {string} first, otherwise the nearest current inherited group {string} by stable parent and ancestor GroupId provenance, otherwise returns Denied")
    public void requireDirectFirstSnapshot(
            String directPermission,
            String inheritedPermission) {
        harness.requireDirectFirstSnapshot(directPermission, inheritedPermission);
    }

    @Then("every decision and its internal allowed provenance match the fixed principal matrix, including direct precedence when both grants exist")
    public void requireDecisionsAndProvenance() {
        harness.requireDecisionsAndProvenance();
    }

    @Then("inherited GroupId provenance remains internal to the ACL snapshot and neither it nor any allowed provenance becomes a second authorization key")
    public void requireProvenanceInternal() {
        harness.requireProvenanceInternal();
    }

    @Then("no canonical route, storage path, parent GroupId, LOCAL-administrator designation, legacy group capability, or previously advertised link is an authorization key or fallback grant")
    public void requireNoFallbackAuthorization() {
        harness.requireNoFallbackAuthorization();
    }

    @Then("only an Allowed decision permits the web flow to resolve the parent GroupId and canonical route for detail and navigation projection")
    public void requireAllowedOnlyProjection() {
        harness.requireAllowedOnlyProjection();
    }

    @Then("the authoritative-only projection preserves its exact parent, name, kind, and state and derives its canonical route from the current parent route")
    public void requireAuthoritativeProjection() {
        harness.requireAuthoritativeProjection();
    }

    @Then("the legacy-only projection remains readable without fabricating authoritative kind or state, while an exact authoritative\\/legacy overlap emits one detail and never a duplicate as specified by REQ-SQLITE-{word} and REQ-SQLITE-{word}")
    public void requireLegacyAndOverlapProjection(String sqlite005, String sqlite007) {
        harness.requireLegacyAndOverlapProjection(
                Integer.parseInt(sqlite005), Integer.parseInt(sqlite007));
    }

    @Then("each allowed detail presents its exact {string}, {string}, {string}, and derived {string}")
    public void requireAllowedDetailFields(
            String repositoryId,
            String name,
            String parentGroupId,
            String canonicalPath) {
        harness.requireAllowedDetailFields(
                repositoryId, name, parentGroupId, canonicalPath);
    }

    @Then("each allowed detail advertises {string}, {string}, and {string} only as current authorization-filtered affordances")
    public void requireReadAffordances(
            String codeTree,
            String commits,
            String pullRequests) {
        harness.requireReadAffordances(codeTree, commits, pullRequests);
    }

    @Then("no grant provenance, inherited GroupId, authorization basis, or internal decision reason appears in an allowed response or problem response")
    public void requireNoInternalAuthorizationFields() {
        harness.requireNoInternalAuthorizationFields();
    }

    @Then("under one fixed problem-instance fixture every Denied and absent result is a byte-for-byte and shape-identical concealed safe {int} governed by REQ-WEB-{word}")
    public void requireIdenticalConcealedProblems(
            int status,
            String governingRequirement) {
        harness.requireIdenticalConcealedProblems(
                status, Integer.parseInt(governingRequirement));
    }

    @Then("every Denied or absent request performs zero parent resolution, canonical-route derivation, detail or navigation projection, and Git work after the identity lookup and ACL decision, when present")
    public void requireZeroPostDecisionWork() {
        harness.requireZeroPostDecisionWork();
    }

    @Then("the overlap mismatch fails closed as specified by REQ-SQLITE-{word} with no detail emission, legacy fallback, or Git work")
    public void requireMismatchFailsClosed(String sqliteRequirement) {
        harness.requireMismatchFailsClosed(Integer.parseInt(sqliteRequirement));
    }

    @Then("every detail or advertised-affordance GET reauthenticates the principal and reevaluates current authorization, so a link never grants access")
    public void requireFreshAuthorization() {
        harness.requireFreshAuthorization();
    }

    @Then("the future {string} affordance remains specified separately by REQ-WEB-{word}")
    public void requireFutureRefsExcluded(String relation, String requirementNumber) {
        harness.requireFutureRefsExcluded(
                relation, Integer.parseInt(requirementNumber));
    }

    @Then("each allowed detail contains no recursive descendant tree")
    public void requireNoRecursiveTree() {
        harness.requireNoRecursiveTree();
    }
}
