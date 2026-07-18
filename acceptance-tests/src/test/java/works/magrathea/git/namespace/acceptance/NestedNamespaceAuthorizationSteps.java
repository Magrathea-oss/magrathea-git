package works.magrathea.git.namespace.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;

public final class NestedNamespaceAuthorizationSteps {

    private NestedNamespaceAuthorizationHarness harness;

    @Before("@REQ-NS-002 or @REQ-NS-003")
    public void startCatalog() throws IOException {
        harness = new NestedNamespaceAuthorizationHarness();
        harness.start();
    }

    @After("@REQ-NS-002 or @REQ-NS-003")
    public void stopCatalog() throws IOException {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("the repository {string} exists")
    public void repositoryExists(String canonicalPath) {
        harness.createRepository(canonicalPath);
    }

    @Given("principal {string} has repository-read permission inherited from {string}")
    public void principalHasInheritedRepositoryRead(String principalId, String permissionScope) {
        harness.grantInheritedRepositoryRead(principalId, permissionScope);
    }

    @When("{string} requests the repository summary")
    public void principalRequestsRepositorySummary(String principalId) {
        harness.requestRepositorySummary(principalId);
    }

    @Then("the repository summary is available to {string}")
    public void repositorySummaryIsAvailable(String principalId) {
        harness.requireSummaryAvailable(principalId);
    }

    @Then("the authorization decision identifies {string} as the inherited permission scope")
    public void decisionIdentifiesInheritedPermissionScope(String permissionScope) {
        harness.requireInheritedPermissionScope(permissionScope);
    }

    @Given("{string} resolves to repository {string}")
    public void namespacePathResolvesToRepositoryLabel(String canonicalPath, String repositoryLabel) {
        harness.resolveRepositoryLabel(canonicalPath, repositoryLabel);
    }

    @Given("principal {string} has no read permission for repository {string}")
    public void principalHasNoRepositoryRead(String principalId, String repositoryLabel) {
        harness.recordNoRepositoryRead(principalId, repositoryLabel);
    }

    @When("{string} requests that repository through its namespace path")
    public void principalRequestsRepositoryThroughNamespacePath(String principalId) {
        harness.requestRepositorySummary(principalId);
    }

    @Then("access is denied")
    public void accessIsDenied() {
        harness.requireAccessDenied();
    }

    @Then("no repository storage path is used as authorization evidence")
    public void noStoragePathIsUsedAsAuthorizationEvidence() {
        harness.requireNoStoragePathEvidence();
    }
}
