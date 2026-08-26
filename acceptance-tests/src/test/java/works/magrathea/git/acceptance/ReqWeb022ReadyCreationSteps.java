package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;

/** Shared Cucumber glue for the REQ-WEB-022, REQ-WEB-031, and REQ-WEB-032 slices. */
public final class ReqWeb022ReadyCreationSteps {

    private ReqWeb022ReadyCreationAcceptanceHarness harness;

    @Before("@REQ-WEB-022 or @REQ-WEB-031 or @REQ-WEB-032")
    public void startReadyCreationBoundary() throws IOException {
        harness = new ReqWeb022ReadyCreationAcceptanceHarness();
        harness.start();
        SharedScenarioContext.reqWeb022ReadyCreationHarness = harness;
    }

    @After("@REQ-WEB-022 or @REQ-WEB-031 or @REQ-WEB-032")
    public void stopReadyCreationBoundary() throws IOException {
        SharedScenarioContext.reqWeb022ReadyCreationHarness = null;
        if (harness != null) {
            harness.close();
        }
    }

    @Given("subgroup {string} has stable GroupId {string} and current canonical route {string}")
    public void subgroupHasStableIdentityAndCurrentRoute(
            String route, String groupId, String currentRoute) {
        harness.seedSubgroupWithCurrentRoute(route, groupId, currentRoute);
    }

    @Given("admitted repository name {string} satisfies the bounded transport grammar {string}")
    public void admittedRepositoryNameSatisfiesGrammar(String name, String grammar) {
        harness.requireAdmittedName(name, grammar);
    }

    @Given("the production Spring WebFlux RouterFunction is exercised in process with production LOCAL security, a real file-backed SQLite catalog, and real UUID-addressed JGit hosted storage")
    public void productionInProcessBoundaryIsAssembled() {
        harness.requireProductionBoundary();
    }

    @Given("this acceptance boundary uses neither a packaged application nor a live network socket")
    public void boundaryUsesNoPackageOrSocket() {
        harness.requireNoPackagedApplicationOrLiveSocket();
    }

    @Given("production LOCAL security authenticates principal UUID {string} as the sole source of the request principal")
    public void productionLocalSecurityAuthenticatesPrincipal(String principalId) {
        harness.requireSecurityPrincipal(principalId);
    }

    @Given("current authorization permits that principal to {string} against stable parent GroupId {string}")
    public void currentAuthorizationPermitsStableParentCapability(
            String capability, String parentGroupId) {
        harness.requireAuthorizationFixture(capability, parentGroupId);
    }

    @When("the administrator sends the first {string} request")
    public void administratorStagesFirstRequest(String methodAndPath) {
        harness.stageFirstRequest(methodAndPath);
    }

    @When("the request carries exactly one {string} header with canonical lowercase hyphenated UUID {string}")
    public void requestCarriesSoleCanonicalIdempotencyKey(String header, String key) {
        harness.stageSoleIdempotencyHeader(header, key);
    }

    @When("its exact JSON body is")
    public void requestCarriesExactJsonBody(String body) {
        harness.sendExactBody(body);
    }

    @Then("the thin handler extracts the principal UUID only from security, the stable parent GroupId only from the route, the idempotency key only from that header, and the exact repository name only from the body")
    public void handlerExtractsOnlyAdmittedTransportFacts() {
        harness.requireThinExtractionAndSingleDelegation();
    }

    @Then("the server fixes operation {string}, contract version {int}, and RepositoryKind {string} without accepting a client or Repository Governance fallback for those facts")
    public void serverFixesCreationFacts(String operation, int contractVersion, String kind) {
        harness.requireServerFixedFacts(operation, contractVersion, kind);
    }

    @Then("the handler performs only extraction, exactly one ready-creation coordinator delegation, and response mapping")
    public void handlerUsesThinBoundary() {
        harness.requireHandlerBoundary();
    }

    @Then("the first coordination uses current {string} authorization against the stable parent GroupId at every required execution boundary")
    public void firstCoordinationUsesCurrentAuthorization(String capability) {
        harness.requireFirstAuthorization(capability);
    }

    @Then("one SQLite writer transaction atomically begins exactly one RECOVERY_REQUIRED Repository aggregate with that immutable parent GroupId and name, one stable reservation in the shared sibling namespace, direct {string} and {string} creator grants, and one creation WAL intent")
    public void sqliteBeginsExactRecoveryState(String readGrant, String pushGrant) {
        harness.requireBeginState(readGrant, pushGrant);
    }

    @Then("the WAL result fixes canonical path {string} derived from the immutable ancestor slugs plus the admitted name")
    public void walFixesCanonicalPath(String expectedPath) {
        harness.requireWalCanonicalPath(expectedPath);
    }

    @Then("the real JGit adapter receives only the allocated stable RepositoryId, provisions exactly one UUID-addressed hosted repository, and verifies its readiness")
    public void jgitReceivesOnlyStableRepositoryIdentity() {
        harness.requireRealHostedRepository();
    }

    @Then("only after that verification one SQLite writer transaction atomically changes the Repository aggregate to READY and its WAL result to COMPLETED at revision {int}")
    public void sqliteCompletesReadyState(int revision) {
        harness.requireCompletionRevision(revision);
    }

    @Then("the fresh creation performs no Repository Governance or legacy call or write")
    public void freshCreationUsesNoGovernanceOrLegacyPath() {
        harness.requireNoGovernanceOrLegacyEffects();
    }

    @Then("no {int} response is emitted before the READY aggregate and COMPLETED revision-{int} WAL commit")
    public void responseWaitsForReadyCommit(int status, int revision) {
        harness.requireNoPrematureResponse(status, revision);
    }

    @Then("the first response status is {int} Created with media type {string}")
    public void firstResponseIsCreatedJson(int status, String mediaType) {
        harness.requireFirstResponse(status, mediaType);
    }

    @Then("its {string} header is exactly {string}")
    public void responseHeaderIsExact(String header, String expectedValue) {
        harness.requireLocation(header, expectedValue);
    }

    @Then("its one deterministic JSON body contains exactly these members and only the stable {string} link")
    public void responseBodyIsExact(
            String soleLink, DataTable expectedMembers) {
        harness.requireExactResponseBody(soleLink, expectedMembers.asMaps());
    }

    @When("that completed first response is lost before the client observes it")
    public void completedResponseIsLost() {
        harness.loseCompletedFirstResponse();
    }

    @When("the same authenticated principal repeats the exact method, route, sole idempotency-key header, and byte-for-byte request body")
    public void clientRepeatsExactRequest() {
        harness.repeatExactRequest();
    }

    @Then("the coordinator reauthorizes the principal for current {string} against the stable parent GroupId and uses REQ-REPO-{int} completed-result replay")
    public void coordinatorUsesCompletedReplay(String capability, int prerequisiteRequirement) {
        harness.requireReplayAuthorization(capability, prerequisiteRequirement);
    }

    @Then("the repeated response has the identical {int} status, {string} media type, {string} header, and byte-for-byte JSON body")
    public void repeatedResponseIsByteIdentical(
            int status, String mediaType, String locationHeader) {
        harness.requireIdenticalRepeatedResponse(status, mediaType, locationHeader);
    }

    @Then("the replay performs zero additional effect of every kind below")
    public void replayHasZeroAdditionalEffects(DataTable effects) {
        harness.requireZeroAdditionalEffects(effects.asMaps());
    }

    @Then("after both requests the real stores contain exactly this single creation result")
    public void storesContainOneExactCreationResult(DataTable expectedCounts) {
        harness.requireFinalCounts(expectedCounts.asMaps());
    }

    @Then("same-key changed-facts, missing or malformed {string}, sibling, parent, and infrastructure problem mappings, actual restart, failure recovery, scheduled reconciliation, UI or browser behavior, and packaged or live-socket validation remain separate later requirements and are neither exercised nor inferred here")
    public void laterRequirementsRemainExcluded(String headerName) {
        harness.requireLaterRequirementsExcluded(headerName);
    }
}
