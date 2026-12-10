package works.magrathea.git.acceptance.reqweb003;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

public final class PackagedSshPermissionSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path fixtures;
    private Path compliantFile;
    private Path broadenedFile;
    private Path broadenedDirectory;
    private Path specialModeFile;
    private FileTime directoryChangeTime;
    private FileTime fileChangeTime;
    private String cloneUrl;

    @Given("a running packaged SSH Git installation with compliant entries and permission drift")
    public void prepareInstallation() throws Exception {
        runtime.prepareInstallation(false, System.getenv("MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE"));
        Path data = runtime.dataDirectory();
        runtime.launchOpen("ssh-permissions", data);
        var group = runtime.request("/api/groups", null, null, "{\"slug\":\"archives\"}");
        require(group.statusCode() == 201, "Expected a created archive namespace");
        String collection = "/api/groups/" + JSON.readTree(group.body()).required("groupId").asText() + "/repositories";
        var created = runtime.request(collection, null, UUID.randomUUID().toString(), "{\"name\":\"source\"}");
        require(created.statusCode() == 201, "Expected a created VANILLA repository");
        var detail = runtime.request(created.headers().firstValue("Location").orElseThrow(), null, null, null);
        require(detail.statusCode() == 200, "Expected a repository detail with an advertised clone address");
        cloneUrl = JSON.readTree(detail.body()).required("_links").required("urn:magrathea-git:rel:clone-ssh")
                .required("href").asText();

        fixtures = Files.createDirectory(data.resolve("permission-fixtures"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        compliantFile = createPrivateFile("already-private");
        broadenedFile = createPrivateFile("shared-file");
        broadenedDirectory = Files.createDirectory(fixtures.resolve("shared-directory"));
        specialModeFile = createPrivateFile("special-mode-file");
        Files.setAttribute(broadenedFile, "unix:mode", 0644);
        Files.setAttribute(broadenedDirectory, "unix:mode", 0755);
        Files.setAttribute(specialModeFile, "unix:mode", 04600);
        require(mode(specialModeFile) == 04600, "Expected the fixture to retain the special mode bit");
        directoryChangeTime = changeTime(fixtures);
        fileChangeTime = changeTime(compliantFile);
    }

    @When("native Git lists the empty repository through its advertised SSH address")
    public void listEmptyRepository() throws Exception {
        require(runtime.git(runtime.dataDirectory().getParent(), "ls-remote", "--refs", cloneUrl).isEmpty(),
                "Expected successful native discovery with no published refs");
    }

    @Then("the installation has exact owner-only modes and retains the original compliant change timestamps")
    public void verifyPermissions() throws Exception {
        for (var entry : Map.of(fixtures, 0700, compliantFile, 0600, broadenedFile, 0600,
                broadenedDirectory, 0700, specialModeFile, 0600).entrySet()) {
            require(mode(entry.getKey()) == entry.getValue(), "Unexpected Unix mode for " + entry.getKey().getFileName());
        }
        require(directoryChangeTime.equals(changeTime(fixtures)), "SSH rewrote the already-compliant directory mode");
        require(fileChangeTime.equals(changeTime(compliantFile)), "SSH rewrote the already-compliant file mode");
    }

    @After("@REQ-SSH-SVC-016")
    public void close() throws Exception {
        runtime.cleanUp();
    }

    private Path createPrivateFile(String name) throws IOException {
        return Files.createFile(fixtures.resolve(name),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
    }

    private static int mode(Path path) throws IOException {
        return (int) Files.getAttribute(path, "unix:mode", NOFOLLOW_LINKS) & 07777;
    }

    private static FileTime changeTime(Path path) throws IOException {
        return (FileTime) Files.getAttribute(path, "unix:ctime", NOFOLLOW_LINKS);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
