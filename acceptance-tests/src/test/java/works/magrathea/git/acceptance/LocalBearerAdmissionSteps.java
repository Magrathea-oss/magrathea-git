package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Isolated Cucumber wiring for the authoritative REQ-AUTH-003 scenario outline. */
public final class LocalBearerAdmissionSteps {

    private final LocalBearerAdmissionAcceptanceHarness harness =
            new LocalBearerAdmissionAcceptanceHarness();

    @After("@REQ-AUTH-003")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @After("@REQ-AUTH-006")
    public void closeRepositoryDetailHarness() throws Exception {
        harness.close();
    }

    @Given("{string} mode is configured for installation {string}")
    public void localModeIsConfiguredForInstallation(String mode, String installationId)
            throws Exception {
        harness.configureLocalInstallation(mode, installationId);
    }

    @Given("its immutable local administrator principal is {string}")
    public void immutableLocalAdministratorPrincipalIs(String principalId) {
        harness.installImmutableAdministrator(principalId);
    }

    @Given(
            "the local access-token profile requires exactly header member set {string} and no"
                    + " other header member, with a trusted ES256 signature under the current"
                    + " opaque {string} and exact type {string}")
    public void localTokenProfileRequiresExactHeaderSetAndTrustedSignature(
            String headerMemberSet, String keyId, String tokenType) {
        harness.requireExactHeaderAndTrustedSignatureProfile(
                headerMemberSet, keyId, tokenType);
    }

    @Given(
            "it requires exactly claim member set {string} and no other claim member, with the"
                    + " exact installation issuer, administrator subject, and installation API"
                    + " audience")
    public void localTokenProfileRequiresExactClaimSet(String claimMemberSet) {
        harness.requireExactClaimProfile(claimMemberSet);
    }

    @Given(
            "{string} is a canonical unpadded base64url value that decodes to at least {int} bytes,"
                    + " while issuance randomness remains REQ-AUTH-002 behavior")
    public void tokenIdRequiresCanonicalUnpaddedBase64Url(String tokenId, int minimumBytes) {
        harness.requireCanonicalTokenIdProfile(tokenId, minimumBytes);
    }

    @Given(
            "{string} and {string} may not be more than the configured {int} seconds in the future,"
                    + " {string} equals {string}, {string} is exactly {int} minutes after {string},"
                    + " and the token contains no role or permission grant")
    public void localTokenProfileRequiresExactTimesAndNoGrant(
            String issuedAt,
            String notBefore,
            int futureSkewSeconds,
            String equalNotBefore,
            String equalIssuedAt,
            String expiresAt,
            int lifetimeMinutes,
            String lifetimeStart) {
        harness.requireTimeAndGrantProfile(
                issuedAt,
                notBefore,
                futureSkewSeconds,
                equalNotBefore,
                equalIssuedAt,
                expiresAt,
                lifetimeMinutes,
                lifetimeStart);
    }

    @Given("{string} mode has no persistent security context from a prior request")
    public void localModeHasNoPersistentSecurityContext(String mode) {
        harness.assertNoPriorPersistentSecurityContext(mode);
    }

    @Given(
            "an anonymous real production WebFlux HTTP GET request to {string} with no Authorization"
                    + " header, {string} query parameter, or {string} cookie remains REQ-AUTH-002"
                    + " discovery behavior and does not invoke this credential-presentation"
                    + " boundary")
    public void anonymousProductionGetRemainsDiscovery(
            String path, String queryParameter, String cookieName) {
        harness.assertAnonymousDiscovery(path, queryParameter, cookieName);
    }

    @When(
            "^a real production WebFlux HTTP GET request to \"([^\"]+)\" presents (.+) through"
                    + " (.+)$")
    public void productionGetPresentsCredential(
            String path, String credential, String carrier) {
        harness.presentCredential(path, credential, carrier);
    }

    @Then("that credential presentation invokes local bearer admission rather than anonymous discovery")
    public void credentialPresentationInvokesLocalBearerAdmission() {
        harness.assertLocalBearerAdmissionInvoked();
    }

    @Then("^the request is (admitted for current authorization|rejected before principal admission)$")
    public void requestHasOutcome(String outcome) {
        harness.assertOutcome(outcome);
    }

    @Then(
            "only an admitted bearer resolves immutable local principal {string} before current"
                    + " server authorization")
    public void onlyAdmittedBearerResolvesPrincipal(String principalId) {
        harness.assertPrincipalResolutionBoundary(principalId);
    }

    @Then(
            "a rejected request fails closed with a generic {int} and a standards-compliant"
                    + " {string} challenge")
    public void rejectedRequestFailsClosedWithChallenge(int status, String headerName) {
        harness.assertRejectedChallenge(status, headerName);
    }

    @Then(
            "no {string}, authentication cookie, refresh token, query token, server bearer-token"
                    + " session, or alternate authentication path is created or accepted")
    public void noAlternateAuthenticationStateOrPath(String sessionType) {
        harness.assertNoAlternateAuthenticationState(sessionType);
    }

    // ---------------------------------------------------------------------
    // REQ-AUTH-006: the repository-detail route must be authenticated-and-exposed
    // through the real LOCAL security filter chain, not swallowed by denyAll.
    // ---------------------------------------------------------------------

    @Given(
            "^an anonymous real production WebFlux HTTP GET request to \"([^\"]+)\" for the"
                    + " repository-detail route is sent$")
    public void anonymousRepositoryDetailGetIsSent(String path) {
        harness.probeAnonymousRepositoryDetail(path);
    }

    @Then("^that repository-detail route requires authentication and returns the generic 401"
            + " bearer challenge$")
    public void repositoryDetailRouteRequiresAuthentication() {
        harness.assertAnonymousRepositoryDetailRequiresAuthentication();
    }

    @When("^the admitted local administrator requests that repository-detail route with a"
            + " current valid bearer$")
    public void admittedLocalAdministratorRequestsRepositoryDetail() {
        harness.probeAdmittedRepositoryDetail();
    }

    @Then("^the repository-detail route is authenticated-and-exposed and reaches the repository"
            + " handler rather than the deny-all boundary$")
    public void repositoryDetailRouteAuthenticatedAndExposed() {
        harness.assertRepositoryDetailAuthenticatedAndExposed();
    }
}
