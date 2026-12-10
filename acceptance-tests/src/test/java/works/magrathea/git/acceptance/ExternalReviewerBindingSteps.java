package works.magrathea.git.acceptance;

import static org.springframework.util.Assert.isTrue;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.util.UUID;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

public final class ExternalReviewerBindingSteps {
    private static final String ISSUER = "https://id.example.test";
    private static final String FIRST = "Ålice-42";
    private static final String SECOND = "A\u030Alice-42";
    private final OidcBearerAdmissionAcceptanceHarness runtime = new OidcBearerAdmissionAcceptanceHarness();
    private UUID first;
    private UUID second;
    private String firstToken;
    private String secondToken;

    @After("@REQ-AUTH-008")
    public void close() throws Exception {
        runtime.close();
    }

    @Given("an owner-only installation and a trusted HTTPS issuer for two external reviewers")
    public void installation() throws Exception {
        runtime.configureOidc("OIDC", ISSUER, "magrathea-api");
        runtime.startTrustedHttpsIssuer("issuer", ISSUER);
    }

    @When("the owner enables the first reviewer's exact issuer and subject twice through the local command")
    public void enableFirst() {
        first = enable(FIRST);
        isTrue(first.equals(enable(FIRST)), "Enabling the same pair changed the immutable principal");
    }

    @Then("both results identify the same generated principal and only the matching signed token is admitted")
    public void admitFirst() {
        runtime.startReviewerAdmission();
        firstToken = runtime.signedReviewerToken(FIRST);
        secondToken = runtime.signedReviewerToken(SECOND);
        runtime.assertReviewerAdmission(firstToken, first);
        runtime.assertReviewerAdmission(secondToken, null);
    }

    @When("the owner disables the first binding and repeats the operation")
    public void disableFirst() {
        run("disable", ISSUER, FIRST, 0);
        run("disable", ISSUER, FIRST, 0);
    }

    @Then("the same unexpired token is denied and disabling an unknown pair creates no binding")
    public void revoked() throws Exception {
        runtime.assertReviewerAdmission(firstToken, null);
        run("disable", ISSUER, SECOND, 0);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + runtime.bindingDirectory().resolve("oidc-bindings.sqlite"));
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT issuer, subject, principal_id, active FROM oidc_principal_binding")) {
            isTrue(rows.next(), "Revocation lost the binding");
            isTrue(ISSUER.equals(rows.getString(1)), "Revocation changed the issuer");
            isTrue(FIRST.equals(rows.getString(2)), "Revocation changed the subject");
            isTrue(first.toString().equals(rows.getString(3)), "Revocation changed the principal");
            isTrue(rows.getInt(4) == 0, "The revoked binding is still active");
            isTrue(!rows.next(), "Disabling an unknown pair created a binding");
        }
    }

    @When("the owner restores the first binding and enables the second reviewer")
    public void enableBoth() {
        isTrue(first.equals(enable(FIRST)), "Enabling the same pair changed the immutable principal");
        second = enable(SECOND);
        isTrue(!first.equals(second), "Distinct external pairs were linked");
    }

    @Then("each signed token resolves to its own stable principal without granting review permission")
    public void admitBoth() {
        runtime.assertReviewerAdmission(firstToken, first);
        runtime.assertReviewerAdmission(secondToken, second);
        isTrue(Files.notExists(runtime.bindingDirectory().resolve("pull-requests.sqlite")), "Unexpected review store");
        isTrue(Files.notExists(runtime.bindingDirectory().resolve("namespace-catalog.sqlite")), "Unexpected catalog store");
        run("disable", ISSUER + "/", FIRST, 0);
        runtime.assertReviewerAdmission(firstToken, first);
    }

    @Then("an installation lock held by another operation prevents a binding change")
    public void heldLock() {
        try (var lock = OwnerOnlyInstallationLock.acquire(runtime.bindingDirectory())) {
            run("disable", ISSUER, FIRST, 4);
            isTrue(lock.isHeld(), "The incumbent lost the lock");
            runtime.assertReviewerAdmission(firstToken, first);
        }
    }

    @Then("owner commands preserve assigned legacy identities and reject malformed stored principal IDs atomically")
    public void legacyIdentities() throws Exception {
        UUID historical = UUID.randomUUID();
        try (var database = DriverManager.getConnection("jdbc:sqlite:" + runtime.bindingDirectory().resolve("oidc-bindings.sqlite"));
                var insert = database.prepareStatement(
                        "INSERT INTO oidc_principal_binding(issuer,subject,principal_id,active) VALUES(?,?,?,0)")) {
            insert.setString(1, ISSUER);
            insert.setString(2, "historical");
            insert.setString(3, historical.toString());
            insert.executeUpdate();
            insert.setString(2, "unassigned");
            insert.setNull(3, java.sql.Types.VARCHAR);
            insert.executeUpdate();
            insert.setString(2, "invalid");
            insert.setString(3, "1-1-1-1-1");
            insert.executeUpdate();
            isTrue(historical.equals(enable("historical")), "Reactivation replaced a historical principal");
            UUID assigned = enable("unassigned");
            runtime.assertReviewerAdmission(runtime.signedReviewerToken("unassigned"), assigned);
            run("enable", ISSUER, "invalid", 4);
            try (var query = database.createStatement();
                    var rows = query.executeQuery("SELECT active, principal_id FROM oidc_principal_binding WHERE subject='invalid'")) {
                isTrue(rows.next() && rows.getInt(1) == 0 && "1-1-1-1-1".equals(rows.getString(2)),
                        "Malformed binding was changed");
            }
        }
    }

    private UUID enable(String subject) {
        return UUID.fromString(run("enable", ISSUER, subject, 0).strip());
    }

    private String run(String action, String issuer, String subject, int expectedStatus) {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        try (var out = new PrintStream(output, true, StandardCharsets.UTF_8);
                var err = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
            var result = MagratheaGitApplication.launch(new String[]{"oidc-binding", action, "--data-dir",
                    runtime.bindingDirectory().toString(), "--issuer", issuer, "--subject", subject},
                    InputStream.nullInputStream(), () -> null, out, err,
                    () -> { throw new AssertionError("The binding owner command fell through to web startup"); });
            isTrue(result.osLocalCommand(), "Expected an OS-local binding operation");
            isTrue(expectedStatus == result.exitCode(), "Unexpected binding command result " + result.exitCode() + " " + errors.toString(StandardCharsets.UTF_8));
        }
        return output.toString(StandardCharsets.UTF_8);
    }
}
