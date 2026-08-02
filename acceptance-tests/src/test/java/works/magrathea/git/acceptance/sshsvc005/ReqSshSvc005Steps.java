package works.magrathea.git.acceptance.sshsvc005;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused glue for the runner-neutral REQ-SSH-SVC-005 scenario. */
public final class ReqSshSvc005Steps {

    private RealRestrictedSshGitAcceptanceHarness harness;

    @Before("@REQ-SSH-SVC-005")
    public void createProductionSshEnvironment() throws Exception {
        harness = new RealRestrictedSshGitAcceptanceHarness();
    }

    @After("@REQ-SSH-SVC-005")
    public void closeProductionSshEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("owner-only installation data contains the empty ungoverned repository {string} provisioned for writer principal {string}")
    public void provisionOwnerOnlyRepository(String repositoryPath, String principal) throws Exception {
        harness.provisionOwnerOnlyRepository(repositoryPath, principal);
    }

    @Given("that data contains an active key for {string}, exact direct {string} and {string} grants, and a persistent SSH host key")
    public void verifyProvisionedIdentityPermissionsAndHostKey(
            String principal, String readPermission, String pushPermission) throws Exception {
        harness.verifyProvisionedIdentityPermissionsAndHostKey(
                principal, readPermission, pushPermission);
    }

    @Given("the SSH endpoint is configured to bind to {string} and advertise {string}")
    public void configureEndpoint(String bindAddress, String advertisedAddress) throws Exception {
        harness.configureEndpoint(bindAddress, advertisedAddress);
    }

    @Given("two clean client workspaces use a standard external Git CLI with a private key whose public key is active for principal {string}")
    public void configureExternalGitClients(String principal) throws Exception {
        harness.configureExternalGitClients(principal);
    }

    @Given("each client connects with the fixed transport username {string}")
    public void requireFixedTransportUsername(String username) {
        harness.requireFixedTransportUsername(username);
    }

    @Given("each client enables strict known-host verification for {string} using the persistent host-key fingerprint")
    public void configureStrictKnownHost(String address) throws Exception {
        harness.configureStrictKnownHost(address);
    }

    @When("the application starts against that installation data")
    public void startApplication() {
        harness.startApplication();
    }

    @Then("a real restricted SSH socket listens at the configured bind address")
    public void requireRealRestrictedSocket() throws Exception {
        harness.requireRealRestrictedSocket();
    }

    @Then("the exact advertised clone URI is {string}")
    public void requireAdvertisedCloneUri(String expectedUri) {
        harness.requireAdvertisedCloneUri(expectedUri);
    }

    @When("the first client clones the empty repository from that advertised URI")
    public void firstClientClonesEmptyRepository() throws Exception {
        harness.firstClientClonesEmptyRepository();
    }

    @When("the first client creates commit {string} on {string} and pushes only {string}")
    public void firstClientCommitsAndPushes(
            String message, String branch, String refName) throws Exception {
        harness.firstClientCommitsAndPushes(message, branch, refName);
    }

    @Then("the push succeeds and {string} identifies that commit")
    public void requireFirstPush(String refName) throws Exception {
        harness.requireFirstPush(refName);
    }

    @When("the second client clones from the same advertised URI")
    public void secondClientClones() throws Exception {
        harness.secondClientClones();
    }

    @Then("its {string} branch contains commit {string}")
    public void requireSecondClone(String branch, String message) throws Exception {
        harness.requireSecondClone(branch, message);
    }

    @When("the first client creates descendant commit {string} and again pushes only {string}")
    public void firstClientPushesDescendant(String message, String refName) throws Exception {
        harness.firstClientPushesDescendant(message, refName);
    }

    @When("the second client executes {string}")
    public void secondClientExecutes(String command) throws Exception {
        harness.secondClientExecutes(command);
    }

    @Then("the second client fast-forwards to commit {string}")
    public void requireFastForward(String message) throws Exception {
        harness.requireFastForward(message);
    }

    @Then("every repository read checks {string}'s current direct {string} grant by stable repository UUID")
    public void requireCurrentDirectReadChecks(String principal, String permission) {
        harness.requireCurrentDirectReadChecks(principal, permission);
    }

    @Then("every push checks {string}'s current direct {string} grant by stable repository UUID")
    public void requireCurrentDirectPushChecks(String principal, String permission) {
        harness.requireCurrentDirectPushChecks(principal, permission);
    }

    @Then("no governance profile, binding, metadata, or repository governance state is queried during startup or Git operations")
    public void requireZeroGovernanceQueries() throws Exception {
        harness.requireZeroGovernanceQueries();
    }

    @Then("every client operation crosses the advertised TCP and SSH socket without direct access to the server data")
    public void requireSocketIsolation() throws Exception {
        harness.requireSocketIsolation();
    }

    @Then("the Git sessions expose neither a shell nor a server filesystem path")
    public void requireRestrictedSurface() throws Exception {
        harness.requireRestrictedSurface();
    }
}
