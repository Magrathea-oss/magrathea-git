package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Isolated Cucumber wiring for the authoritative REQ-AUTH-005 scenario. */
public final class LocalAdministratorRecoverySteps {

    private final LocalAdministratorRecoveryAcceptanceHarness harness =
            new LocalAdministratorRecoveryAcceptanceHarness();

    @After("@REQ-AUTH-005")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given(
            "the {string} service for owner-only, no-symlink data directory {string} is stopped")
    public void stoppedLocalService(String mode, String documentedDataDirectory) throws Exception {
        harness.prepareStoppedLocalInstallation(mode, documentedDataDirectory);
    }

    @Given(
            "exactly one local administrator has immutable principal ID {string}, exact"
                    + " case-sensitive username {string}, and a PHC credential for the old secret")
    public void initialLocalAdministrator(
            String principalId, String username) throws Exception {
        harness.installInitialAdministrator(principalId, username);
    }

    @Given(
            "that administrator has an outstanding otherwise-valid access token signed under the"
                    + " current predecessor {string}")
    public void outstandingPredecessorToken(String keyIdMember) throws Exception {
        harness.issueOutstandingPredecessorToken(keyIdMember);
    }

    @When(
            "the OS-local operator runs one of the packaged production dispatch paths: exact"
                    + " command {string} for TTY secret entry, or exact command {string} for stdin"
                    + " secret entry")
    public void runPackagedRecoveryCommand(String ttyCommand, String stdinCommand)
            throws Exception {
        harness.preparePackagedRecoveryCommand(ttyCommand, stdinCommand);
    }

    @When("supplies the replacement secret only through the selected TTY or stdin secret channel")
    public void supplyReplacementSecret() throws Exception {
        harness.executePackagedRecoveryThroughStdin();
    }

    @Then(
            "the operation proceeds only while the service is stopped and itself acquires and holds"
                    + " an exclusive owner-only, no-symlink installation lock for its complete"
                    + " execution")
    public void operationOwnsExclusiveLock() throws Exception {
        harness.assertStoppedServiceAndCompleteExclusiveLock();
    }

    @Then(
            "the replacement secret is never accepted from or copied into a command argument,"
                    + " environment variable, network request, log, response, or raw persisted"
                    + " value")
    public void replacementSecretRemainsInSecretChannel() throws Exception {
        harness.assertReplacementSecretConfinement();
    }

    @Then(
            "administrator and login records remain cardinality one with the same immutable"
                    + " principal ID and exact username, and their only changed field is the PHC"
                    + " credential")
    public void administratorIdentityRemainsStable() throws Exception {
        harness.assertOnlyCredentialChanged();
    }

    @Then(
            "the old PHC credential is replaced by one fresh Argon2id v19 PHC credential for the"
                    + " replacement secret with a random {int}-byte salt, {int}-byte output,"
                    + " {string}, {string}, and {string}")
    public void exactReplacementCredential(
            int saltBytes,
            int outputBytes,
            String memoryCost,
            String iterationCost,
            String parallelism) throws Exception {
        harness.assertExactReplacementCredential(
                saltBytes, outputBytes, memoryCost, iterationCost, parallelism);
    }

    @Then(
            "one freshly generated P-256 key pair usable only for ES256 and one freshly generated"
                    + " opaque random current {string} atomically replace the owner-only no-symlink"
                    + " signing material")
    public void atomicP256Replacement(String keyIdMember) throws Exception {
        harness.assertAtomicP256Replacement(keyIdMember);
    }

    @Then("the new current {string} differs from the predecessor {string}")
    public void currentKeyIdDiffers(String currentKeyId, String predecessorKeyId) {
        harness.assertKeyIdChanged(currentKeyId, predecessorKeyId);
    }

    @Then(
            "no predecessor private-key material, predecessor public verification key or file,"
                    + " key-history entry, or temporary replacement artifact remains in the"
                    + " installation")
    public void predecessorMaterialIsRemoved() throws Exception {
        harness.assertNoPredecessorMaterialRemains();
    }

    @Then(
            "exactly one durable recovery audit marker is committed with exact field set {string},"
                    + " a new UUID {string}, exact {string}, principal ID {string}, and an RFC 3339"
                    + " UTC {string} ending in {string}")
    public void exactRecoveryAuditMarker(
            String fieldSet,
            String eventId,
            String eventType,
            String principalId,
            String occurredAt,
            String utcSuffix) throws Exception {
        harness.assertExactAuditMarker(
                fieldSet, eventId, eventType, principalId, occurredAt, utcSuffix);
    }

    @Then(
            "the audit marker contains no old or replacement secret, PHC credential, private key,"
                    + " public key, or {string}")
    public void auditMarkerContainsNoSensitiveMaterial(String keyId) throws Exception {
        harness.assertAuditMarkerContainsNoSensitiveMaterial(keyId);
    }

    @Then(
            "no default, emergency, second administrator, network recovery path, or password-reset"
                    + " path is created")
    public void noAlternateRecoveryOrAdministrator() throws Exception {
        harness.assertNoAlternateRecoveryOrAdministrator();
    }

    @When(
            "an otherwise equivalent recovery execution is interrupted after its new signing key"
                    + " is activated but before its replacement credential and audit marker are"
                    + " committed")
    public void interruptRecoveryAfterKeyActivation() throws Exception {
        harness.interruptEquivalentRecoveryAfterKeyActivation();
    }

    @Then(
            "the incomplete installation fails closed before listener bind and cannot start until"
                    + " the same stopped-service OS-local recovery operation completes it")
    public void incompleteInstallationFailsClosedAndResumes() throws Exception {
        harness.assertInterruptedInstallationFailsClosedAndResumes();
    }

    @When(
            "a fresh production {string} runtime starts from the successfully recovered installation"
                    + " and receives the outstanding old token in an Authorization Bearer header on"
                    + " a real live-socket HTTP GET to {string}")
    public void presentOldTokenToRecoveredRuntime(String mode, String path) throws Exception {
        harness.presentOldTokenToRecoveredRuntime(mode, path);
    }

    @Then(
            "the response is the generic {int} with a standards-compliant {string} challenge and no"
                    + " indication that recovery or key replacement occurred")
    public void oldTokenIsRejectedGenerically(
            int status, String challengeHeader) {
        harness.assertOldTokenRejectedGenerically(status, challengeHeader);
    }

    @When(
            "a client discovers the local credential-exchange target through a real live-socket"
                    + " HTTP GET to {string}")
    public void discoverCredentialExchange(String path) throws Exception {
        harness.discoverCredentialExchange(path);
    }

    @When(
            "makes real live-socket JSON POST exchanges to that exact target with username"
                    + " {string}, first using the old secret and then the replacement secret")
    public void exchangeOldAndReplacementCredentials(String username) throws Exception {
        harness.exchangeOldAndReplacementCredentials(username);
    }

    @Then("the old credential receives the generic {int}")
    public void oldCredentialIsRejected(int status) {
        harness.assertOldCredentialRejected(status);
    }

    @Then(
            "the replacement credential succeeds and returns a bearer access token whose header"
                    + " uses ES256 and the new current opaque {string}")
    public void replacementCredentialReturnsCurrentToken(String keyIdMember) throws Exception {
        harness.assertReplacementCredentialReturnsCurrentToken(keyIdMember);
    }

    @Then(
            "production functional and annotated HTTP route mappings contain no recovery or"
                    + " password-reset route")
    public void noProductionRecoveryRouteMappings() {
        harness.assertNoRecoveryRouteMappings();
    }

    @Then(
            "method-appropriate live HTTP probes of recovery and password-reset candidate surfaces"
                    + " are indistinguishable from an unmapped control and leave the principal,"
                    + " credential, signing material, and audit marker unchanged")
    public void liveRecoveryRouteProbesAreUnmapped() throws Exception {
        harness.assertLiveRecoveryRouteProbesAreUnmappedAndNonMutating();
    }
}
