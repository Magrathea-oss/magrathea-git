package works.magrathea.git.reqsshsvc008.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused glue for the REQ-SSH-SVC-008 authoritative real-listener clone scenario. */
public final class ReqSshSvc008Steps {

    private OnlineReadyRealSshCloneAcceptanceHarness harness;

    @Before("@REQ-SSH-SVC-008")
    public void createOnlineReadyCloneEnvironment() throws Exception {
        harness = new OnlineReadyRealSshCloneAcceptanceHarness();
    }

    @After("@REQ-SSH-SVC-008")
    public void closeOnlineReadyCloneEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("a fresh installation data directory is readable, writable, and searchable only by its operating-system owner")
    public void prepareFreshOwnerOnlyInstallation() throws Exception {
        harness.prepareFreshOwnerOnlyInstallation();
    }

    @Given("the production online creation path specified by REQ-SQLITE-011 followed by the production completion path specified by REQ-REPO-005 has created exactly one Repository with these facts")
    public void createOnlineReadyRepository(DataTable facts) throws Exception {
        harness.createOnlineReadyRepository(facts);
    }

    @Given("the administrator could create it only with the current creation grant for that stable parent group")
    public void requireExactCreationGrantBoundary() throws Exception {
        harness.requireExactCreationGrantBoundary();
    }

    @Given("namespace_repository_catalog contains exactly that complete authoritative Repository row")
    public void requireAuthoritativeRepositoryRow() throws Exception {
        harness.requireAuthoritativeRepositoryRow();
    }

    @Given("vanilla_repository_creation_wal contains its exact frozen request and result with status {string}, result RepositoryState {string}, contract version {int}, revision {long}, and SQL NULL blocked reason")
    public void requireExactCompletionWal(
            String status,
            String repositoryState,
            int contractVersion,
            long revision) throws Exception {
        harness.requireExactCompletionWal(status, repositoryState, contractVersion, revision);
    }

    @Given("current_repository_permission_grant contains exactly these current direct grants for that RepositoryId")
    public void requireExactDirectGrants(DataTable grants) throws Exception {
        harness.requireExactDirectGrants(grants);
    }

    @Given("UUID-addressed hosted storage already contains only derived directory {string} under the configured hosted-storage root, exactly URL-safe Base64 without padding of the RepositoryId UUID text plus {string}")
    public void requireExactHostedStorageAddress(String directory, String suffix)
            throws Exception {
        harness.requireExactHostedStorageAddress(directory, suffix);
    }

    @Given("that existing directory is a non-symlink bare format-version-1 reftable repository with symbolic {string} targeting {string} and zero tenant refs and objects")
    public void requireEmptyExistingHostedRepository(String symbolicRef, String target)
            throws Exception {
        harness.requireEmptyExistingHostedRepository(symbolicRef, target);
    }

    @Given("catalog_repository and vanilla_repository_provisioning contain zero rows, and no governance profile, binding, metadata, or state exists")
    public void requireNoLegacyOrGovernanceState() throws Exception {
        harness.requireNoLegacyOrGovernanceState();
    }

    @Given("the former {string} storage root contains one distinct owner-only bare repository whose exact directory tree must be preserved")
    public void requireFormerRootFixture(String formerRoot) throws Exception {
        harness.requireFormerRootFixture(formerRoot);
    }

    @Given("both storage roots contain different owner-only receive-pack quarantine attempts and one exactly matching attempt")
    public void prepareQuarantineMigrationFixtures() throws Exception {
        harness.prepareQuarantineMigrationFixtures();
    }

    @Then("startup migrates the former {string} repository and merges the receive-pack quarantine subtrees into hosted storage, deduplicating only byte-identical same-name attempts while preserving every other path, byte, and mode before removing the former root")
    public void requireFormerRootMigration(String formerRoot) throws Exception {
        harness.requireFormerRootMigration(formerRoot);
    }

    @Given("accepted-key identity immutably maps the exact active public key from {string} to principal ID {string}")
    public void persistAcceptedActiveKey(String publicKeyFile, String principalId)
            throws Exception {
        harness.persistAcceptedActiveKey(publicKeyFile, principalId);
    }

    @Given("the installation data contains a persistent SSH host key")
    public void generatePersistentHostKey() throws Exception {
        harness.generatePersistentHostKey();
    }

    @Given("the restricted SSH listener is configured to bind and advertise the same captured available loopback endpoint")
    public void captureAndConfigureLoopbackEndpoint() throws Exception {
        harness.captureAndConfigureLoopbackEndpoint();
    }

    @Given("one isolated clean client workspace outside the installation data uses a standard external Git CLI with OpenSSH and the private key corresponding to {string}")
    public void configureExternalClient(String publicKeyFile) throws Exception {
        harness.configureExternalClient(publicKeyFile);
    }

    @Given("before cloning that isolated client deliberately configures {string} in its Git configuration and reads back exact value {string} as a negative control")
    public void configureClientDefaultBranch(String setting, String expectedValue)
            throws Exception {
        harness.configureClientDefaultBranch(setting, expectedValue);
    }

    @Given("that client uses fixed transport username {string} and pins the persistent host-key fingerprint for the captured endpoint with strict known-host verification")
    public void configureStrictSshTransport(String username) throws Exception {
        harness.configureStrictSshTransport(username);
    }

    @Given("no server data path, object alternate, or other direct access to the installation data or hosted-storage root is supplied to that client")
    public void requireClientIsolationBeforeStart() throws Exception {
        harness.requireClientIsolationBeforeStart();
    }

    @When("the application starts against that installation data")
    public void startApplication() throws Exception {
        harness.startApplication();
    }

    @Then("the real restricted SSH listener binds and advertises the captured loopback endpoint")
    public void requireRealRestrictedListener() throws Exception {
        harness.requireRealRestrictedListener();
    }

    @Then("the exact advertised clone URI uses scheme {string}, fixed username {string}, that endpoint, and URI path {string}")
    public void requireExactAdvertisedUri(String scheme, String username, String path) {
        harness.requireExactAdvertisedUri(scheme, username, path);
    }

    @When("the external client runs {string} from that exact advertised URI")
    public void cloneFromAdvertisedUri(String command) throws Exception {
        harness.cloneFromAdvertisedUri(command);
    }

    @Then("the exact clone invocation contains no {string} and no branch-selection option or per-invocation configuration that selects {string}")
    public void requireUnforcedCloneInvocation(String forbiddenOption, String branch)
            throws Exception {
        harness.requireUnforcedCloneInvocation(forbiddenOption, branch);
    }

    @Then("the standard Git\\/OpenSSH client requests Git protocol v2 by negotiating the exact SSH environment pair {string}")
    public void requireExactProtocolV2Negotiation(String environmentPair) throws Exception {
        harness.requireExactProtocolV2Negotiation(environmentPair);
    }

    @Then("the restricted listener passes only {string} to the Git protocol adapter and ignores other environment entries")
    public void captureRestrictedProtocolParameterEvidence(String protocolParameter)
            throws Exception {
        harness.captureRestrictedProtocolParameterEvidence(protocolParameter);
    }

    @Then("the clone crosses the advertised TCP socket and SSH transport and succeeds as an empty clone")
    public void requireExternalEmptyClone() throws Exception {
        harness.requireExternalEmptyClone();
    }

    @Then("public-key authentication identifies immutable principal ID {string} from the accepted active key")
    public void requirePublicKeyAuthentication(String principalId) throws Exception {
        harness.requirePublicKeyAuthentication(principalId);
    }

    @Then("restricted command parsing accepts only the complete request {string} for this clone")
    public void requireExactRestrictedCommand(String request) {
        harness.requireExactRestrictedCommand(request);
    }

    @Then("one query-only authoritative route snapshot derives canonical route {string} from the current parent route and exact RepositoryName, matches the complete {string} and {string} Repository row with its exact {string} and {string} WAL corroboration, and returns RepositoryId {string}")
    public void requireAuthoritativeRouteSnapshot(
            String route,
            String repositoryKind,
            String repositoryState,
            String walStatus,
            String walResultState,
            String repositoryId) throws Exception {
        harness.requireAuthoritativeRouteSnapshot(
                route,
                repositoryKind,
                repositoryState,
                walStatus,
                walResultState,
                repositoryId);
    }

    @Then("only after that unique resolution a separate fresh query-only current-permission lookup authorizes the principal's direct {string} grant by that exact RepositoryId")
    public void requireFreshDirectReadAuthorization(String permission) {
        harness.requireFreshDirectReadAuthorization(permission);
    }

    @Then("upload-pack opens only the already-established hosted repository for that RepositoryId without provisioning, repairing, or resolving any storage path supplied by the client")
    public void requireExistingOnlyUploadPack() throws Exception {
        harness.requireExistingOnlyUploadPack();
    }

    @Then("through that protocol-v2 session the listener advertises remote {string} as unborn with symref target {string}")
    public void captureProtocolV2UnbornAdvertisement(String symbolicRef, String target)
            throws Exception {
        harness.captureProtocolV2UnbornAdvertisement(symbolicRef, target);
    }

    @Then("runtime query evidence reports resolution source {string}, zero legacy route or identity claims, zero legacy selection or fallback, and zero governance queries")
    public void requireRuntimeQueryEvidence(String source) {
        harness.requireRuntimeQueryEvidence(source);
    }

    @Then("the local clone's symbolic {string} branch is {string}")
    public void requireLocalSymbolicHead(String symbolicRef, String branch) throws Exception {
        harness.requireLocalSymbolicHead(symbolicRef, branch);
    }

    @Then("no hook, fixture, or post-clone command rewrites the local symbolic {string}")
    public void requireNoPostCloneHeadRewrite(String symbolicRef) throws Exception {
        harness.requireNoPostCloneHeadRewrite(symbolicRef);
    }

    @Then("that {string} branch is selected despite the isolated client's verified {string} negative control, proving the server's protocol-v2 unborn {string} symref advertisement is authoritative")
    public void requireServerAuthoritativeDefaultBranch(
            String branch,
            String negativeControl,
            String symbolicRef) throws Exception {
        harness.requireServerAuthoritativeDefaultBranch(branch, negativeControl, symbolicRef);
    }

    @Then("the local clone's {string} points to the exact advertised clone URI")
    public void requireExactOrigin(String remote) throws Exception {
        harness.requireExactOrigin(remote);
    }

    @Then("the server repository remains unborn with symbolic {string} targeting {string} and zero tenant refs and objects")
    public void requireUnchangedUnbornServerRepository(String symbolicRef, String target)
            throws Exception {
        harness.requireUnchangedUnbornServerRepository(symbolicRef, target);
    }

    @Then("both migrated receive-pack quarantine attempts remain unchanged after the clone")
    public void requireQuarantineAttemptsUnchanged() throws Exception {
        harness.requireQuarantineAttemptsUnchanged();
    }

    @Then("the complete authoritative catalog, creation WAL, direct grants, accepted-key mapping, persistent host key, and hosted repository state remain unchanged")
    public void requireNamedDurableStateUnchanged() throws Exception {
        harness.requireNamedDurableStateUnchanged();
    }

    @Then("no SQLite write, hosted-storage mutation, receive-pack, shell, or server filesystem path disclosure occurs")
    public void requireNoMutationOrRestrictedSurfaceEscape() throws Exception {
        harness.requireNoMutationOrRestrictedSurfaceEscape();
    }

    @Then("push, process restart, REST behavior, and branch-listing or tag-listing API behavior remain outside this requirement")
    public void requireExcludedBehaviorRemainsOutside() {
        harness.requireExcludedBehaviorRemainsOutside();
    }
}
