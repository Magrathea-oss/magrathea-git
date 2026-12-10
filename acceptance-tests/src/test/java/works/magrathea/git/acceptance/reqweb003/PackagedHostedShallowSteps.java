package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

public final class PackagedHostedShallowSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String README = "Exact shallow archive tip\n";
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path work;
    private Path hosted;
    private Path control;
    private Path clone;
    private UUID repositoryId;
    private String commit;
    private String remote;
    private List<String> objectsBefore;
    private int version;

    @Given("the packaged installation hosts a shallow archive with only a detached HEAD")
    public void prepare() throws Exception {
        runtime.prepareInstallation(false, System.getenv("MAGRATHEA_HOSTED_SHALLOW_TEST_IMAGE"));
        Path data = runtime.dataDirectory();
        work = data.getParent();
        runtime.launchOpen("hosted-shallow-initial", data);
        var group = runtime.request("/api/groups", null, null, "{\"slug\":\"archive\"}");
        require(group.statusCode() == 201, "The archive group must be created");
        String groupId = JSON.readTree(group.body()).required("groupId").asText();
        var created = runtime.request("/api/groups/" + groupId + "/repositories", null,
                UUID.randomUUID().toString(), "{\"name\":\"shallow-head\"}");
        require(created.statusCode() == 201, "The shallow archive must have a stable repository identity");
        repositoryId = UUID.fromString(JSON.readTree(created.body()).required("repositoryId").asText());
        var detail = runtime.request("/api/repositories/" + repositoryId, null, null, null);
        require(detail.statusCode() == 200, "The shallow archive detail must be readable");
        remote = JSON.readTree(detail.body()).required("_links").required("urn:magrathea-git:rel:clone-ssh")
                .required("href").asText();
        String storeName = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        hosted = data.resolve("hosted-repositories").resolve(storeName + ".git");
        runtime.stopRuntime();

        Path fullHistory = Files.createDirectory(work.resolve("full-history"));
        runtime.git(fullHistory, "init", "--initial-branch=main");
        Files.writeString(fullHistory.resolve("README.md"), "Earlier commit outside the archive\n");
        runtime.git(fullHistory, "add", "README.md");
        runtime.git(fullHistory, "commit", "-m", "Record earlier content");
        Files.writeString(fullHistory.resolve("README.md"), README);
        runtime.git(fullHistory, "commit", "-am", "Record archive tip");
        commit = runtime.git(fullHistory, "rev-parse", "HEAD");
        runtime.git(hosted, "fetch", "--depth=1", "--no-tags", "--no-write-fetch-head",
                fullHistory.toUri().toString(), "HEAD");
        runtime.git(hosted, "update-ref", "--no-deref", "HEAD", commit);
        try (var paths = Files.walk(hosted)) {
            for (Path path : paths.toList()) {
                Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(Files.isDirectory(path)
                        ? "rwx------" : "rw-------"));
            }
        }
        objectsBefore = objects(hosted);
        require(objectsBefore.size() == 3, "The hosted archive must contain only its tip commit, tree and blob");
        verifyGitState(hosted);
        runtime.launchOpen("hosted-shallow-ready", data);
    }

    @When("native Git clones the archive using protocol version {int} through its advertised SSH address")
    public void cloneArchive(int protocol) throws Exception {
        version = protocol;
        control = work.resolve("native-control");
        clone = work.resolve("ssh-clone");
        String nativeAddress = hosted.toUri().toString();
        String protocolOption = "protocol.version=" + protocol;
        runtime.git(work, "-c", protocolOption, "clone", "--no-tags", "--", nativeAddress, control.toString());
        verifyGitState(control);
        require(runtime.git(work, "-c", protocolOption, "ls-remote", "--symref", "--", remote)
                .equals(runtime.git(work, "-c", protocolOption, "ls-remote", "--symref", "--", nativeAddress)),
                "The listener must advertise the same detached HEAD as native Git");
        runtime.git(work, "-c", protocolOption, "clone", "--no-tags", "--", remote, clone.toString());
    }

    @Then("the clone matches the native control's detached HEAD, shallow boundary and reachable objects")
    public void verifyClone() throws Exception {
        verifyGitState(clone);
        require(Files.readString(clone.resolve("README.md")).equals(README)
                        && Files.readString(control.resolve("README.md")).equals(README),
                "The clone did not check out the exact archived blob");
        require(objects(clone).equals(objects(control)) && objects(clone).equals(objectsBefore),
                "The clone must contain exactly the shallow archive's objects");
    }

    @Then("the archive retains its exact Git objects, unnamed tip and shallow boundary")
    public void verifyArchive() throws Exception {
        verifyGitState(hosted);
        require(objects(hosted).equals(objectsBefore), "The read changed the hosted objects");
    }

    @When("the current SSH principal loses repository READ")
    public void revokeRead() throws Exception {
        Path catalog = runtime.dataDirectory().resolve("namespace-catalog.sqlite");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalog);
                var statement = connection.prepareStatement("""
                        DELETE FROM current_repository_permission_grant
                        WHERE repository_id = ? AND permission = 'REPOSITORY_READ'
                        """)) {
            statement.setString(1, repositoryId.toString());
            require(statement.executeUpdate() == 1, "The fixture must revoke one direct SSH READ grant");
        }
    }

    @Then("the same Git transport refuses another read of the archive")
    public void verifyRevocation() throws Exception {
        runtime.git(work, 128, "-c", "protocol.version=" + version, "ls-remote", "--", remote);
        verifyArchive();
    }

    @After("@REQ-SSH-SVC-019")
    public void cleanUp() throws Exception {
        runtime.cleanUp();
    }

    private void verifyGitState(Path repository) throws Exception {
        require(runtime.git(repository, "rev-parse", "--verify", "HEAD").equals(commit),
                "Git HEAD differs from the detached archive tip");
        runtime.git(repository, 1, "symbolic-ref", "--quiet", "HEAD");
        require(runtime.git(repository, "for-each-ref", "--format=%(refname)").isEmpty(),
                "A named ref was created for an unnamed archive");
        require(runtime.git(repository, "rev-parse", "--is-shallow-repository").equals("true")
                        && runtime.git(repository, "rev-list", "--count", "HEAD").equals("1"),
                "The clone must retain the original one-commit shallow boundary");
        Path shallow = Path.of(runtime.git(repository, "rev-parse", "--path-format=absolute", "--git-path", "shallow"));
        require(Files.readString(shallow).strip().equals(commit), "The shallow boundary moved");
        runtime.git(repository, "fsck", "--full", "--strict", "--no-dangling");
    }

    private List<String> objects(Path repository) throws Exception {
        return runtime.git(repository, "cat-file", "--batch-all-objects", "--batch-check=%(objectname)")
                .lines().sorted().toList();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
