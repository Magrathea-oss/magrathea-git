package works.magrathea.git.reqsshsvc009.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;

/**
 * REQ-SSH-SVC-009: hosted repository storage created by the online path keeps
 * the owner-only installation layout.
 *
 * <p>{@code OwnerOnlySshGitRuntimeLayout.validateTree} walks the whole
 * installation data directory and refuses to start the Git listener when any
 * directory is broader than {@code rwx------} or any regular file is broader
 * than {@code rw-------}. The deployed observation this requirement closes is
 * that a directory served only by the online creation path held
 * {@code hosted-repositories} at {@code rwxr-xr-x} with {@code rw-r--r--}
 * files, which made the combined API-plus-SSH shape fail closed until an
 * operator chmodded the tree.</p>
 */
public final class HostedStorageOwnerOnlyLayoutSteps {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE = Set.of(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    private static final String HOSTED_REPOSITORIES = "hosted-repositories";
    private static final List<String> REPOSITORY_ALIASES = List.of("road-runner-repository");
    private static final UUID ROAD_RUNNER_REPOSITORY =
            UUID.fromString("6f2c4a86-1d7b-4f0e-9a55-2c8e4b3d1077");

    private Path directory;
    private Path hostedRoot;
    private LocalBareHostedRepositoryProvisioningAdapter adapter;
    private byte[] originalTableList;

    @Before("@REQ-SSH-SVC-009")
    public void startInstallation() throws IOException {
        directory = Files.createTempDirectory("req-ssh-svc-009-");
        hostedRoot = directory.resolve(HOSTED_REPOSITORIES);
        adapter = new LocalBareHostedRepositoryProvisioningAdapter(hostedRoot, 1, 8);
    }

    @After("@REQ-SSH-SVC-009")
    public void stopInstallation() throws IOException {
        if (adapter != null) {
            adapter.close();
            adapter = null;
        }
        if (directory != null) {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.toList().reversed()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    @Given("an installation data directory {string} holding no hosted repository storage")
    public void installationWithoutHostedStorage(String alias) {
        if (Files.exists(hostedRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new AssertionError("the installation data directory must start without hosted "
                    + "repository storage, but found " + hostedRoot);
        }
    }

    @When("the online path provisions bare hosted storage for repository {string}")
    public void provisionHostedStorage(String alias) {
        if (adapter.provision(repositoryId(alias)).block() == null) {
            throw new AssertionError("hosted provisioning emitted no result");
        }
    }

    @Then("the hosted repositories root and its provisioned repository tree are owner-only for their node type")
    public void hostedStorageIsOwnerOnly() throws IOException {
        requireOwnerOnlyTree(hostedRoot);
    }

    @And("the provisioned repository is a bare format-version-one reftable store whose HEAD targets refs\\/heads\\/main")
    public void provisionedRepositoryIsCompatibleBareStore() throws IOException {
        Path gitDirectory = hostedRoot.resolve(derivedName(ROAD_RUNNER_REPOSITORY));
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build()) {
            String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
            long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
            Ref head = repository.exactRef(Constants.HEAD);
            if (!repository.isBare()
                    || format != 1
                    || !"reftable".equalsIgnoreCase(refStorage)
                    || head == null
                    || !head.isSymbolic()
                    || !(Constants.R_HEADS + "main").equals(head.getTarget().getName())) {
                throw new AssertionError("provisioned hosted storage is not a bare format-version-one "
                        + "reftable store whose HEAD targets refs/heads/main: bare="
                        + repository.isBare() + " format=" + format + " refStorage=" + refStorage
                        + " head=" + head);
                    }
        }
    }

    @And("its reftable markers allow native Git to discover the same symbolic HEAD")
    public void discoverNativeReftable() throws Exception {
        Path gitDirectory = hostedRoot.resolve(derivedName(ROAD_RUNNER_REPOSITORY));
        Path head = gitDirectory.resolve("HEAD");
        Path heads = gitDirectory.resolve("refs/heads");
        if (!Files.isRegularFile(head, LinkOption.NOFOLLOW_LINKS)
                || !"ref: refs/heads/.invalid".equals(Files.readString(head).stripTrailing())
                || !Files.isRegularFile(heads, LinkOption.NOFOLLOW_LINKS)) {
            throw new AssertionError("Provisioning omitted the standard Git reftable discovery markers");
        }
        if (originalTableList != null && !java.util.Arrays.equals(originalTableList,
                Files.readAllBytes(gitDirectory.resolve("reftable/tables.list")))) {
            throw new AssertionError("Restoring Git discovery markers changed the reference table stack");
        }
        var help = git("init", "-h");
        if (!help.output().contains("--ref-format")) return;
        var symbolic = git("--git-dir=" + gitDirectory, "symbolic-ref", "HEAD");
        if (symbolic.status() != 0 || !"refs/heads/main".equals(symbolic.output().strip())) {
            throw new AssertionError("Native Git did not discover the symbolic HEAD: " + symbolic.output());
        }
        var refs = git("--git-dir=" + gitDirectory, "for-each-ref");
        if (refs.status() != 0 || !refs.output().isEmpty()) {
            throw new AssertionError("Native Git did not see an empty ref namespace: " + refs.output());
        }
    }

    @Given("the hosted repository still uses its original reftable layout without discovery markers")
    public void useOriginalHostedLayout() throws IOException {
        Path gitDirectory = hostedRoot.resolve(derivedName(ROAD_RUNNER_REPOSITORY));
        originalTableList = Files.readAllBytes(gitDirectory.resolve("reftable/tables.list"));
        Files.delete(gitDirectory.resolve("HEAD"));
        Files.delete(gitDirectory.resolve("refs/heads"));
        Files.delete(gitDirectory.resolve("refs"));
    }

    private record GitResult(int status, String output) {}

    private static GitResult git(String... arguments) throws Exception {
        var command = new java.util.ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try {
            if (!process.waitFor(10, TimeUnit.SECONDS)) throw new AssertionError("Native Git did not finish");
            return new GitResult(process.exitValue(), new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    @Given("the hosted repository tree of repository {string} has directory permissions {string} and file permissions {string}")
    public void broadenHostedTree(String alias, String directoryMode, String fileMode)
            throws IOException {
        Path gitDirectory = hostedRoot.resolve(derivedName(repositoryId(alias)));
        try (var paths = Files.walk(gitDirectory)) {
            for (Path path : paths.toList()) {
                Files.setPosixFilePermissions(path, attributes(path).isDirectory()
                        ? PosixFilePermissions.fromString(directoryMode)
                        : PosixFilePermissions.fromString(fileMode));
            }
        }
    }

    @And("provisioning creates no ref and writes no tenant object")
    public void provisioningAddsNoContent() throws IOException {
        Path gitDirectory = hostedRoot.resolve(derivedName(ROAD_RUNNER_REPOSITORY));
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build()) {
            List<Ref> refs = repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS);
            if (!refs.isEmpty()) {
                throw new AssertionError("idempotent provisioning created refs: " + refs);
            }
        }
        Path objects = gitDirectory.resolve(Constants.OBJECTS);
        try (var paths = Files.walk(objects)) {
            List<Path> tenantObjects = paths
                    .filter(path -> attributes(path).isRegularFile())
                    .filter(path -> !path.startsWith(objects.resolve("info"))
                            && !path.startsWith(objects.resolve("pack")))
                    .toList();
            if (!tenantObjects.isEmpty()) {
                throw new AssertionError("idempotent provisioning wrote tenant objects: "
                        + tenantObjects);
            }
        }
    }

    private void requireOwnerOnlyTree(Path root) throws IOException {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new AssertionError("hosted repositories root is absent or not a directory: " + root);
        }
        List<Path> violations;
        try (var paths = Files.walk(root)) {
            violations = paths.filter(path -> {
                PosixFileAttributes node = attributes(path);
                if (node.isDirectory()) {
                    return !node.permissions().equals(OWNER_DIRECTORY);
                }
                if (node.isRegularFile()) {
                    return !node.permissions().equals(OWNER_FILE);
                }
                return true;
            }).toList();
        }
        if (!violations.isEmpty()) {
            throw new AssertionError("hosted repository storage is not owner-only: " + violations);
        }
    }

    private static PosixFileAttributes attributes(Path path) {
        try {
            if (Files.isSymbolicLink(path)) {
                throw new IOException("hosted repository storage contains a symbolic link");
            }
            return Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException failure) {
            throw new AssertionError("hosted repository storage attributes are unavailable: "
                    + failure.getMessage());
        }
    }

    private static UUID repositoryId(String alias) {
        if (!REPOSITORY_ALIASES.contains(alias)) {
            throw new AssertionError("Unknown repository alias: " + alias);
        }
        return ROAD_RUNNER_REPOSITORY;
    }

    private static String derivedName(UUID repositoryId) {
        return java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)) + ".git";
    }
}
