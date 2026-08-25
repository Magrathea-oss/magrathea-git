package works.magrathea.git.reqrepo005.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-005 online VANILLA completion. */
public final class OnlineVanillaRepositoryCompletionSteps {

    private final OnlineVanillaRepositoryCompletionHarness harness =
            new OnlineVanillaRepositoryCompletionHarness();

    @After("@REQ-REPO-005")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("REQ-SQLITE-011 has committed one exact online VANILLA Repository creation INTENT with these frozen request and result facts")
    public void reqSqlite011CommittedExactIntent(DataTable facts) throws Exception {
        harness.commitExactIntent(facts);
    }

    @Given("that begin commit contains exactly this creation-specific current state")
    public void beginCommitContainsExactCurrentState(DataTable state) throws Exception {
        harness.requireExactBeginState(state);
    }

    @Given("UUID-addressed hosted storage for RepositoryId {string} is exactly the established directory {string} under the configured hosted-storage root, derived as URL-safe Base64 without padding of the RepositoryId UUID text plus {string}")
    public void hostedStorageUsesEstablishedDerivedAddress(
            String repositoryId,
            String directoryName,
            String suffix) {
        harness.establishHostedStorageAddress(repositoryId, directoryName, suffix);
    }

    @Given("that established derived hosted Git directory is initially absent")
    public void establishedHostedDirectoryIsInitiallyAbsent() {
        harness.requireEstablishedHostedDirectoryInitiallyAbsent();
    }

    @When("the online VANILLA completion process loads that exact INTENT and frozen result by its canonical idempotency key")
    public void completeOnlineVanillaCreation() {
        harness.complete();
    }

    @Then("principal {string} is reauthorized for {string} against current stable parent GroupId {string} immediately before any hosted-Git mutation")
    public void principalIsReauthorizedBeforeGit(
            String principalId, String capability, String parentGroupId) {
        harness.requireAuthorizationBeforeGit(principalId, capability, parentGroupId);
    }

    @Then("the Namespace-owned Git anti-corruption layer passes only RepositoryId {string} to the real JGit adapter bounded to its configured hosted-storage root")
    public void gitAclPassesOnlyRepositoryId(String repositoryId) {
        harness.requireGitAclInput(repositoryId);
    }

    @Then("no route, principal, grant, or governance-profile fact crosses that boundary or enters hosted storage")
    public void noNamespaceOrGovernanceFactsCrossGitBoundary() {
        harness.requireNoForbiddenGitFacts();
    }

    @Then("that adapter idempotently provisions and verifies exactly this compatible hosted repository")
    public void adapterProvisionsAndVerifiesCompatibleRepository(DataTable properties)
            throws Exception {
        harness.requireCompatibleEmptyHostedRepository(properties);
    }

    @Then("the configured hosted-storage root contains only derived directory {string} for that RepositoryId, with neither raw UUID directory {string} nor any second directory")
    public void hostedRootContainsOnlyEstablishedDerivedDirectory(
            String directoryName,
            String rawRepositoryId) throws Exception {
        harness.requireOnlyEstablishedHostedDirectory(directoryName, rawRepositoryId);
    }

    @Then("the trusted storage verification returned by that adapter carries exactly RepositoryId {string}")
    public void trustedVerificationCarriesRepositoryId(String repositoryId) {
        harness.requireTrustedVerification(repositoryId);
    }

    @Then("after storage verification, principal {string} is reauthorized again for {string} against the same current stable parent GroupId immediately before catalog completion")
    public void principalIsReauthorizedBeforeCompletion(
            String principalId, String capability) {
        harness.requireAuthorizationBeforeCompletion(principalId, capability);
    }

    @Then("one short SQLite writer transaction reloads and matches exactly this completion evidence")
    public void transactionReloadsExactCompletionEvidence(DataTable evidence)
            throws Exception {
        harness.requireExactCompletionEvidence(evidence);
    }

    @Then("only after every match that transaction constructs this complete RepositoryReadinessVerification")
    public void transactionConstructsCompleteReadinessVerification(DataTable verification) {
        harness.requireCompleteReadinessVerification(verification);
    }

    @Then("the transaction executes the Repository aggregate's RECOVERY_REQUIRED-to-READY domain transition with that verification")
    public void transactionExecutesReadyTransition() {
        harness.requireReadyTransition();
    }

    @Then("only while the WAL still has status {string}, the exact frozen fingerprint, and revision {long}, that transaction atomically commits this exact state")
    public void transactionConditionallyCommitsReady(
            String status, long revision, DataTable changes) throws Exception {
        harness.requireConditionalAtomicCommit(status, revision, changes);
    }

    @Then("no creation result is emitted before that transaction commits")
    public void noResultBeforeCommit() {
        harness.requireNoPreCommitResult();
    }

    @Then("only after the commit exactly one result with outcome {string} is emitted with the same RepositoryId, parent GroupId, exact RepositoryName, RepositoryKind, and canonical route")
    public void oneReadyResultIsEmitted(String outcome) {
        harness.requireOnePostCommitResult(outcome);
    }

    @Then("after that READY result the existing LocalBareHostedRepositoryReadAdapter resolves RepositoryId {string} to that same derived {string} repository, where a bounded history read of unborn {string} fails with typed reason {string} rather than {string}")
    public void hostedReadAdapterReusesEstablishedDirectory(
            String repositoryId,
            String suffix,
            String exactRef,
            String requiredReason,
            String forbiddenReason) throws Exception {
        harness.requireReadAdapterCompatibility(
                repositoryId, suffix, exactRef, requiredReason, forbiddenReason);
    }

    @Then("the existing LocalBareSshGitProtocolAdapter opens upload-pack for that same RepositoryId and completes successfully when client input is only the Git flush packet {string}")
    public void sshUploadPackReusesEstablishedDirectory(String flushPacket) throws Exception {
        harness.requireSshUploadPackCompatibility(flushPacket);
    }

    @Then("neither compatibility check provisions storage, and afterward the configured hosted-storage root still contains only derived directory {string}")
    public void compatibilityChecksDoNotProvision(String directoryName) throws Exception {
        harness.requireCompatibilityChecksDidNotProvision(directoryName);
    }

    @Then("no governance metadata, SSH-key mapping, catalog_repository row, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning row is created or changed")
    public void noExcludedStateIsChanged() throws Exception {
        harness.requireNoExcludedStateChange();
    }

    @Then("fixed transport username assignment, clone URI publication, REST exposure, and full SSH-listener end-to-end validation remain later requirements and are not inferred from this completion")
    public void laterRequirementsRemainExcluded() {
        harness.requireLaterRequirementsExcluded();
    }
}
