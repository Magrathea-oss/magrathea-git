package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.ObjectMapper;

public final class DevelopmentSshLauncherSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String HOST_KEY = "ssh-host-ed25519";
    private static final String README = "# Published through the development launcher\n";
    private static final String MAIN = "refs/heads/main";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private Path work;
    private Path data;
    private Path launcher;
    private URI origin;
    private int sshPort;
    private String publicHostKey;
    private byte[] hostKey;
    private byte[] keys;
    private String installationId;
    private String cloneUrl;
    private String revisionUrl;
    private String commit;
    private Process service;
    private ReqWeb003CdpBrowser browser;

    @Given("a fresh development data directory and a client OpenSSH public key")
    public void prepareLauncher() throws Exception {
        work = Files.createTempDirectory("magrathea-development-launcher-");
        data = work.resolve("installation");
        launcher = Path.of("../scripts/dev-web.sh").toRealPath();
        try (var web = reservePort(); var ssh = reservePort()) {
            origin = URI.create("http://127.0.0.1:" + web.getLocalPort());
            sshPort = ssh.getLocalPort();
        }
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", work.resolve("client-key").toString()), work, Map.of());
    }

    @When("the operator starts the packaged development launcher with that public key")
    public void startLauncher() throws Exception { start("initial", work.resolve("client-key.pub"), data); }

    @Then("the launcher initializes one key binding and advertises loopback Git SSH without provisioning a repository")
    public void verifyFreshInstallation() throws Exception {
        publicHostKey = run(List.of("ssh-keygen", "-y", "-f", data.resolve(HOST_KEY).toString()), work, Map.of());
        hostKey = Files.readAllBytes(data.resolve(HOST_KEY));
        installationId = Files.readString(data.resolve("development-installation-id"));
        keys = Files.readAllBytes(data.resolve("ssh-public-keys.sqlite"));
        require(Files.getPosixFilePermissions(data.resolve(HOST_KEY)).equals(PosixFilePermissions.fromString("rw-------")),
                "The launcher did not protect the persistent host key");
        String principal = oneValue("identity-access.sqlite", "SELECT principal_id FROM local_principal");
        require(principal.equals(oneValue("ssh-public-keys.sqlite", "SELECT principal FROM ssh_public_key WHERE active=1")),
                "The launcher did not enroll the initialized administrator's key");
        for (String table : List.of("catalog_repository", "namespace_repository_catalog", "current_repository_permission_grant")) {
            require("0".equals(oneValue("namespace-catalog.sqlite", "SELECT count(*) FROM " + table)),
                    "The launcher created a repository or grant before the browser request");
        }
        require(portOpen(sshPort) && Files.readString(work.resolve("initial.log")).contains("SSH Git host key for 127.0.0.1 on port " + sshPort),
                "The packaged app did not advertise loopback SSH for the selected port");
        Files.writeString(work.resolve("known_hosts"), "[127.0.0.1]:" + sshPort + " " + publicHostKey + "\n");
    }

    @When("a no-login browser creates a repository and Git pushes through the advertised SSH address")
    public void publishFromBrowser() throws Exception {
        browser = ReqWeb003CdpBrowser.launch();
        browser.navigate(origin + "/");
        browser.waitForText("Development · No login");
        createAndOpen("Create root group", "development");
        createAndOpen("Create subgroup", "testing");
        createAndOpen("Create repository", "launcher");
        browser.waitForExpression("!!document.querySelector('.repository-clone summary')", "the repository Code menu");
        browser.keyboardActivate("document.querySelector('.repository-clone summary')", "Open the Code menu");
        browser.waitForExpression("!!document.querySelector('.clone-url')", "the SSH clone address");
        cloneUrl = String.valueOf(browser.evaluate("document.querySelector('.clone-url').value"));
        require(cloneUrl.equals("ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/launcher.git"),
                "The browser advertised the wrong loopback SSH endpoint");
        String repo = oneValue("namespace-catalog.sqlite", "SELECT repository_id FROM namespace_repository_catalog WHERE repository_name='launcher'");
        Path source = work.resolve("source");
        git(work, "clone", cloneUrl, source.toString());
        require(git(source, "symbolic-ref", "HEAD").equals(MAIN), "Native Git did not receive the unborn default branch");
        Files.writeString(source.resolve("README.md"), README);
        git(source, "add", "README.md");
        git(source, "commit", "--quiet", "-m", "Publish using the development launcher");
        commit = git(source, "rev-parse", "HEAD");
        git(source, "push", "origin", "HEAD:" + MAIN);
        revisionUrl = origin + "/#/repositories/" + repo + "/revision/" + commit + "/code";
        browser.navigate(revisionUrl);
        requirePinnedReadme();
    }

    @When("the operator restarts the same development launcher")
    public void restartLauncher() throws Exception {
        long first = service.pid();
        stop();
        start("restart", work.resolve("client-key.pub"), data);
        require(first != service.pid(), "The launcher did not start a replacement process");
    }

    @Then("the same browser link and strict native clone recover the commit and the original host key")
    public void verifyRestart() throws Exception {
        require(Arrays.equals(hostKey, Files.readAllBytes(data.resolve(HOST_KEY)))
                        && Arrays.equals(keys, Files.readAllBytes(data.resolve("ssh-public-keys.sqlite")))
                        && installationId.equals(Files.readString(data.resolve("development-installation-id"))),
                "The launcher replaced an existing host, administrator binding, or installation identity");
        browser.reload();
        requirePinnedReadme();
        require(git(work, "ls-remote", cloneUrl, MAIN).equals(commit + "\t" + MAIN), "The native ref changed across restart");
        Path reader = work.resolve("reader");
        git(work, "clone", cloneUrl, reader.toString());
        require(commit.equals(git(reader, "rev-parse", "HEAD")) && README.equals(Files.readString(reader.resolve("README.md"))),
                "Strict clone after restart received another commit or README");
    }

    @Then("an invalid SSH key makes the launcher stop before the web or Git listener starts")
    public void verifyInvalidKey() throws Exception {
        stop();
        Path invalid = Files.writeString(work.resolve("invalid.pub"), "not an OpenSSH public key\n");
        Path rejected = work.resolve("rejected-installation");
        service = launch("invalid", invalid, rejected);
        require(service.waitFor(30, TimeUnit.SECONDS) && service.exitValue() == 2,
                "The launcher did not refuse a malformed explicit enrollment");
        require(!portOpen(origin.getPort()) && !portOpen(sshPort) && Files.notExists(rejected.resolve(HOST_KEY))
                        && !Files.readString(work.resolve("invalid.log")).contains("Development web access"),
                "An invalid SSH key started a listener or created a host identity");
    }

    @Then("the launcher without a key option still opens the no-login web without starting Git SSH")
    public void verifyWebOnlyDefault() throws Exception {
        Path webOnly = work.resolve("web-only");
        start("web-only", null, webOnly);
        browser.navigate(origin + "/");
        browser.waitForText("Development · No login");
        browser.waitForExpression("!!document.querySelector('form[aria-label=\"Create root group\"]')", "the default catalog entry point");
        require(!portOpen(sshPort) && Files.notExists(webOnly.resolve(HOST_KEY))
                        && Files.notExists(webOnly.resolve("ssh-public-keys.sqlite")),
                "The default launcher unexpectedly enabled Git SSH or enrolled a key");
    }

    @After
    public void close() throws Exception {
        try {
            if (browser != null) browser.close();
        } finally {
            stop();
        }
    }

    private void createAndOpen(String action, String name) throws Exception {
        String form = "document.querySelector('form[aria-label=\"" + action + "\"]')";
        browser.waitForExpression("!!" + form, action);
        browser.evaluate("document.querySelectorAll('details').forEach(node => node.open=true); " + form
                + ".querySelector('input').value=" + JSON.writeValueAsString(name));
        browser.keyboardActivate(form + ".querySelector('button[type=submit]')", action);
        String card = "Array.from(document.querySelectorAll('a.entity-card')).find(card => card.querySelector('.entity-title')?.textContent.trim()==="
                + JSON.writeValueAsString(name) + ")";
        browser.waitForExpression("!!(" + card + ")", "the created " + name + " link");
        browser.physicalClick(card, "Open " + name);
    }

    private void requirePinnedReadme() throws Exception {
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent === "
                + JSON.writeValueAsString(README), "the exact published README");
        require(revisionUrl.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate(
                "localStorage.length === 0 && sessionStorage.length === 0 && document.cookie === ''"))
                && browser.requests().stream().filter(req -> req.pathAndQuery().startsWith("/api/"))
                        .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "The launcher required web credentials or changed the pinned revision");
    }

    private void start(String label, Path key, Path root) throws Exception {
        service = launch(label, key, root);
        long deadline = System.nanoTime() + Duration.ofSeconds(40).toNanos();
        while (service.isAlive() && System.nanoTime() < deadline) {
            try {
                var request = HttpRequest.newBuilder(origin.resolve("/api/groups")).timeout(Duration.ofSeconds(2)).GET().build();
                if (http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200 && (key == null || portOpen(sshPort))) return;
            } catch (IOException notListening) {
                // Retry the live process until both listeners are ready.
            }
            Thread.sleep(100);
        }
        throw new AssertionError("The development launcher did not start its loopback services:\n" + Files.readString(work.resolve(label + ".log")));
    }

    private Process launch(String label, Path key, Path root) throws IOException {
        var command = new ArrayList<>(List.of("bash", launcher.toString(), "--acknowledge-single-operator"));
        if (key != null) command.addAll(List.of("--ssh-public-key", key.toString()));
        var builder = new ProcessBuilder(command)
                .directory(work.toFile()).redirectErrorStream(true).redirectOutput(work.resolve(label + ".log").toFile());
        builder.environment().keySet().removeIf(name -> name.startsWith("MAGRATHEA_") || name.startsWith("SPRING_"));
        builder.environment().putAll(Map.of("MAGRATHEA_DEV_DATA_DIRECTORY", root.toString(),
                "MAGRATHEA_DEV_PORT", Integer.toString(origin.getPort()), "MAGRATHEA_DEV_SSH_PORT", Integer.toString(sshPort)));
        builder.environment().remove("SERVER_ADDRESS");
        if (key != null) {
            builder.environment().putAll(Map.of("SERVER_ADDRESS", "192.0.2.1", "MAGRATHEA_SSH_GIT_BIND_HOST", "192.0.2.1",
                    "MAGRATHEA_SSH_GIT_ADVERTISED_HOST", "192.0.2.1"));
        }
        return builder.start();
    }

    private void stop() throws InterruptedException {
        if (service == null || !service.isAlive()) return;
        service.destroy();
        if (!service.waitFor(15, TimeUnit.SECONDS)) {
            service.destroyForcibly();
            require(service.waitFor(15, TimeUnit.SECONDS), "The packaged development process did not exit");
        }
    }

    private String oneValue(String database, String query) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve(database));
                var statement = connection.createStatement(); var rows = statement.executeQuery(query)) {
            require(rows.next(), "The launcher database query returned no row");
            String value = rows.getString(1);
            require(!rows.next(), "The launcher database query returned multiple rows");
            return value;
        }
    }

    private String git(Path cwd, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return run(command, cwd, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1",
                "GIT_AUTHOR_NAME", "Development Launcher", "GIT_AUTHOR_EMAIL", "launcher@example.test",
                "GIT_COMMITTER_NAME", "Development Launcher", "GIT_COMMITTER_EMAIL", "launcher@example.test",
                "GIT_SSH_COMMAND", "ssh -F /dev/null -o StrictHostKeyChecking=yes -o BatchMode=yes -o IdentitiesOnly=yes"
                        + " -o UserKnownHostsFile='" + work.resolve("known_hosts") + "' -i '" + work.resolve("client-key") + "'"));
    }

    private String run(List<String> command, Path cwd, Map<String, String> env) throws Exception {
        Path log = Files.createTempFile(work, "client-", ".log");
        var builder = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().putAll(env);
        var process = builder.start();
        try {
            require(process.waitFor(30, TimeUnit.SECONDS), "The native client did not finish");
            String output = Files.readString(log);
            require(process.exitValue() == 0, "The native client failed:\n" + output);
            return output.strip();
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static ServerSocket reservePort() throws IOException {
        return new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
    }

    private static boolean portOpen(int port) {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 500);
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
