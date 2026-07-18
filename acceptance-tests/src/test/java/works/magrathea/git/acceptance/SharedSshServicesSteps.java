package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

public final class SharedSshServicesSteps {

    private SshGitServicesAcceptanceHarness harness;

    @Before(
            "@REQ-SSH-SVC-001 or @REQ-SSH-SVC-002 or @REQ-SSH-SVC-003 or @REQ-SSH-SVC-004")
    public void startSshServicesEnvironment() throws Exception {
        harness = new SshGitServicesAcceptanceHarness();
    }

    @After(
            "@REQ-SSH-SVC-001 or @REQ-SSH-SVC-002 or @REQ-SSH-SVC-003 or @REQ-SSH-SVC-004")
    public void stopSshServicesEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("SSH public-key authentication identified principal {string}")
    public void sshPublicKeyAuthenticationIdentifiedPrincipal(String principal) {
        harness.identifyPrincipal(principal);
    }

    @Given("{string} resolves to repository {string}")
    public void resolvesToRepository(String namespacePath, String repositoryId) throws Exception {
        harness.resolve(namespacePath, repositoryId);
    }

    @Given("{string} currently has read permission for repository {string}")
    public void currentlyHasReadPermission(String principal, String repositoryId) {
        harness.grantRead(principal, repositoryId);
    }

    @Given("{string} currently has push permission for repository {string}")
    public void currentlyHasPushPermission(String principal, String repositoryId) {
        harness.grantWrite(principal, repositoryId);
    }

    @When("the client requests {string}")
    public void clientRequests(String command) {
        harness.request(command);
    }

    @When("the client requests an interactive shell")
    public void clientRequestsInteractiveShell() {
        harness.requestInteractiveShell();
    }

    @When("the client requests a PTY")
    public void clientRequestsPty() {
        harness.requestPty();
    }

    @When("the client requests upload-pack with {string}")
    public void clientRequestsUploadPackWith(String repositoryPath) {
        harness.requestUploadPack(repositoryPath);
    }

    @When("the client requests upload-pack with a path containing a NUL control character")
    public void clientRequestsUploadPackWithNulPath() {
        harness.requestUploadPackWithNul();
    }

    @Then("upload-pack starts for repository {string}")
    public void uploadPackStartsForRepository(String expectedRepositoryId) {
        harness.assertUploadPackStarted(expectedRepositoryId);
    }

    @Then("receive-pack starts for repository {string}")
    public void receivePackStartsForRepository(String expectedRepositoryId) {
        harness.assertReceivePackStarted(expectedRepositoryId);
    }

    @Then("the SSH request is rejected")
    public void sshRequestIsRejected() {
        harness.assertRejected();
    }

    @Then("no shell command is executed")
    public void noShellCommandIsExecuted() {
        harness.assertNoShellCommandExecuted();
    }

    @Then("no repository is accessed")
    public void noRepositoryIsAccessed() {
        harness.assertNoRepositoryAccess();
    }

    @Then("the client can negotiate advertised refs and objects")
    public void clientCanNegotiateAdvertisedRefsAndObjects() {
        harness.assertAdvertisedRefsAndObjectNegotiation();
    }

    @Then("proposed ref updates remain subject to ref policy")
    public void proposedRefUpdatesRemainSubjectToRefPolicy() throws Exception {
        harness.assertProposedUpdatesReachedPolicy();
    }

    @Then("no private repository information is disclosed")
    public void noPrivateRepositoryInformationIsDisclosed() {
        harness.assertNoPrivateInformationDisclosed();
    }
}
