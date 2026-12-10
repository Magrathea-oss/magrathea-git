package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.ObjectMapper;
import works.magrathea.git.bootstrap.MagratheaGitApplication;

final class LocalKeyEnrollmentJourney {
    private static final String README = "# Published with the enrolled SSH key\n";
    private static final String READ_REF = "refs/heads/main";
    private final OpenDevelopmentAccessSteps steps;
    private final Path directory;
    private final Path data;
    private final UUID administrator;
    private final URI origin;
    private String repository;
    private String commit;
    private String cloneUrl;

    LocalKeyEnrollmentJourney(OpenDevelopmentAccessSteps steps, Path directory, Path data, UUID administrator, URI origin) {
        this.steps = steps;
        this.directory = directory;
        this.data = data;
        this.administrator = administrator;
        this.origin = origin;
    }

    void enrollTwice() throws Exception {
        require(Files.notExists(data.resolve("namespace-catalog.sqlite")) && Files.notExists(data.resolve("ssh-public-keys.sqlite")),
                "The installation already had an SSH catalog before enrollment");
        String expected = "SSH public key enrolled for: " + administrator;
        var first = enroll();
        require(first.exitCode() == 0 && first.output().equals(expected) && first.error().isEmpty(),
                "The stopped-service command did not enroll the initialized administrator's SSH key: " + first.error());
        byte[] beforeReplay = Files.readAllBytes(data.resolve("ssh-public-keys.sqlite"));
        require(first.equals(enroll()) && java.util.Arrays.equals(beforeReplay, Files.readAllBytes(data.resolve("ssh-public-keys.sqlite"))),
                "An exact enrollment replay changed the receipt or persisted key database");
    }

    void verifyKeyOnlyState() throws Exception {
        require(keyState().equals(administrator + ":1"), "The SSH key did not bind to the immutable local administrator");
        for (String database : List.of("namespace-catalog.sqlite", "ssh-public-keys.sqlite")) {
            require(Files.getPosixFilePermissions(data.resolve(database)).equals(PosixFilePermissions.fromString("rw-------")),
                    "An installation database is not owner-only: " + database);
        }
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.createStatement()) {
            for (String table : List.of("namespace_group", "namespace_group_catalog", "catalog_repository", "namespace_repository_catalog",
                    "current_repository_permission_grant", "vanilla_repository_provisioning")) {
                try (var rows = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                    require(rows.next() && rows.getInt(1) == 0, "SSH key enrollment created an unrelated catalog row: " + table);
                }
            }
        }
        try (var hosted = Files.list(data.resolve("hosted-repositories"))) {
            require(hosted.findAny().isEmpty(), "SSH key enrollment provisioned a Git repository");
        }
    }

    void publish(String repositoryId) throws Exception {
        repository = repositoryId;
        var detail = steps.get("/api/repositories/" + repository);
        require(detail.statusCode() == 200, "The no-login browser-created repository was not available");
        cloneUrl = new ObjectMapper().readTree(detail.body()).path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
        URI advertised = URI.create(cloneUrl);
        require(advertised.getScheme().equals("ssh") && advertised.getUserInfo().equals("git")
                        && advertised.getHost().equals("127.0.0.1") && advertised.getPath().equals("/~/development/testing/sandbox.git"),
                "Code did not advertise the fixed-git SSH clone URL");
        Path source = directory.resolve("enrolled-key-source");
        git(directory, "clone", cloneUrl, source.toString());
        Files.writeString(source.resolve("README.md"), README);
        git(source, "add", "README.md");
        git(source, "commit", "-m", "Publish through the enrolled key");
        commit = git(source, "rev-parse", "HEAD");
        git(source, "push", "origin", "HEAD:" + READ_REF);
        require(git(directory, "ls-remote", cloneUrl, READ_REF).equals(commit + "\t" + READ_REF), "Native Git did not publish the pinned ref");
    }

    void verifyRestart(ReqWeb003CdpBrowser browser) throws Exception {
        browser.navigate(origin + "/#/repositories/" + repository + "/revision/" + commit + "/code");
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent === "
                + new ObjectMapper().writeValueAsString(README), "the pinned Git commit after restart");
        require(browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                        .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent), "The development browser sent a bearer");
        Path fresh = directory.resolve("enrolled-key-fresh-clone");
        git(directory, "clone", "--branch", "main", cloneUrl, fresh.toString());
        require(commit.equals(git(fresh, "rev-parse", "HEAD")) && README.equals(Files.readString(fresh.resolve("README.md"))),
                "Fresh native Git clone retrieved a different commit");
    }

    void verifyRunningLock() throws Exception {
        var attempt = enroll();
        require(attempt.exitCode() == 4 && attempt.output().isEmpty() && keyState().equals(administrator + ":1"),
                "The running installation lock did not refuse enrollment");
    }

    void verifyReadDenied() throws Exception {
        require(steps.get("/api/repositories/" + repository).statusCode() == 404, "The browser retained access after the repository READ grant was removed");
        var process = new ProcessBuilder("git", "ls-remote", cloneUrl, READ_REF)
                .directory(directory.toFile()).redirectErrorStream(true).redirectOutput(directory.resolve("enrollment-denial.log").toFile());
        process.environment().putAll(steps.gitEnvironment());
        Process remote = process.start();
        try {
            require(remote.waitFor(20, TimeUnit.SECONDS) && remote.exitValue() != 0
                            && !Files.readString(directory.resolve("enrollment-denial.log")).contains(commit)
                            && keyState().equals(administrator + ":1"), "Accepted SSH key bypassed the current repository READ grant");
        } finally {
            if (remote.isAlive()) remote.destroyForcibly();
        }
    }

    void verifyRefusedBindings() throws Exception {
        assertRefusedKeyState(administrator, false);
        assertRefusedKeyState(UUID.randomUUID(), true);
    }

    private void assertRefusedKeyState(UUID principal, boolean active) throws Exception {
        try (var connection = openKeys();
                var statement = connection.prepareStatement("UPDATE ssh_public_key SET principal=?, active=?")) {
            statement.setString(1, principal.toString());
            statement.setInt(2, active ? 1 : 0);
            require(statement.executeUpdate() == 1, "The SSH key fixture was not singular");
        }
        var attempt = enroll();
        require(attempt.exitCode() == 3 && attempt.output().isEmpty()
                        && keyState().equals(principal + (active ? ":1" : ":0")),
                "Stopped-service enrollment rebound or reactivated a key");
    }

    private java.sql.Connection openKeys() throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + data.resolve("ssh-public-keys.sqlite"));
    }

    private String keyState() throws Exception {
        try (var connection = openKeys(); var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT principal, active FROM ssh_public_key")) {
            require(rows.next(), "SSH key is missing");
            String state = rows.getString(1) + ":" + rows.getInt(2);
            require(!rows.next(), "SSH key enrollment duplicated a row");
            return state;
        }
    }

    private String git(Path path, String... args) throws Exception {
        var command = new java.util.ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), path).strip();
    }

    private Receipt enroll() throws Exception {
        var output = new ByteArrayOutputStream();
        var error = new ByteArrayOutputStream();
        String[] arguments = {"ssh-git", "enroll-local-key", "--data-dir", data.toString(),
                "--public-key-file", directory.resolve("client-key.pub").toString()};
        try (var out = new PrintStream(output, false, StandardCharsets.UTF_8);
                var err = new PrintStream(error, false, StandardCharsets.UTF_8)) {
            var result = MagratheaGitApplication.launch(arguments, InputStream.nullInputStream(), () -> null, out, err,
                    () -> { throw new AssertionError("Stopped-service enrollment started the web listener"); });
            return new Receipt(result.exitCode(), output.toString(StandardCharsets.UTF_8).strip(), error.toString(StandardCharsets.UTF_8).strip());
        }
    }

    private record Receipt(int exitCode, String output, String error) {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
