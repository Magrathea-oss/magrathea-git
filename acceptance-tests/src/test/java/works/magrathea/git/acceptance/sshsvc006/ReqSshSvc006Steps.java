package works.magrathea.git.acceptance.sshsvc006;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused glue for the runner-neutral REQ-SSH-SVC-006 graceful-restart scenario. */
public final class ReqSshSvc006Steps {

    private GracefulRestartSshGitAcceptanceHarness harness;

    @Before("@REQ-SSH-SVC-006")
    public void createRestartEnvironment() throws Exception {
        harness = new GracefulRestartSshGitAcceptanceHarness();
    }

    @After("@REQ-SSH-SVC-006")
    public void closeRestartEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("the application is configured to bind to {string} and advertise {string}")
    public void configureApplication(String bindAddress, String advertisedAddress) throws Exception {
        harness.configureApplication(bindAddress, advertisedAddress);
    }

    @Given("it serves the ungoverned repository {string} from an owner-only persistent data volume")
    public void serveUngovernedRepository(String repositoryPath) throws Exception {
        harness.serveUngovernedRepository(repositoryPath);
    }

    @Given("that data volume contains the persistent SSH host key, canonical catalog mapping, active client key, and exact direct repository grants")
    public void verifyPersistentIdentityAndAuthorizationState() throws Exception {
        harness.verifyPersistentIdentityAndAuthorizationState();
    }

    @Given("two one-ref pushes have created commits {string} and {string} on {string}")
    public void createTwoOneRefPushes(
            String firstMessage, String secondMessage, String refName) throws Exception {
        harness.createTwoOneRefPushes(firstMessage, secondMessage, refName);
    }

    @Given("an external Git client pins the current host-key fingerprint with strict known-host verification and connects as {string} with the private key corresponding to the accepted public key for principal {string}")
    public void verifyPinnedExternalClient(String username, String principal) throws Exception {
        harness.verifyPinnedExternalClient(username, principal);
    }

    @Given("the host-key fingerprint, canonical path-to-UUID mapping, active key, exact direct permissions, and complete hosted ref and object inventories are captured")
    public void capturePersistentState() throws Exception {
        harness.capturePersistentState();
    }

    @When("the application stops gracefully")
    public void stopApplicationGracefully() throws Exception {
        harness.stopApplicationGracefully();
    }

    @When("a new application process starts against the same data volume with the same bind and advertised addresses")
    public void startNewApplicationProcess() throws Exception {
        harness.startNewApplicationProcess();
    }

    @Then("the host-key fingerprint is unchanged")
    public void requireUnchangedHostFingerprint() throws Exception {
        harness.requireUnchangedHostFingerprint();
    }

    @Then("canonical path {string} maps to the same repository UUID")
    public void requireUnchangedCanonicalMapping(String repositoryPath) throws Exception {
        harness.requireUnchangedCanonicalMapping(repositoryPath);
    }

    @Then("{string}'s active key and exact direct {string} and {string} grants are unchanged")
    public void requireUnchangedKeyAndGrants(
            String principal, String readPermission, String pushPermission) throws Exception {
        harness.requireUnchangedKeyAndGrants(principal, readPermission, pushPermission);
    }

    @Then("every hosted ref and object is identical to the captured inventories")
    public void requireUnchangedGitInventory() throws Exception {
        harness.requireUnchangedGitInventory();
    }

    @Then("no governance profile, binding, metadata, or repository governance state has been created or queried")
    public void requireNoGovernanceStateOrQueries() throws Exception {
        harness.requireNoGovernanceStateOrQueries();
    }

    @When("the same external Git client clones again from {string} without changing its strict known-host entry")
    public void cloneAfterRestart(String cloneUri) throws Exception {
        harness.cloneAfterRestart(cloneUri);
    }

    @Then("the new clone contains commit {string} on {string}")
    public void requirePostRestartClone(String message, String branch) throws Exception {
        harness.requirePostRestartClone(message, branch);
    }

    @When("that clone creates descendant commit {string} and pushes only {string}")
    public void pushAfterRestart(String message, String refName) throws Exception {
        harness.pushAfterRestart(message, refName);
    }

    @When("a workspace of that same external Git client retained from before the restart executes {string}")
    public void retainedWorkspacePulls(String command) throws Exception {
        harness.retainedWorkspacePulls(command);
    }

    @Then("the retained workspace fast-forwards to commit {string}")
    public void requireRetainedWorkspaceFastForward(String message) throws Exception {
        harness.requireRetainedWorkspaceFastForward(message);
    }

    @Then("the post-restart clone, pull, and push each use the unchanged host key, accepted public-key identity, and current direct repository grants")
    public void requirePostRestartSecurityEvidence() throws Exception {
        harness.requirePostRestartSecurityEvidence();
    }
}
