package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Isolated Cucumber wiring for the authoritative REQ-AUTH-004 scenario outline. */
public final class OidcBearerAdmissionSteps {

    private final OidcBearerAdmissionAcceptanceHarness harness =
            new OidcBearerAdmissionAcceptanceHarness();

    @After("@REQ-AUTH-004")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("{string} mode trusts exact issuer {string} and audience {string}")
    public void oidcModeTrustsExactIssuerAndAudience(
            String mode, String issuer, String audience) throws Exception {
        harness.configureOidc(mode, issuer, audience);
    }

    @Given(
            "its allowed asymmetric algorithms are {string}, maximum access-token lifetime is {int}"
                    + " minutes, and clock skew is {int} seconds")
    public void allowedAlgorithmsLifetimeAndSkew(
            String algorithms, int lifetimeMinutes, int skewSeconds) {
        harness.configureTokenProfile(algorithms, lifetimeMinutes, skewSeconds);
    }

    @Given(
            "a real HTTPS issuer endpoint presents a certificate accepted by the configured trust"
                    + " store, serves metadata whose exact {string} is {string}, and identifies its"
                    + " HTTPS issuer-owned JWKS location")
    public void realHttpsIssuerEndpoint(
            String issuerMember, String metadataIssuer) throws Exception {
        harness.startTrustedHttpsIssuer(issuerMember, metadataIssuer);
    }

    @Given(
            "the production issuer client limits each metadata or JWKS exchange to a {int}-second"
                    + " connect, a {int}-second response, and a {int}-KiB decoded body")
    public void boundedIssuerExchanges(
            int connectSeconds, int responseSeconds, int bodyKibibytes) {
        harness.requireBoundedIssuerExchanges(
                connectSeconds, responseSeconds, bodyKibibytes);
    }

    @Given(
            "metadata and JWKS cache entries expire no later than {int} minutes, stale entries are"
                    + " not used after expiry, and an unknown {string} can cause at most one refresh"
                    + " per request and one refresh per issuer in {int} seconds")
    public void boundedIssuerCaches(
            int expiryMinutes, String keyIdMember, int refreshWindowSeconds) {
        harness.requireBoundedIssuerCaches(
                expiryMinutes, keyIdMember, refreshWindowSeconds);
    }

    @Given(
            "every metadata and JWKS value used by this outline is acquired by the production client"
                    + " through those real trusted HTTPS exchanges; test-only direct key or decoder"
                    + " injection is not evidence")
    public void productionClientMustAcquireIssuerMaterial() throws Exception {
        harness.requireProductionHttpsAcquisition();
    }

    @Given(
            "current durable binding \\({string}, {string} using U+00C5) is active and maps to"
                    + " immutable local principal {string}")
    public void activeDurableBinding(
            String issuer, String subject, String principalId) throws Exception {
        harness.installDurableBinding(issuer, subject, principalId, true);
    }

    @Given(
            "current durable binding \\({string}, {string}) exists but is inactive")
    public void inactiveDurableBinding(String issuer, String subject) throws Exception {
        harness.installDurableBinding(issuer, subject, null, false);
    }

    @When(
            "^for (.+), each token described by (.+) is sent as \"Authorization: Bearer"
                    + " <compact-token>\" on a real live-socket HTTP GET to \"([^\"]+)\" through"
                    + " the production WebFlux listener$")
    public void sendTokenVariations(
            String caseGroup, String tokenVariation, String path) {
        harness.sendTokenVariations(caseGroup, tokenVariation, path);
    }

    @Then(
            "all five requests are admitted as principal {string} and only then proceed to current"
                    + " authorization")
    public void acceptedProfilesAreAdmitted(String principalId) {
        harness.assertAcceptedProfiles(principalId);
    }

    @Then(
            "every request receives the generic {int}, no alternate pair resolves, and no principal,"
                    + " binding, or grant is created or changed")
    public void exactBindingFailuresAreGeneric(
            int status) {
        harness.assertExactBindingFailures(status);
    }

    @Then("every request receives the generic {int} before binding resolution")
    public void invalidTokensFailBeforeBindingResolution(int status) {
        harness.assertInvalidTokensFailBeforeBindingResolution(status);
    }

    @Then(
            "the request receives the generic {int} after exactly one bounded real HTTPS refresh of"
                    + " the configured issuer JWKS, with zero requests to either token-provided trap"
                    + " endpoint")
    public void unknownKeyRefreshIsBounded(int status) {
        harness.assertUnknownKeyRefreshIsBounded(status);
    }

    @Then(
            "only a signed RFC 9068 access token with exact {string} value {string} or {string} is"
                    + " eligible for admission")
    public void onlyRfc9068TokenTypesAreEligible(
            String typeMember, String shortType, String mediaType) {
        harness.assertRfc9068Types(typeMember, shortType, mediaType);
    }

    @Then(
            "eligible claims include present {string}, {string}, {string}, {string}, {string},"
                    + " {string}, and {string} values, with {string} and {string} each a nonempty"
                    + " string")
    public void eligibleClaimsAreRequired(
            String issuer,
            String subject,
            String audience,
            String expiry,
            String clientId,
            String issuedAt,
            String tokenId,
            String nonemptyClientId,
            String nonemptyTokenId) {
        harness.assertRequiredClaims(
                issuer,
                subject,
                audience,
                expiry,
                clientId,
                issuedAt,
                tokenId,
                nonemptyClientId,
                nonemptyTokenId);
    }

    @Then(
            "eligibility requires the exact issuer and expected audience, an allowed asymmetric"
                    + " algorithm and a currently verifiable key from the configured issuer JWKS,"
                    + " {string} no more than {int} seconds in the future, and a positive {string}"
                    + " minus {string} no greater than {int} minutes")
    public void eligibilityRequiresTrustedProfile(
            String issuedAt,
            int futureSkewSeconds,
            String expiry,
            String lifetimeStart,
            int lifetimeMinutes) {
        harness.assertTrustedProfile(
                issuedAt, futureSkewSeconds, expiry, lifetimeStart, lifetimeMinutes);
    }

    @Then(
            "a token is expired only when the validation instant is more than {int} seconds after"
                    + " {string}")
    public void expiryUsesConfiguredSkew(int skewSeconds, String expiry) {
        harness.assertExpirySkew(skewSeconds, expiry);
    }

    @Then(
            "only after token validation, the decoded exact \\({string}, {string}) pair resolves"
                    + " through the current durable binding store to an active immutable local"
                    + " principal before current server authorization")
    public void bindingResolvesOnlyAfterValidation(String issuer, String subject) {
        harness.assertBindingResolutionOrder(issuer, subject);
    }

    @Then(
            "binding lookup compares exact case-sensitive Unicode scalar sequences without case"
                    + " folding, URI normalization, or Unicode normalization")
    public void bindingLookupIsExactUnicode() {
        harness.assertExactUnicodeBindingLookup();
    }

    @Then(
            "no principal, binding, or grant is linked, provisioned, or inferred from {string} alone,"
                    + " username, email, display name, group, role, scope, or entitlement")
    public void noIdentityInference(String subject) {
        harness.assertNoIdentityInference(subject);
    }

    @Then(
            "{string} mode creates no LOCAL password, bootstrap, or signing-token route; session or"
                    + " cookie security context; OAuth client login; or authority derived from"
                    + " token claims")
    public void oidcModeIsCompletelyIsolated(String mode) {
        harness.assertOidcIsolation(mode);
    }

    @Then(
            "every invalid token fails closed with the same generic {int} and standards-compliant"
                    + " {string} challenge, while every valid token with an unmapped or inactive"
                    + " exact pair receives the same generic {int} as no global API admission")
    public void failuresAreGeneric(
            int unauthorized,
            String challengeHeader,
            int forbidden) {
        harness.assertGenericFailures(unauthorized, challengeHeader, forbidden);
    }

    @Then(
            "any unknown {string} refresh uses only the bounded configured-issuer metadata and JWKS"
                    + " location, and a token-provided {string} or {string} trap endpoint is never"
                    + " contacted")
    public void unknownKeyIgnoresTokenUrls(
            String keyId, String keySetUrl, String certificateUrl) {
        harness.assertUnknownKeyIgnoresTokenUrls(keyId, keySetUrl, certificateUrl);
    }
}
