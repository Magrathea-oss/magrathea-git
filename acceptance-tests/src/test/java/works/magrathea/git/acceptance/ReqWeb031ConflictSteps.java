package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused Cucumber glue for the REQ-WEB-031 completed-key name conflict. */
public final class ReqWeb031ConflictSteps {

    @Given("the REQ-WEB-022 production Spring WebFlux RouterFunction is exercised in process with production LOCAL security, a real file-backed SQLite catalog, and real UUID-addressed JGit hosted storage")
    public void reqWeb022ProductionBoundaryIsReused() {
        harness().requireProductionBoundary();
    }

    @Given("^REQ-WEB-022 has completed exactly one first \"([^\"]+)\" request with exactly one canonical \"([^\"]+)\" header \"([^\"]+)\" and exact body (\\{.*\\})$")
    public void reqWeb022HasCompletedOneOriginalCreation(
            String methodAndPath, String header, String key, String body) {
        harness().completeOriginalCreation(methodAndPath, header, key, body);
    }

    @Given("its original exact response is retained byte-for-byte with status {int} Created, media type {string}, Location {string}, and the deterministic JSON body specified by REQ-WEB-022")
    public void originalResponseIsRetained(
            int status, String mediaType, String location) {
        harness().requireOriginalResponse(status, mediaType, location);
    }

    @Given("the original completed state contains exactly one READY Repository aggregate, one stable sibling reservation, the direct {string} and {string} creator grants, one COMPLETED revision-2 creation WAL, and one UUID-addressed hosted JGit repository for RepositoryId {string}")
    public void originalCompletedStateIsExact(
            String readGrant, String pushGrant, String repositoryId) {
        harness().requireOriginalCompletedState(readGrant, pushGrant, repositoryId);
    }

    @Given("the real SQLite file and the UUID-addressed hosted repository bytes are captured after that completed state")
    public void completedStateBytesAreCaptured() {
        harness().captureCompletedStateBytes();
    }

    @Given("valid exact RepositoryName {string} satisfies grammar {string} and differs from {string} without changing any other canonical request fact")
    public void changedNameIsTheOnlyChangedFact(
            String changedName, String grammar, String retainedName) {
        harness().requireChangedName(changedName, grammar, retainedName);
    }

    @When("the same authenticated principal sends exactly one changed-name request through that production route")
    public void samePrincipalStagesChangedNameRequest() {
        harness().stageChangedRequest();
    }

    @When("it retains the exact method, route, and sole canonical {string} header of the completed request")
    public void changedRequestRetainsTransportFacts(String header) {
        harness().requireRetainedChangedRequestFacts(header);
    }

    @Then("the thin handler is entered exactly once and performs only extraction, exactly one ready-creation coordinator delegation, and response mapping, with no handler or coordinator retry")
    public void changedRequestUsesOneThinHandlerAttempt() {
        harness().requireChangedThinHandler();
    }

    @Then("that sole coordination reauthorizes the principal for current {string} against stable parent GroupId {string} before any request-fingerprint or retained-key comparison")
    public void changedRequestReauthorizesBeforeComparison(
            String capability, String parentGroupId) {
        harness().requireChangedAuthorizationBeforeComparison(
                capability, parentGroupId);
    }

    @Then("the existing REQ-SQLITE-{word} behavior recomputes a valid different contract-version-1 fingerprint and terminates with exact OnlineVanillaRepositoryCreationIntegrityException reason {string}")
    public void changedRequestTerminatesWithTypedConflict(
            String requirement, String reason) {
        harness().requireTypedRequestFingerprintConflict(requirement, reason);
    }

    @Then("no READY creation result, onNext signal, 201 response, Location header, or repository success body is emitted for the changed-name request")
    public void changedRequestEmitsNoSuccess() {
        harness().requireNoChangedSuccessSignalOrRepresentation();
    }

    @Then("the web adapter deterministically maps that typed conflict to one {int} response with media type {string}")
    public void webAdapterMapsTypedConflict(int status, String mediaType) {
        harness().requireChangedProblemMapping(status, mediaType);
    }

    @Then("the RFC 9457 problem document contains exactly these stable safe members")
    public void conflictProblemHasExactMembers(DataTable expectedMembers) {
        harness().requireExactConflictProblem(expectedMembers.asMaps());
    }

    @Then("neither the problem document nor any response header exposes an idempotency-key value, principal ID, parent GroupId, requested or retained RepositoryName, request fingerprint, method or route, RepositoryId, SQL text or schema, SQLite or Git path, stack trace, raw exception type or reason, or internal authorization or comparison reasoning")
    public void conflictResponseIsSanitized() {
        harness().requireSanitizedConflictResponse();
    }

    @Then("the changed-name request performs zero of every prohibited effect below")
    public void changedRequestHasZeroEffects(DataTable prohibitedEffects) {
        harness().requireChangedZeroEffects(prohibitedEffects.asMaps());
    }

    @Then("the original READY aggregate, stable sibling reservation, two creator grants, COMPLETED revision-2 WAL, and hosted repository retain exactly their pre-conflict values and counts")
    public void originalLogicalAndHostedStateSurvivesConflict() {
        harness().requireOriginalStateAfterConflict();
    }

    @Then("the SQLite file and UUID-addressed hosted repository bytes remain byte-for-byte identical to their captured completed-state snapshots")
    public void originalBytesSurviveConflict() {
        harness().requireOriginalBytesAfterConflict();
    }

    @When("^the same authenticated principal subsequently repeats the exact original method, route, sole idempotency-key header, and byte-for-byte body (\\{.*\\})$")
    public void samePrincipalRepeatsOriginalRequest(String body) {
        harness().repeatOriginalAfterConflict(body);
    }

    @Then("the coordinator reauthorizes current {string} against the stable parent GroupId and uses REQ-REPO-{word} completed-result replay")
    public void replayAfterConflictReauthorizes(
            String capability, String prerequisiteRequirement) {
        harness().requireReplayAfterConflictAuthorization(
                capability, prerequisiteRequirement);
    }

    @Then("the subsequent response has the identical {int} status, {string} media type, Location header, and byte-for-byte JSON body captured from the original response")
    public void subsequentResponseIsOriginal(
            int status, String mediaType) {
        harness().requireSubsequentResponseIdentical(status, mediaType);
    }

    @Then("the subsequent exact replay performs zero additional effects of every kind prohibited for the changed-name request")
    public void replayAfterConflictHasZeroEffects() {
        harness().requireReplayAfterConflictZeroEffects();
    }

    @Then("the original completed logical state, SQLite file bytes, and UUID-addressed hosted repository bytes remain unchanged after that replay, proving the conflict did not poison exact replay")
    public void conflictDidNotPoisonReplay() {
        harness().requireOriginalStateAndBytesAfterReplay();
    }

    @Then("changed-principal and changed-parent public variants, missing, duplicate, or malformed {string}, sibling, parent, and infrastructure problem mappings, restart, failure recovery, reconciliation, browser or UI behavior, and packaged or live-socket validation remain separate requirements and are neither exercised nor inferred here")
    public void separateVariantsRemainExcluded(String headerName) {
        harness().requireConflictScenarioExclusions(headerName);
    }

    private static ReqWeb022ReadyCreationAcceptanceHarness harness() {
        ReqWeb022ReadyCreationAcceptanceHarness active =
                SharedScenarioContext.reqWeb022ReadyCreationHarness;
        if (active == null) {
            throw new AssertionError("The REQ-WEB-031 production boundary is absent");
        }
        return active;
    }
}
