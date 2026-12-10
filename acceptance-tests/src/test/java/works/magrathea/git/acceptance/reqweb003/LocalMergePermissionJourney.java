package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.UUID;
import works.magrathea.git.bootstrap.MagratheaGitApplication;

record LocalMergePermissionJourney(ReviewMergeAssessmentJourney fixture, String vanilla) {
    void requireSetup() {
        fixture.browser().setViewport(390, 844, true);
        fixture.browser().waitForText("You do not have merge permission.");
        fixture.browser().keyboardActivate("document.querySelector('[data-merge-permission-setup] summary')", "Show local merge setup");
        String expected = "bash scripts/dev-web.sh --acknowledge-single-operator --enable-review-merge " + fixture.repository();
        Object observed = fixture.browser().evaluate("document.querySelector('[data-merge-permission-setup] code')?.textContent");
        check(expected.equals(observed), "Missing scoped local merge setup for the governed review");
        check(Boolean.TRUE.equals(fixture.browser().evaluate(
                "document.querySelector('[data-merge-permission-setup]').open && document.documentElement.scrollWidth <= innerWidth")),
                "The expanded local command exceeds the mobile viewport");
    }

    void refuseLive() {
        command("enable-merge", fixture.repository(), 4, "Stop the service");
    }

    void enable() {
        command("enable-merge", fixture.repository(), 0, "Merge permission enabled for " + fixture.repository());
    }

    void grant() throws Exception {
        command("enable-merge", vanilla, 3, "Repository unavailable");
        command("enable-merge", UUID.randomUUID().toString(), 3, "Repository unavailable");
        command("enable-merge", "1-1-1-1-1", 2, "Usage");
        enable();
        command("enable-merge", fixture.repository(), 0, "Merge permission already enabled for " + fixture.repository());
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + fixture.data().resolve("pull-requests.sqlite"));
                var query = db.createStatement();
                var rows = query.executeQuery("SELECT repository_id,principal_id FROM pull_request_merge_permission WHERE allowed=1")) {
            check(rows.next() && fixture.repository().equals(rows.getString(1))
                    && fixture.actor().equals(rows.getString(2)) && !rows.next(), "Merge permission escaped the selected repository and operator");
        }
    }

    void inspectGrant() {
        fixture.browser().reload();
        fixture.browser().waitForText("You have merge permission.");
        fixture.browser().waitForText("0 of 2 required approvals");
        check(Boolean.TRUE.equals(fixture.browser().evaluate(
                "!document.querySelector('[data-merge-permission-setup], [data-merge-request]')")),
                "A permission grant retained setup instructions or bypassed review requirements");
    }

    void revoke() throws Exception {
        changeReadGrant(false);
        try {
            command("enable-merge", fixture.repository(), 3, "Repository unavailable");
            command("disable-merge", fixture.repository(), 0, "Merge permission disabled for " + fixture.repository());
            command("disable-merge", fixture.repository(), 0, "Merge permission already disabled for " + fixture.repository());
        } finally {
            changeReadGrant(true);
        }
    }

    private void changeReadGrant(boolean restore) throws Exception {
        String sql = restore
                ? "INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_READ')"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'";
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + fixture.data().resolve("namespace-catalog.sqlite"));
                var write = db.prepareStatement(sql)) {
            write.setString(1, fixture.actor());
            write.setString(2, fixture.repository());
            check(write.executeUpdate() == 1, "Unable to change scoped catalog grant in the fixture");
        }
    }

    private void command(String operation, String repository, int status, String message) {
        var output = new ByteArrayOutputStream();
        try (var stream = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            var result = MagratheaGitApplication.launch(
                    new String[] {"review-access", operation, "--data-dir", fixture.data().toString(), "--repository", repository},
                    InputStream.nullInputStream(), () -> { throw new AssertionError("Unexpected password prompt"); },
                    stream, stream, () -> { throw new AssertionError("Unexpected service startup"); });
            String text = output.toString(StandardCharsets.UTF_8);
            check(result.osLocalCommand() && result.exitCode() == status && text.contains(message),
                    "Unexpected result for " + operation + " (" + result.exitCode() + "): " + text);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
