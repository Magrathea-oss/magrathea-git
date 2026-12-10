package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

public final class AdvertisedSshRepositoryNameSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String MAIN = "refs/heads/main";
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path work;
    private String collection;
    private Repository first;
    private Repository second;

    @Given("a packaged development installation with the administrator's SSH key enrolled")
    public void startInstallation() throws Exception {
        runtime.prepareInstallation(false, System.getenv("MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE"));
        Path data = runtime.dataDirectory();
        work = data.getParent();
        runtime.launchOpen("advertised-ssh", data);
        var group = runtime.request("/api/groups", null, null, "{\"slug\":\"archives\"}");
        require(group.statusCode() == 201, "Could not create the archive namespace");
        collection = "/api/groups/" + JSON.readTree(group.body()).required("groupId").asText() + "/repositories";
    }

    @When("the operator creates sibling VANILLA repositories named {string} and {string}")
    public void createSiblings(String firstName, String secondName) throws Exception {
        first = create(firstName);
        second = create(secondName);
        require(!first.id().equals(second.id()), "Siblings must have distinct stable repository IDs");
    }

    @Then("native Git publishes and clones a different commit through each advertised SSH address")
    public void publishAndCloneSiblings() throws Exception {
        require(runtime.git(work, "ls-remote", "--refs", second.ssh()).isEmpty(),
                "The suffixed repository must start empty");
        String firstCommit = publish(first, "first");
        require(runtime.git(work, "ls-remote", "--refs", second.ssh()).isEmpty(),
                "The advertised address for the suffixed repository exposed its sibling's refs");
        String secondCommit = publish(second, "second");
        require(!firstCommit.equals(secondCommit), "The fixture must publish distinct commit IDs");
        verifyClone(first, firstCommit, "first");
        verifyClone(second, secondCommit, "second");
    }

    private Repository create(String name) throws Exception {
        var created = runtime.request(collection, null, UUID.randomUUID().toString(),
                JSON.writeValueAsString(Map.of("name", name)));
        require(created.statusCode() == 201, "Could not create " + name);
        var receipt = JSON.readTree(created.body());
        require("READY".equals(receipt.required("repositoryState").asText())
                && "VANILLA".equals(receipt.required("repositoryKind").asText()), "Expected a READY VANILLA repository");
        UUID id = UUID.fromString(receipt.required("repositoryId").asText());
        String location = created.headers().firstValue("Location").orElseThrow();
        require(location.equals("/api/repositories/" + id), "The detail link must identify the created repository");
        var detail = runtime.request(location, null, null, null);
        require(detail.statusCode() == 200, "Could not open the repository detail");
        String ssh = JSON.readTree(detail.body()).required("_links").required("urn:magrathea-git:rel:clone-ssh")
                .required("href").asText();
        return new Repository(id, name, ssh);
    }

    private String publish(Repository repository, String content) throws Exception {
        Path source = Files.createDirectory(work.resolve("source-" + content));
        runtime.git(source, "init", "--object-format=sha1", "--initial-branch=main");
        Files.writeString(source.resolve("README.md"), content);
        runtime.git(source, "add", "README.md");
        runtime.git(source, "commit", "-m", "Publish " + content);
        runtime.git(source, "push", "--force-with-lease=" + MAIN + ":", repository.ssh(), MAIN + ":" + MAIN);
        return runtime.git(source, "rev-parse", "HEAD");
    }

    private void verifyClone(Repository repository, String commit, String content) throws Exception {
        require(URI.create(repository.ssh()).getPath().equals("/~/archives/" + repository.name() + ".git"),
                "The SSH address must append one suffix to the complete catalog name");
        require(runtime.git(work, "ls-remote", "--refs", repository.ssh()).equals(commit + "\t" + MAIN),
                "The SSH address must advertise only its own exact ref");
        Path checkout = work.resolve("clone-" + content);
        runtime.git(work, "clone", "--", repository.ssh(), checkout.toString());
        require(runtime.git(checkout, "rev-parse", "HEAD").equals(commit)
                && Files.readString(checkout.resolve("README.md")).equals(content),
                "The clone must contain the exact commit and content for " + repository.name());
    }

    @After("@REQ-SSH-SVC-015")
    public void close() throws Exception {
        runtime.cleanUp();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record Repository(UUID id, String name, String ssh) {}
}
