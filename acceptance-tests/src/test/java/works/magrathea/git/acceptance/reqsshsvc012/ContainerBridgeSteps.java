package works.magrathea.git.acceptance.reqsshsvc012;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Opt-in integration fixture for a built image and a real rootless Podman bridge. */
public final class ContainerBridgeSteps {
    private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(35);
    private static final String INSTALLATION = "/var/lib/magrathea-git";
    private static final String RUNTIME_CONFIG = "/var/cache/magrathea-git";
    private static final String KNOWN_HOST = "127.0.0.1";
    private static final String MAIN = "refs/heads/main";
    private static final String REPOSITORY_ROUTE = "development/testing/online";
    private static final String CREATION_JSON = "{\"name\":\"online\"}";
    private static final String FIRST_README = "# First commit through the published port\n";
    private static final String SECOND_README = "# Next commit after replacing the container\n";
    private static final ObjectMapper JSON = new ObjectMapper();

    private Path work;
    private Path data;
    private String image;
    private String network;
    private boolean networkCreated;
    private String container;
    private String installationId;
    private String administrator;
    private String repositoryId;
    private String creationResource;
    private String creationKey;
    private HttpResponse<String> firstCreation;
    private String cloneUrl;
    private String firstCommit;
    private byte[] knownHosts;
    private int httpPort;
    private int sshPort;
    private URI origin;
    private HttpClient client;
    private Map<String, String> gitEnvironment;

    @Given("the packaged runtime image provisions an isolated owner-only installation and SSH key")
    public void provisionImageInstallation() throws Exception {
        String requestedImage = requiredEnvironment("MAGRATHEA_BRIDGE_TEST_IMAGE");
        String expectedDigest = requiredEnvironment("MAGRATHEA_BRIDGE_TEST_JAR_SHA256");
        require(expectedDigest.matches("[0-9a-f]{64}"),
                "Expected the exact lowercase SHA-256 of the input executable");
        work = Files.createTempDirectory("magrathea-bridge-");
        data = Files.createDirectory(work.resolve("data"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        String suffix = UUID.randomUUID().toString();
        installationId = suffix;
        network = "magrathea-test-" + suffix;
        container = network + "-runtime";
        image = run(List.of("podman", "image", "inspect", "--format", "{{.Id}}", requestedImage));
        verifyImage(expectedDigest);

        try (ServerSocket http = portReservation(); ServerSocket ssh = portReservation()) {
            httpPort = http.getLocalPort();
            sshPort = ssh.getLocalPort();
        }
        origin = URI.create("https://" + KNOWN_HOST + ":" + httpPort);
        String secret = UUID.randomUUID().toString();
        offline(List.of("local-admin", "init", "--data-dir", INSTALLATION,
                "--username", "development.admin", "--secret-stdin"), secret + "\n");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("identity-access.sqlite"));
                var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT principal_id FROM local_principal")) {
            require(result.next(), "Packaged CLI did not initialize the administrator");
            administrator = UUID.fromString(result.getString(1)).toString();
            require(!result.next(), "The isolated installation must have one administrator");
        }
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", work.resolve("client-key").toString()));
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", data.resolve("host-key").toString()));
        Files.copy(work.resolve("client-key.pub"), data.resolve("client-key.pub"));
        secureFile(data.resolve("client-key.pub"));
        secureFile(data.resolve("host-key.pub"));
        String provisioned = offline(List.of("ssh-git", "provision", "--data-dir", INSTALLATION,
                "--repository-path", "development/testing/offline", "--principal", administrator,
                "--public-key-file", INSTALLATION + "/client-key.pub"), null);
        require(provisioned.matches("Repository provisioned: [0-9a-f-]{36}"), "Offline provisioning did not return a repository identity");
        Files.writeString(work.resolve("known_hosts"),
                "[" + KNOWN_HOST + "]:" + sshPort + " " + Files.readString(data.resolve("host-key.pub")));
        knownHosts = Files.readAllBytes(work.resolve("known_hosts"));
        configureClientTls();
        gitEnvironment = Map.of(
                "GIT_SSH_COMMAND", "ssh -F /dev/null -o BatchMode=yes -o IdentitiesOnly=yes"
                        + " -o GlobalKnownHostsFile=/dev/null -o UpdateHostKeys=no"
                        + " -o StrictHostKeyChecking=yes -o UserKnownHostsFile=" + work.resolve("known_hosts")
                        + " -i " + work.resolve("client-key"),
                "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1",
                "GIT_AUTHOR_NAME", "Bridge Git Operator", "GIT_AUTHOR_EMAIL", "operator@example.test",
                "GIT_COMMITTER_NAME", "Bridge Git Operator", "GIT_COMMITTER_EMAIL", "operator@example.test");
    }

    private void verifyImage(String expectedDigest) throws Exception {
        require(run(List.of("podman", "info", "--format", "{{.Host.Security.Rootless}}")).equals("true"),
                "The acceptance boundary requires rootless Podman");
        require(run(List.of("podman", "image", "inspect", "--format", "{{.Config.User}}", image)).equals("10001:10001"),
                "The image must select the packaged non-root user");
        String digest = run(List.of("podman", "run", "--rm", "--network", "none", "--pull=never",
                "--entrypoint", "sha256sum", image, "/opt/magrathea-git/application.jar"));
        require(digest.startsWith(expectedDigest + " "), "The runtime image embeds a different executable");
    }

    private void configureClientTls() throws Exception {
        Path certificate = data.resolve("tls-certificate.pem");
        Path privateKey = data.resolve("tls-key.pem");
        run(List.of("openssl", "req", "-x509", "-newkey", "ec", "-pkeyopt", "ec_paramgen_curve:P-256",
                "-noenc", "-days", "1", "-subj", "/CN=" + KNOWN_HOST,
                "-addext", "subjectAltName=IP:" + KNOWN_HOST,
                "-keyout", privateKey.toString(), "-out", certificate.toString()));
        secureFile(privateKey);
        secureFile(certificate);
        var trusted = KeyStore.getInstance("PKCS12");
        trusted.load(null, null);
        try (var input = Files.newInputStream(certificate)) {
            trusted.setCertificateEntry("installation", CertificateFactory.getInstance("X.509").generateCertificate(input));
        }
        var factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(trusted);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, factory.getTrustManagers(), null);
        client = HttpClient.newBuilder().sslContext(tls).connectTimeout(Duration.ofSeconds(2)).build();
    }

    @When("the development runtime starts as its non-root user with bridge-published HTTPS and SSH ports")
    public void startBridgeRuntime() throws Exception {
        run(List.of("podman", "network", "create", "--driver", "bridge", "--disable-dns", network));
        networkCreated = true;
        require(run(List.of("podman", "network", "inspect", "--format", "{{.Driver}}", network)).equals("bridge"),
                "The fixture network must use the bridge driver");
        launch();
        var shell = request("/", null);
        require(shell.statusCode() == 200 && shell.body().contains("name=\"magrathea-web-access\" content=\"open\""),
                "Published HTTPS did not provide the open production shell");
    }

    private void launch() throws Exception {
        run(List.of("podman", "run", "--detach", "--pull=never", "--name", container,
                "--network", network, "--publish", KNOWN_HOST + ":" + httpPort + ":8080",
                "--publish", KNOWN_HOST + ":" + sshPort + ":2222", "--userns=keep-id:uid=10001,gid=10001",
                "--mount", bindMount(), image,
                "--spring.profiles.active=development", "--server.address=0.0.0.0", "--server.port=8080",
                "--server.ssl.enabled=true", "--server.ssl.enabled-protocols=TLSv1.3",
                "--server.ssl.certificate=file:" + INSTALLATION + "/tls-certificate.pem",
                "--server.ssl.certificate-private-key=file:" + INSTALLATION + "/tls-key.pem",
                "--magrathea.open-access.single-operator-acknowledged=true",
                "--magrathea.local-authentication.public-origin=" + origin,
                "--magrathea.local-authentication.data-directory=" + INSTALLATION,
                "--magrathea.local-authentication.installation-id=" + installationId,
                "--magrathea.ssh-git.enabled=true", "--magrathea.ssh-git.advertised-host=" + KNOWN_HOST,
                "--magrathea.ssh-git.advertised-port=" + sshPort, "--magrathea.ssh-git.host-key-path=" + INSTALLATION + "/host-key"));
        long deadline = System.nanoTime() + STARTUP_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline
                && run(List.of("podman", "inspect", "--format", "{{.State.Running}}", container)).equals("true")) {
            try {
                if (request("/api/groups", null).statusCode() == 200 && sshAcceptsConnections()) {
                    verifyPublishedInstallation();
                    return;
                }
            } catch (IOException starting) {
                // Retry until both published listeners are ready.
            }
            Thread.sleep(200);
        }
        throw new AssertionError("The published HTTPS and SSH listeners did not start:\n"
                + run(List.of("podman", "logs", "--tail", "60", container)));
    }

    private boolean sshAcceptsConnections() {
        try (var socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress(KNOWN_HOST, sshPort), 1000);
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }

    private void verifyPublishedInstallation() throws Exception {
        for (var port : Map.of("2222/tcp", sshPort, "8080/tcp", httpPort).entrySet()) {
            require(run(List.of("podman", "port", container, port.getKey())).equals(KNOWN_HOST + ":" + port.getValue()),
                    "Expected the published loopback port for " + port.getKey());
        }
        require(run(List.of("podman", "exec", container, "id", "-u")).equals("10001"),
                "The application container must run with the non-root image identity");
        String layout = run(List.of("podman", "exec", container, "stat", "-c", "%u:%g %a",
                INSTALLATION, INSTALLATION + "/hosted-repositories", INSTALLATION + "/namespace-catalog.sqlite"));
        require(layout.lines().toList().equals(List.of("10001:10001 700", "10001:10001 700", "10001:10001 600")),
                "The mounted directory and hosted state must keep the owner-only layout");
    }

    @When("the no-login HTTPS catalog creates a ready VANILLA repository beside the offline one")
    public void createOnlineRepository() throws Exception {
        String root = create("/api/groups", "{\"slug\":\"development\"}").path("groupId").asText();
        String group = create("/api/groups/" + root + "/groups", "{\"slug\":\"testing\"}").path("groupId").asText();
        creationResource = "/api/groups/" + group + "/repositories";
        creationKey = UUID.randomUUID().toString();
        firstCreation = request(creationResource, CREATION_JSON, creationKey);
        require(firstCreation.statusCode() == 201, "Expected creation through published HTTPS: " + firstCreation.body());
        JsonNode created = JSON.readTree(firstCreation.body());
        repositoryId = UUID.fromString(created.path("repositoryId").asText()).toString();
        require(created.path("repositoryKind").asText().equals("VANILLA")
                        && created.path("repositoryState").asText().equals("READY"),
                "The published catalog did not create a ready VANILLA repository");
        verifyRepositoryListing();
        verifyDurableCreation();
    }

    private void verifyRepositoryListing() throws Exception {
        var listing = request(creationResource, null);
        require(listing.statusCode() == 200, "Published HTTPS did not list the repositories");
        var routes = new ArrayList<String>();
        JSON.readTree(listing.body()).path("repositories").forEach(row -> routes.add(row.path("canonicalPath").asText()));
        require(routes.equals(List.of("development/testing/offline", REPOSITORY_ROUTE)),
                "The bounded listing must include the offline and online repositories");
    }

    @Then("native Git clones and pushes through the advertised bridge port with strict host verification")
    public void exchangeFirstCommit() throws Exception {
        cloneUrl = advertisedCloneUrl();
        require(cloneUrl.equals("ssh://git@" + KNOWN_HOST + ":" + sshPort + "/~/" + REPOSITORY_ROUTE + ".git"),
                "The authorized clone location must advertise the published SSH port");
        git(work, "-c", "init.defaultBranch=client-default", "clone", cloneUrl, "writer");
        Path writer = work.resolve("writer");
        require(git(writer, "symbolic-ref", "HEAD").equals(MAIN), "The bridge clone must keep the remote symbolic default");
        firstCommit = pushReadme(writer, FIRST_README, "Publish the first commit across the bridge");
        git(work, "clone", cloneUrl, "reader");
        verifyCheckout(work.resolve("reader"), firstCommit, FIRST_README);
        verifyRead(firstCommit);
    }

    @When("a replacement container starts on the same installation and bridge ports")
    public void replaceRuntime() throws Exception {
        String original = run(List.of("podman", "inspect", "--format", "{{.Id}}", container));
        run(List.of("podman", "stop", "--time", "15", container));
        run(List.of("podman", "rm", container));
        launch();
        require(!run(List.of("podman", "inspect", "--format", "{{.Id}}", container)).equals(original),
                "Restart must replace the application container");
        require(advertisedCloneUrl().equals(cloneUrl), "Restart changed the repository's published SSH address");
        verifyDurableCreation();
    }

    @Then("repeating the original creation request returns the exact retained result")
    public void replayCreationAfterRestart() throws Exception {
        var replay = request(creationResource, CREATION_JSON, creationKey);
        require(replay.statusCode() == firstCreation.statusCode()
                        && replay.headers().firstValue("Location").orElseThrow().equals("/api/repositories/" + repositoryId)
                        && replay.headers().firstValue("Location").equals(firstCreation.headers().firstValue("Location"))
                        && replay.headers().firstValue("Content-Type").equals(firstCreation.headers().firstValue("Content-Type"))
                        && replay.body().equals(firstCreation.body()),
                "Published HTTPS must return the same completed creation response after the container is replaced");
        verifyRepositoryListing();
        verifyDurableCreation();
    }

    @Then("the same native Git clients clone, push and fast-forward to the exact commit after restart")
    public void exchangeAfterRestart() throws Exception {
        git(work, "clone", cloneUrl, "fresh-after-restart");
        verifyCheckout(work.resolve("fresh-after-restart"), firstCommit, FIRST_README);
        Path writer = work.resolve("writer");
        String secondCommit = pushReadme(writer, SECOND_README, "Fast-forward through the replacement container");
        require(git(writer, "rev-parse", "HEAD^").equals(firstCommit), "Expected a single descendant commit");
        Path reader = work.resolve("reader");
        git(reader, "pull", "--ff-only");
        verifyCheckout(reader, secondCommit, SECOND_README);
        require(git(work, "ls-remote", cloneUrl, MAIN).equals(secondCommit + "\t" + MAIN),
                "The published SSH ref must identify the exact descendant commit");
        verifyRead(secondCommit);
        require(java.util.Arrays.equals(knownHosts, Files.readAllBytes(work.resolve("known_hosts"))),
                "The native clients must reuse the original strict host key binding");
    }

    @Then("the runtime records JGit filesystem attributes in private container storage")
    public void verifyFilesystemAttributes() throws Exception {
        requireNoJGitCacheFailure();
        String mode = run(List.of("podman", "exec", container, "stat", "-c", "%u:%g %a", RUNTIME_CONFIG));
        require(mode.equals("10001:10001 700"), "The runtime configuration directory must belong only to the service user");
        String expected = RUNTIME_CONFIG + "/jgit/config";
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            String discovered = run(List.of("podman", "exec", container, "find", RUNTIME_CONFIG, "-maxdepth", "2",
                    "-path", expected, "-type", "f", "-print"));
            if (discovered.equals(expected)) {
                String attributes = run(List.of("podman", "exec", container, "git", "config", "--file", expected,
                        "--get-regexp", "^filesystem\\..*\\.timestampresolution$"));
                require(!attributes.isBlank(), "Expected measured filesystem attributes in the runtime JGit config");
                requireNoJGitCacheFailure();
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("JGit did not persist its measured filesystem attributes after native Git traffic");
    }

    private void requireNoJGitCacheFailure() throws Exception {
        var errors = run(List.of("podman", "logs", container)).lines()
                .filter(line -> line.contains("/jgit/config")
                        && (line.contains("failed") || line.contains("Cannot save config file")))
                .toList();
        require(errors.isEmpty(), "JGit could not write its filesystem attributes:\n" + String.join("\n", errors));
    }

    private String pushReadme(Path writer, String text, String message) throws Exception {
        Files.writeString(writer.resolve("README.md"), text);
        git(writer, "add", "README.md");
        git(writer, "commit", "--quiet", "-m", message);
        String committed = git(writer, "rev-parse", "HEAD");
        git(writer, "push", "origin", "HEAD:" + MAIN);
        return committed;
    }

    private void verifyCheckout(Path checkout, String expectedCommit, String readme) throws Exception {
        require(git(checkout, "rev-parse", "HEAD").equals(expectedCommit)
                        && Files.readString(checkout.resolve("README.md")).equals(readme),
                "The external client must receive the exact Git commit and README bytes");
    }

    private void verifyRead(String commit) throws Exception {
        var history = request("/api/repositories/" + repositoryId + "/commits?ref=refs%2Fheads%2Fmain", null);
        require(history.statusCode() == 200 && JSON.readTree(history.body())
                        .path("commits").path(0).path("objectId").asText().equals(commit),
                "Published HTTPS history must observe the exact Git commit from SSH");
    }

    private void verifyDurableCreation() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement("""
                    SELECT c.repository_kind, c.repository_state, w.status, w.revision
                    FROM namespace_repository_catalog c
                    JOIN vanilla_repository_creation_wal w ON w.repository_id = c.repository_id
                    WHERE c.repository_id = ? AND w.principal_id = ?
                    """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, administrator);
            try (var result = statement.executeQuery()) {
                require(result.next() && result.getString(1).equals("VANILLA") && result.getString(2).equals("READY")
                                && result.getString(3).equals("COMPLETED") && result.getInt(4) == 2 && !result.next(),
                        "Expected one authoritative READY repository and the retained creator result");
            }
        }
    }

    private String advertisedCloneUrl() throws Exception {
        var detail = request("/api/repositories/" + repositoryId, null);
        require(detail.statusCode() == 200, "The online repository must open through the published HTTPS port");
        return JSON.readTree(detail.body()).path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
    }

    private JsonNode create(String resource, String body) throws Exception {
        var result = request(resource, body);
        require(result.statusCode() == 201, "Expected creation at " + resource + ": " + result.body());
        return JSON.readTree(result.body());
    }

    private HttpResponse<String> request(String path, String body) throws IOException, InterruptedException {
        return request(path, body, body == null ? null : UUID.randomUUID().toString());
    }

    private HttpResponse<String> request(String path, String body, String key) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(8));
        if (body != null) {
            request.header("Content-Type", "application/json").header("Origin", origin.toString())
                    .header("Idempotency-Key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String bindMount() {
        return "type=bind,src=" + data + ",target=" + INSTALLATION;
    }

    private String offline(List<String> operation, String input) throws Exception {
        var command = new ArrayList<>(List.of("podman", "run", "--rm", "--network", "none", "--pull=never",
                "--userns=keep-id:uid=10001,gid=10001", "--mount", bindMount()));
        if (input != null) {
            command.add("--interactive");
        }
        command.add(image);
        command.addAll(operation);
        return run(command, work, Map.of(), input);
    }

    private String git(Path checkout, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return run(command, checkout, gitEnvironment, null);
    }

    private String run(List<String> command) throws Exception {
        return run(command, work, Map.of(), null);
    }

    private String run(List<String> command, Path workingDirectory, Map<String, String> environment, String input)
            throws Exception {
        Path log = Files.createTempFile(work, "command-", ".log");
        var builder = new ProcessBuilder(command).directory(workingDirectory.toFile()).redirectErrorStream(true)
                .redirectOutput(log.toFile());
        builder.environment().putAll(environment);
        Process process = builder.start();
        try {
            try (var stdin = process.getOutputStream()) {
                if (input != null) {
                    stdin.write(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            require(process.waitFor(60, TimeUnit.SECONDS), "Timed out running " + command.getFirst());
            String output = Files.readString(log).strip();
            require(process.exitValue() == 0, "Command failed: " + String.join(" ", command) + "\n" + output);
            return output;
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    @After
    public void cleanUp() throws Exception {
        if (networkCreated) {
            try {
                run(List.of("podman", "rm", "--force", "--ignore", container));
            } finally {
                run(List.of("podman", "network", "rm", network));
            }
        }
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        require(value != null && !value.isBlank(), "Set " + name + " for the opt-in container test");
        return value;
    }

    private static void secureFile(Path path) throws IOException {
        Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
    }

    private static ServerSocket portReservation() throws IOException {
        return new ServerSocket(0, 1, InetAddress.getByName(KNOWN_HOST));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
