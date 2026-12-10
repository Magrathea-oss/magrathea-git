package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

record LocalReviewEnablementJourney(Path data, String repository, UUID operator) {
    private int enable(String id, String expectedOutput) {
        var output = new ByteArrayOutputStream();
        try (var stream = new PrintStream(output)) {
            var result = MagratheaGitApplication.launch(
                    new String[] {"review-access", "enable", "--data-dir", data.toString(), "--repository", id},
                    InputStream.nullInputStream(), () -> { throw new AssertionError("Unexpected login prompt"); },
                    stream, stream, () -> { throw new AssertionError("Local review command fell through to web startup"); });
            if (!result.osLocalCommand()) throw new AssertionError("Expected an OS-local command");
            if (!output.toString().contains(expectedOutput)) throw new AssertionError("Unexpected command outcome: " + output);
            return result.exitCode();
        }
    }

    private String jdbc() { return "jdbc:sqlite:" + data.resolve("pull-requests.sqlite"); }

    void refuseLive() {
        if (enable(repository, "Stop the service") != 4) throw new AssertionError("Enabled review access without the installation lock");
    }

    void enableTwice() {
        if (enable(repository, "Code Review enabled for " + repository) != 0
                || enable(repository, "Code Review already enabled for " + repository) != 0) throw new AssertionError("Local enablement or repeat refused");
    }

    void requireGrant(boolean allowed) throws Exception {
        try (var connection = DriverManager.getConnection(jdbc()); var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT repository_id,principal_id,allowed FROM pull_request_read_permission")) {
            if (!rows.next() || !repository.equals(rows.getString(1)) || !operator.toString().equals(rows.getString(2))
                    || rows.getBoolean(3) != allowed || rows.next()) throw new AssertionError("Wrong durable grant scope or value");
        }
    }

    void revoke() {
        try (var store = new SqlitePullRequestRepositoryAdapter(jdbc(), 1, 8)) {
            store.setReadPermission(repository, operator.toString(), false).block();
        }
    }

    void refuseInvalidRequests() throws Exception {
        if (enable(repository, "Repository unavailable") != 3
                || enable(UUID.randomUUID().toString(), "Repository unavailable") != 3
                || enable("1-1-1-1-1", "Usage:") != 2) {
            throw new AssertionError("Invalid or unreadable repository accepted");
        }
        requireGrant(false);
    }
}
