package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Thin Cucumber wiring for the active REQ-AUTH-002 RED scenario. */
public final class LocalCredentialExchangeSteps {

    private final LocalCredentialExchangeAcceptanceHarness harness =
            new LocalCredentialExchangeAcceptanceHarness();

    @After("@REQ-AUTH-002")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("{string} mode is configured with public origin {string}")
    public void localModeIsConfiguredWithPublicOrigin(String mode, String publicOrigin)
            throws Exception {
        harness.configureLocalMode(mode, publicOrigin);
    }

    @Given("installation {string} has local administrator principal {string}")
    public void installationHasLocalAdministratorPrincipal(
            String installationId, String principalId) {
        harness.identifyInstallation(installationId, principalId);
    }

    @Given(
            "username {string} has a valid secret stored only as an Argon2id v19 PHC credential"
                    + " with a random {int}-byte salt, {int}-byte output, {string}, {string},"
                    + " and {string}")
    public void usernameHasValidArgon2idCredential(
            String username,
            int saltBytes,
            int outputBytes,
            String memoryCost,
            String iterationCost,
            String parallelism) {
        harness.initializeCredential(
                username, saltBytes, outputBytes, memoryCost, iterationCost, parallelism);
    }

    @When("an anonymous client makes a real HTTP GET request to {string}")
    public void anonymousClientMakesRealHttpGet(String path) {
        harness.anonymousGet(path);
    }

    @Then("the successful response has media type {string}")
    public void successfulResponseHasMediaType(String mediaType) {
        harness.assertSuccessfulMediaType(mediaType);
    }

    @Then(
            "its HAL links contain self and one non-templated {string} relation at the configured public"
                    + " origin")
    public void halLinksAdvertiseCredentialExchange(String relation) {
        harness.assertDiscoveryRelation(relation);
    }

    @Then("the client can obtain the exchange target without constructing or already knowing its path")
    public void clientObtainsExchangeTargetFromDiscovery() {
        harness.assertTargetWasDiscovered();
    }

    @When("the client follows that exact target with a real HTTP POST whose media type is {string}")
    public void clientPostsToDiscoveredTarget(String mediaType) {
        harness.prepareDiscoveredPost(mediaType);
    }

    @When(
            "the JSON object contains string members {string} and {string} carrying {string} and"
                    + " that exact valid secret")
    public void jsonContainsCredentialMembers(
            String usernameMember, String secretMember, String username) {
        harness.postValidCredential(usernameMember, secretMember, username);
    }

    @Then("the secret and rejected secret values appear in no persisted value, log, token, or response")
    public void secretValuesAreNotExposed() throws Exception {
        harness.assertNoSecretExposure();
    }

    @Then(
            "the response contains one bearer access token with header {string}, {string}, and an"
                    + " opaque random key-version {string}")
    public void responseContainsProfiledBearerToken(
            String algorithm, String tokenType, String keyId) throws Exception {
        harness.assertProfiledBearerToken(algorithm, tokenType, keyId);
    }

    @Then("the token claim {string} is {string}")
    public void tokenClaimIs(String claim, String expectedValue) throws Exception {
        harness.assertTokenClaim(claim, expectedValue);
    }

    @Then(
            "{string} is an integer, {string} equals {string}, and {string} is exactly {int} minutes"
                    + " after {string}")
    public void tokenTimeClaimsAreBounded(
            String issuedAt,
            String notBefore,
            String equalIssuedAt,
            String expiresAt,
            int lifetimeMinutes,
            String lifetimeStart) throws Exception {
        harness.assertTokenTimes(
                issuedAt, notBefore, equalIssuedAt, expiresAt, lifetimeMinutes, lifetimeStart);
    }

    @Then("{string} is random with at least {int} bits of entropy")
    public void claimHasMinimumEntropy(String claim, int minimumBits) throws Exception {
        harness.assertClaimEntropy(claim, minimumBits);
    }

    @Then("the token contains no role or permission grant")
    public void tokenContainsNoAuthorizationGrant() throws Exception {
        harness.assertNoAuthorizationGrant();
    }

    @Then(
            "the successful HTTP response has media type {string} and represents the"
                    + " credential-exchange result as HAL")
    public void successfulExchangeResponseIsHal(String mediaType) {
        harness.assertSuccessfulExchangeHal(mediaType);
    }

    @When(
            "two actual JSON exchanges from direct remote IP address {string} supply the same wrong"
                    + " password in the {string} member, one for {string} and one for unknown"
                    + " username {string}")
    public void knownAndUnknownUsersSupplySameWrongPassword(
            String remoteAddress,
            String secretMember,
            String knownUsername,
            String unknownUsername) {
        harness.exchangeKnownAndUnknownWrong(
                remoteAddress, secretMember, knownUsername, unknownUsername);
    }

    @Then(
            "both actual HTTP responses are indistinguishable generic {int} responses in status,"
                    + " headers, media type, body shape, and body content")
    public void failedResponsesAreIndistinguishable(int status) {
        harness.assertIndistinguishableFailures(status);
    }

    @Then("the known username is checked by an Argon2id verification against its stored PHC credential")
    public void knownUsernameUsesStoredCredentialVerification() {
        harness.assertKnownVerification();
    }

    @Then("the unknown username triggers a dummy Argon2id verification with the same accepted cost profile")
    public void unknownUsernameUsesDummyCredentialVerification() {
        harness.assertDummyVerification();
    }

    @When(
            "five wrong-password exchanges for exact case-sensitive username {string} arrive within"
                    + " a rolling {int}-minute window from direct remote addresses {string} and"
                    + " {string}, which identify the same canonical IP address")
    public void wrongPasswordsArriveFromEquivalentIpAddresses(
            String username,
            int windowMinutes,
            String firstAddress,
            String equivalentAddress) {
        harness.sendFiveCanonicalPairFailures(
                username, windowMinutes, firstAddress, equivalentAddress);
    }

    @When("every exchange carries different spoofed {string} and {string} client addresses")
    public void exchangesCarrySpoofedForwardingAddresses(
            String forwardedHeader, String xForwardedForHeader) {
        harness.assertSpoofingWasIgnored(forwardedHeader, xForwardedForHeader);
    }

    @Then(
            "all five responses are generic {int} responses and consume the allowance for the one"
                    + " exact pair \\({string}, {string}\\)")
    public void failuresConsumeOneExactPairAllowance(
            int status, String remoteAddress, String username) throws Exception {
        harness.assertFiveFailuresConsumedPair(status, remoteAddress, username);
    }

    @Then(
            "failures for username {string} or canonical direct remote IP address {string} are"
                    + " counted only for their independent exact pairs")
    public void failuresUseIndependentExactPairs(String username, String remoteAddress)
            throws Exception {
        harness.assertIndependentPairs(username, remoteAddress);
    }

    @When(
            "the durable limiter store is closed, all in-memory limiter state is discarded, and the"
                    + " store is independently reopened before another exchange for \\({string},"
                    + " {string}\\)")
    public void limiterStoreIsIndependentlyReopened(String remoteAddress, String username) {
        harness.reopenLimiter(remoteAddress, username);
    }

    @Then(
            "the sixth and every later attempt for that pair receives the same generic {int} response"
                    + " until the oldest counted failure leaves the rolling window")
    public void limitedAttemptsReceiveGenericResponse(int status) {
        harness.assertSixthAndLaterLimited(status);
    }

    @Then(
            "each generic {int} has a {string} header denoting the remaining delay until that oldest"
                    + " failure leaves the window")
    public void limitedResponseHasRemainingDelayHeader(int status, String header) {
        harness.assertRetryAfter(status, header);
    }

    @Then("neither reopening the store nor changing a forwarded address resets or partitions the direct-address pair")
    public void durableDirectAddressPairIsNotResetOrPartitioned() {
        harness.assertReopenAndForwardingDidNotPartition();
    }

    @When(
            "exact pair \\({string}, {string}\\) has four counted failures and then supplies the valid"
                    + " credential before reaching its limit")
    public void exactPairAuthenticatesBeforeLimit(String remoteAddress, String username) {
        harness.authenticatePairAfterFourFailures(remoteAddress, username);
    }

    @Then(
            "authentication succeeds and durably clears only the failures for pair \\({string},"
                    + " {string}\\)")
    public void authenticationClearsOnlyExactPair(String remoteAddress, String username)
            throws Exception {
        harness.assertSuccessClearsOnlyPair(remoteAddress, username);
    }

    @Then(
            "neither the valid nor a rejected secret is copied from the inbound JSON into a URI,"
                    + " HTTP header, HAL link, persisted value, log, token, or response")
    public void inboundSecretsAreNotCopiedToOutputs() throws Exception {
        harness.assertInboundSecretsNotCopied();
    }

    @Then(
            "the exchange creates or accepts no {string}, authentication cookie, refresh token, or"
                    + " server-side bearer-token session")
    public void exchangeCreatesNoServerSideSession(String sessionType) {
        harness.assertNoSessionState(sessionType);
    }

    @Then("the installation exposes no OAuth authorization, token, browser-login, callback, or OpenID Provider endpoint")
    public void installationExposesNoAlternateLoginEndpoints() {
        harness.assertNoOAuthEndpoints();
    }
}
