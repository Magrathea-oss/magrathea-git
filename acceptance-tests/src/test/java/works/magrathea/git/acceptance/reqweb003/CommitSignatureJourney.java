package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class CommitSignatureJourney {
    private static final String SIGNATURE_HEADER = "gpgsig -----BEGIN SSH SIGNATURE-----";
    private static final String SIGNED_SUBJECT = "Record an SSH signature on this change";
    private static final String MARKER = "[data-commit-signature]";
    private static final Map<String, String> GIT_ENVIRONMENT = Map.of(
            "GIT_CONFIG_NOSYSTEM", "1", "GIT_CONFIG_GLOBAL", "/dev/null");
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String shell;
    private final String api;
    private final Path directory;
    private final Path seed;
    private String unsigned;
    private String signed;

    CommitSignatureJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path directory) {
        this.steps = steps;
        this.browser = browser;
        this.shell = origin + "/#/repositories/" + repository;
        this.api = "/api/repositories/" + repository;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
    }

    void publish() throws Exception {
        Path key = directory.resolve("commit-fixture-key");
        steps.runAt(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", key.toString()), Map.of(), directory);
        var allowed = Files.writeString(directory.resolve("allowed-signers"),
                "operator@example.test " + Files.readString(key.resolveSibling("commit-fixture-key.pub")));
        git("commit", "--no-gpg-sign", "--allow-empty", "-qm", "Record an unsigned change", "-m", SIGNATURE_HEADER);
        unsigned = git("rev-parse", "HEAD").strip();
        Files.writeString(seed.resolve("signed.txt"), "Tracked signed change\n");
        git("add", "signed.txt");
        git("-c", "gpg.format=ssh", "-c", "user.signingkey=" + key, "commit", "-S", "-qm", SIGNED_SUBJECT);
        signed = git("rev-parse", "HEAD").strip();
        git("-c", "gpg.format=ssh", "-c", "gpg.ssh.allowedSignersFile=" + allowed, "verify-commit", signed);
        steps.updateComparisonBranch(signed);
    }

    void checkGitObjects() throws Exception {
        var history = steps.revisionJson(historyQuery());
        require(signed.equals(history.path("capturedTip").asText()), "History did not retain the signed Git tip");
        for (String oid : List.of(signed, unsigned)) {
            String object = git("cat-file", "commit", oid);
            require(object.contains("\n" + SIGNATURE_HEADER), "The Git fixture did not contain its expected header or message text");
            boolean signedObject = object.substring(0, object.indexOf("\n\n")).contains("\n" + SIGNATURE_HEADER);
            require(signedObject == oid.equals(signed), "The fixture did not distinguish a Git signature from message text");
            var detail = steps.revisionJson(commitQuery(oid));
            var row = history.path("commits").valueStream()
                    .filter(commit -> oid.equals(commit.path("objectId").asText())).findFirst().orElseThrow();
            checkPresence(detail, oid, signedObject);
            checkPresence(row, oid, signedObject);
        }
    }

    private static void checkPresence(JsonNode commit, String oid, boolean signedObject) {
        var metadata = commit.path("metadata");
        var present = metadata.path("signaturePresent");
        require(oid.equals(commit.path("objectId").asText()) && present.isBoolean() && present.asBoolean() == signedObject,
                "The commit response must reflect Git signature presence for the exact object");
        require(!metadata.toString().contains("BEGIN SSH SIGNATURE") && !metadata.has("verification"),
                "The commit metadata disclosed raw signature data or a trust result");
    }

    void browse() throws Exception {
        var history = shell + "/revision/" + signed + "/commits";
        var code = shell + "/revision/" + signed + "/code";
        var plain = shell + "/revision/" + unsigned + "/code";
        var signedRow = "document.querySelector('[data-history-commit=\"" + signed + "\"]')";
        var unsignedRow = "document.querySelector('[data-history-commit=\"" + unsigned + "\"]')";
        browser.setViewport(390, 844, true);
        browser.navigate(code);
        browser.waitForExpression("!!document.querySelector('[data-latest-commit=\"" + signed + "\"] " + MARKER + "')",
                "The captured Code commit displays its signature label");
        steps.updateComparisonBranch(unsigned);
        browser.navigate(plain);
        browser.waitForExpression("!!document.querySelector('[data-latest-commit=\"" + unsigned + "\"]')",
                "Code loads the unsigned captured commit");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + MARKER + "')")),
                "The unsigned Code view inherited another commit's signature label");
        browser.navigate(history);
        browser.waitForExpression("!!" + signedRow + "?.querySelector('" + MARKER + "') && !!" + unsignedRow,
                "The pinned history matches the two recorded commits");
        require(Boolean.TRUE.equals(browser.evaluate("!" + unsignedRow + ".querySelector('" + MARKER + "')")),
                "Signature-like message text marked the unsigned commit");
        browser.keyboardActivate(signedRow + ".querySelector('a.commit-object-link')", "Inspect the signed commit from history");
        browser.waitForExpression("location.href === '" + shell + "/commits/" + signed
                + "' && !!document.querySelector('.commit-inspection " + MARKER + "')", "The exact commit discloses its signature");
        browser.waitForText("Signature present · Unverified");
        browser.back();
        browser.waitForExpression("location.href === '" + history + "' && !!" + signedRow + "?.querySelector('" + MARKER + "')",
                "Back restores the pinned history after the branch moves");
        browser.reload();
        browser.waitForExpression("!!" + signedRow + "?.querySelector('" + MARKER + "')"
                + " && document.documentElement.scrollWidth <= innerWidth", "Reload restores the mobile signature disclosure");
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(historyQuery(), 403);
        steps.assertRevisionFailure(commitQuery(signed), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + MARKER + "')")),
                "The denied repository retained its signature disclosure");
    }

    private String historyQuery() { return "/commits?commitId=" + signed; }
    private static String commitQuery(String oid) { return "/commit?commitId=" + oid; }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "user.name=Operator", "-c", "user.email=operator@example.test"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, GIT_ENVIRONMENT, seed);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
