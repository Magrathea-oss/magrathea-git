package works.magrathea.git.bootstrap.layout.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import works.magrathea.git.bootstrap.OwnerOnlySshLayoutHeapProbe;

public final class OwnerOnlySshLayoutHeapSteps {
    private static final int FILES_PER_DIRECTORY = 1024;
    private static final String FILE_PREFIX = "installation-object-mode-check-content-entry-";
    private Path work;
    private Path data;
    private Path endOfTree;
    private Path outside;
    private List<String> result;
    private String container;

    @Given("an isolated owner-only SSH installation contains {int} private files")
    public void createVolume(int fileCount) throws Exception {
        var directoryMode = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"));
        var fileMode = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
        work = Files.createTempDirectory("owner-only-layout-heap-", directoryMode);
        data = Files.createDirectory(work.resolve("installation"), directoryMode);
        for (String name : List.of("namespace-catalog.sqlite", "ssh-public-keys.sqlite", "host-key")) {
            Files.createFile(data.resolve(name), fileMode);
        }
        Path hosted = Files.createDirectory(data.resolve("hosted-repositories"), directoryMode);
        for (int index = 0; index < fileCount; index++) {
            Path directory = hosted.resolve("objects-" + index / FILES_PER_DIRECTORY);
            if (index % FILES_PER_DIRECTORY == 0) {
                Files.createDirectory(directory, directoryMode);
            }
            endOfTree = Files.createFile(directory.resolve(FILE_PREFIX + index), fileMode);
        }
        outside = Files.createFile(work.resolve("external-file"), fileMode);
        Files.setPosixFilePermissions(outside, PosixFilePermissions.fromString("rw-r--r--"));
    }

    @When("the production storage layout opens and maintains the installation in a Java process with a {int} MiB heap")
    public void exerciseProductionLayout(int heap) throws Exception {
        var output = work.resolve("child.log");
        String image = System.getenv("MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE");
        var command = image == null ? javaCommand(heap) : containerCommand(heap, image);
        var child = new ProcessBuilder(command)
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            require(child.waitFor(90, TimeUnit.SECONDS), "The constrained child JVM did not finish");
            result = Files.readAllLines(output);
            require(child.exitValue() == 0, String.join("\n", result));
        } finally {
            if (child.isAlive()) child.destroyForcibly().waitFor();
        }
    }

    private List<String> javaCommand(int heap) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        return List.of(java, "-Xmx" + heap + "m", "-cp", classpath, OwnerOnlySshLayoutHeapProbe.class.getName(),
                data.toString(), endOfTree.toString(), outside.toString());
    }

    private List<String> containerCommand(int heap, String image) throws Exception {
        String main = OwnerOnlySshLayoutHeapProbe.class.getName();
        String resource = main.replace('.', '/') + ".class";
        Path probe = work.resolve("probe-classes").resolve(resource);
        Files.createDirectories(probe.getParent());
        try (var input = OwnerOnlySshLayoutHeapProbe.class.getResourceAsStream("/" + resource)) {
            require(input != null, "Expected the compiled layout probe");
            Files.copy(input, probe);
        }
        var mount = Path.of("/layout-fixture");
        container = "magrathea-ssh-layout-" + UUID.randomUUID();
        return List.of("podman", "run", "--rm", "--pull=never", "--network=none", "--name", container,
                "--userns=keep-id:uid=10001,gid=10001", "--mount", "type=bind,src=" + work + ",target=" + mount,
                "--entrypoint", "java", image, "-Xmx" + heap + "m", "-Dloader.path=" + mount.resolve("probe-classes"),
                "-Dloader.main=" + main, "-cp", "/opt/magrathea-git/application.jar",
                "org.springframework.boot.loader.launch.PropertiesLauncher",
                mount.resolve(work.relativize(data)).toString(), mount.resolve(work.relativize(endOfTree)).toString(),
                mount.resolve(work.relativize(outside)).toString());
    }

    @Then("it repairs broadened permissions and validates the complete tree")
    public void verifyCompleteRepair() {
        require(result.contains("Complete owner-only validation and repair passed"), "Missing exact permission proof");
    }

    @Then("repair restores a private directory's read permission before enumerating its children")
    public void verifyDirectoryRepairBeforeEnumeration() {
        require(result.contains("Private directory repaired before child enumeration"), "Missing directory repair proof");
    }

    @Then("it refuses a symlink without changing the external target")
    public void verifyLinkRefusal() {
        require(result.contains("Symbolic-link target mode preserved"), "Missing link refusal proof");
    }

    @Then("startup refuses special permission bits on private files and directories without changing their modes")
    public void verifySpecialModeRefusal() {
        require(result.contains("Existing special modes refused without repair"), "Missing startup mode proof");
    }

    @After("@REQ-SSH-SVC-017")
    public void removeFixture() throws Exception {
        if (container != null) {
            var cleanup = new ProcessBuilder("podman", "rm", "--force", "--ignore", container)
                    .redirectErrorStream(true).redirectOutput(work.resolve("container-cleanup.log").toFile()).start();
            require(cleanup.waitFor(30, TimeUnit.SECONDS) && cleanup.exitValue() == 0, "Could not remove the layout test container");
        }
        if (work == null) return;
        Files.walkFileTree(work, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws java.io.IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, java.io.IOException failure) throws java.io.IOException {
                if (failure != null) throw failure;
                Files.delete(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
