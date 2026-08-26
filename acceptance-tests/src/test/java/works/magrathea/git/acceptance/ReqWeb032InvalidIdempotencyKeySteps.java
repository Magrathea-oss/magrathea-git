package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused Cucumber glue for REQ-WEB-032 invalid Idempotency-Key shapes. */
public final class ReqWeb032InvalidIdempotencyKeySteps {

    @Given("the real catalog and UUID-addressed hosted-storage bytes and all logical counts are captured before the requests")
    public void realStoreStateIsCaptured() {
        harness().captureInvalidHeaderBaseline();
    }

    @Given("each repository-creation request below carries the exact valid name-only JSON body")
    public void eachRequestCarriesTheExactValidBody(String body) {
        harness().stageInvalidHeaderRequestBody(body);
    }

    @When("the administrator independently sends each table row once through the stable-parent route {string}, where \"[absent]\" means that no header field value is sent")
    public void administratorSendsEachInvalidHeaderForm(
            String methodAndPath, DataTable headerForms) {
        harness().sendInvalidHeaderCases(methodAndPath, headerForms.asMaps());
    }

    @Then("production LOCAL security authenticates every request and the router syntactically parses the stable parent GroupId route")
    public void productionSecurityAndStableRouteRunFirst() {
        harness().requireEveryInvalidRequestAuthenticatedAndRouteParsed();
    }

    @Then("each request enters the production handler exactly once")
    public void eachRequestEntersTheHandlerOnce() {
        harness().requireEveryInvalidRequestEnteredHandlerOnce();
    }

    @Then("Idempotency-Key header-shape validation rejects each request before any body-to-command mapping or application coordination")
    public void headerValidationPrecedesBodyAndCoordination() {
        harness().requireInvalidHeaderValidationBeforeBodyOrCoordination();
    }

    @Then("for each request the adapter performs only extraction, validation, and problem mapping, without blocking or internally subscribing")
    public void adapterRemainsReactiveAndTransportOnly() {
        harness().requireReactiveInvalidHeaderBoundary();
    }

    @Then("each request returns status {int} with media type {string} using the REQ-API-003 invalid-request-shape vocabulary")
    public void eachRequestReturnsInvalidRequestShape(
            int status, String mediaType) {
        harness().requireInvalidHeaderProblemResponses(status, mediaType);
    }

    @Then("each problem document contains exactly these five RFC 9457 members")
    public void eachProblemHasExactlyFiveMembers(DataTable expectedMembers) {
        harness().requireExactInvalidHeaderProblems(expectedMembers.asMaps());
    }

    @Then("no problem document contains an \"errors\" extension or any sixth member")
    public void noProblemHasAnErrorsExtension() {
        harness().requireNoInvalidHeaderProblemExtensions();
    }

    @Then("apart from the opaque \"instance\", all safe members are identical across the four header forms")
    public void allSafeMembersAreCommon() {
        harness().requireCommonInvalidHeaderSafeMembers();
    }

    @Then("except for the opaque correlation UUID carried by the problem {string}, no response body or header reveals which header form was supplied, its presence, value count or value, any request or domain UUID \\(including a principal UUID, parent GroupId, Idempotency-Key value, or RepositoryId), a parser diagnostic, a cause, any request or body fragment, the principal or parent, a key or fingerprint, a SQL or Git path, an exception, a stack trace, or internal validation, authorization, or coordination reasoning")
    public void invalidHeaderResponsesAreSanitized(String instanceMember) {
        if (!"instance".equals(instanceMember)) {
            throw new AssertionError("The opaque problem member changed");
        }
        harness().requireSanitizedInvalidHeaderResponses();
    }

    @Then("no response carries an \"Idempotency-Key\", \"Location\", or \"Retry-After\" header")
    public void prohibitedResponseHeadersAreAbsent() {
        harness().requireNoInvalidHeaderResponseHeaders();
    }

    @Then("all four requests together perform zero instances of every prohibited downstream work or outcome")
    public void allRequestsPerformZeroDownstreamWork(DataTable prohibitedWork) {
        harness().requireZeroInvalidHeaderDownstreamWork(prohibitedWork.asMaps());
    }

    @Then("the real catalog and UUID-addressed hosted-storage bytes and every logical count remain unchanged after all four requests")
    public void realStoreStateAndBytesRemainUnchanged() {
        harness().requireInvalidHeaderStateAndBytesUnchanged();
    }

    @Then("anonymous-authentication behavior, a malformed body or name, a malformed stable-parent route, changed-principal or changed-parent completed-key variants, sibling, parent, or infrastructure problem mappings, restart, recovery, or reconciliation, UI or browser behavior, and packaged-application or live-socket validation remain separate requirements and are neither exercised nor inferred here")
    public void separateBehaviorsRemainExcluded() {
        harness().requireInvalidHeaderScenarioExclusions();
    }

    private static ReqWeb022ReadyCreationAcceptanceHarness harness() {
        ReqWeb022ReadyCreationAcceptanceHarness active =
                SharedScenarioContext.reqWeb022ReadyCreationHarness;
        if (active == null) {
            throw new AssertionError("The REQ-WEB-032 production boundary is absent");
        }
        return active;
    }
}
