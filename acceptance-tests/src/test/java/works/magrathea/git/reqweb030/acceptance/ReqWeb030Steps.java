package works.magrathea.git.reqweb030.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Isolated Cucumber bindings for REQ-WEB-030. */
public final class ReqWeb030Steps {

    private final ReqWeb030AcceptanceHarness harness = new ReqWeb030AcceptanceHarness();

    @Before("@REQ-WEB-030")
    public void startHarness() throws Exception {
        harness.start();
    }

    @After("@REQ-WEB-030")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("the configured public origin is {string}")
    public void configuredPublicOrigin(String origin) {
        harness.configurePublicOrigin(origin);
    }

    @Given("repository {string} has stable repositoryId {string} and canonicalPath {string}")
    public void repositoryHasStableIdentity(
            String route, String repositoryId, String canonicalPath) throws Exception {
        harness.seedRepository(route, repositoryId, canonicalPath);
    }

    @Given("authenticated principal {string} currently holds {string} permission for that stable repositoryId")
    public void principalCurrentlyHoldsPermission(String principal, String permission) {
        harness.grantCurrentRead(principal, permission);
    }

    @Given("the read-authorized repository detail advertises {string} at the stable RepositoryId route {string}")
    public void detailAdvertisesRefsRelation(String relation, String uriTemplate) {
        harness.requireDetailTemplate(relation, uriTemplate);
    }

    @Given("any repository representation available without current {string} permission omits the {string} relation")
    public void unauthorizedRepresentationsOmitRelation(String permission, String relation) {
        harness.requireUnauthorizedRepresentationOmission(permission, relation);
    }

    @Given("distinct labels {string}, {string}, {string}, {string}, and {string} identify the fixtures' full exact Git object IDs")
    public void labelsIdentifyFullObjectIds(
            String develop,
            String feature,
            String lightweight,
            String annotated,
            String peeled) {
        harness.declareObjectLabels(develop, feature, lightweight, annotated, peeled);
    }

    @Given("the real server-managed Git repository has symbolic {string} targeting born branch {string} at {string}, another branch {string} at {string}, and at least one further branch")
    public void repositoryHasBranches(
            String head,
            String defaultRef,
            String defaultLabel,
            String featureRef,
            String featureLabel) {
        harness.seedBranches(head, defaultRef, defaultLabel, featureRef, featureLabel);
    }

    @Given("it has lightweight tag {string} directly and recursively peeled to commit {string}")
    public void repositoryHasLightweightTag(String ref, String label) {
        harness.seedLightweightTag(ref, label);
    }

    @Given("it has annotated tag {string} directly targeting tag object {string} and recursively peeled to commit {string}")
    public void repositoryHasAnnotatedTag(String ref, String tagLabel, String peeledLabel) {
        harness.seedAnnotatedTag(ref, tagLabel, peeledLabel);
    }

    @When("{string} follows the advertised repository-refs GET URI template with branchLimit {int} and tagLimit {int} instead of constructing a route")
    public void followAdvertisedTemplate(String principal, int branchLimit, int tagLimit) {
        harness.followAdvertisedTemplate(principal, branchLimit, tagLimit);
    }

    @Then("the production Spring WebFlux RouterFunction handles that GET and delegates to the REQ-REPO-006 application behavior and real JGit-backed hosted repository")
    public void productionRouteDelegatesToRealJgit() {
        harness.requireProductionDelegation();
    }

    @Then("the endpoint reauthenticates {string} and reauthorizes current {string} permission against the stable repositoryId before Git is accessed")
    public void endpointReauthorizesBeforeGit(String principal, String permission) {
        harness.requireFreshStableAuthorizationBeforeGit(principal, permission);
    }

    @Then("the response status is {int} with media type {string}")
    public void responseStatusAndMediaType(int status, String mediaType) {
        harness.requireSuccess(status, mediaType);
    }

    @Then("the HAL document identifies repositoryId {string} and canonicalPath {string}")
    public void halIdentifiesRepository(String repositoryId, String canonicalPath) {
        harness.requireIdentity(repositoryId, canonicalPath);
    }

    @Then("its born default branch is exactly")
    public void bornDefaultBranchIsExact(DataTable expected) {
        harness.requireDefaultBranch(expected);
    }

    @Then("that default is discovered from the repository's actual symbolic {string} rather than a hardcoded {string} constant")
    public void defaultComesFromHead(String head, String hardcodedRef) {
        harness.requireActualSymbolicDefault(head, hardcodedRef);
    }

    @Then("its {string} bounded page has limit {int}, hasMore {word}, and exactly this full-ref-ascending sequence")
    public void boundedPageIsExact(
            String page, int limit, String hasMore, DataTable expected) {
        harness.requireBoundedPage(page, limit, Boolean.parseBoolean(hasMore), expected);
    }

    @Then("every returned object ID is its fixture label's full exact OID without abbreviation")
    public void objectIdsAreFull() {
        harness.requireFullObjectIds();
    }

    @Then("neither bounded page nor the HAL document exposes a total branch, tag, or ref count")
    public void noTotalsAreExposed() {
        harness.requireNoTotals();
    }

    @Then("the HAL {string} use the configured public origin and contain {string}, {string}, {string}, and {string} relations for that stable repositoryId")
    public void linksUsePublicOrigin(
            String linksMember,
            String self,
            String codeTree,
            String commits,
            String repositoryDetail) {
        harness.requireLinks(
                linksMember, self, codeTree, commits, repositoryDetail);
    }

    @Then("every advertised relation is an authorization-filtered affordance rather than an authorization grant, and following it repeats current authorization")
    public void followingLinksRepeatsAuthorization() {
        harness.requireRevocationDenialWithoutGit();
    }

    @Then("exactly one Mono emits one combined response without an internal subscribe, block, or unbounded collection")
    public void oneMonoEmitsOneCombinedResponse() {
        harness.requireSingleReactiveResponse();
    }

    @Then("discovery changes no repository ref, ref target, Git object, catalogue fact, or authorization fact")
    public void discoveryIsReadOnly() {
        harness.requireNoMutation();
    }

    @Then("authentication, authorization, validation, bounded-limit, concurrent-change, and hosted-storage failures produce stable safe {string} responses without a partial page, implementation detail, storage path, or raw JGit exception")
    public void failuresAreSafe(String mediaType) {
        harness.requireSafeFailureMatrix(mediaType);
    }

    @Then("successful and problem representations expose no raw JGit type or resource")
    public void noRawJgitTypesEscape() {
        harness.requireNoRawJgitTypes();
    }

    @Then("branch or tag selector UI and every ref creation, update, or deletion remain outside this requirement")
    public void mutationAndUiRemainOutOfScope() {
        harness.requireOutOfScopeBoundaries();
    }
}
