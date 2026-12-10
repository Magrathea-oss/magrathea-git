package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedLegacyGroupMigrationSteps {
    private static final String ROOT = "foundation";
    private static final String TEAM = ROOT + "/team";
    private static final String TOOLS = TEAM + "/tools";
    private static final String REPO = TOOLS + "/road-runner";
    private static final String MAIN = "refs/heads/main";
    private static final String README = "# <strong>Historical Git snapshot</strong>\n";
    private static final String SIBLING = "release-sibling";
    private static final String SIBLING_README = "# Created after historical cutover\n";
    private static final String CREATE_SIBLING = "{\"name\":\"" + SIBLING + "\"}";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path installation;
    private Path work;
    private String actor;
    private String repository;
    private String original;
    private String existingGroup;
    private String frozenPolicy;
    private String cloneUrl;
    private String snapshot;
    private ReqWeb003CdpBrowser browser;
    private Path backup;
    private Map<Path, String> backupFiles;
    private String migratedParent;
    private String historicalTip;
    private String sibling;
    private String siblingTip;
    private String siblingKey;
    private HttpResponse<String> replayBeforeRestart;
    private String cutoverImage;

    @Before("@REQ-WEB-300")
    public void selectCutoverImage() {
        cutoverImage = System.getenv("MAGRATHEA_HISTORICAL_CUTOVER_TEST_IMAGE");
    }

    @Given("a stopped installation has a path-only hierarchy, legacy Group grants, a hosted repository and an unrelated stable Group")
    public void preparePositive() throws Exception {
        prepareLegacy(true);
    }

    @Given("the selected packaging mode is used for the original installation")
    public void verifyPackagingMode() {
        boolean imageSelected = cutoverImage != null;
        require((imageSelected ? "https" : "http").equals(runtime.origin().getScheme())
                        && imageSelected == runtime.verifiedContainerGeneration(),
                "Historical cutover did not start in the selected packaging mode");
    }

    private void publishLegacyCommit() throws Exception {
        runtime.launch("legacy-groups-original", installation);
        Path writer = work.resolve("migration-source-writer");
        runtime.git(work, "clone", runtime.sshAddress(REPO), writer.toString());
        Files.writeString(writer.resolve("README.md"), README);
        runtime.git(writer, "add", "README.md");
        runtime.git(writer, "commit", "-m", "Put native Git in the legacy installation");
        original = runtime.git(writer, "rev-parse", "HEAD");
        runtime.git(writer, "push", "origin", "HEAD:" + MAIN);
        runtime.stopRuntime();
        frozenPolicy = policyTip();
    }

    private void prepareLegacy(boolean publish) throws Exception {
        runtime.prepareInstallation(true, cutoverImage);
        installation = runtime.dataDirectory();
        work = installation.getParent();
        try (var db = connection("identity-access.sqlite"); var sql = db.createStatement();
                var row = sql.executeQuery("SELECT principal_id FROM local_principal")) {
            require(row.next(), "Fixture administrator is missing");
            actor = row.getString(1);
        }
        String provision = runtime.cli(List.of("ssh-git", "provision", "--data-dir", runtime.commandDataDirectory(installation).toString(),
                "--repository-path", REPO, "--principal", actor, "--public-key-file", runtime.commandPublicKey().toString()), null);
        String prefix = "Repository provisioned: ";
        repository = provision.lines().filter(line -> line.startsWith(prefix)).findFirst().orElseThrow().substring(prefix.length());
        existingGroup = groupId("development");
        require(rows("SELECT canonical_route FROM namespace_group_catalog WHERE canonical_route LIKE 'foundation%'").isEmpty(),
                "The migration fixture must contain path-only Groups");
        if (publish) publishLegacyCommit();
        try (var db = connection("namespace-catalog.sqlite"); var sql = db.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            db.setAutoCommit(false);
            sql.executeUpdate("ALTER TABLE current_group_permission_grant RENAME TO fixture_stable_grants");
            sql.executeUpdate("""
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN ('REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """);
            sql.executeUpdate("""
                    INSERT INTO current_group_permission_grant
                    SELECT principal_id, canonical_route, permission
                    FROM fixture_stable_grants JOIN namespace_group_catalog USING (group_id)
                    """);
            sql.executeUpdate("DROP TABLE fixture_stable_grants");
            sql.executeUpdate("CREATE INDEX current_group_permission_scope_lookup ON current_group_permission_grant(permission_scope, permission, principal_id)");
            try (var grant = db.prepareStatement("INSERT INTO current_group_permission_grant VALUES(?, ?, ?)")) {
                grant.setString(1, actor);
                grant.setString(2, ROOT);
                grant.setString(3, "REPOSITORY_READ");
                grant.executeUpdate();
                grant.setString(2, TEAM);
                grant.setString(3, "REPOSITORY_CREATE");
                grant.executeUpdate();
                grant.setString(2, TOOLS);
                grant.executeUpdate();
            }
            db.commit();
        }
    }

    @When("the operator runs the packaged legacy Group migration twice")
    public void retryMigration() throws Exception {
        verifyResult(runtime.cli(installation, command(), null), 3, true);
        snapshot = dumpCatalog();
        verifyResult(runtime.cli(installation, command(), null), 0, false);
        require(snapshot.equals(dumpCatalog()), "Retry changed the migrated catalog");
    }

    @Then("stable Group IDs and exact parent links survive the retry with the same grants and sibling reservations")
    public void verifyCatalog() throws Exception {
        String root = groupId(ROOT);
        String team = groupId(TEAM);
        String tools = groupId(TOOLS);
        require(existingGroup.equals(groupId("development")), "The existing stable Group lost its identity");
        require(rows("SELECT parent_group_id || ':' || scope FROM namespace_group_catalog WHERE canonical_route IN ('foundation/team', 'foundation/team/tools') ORDER BY canonical_route")
                        .equals(List.of(root + ":" + root, team + ":" + team)), "The stable parents disagree with the legacy hierarchy");
        require(rows("SELECT group_id || ':' || permission FROM current_group_permission_grant JOIN namespace_group_catalog USING (group_id) WHERE canonical_route LIKE 'foundation%' ORDER BY canonical_route")
                        .equals(List.of(root + ":REPOSITORY_READ", team + ":REPOSITORY_CREATE", tools + ":REPOSITORY_CREATE")), "Path grants were lost or broadened");
        require(rows("SELECT parent_group_id || ':' || owner_id FROM namespace_stable_sibling_reservation WHERE owner_type = 'GROUP' AND admitted_name IN ('team', 'tools') ORDER BY admitted_name")
                        .equals(List.of(root + ":" + team, team + ":" + tools)), "The stable Group claims are missing");
        require(rows("SELECT parent_scope FROM namespace_sibling_reservation WHERE parent_scope LIKE 'foundation%' AND sibling_slug IN ('team', 'tools', 'road-runner') ORDER BY parent_scope")
                        .equals(List.of(ROOT, TEAM, TOOLS)), "Compatibility claims were lost");
        require(rows("SELECT repository_id FROM catalog_repository WHERE canonical_path = '" + REPO + "'").equals(List.of(repository))
                        && rows("SELECT repository_id FROM namespace_repository_catalog WHERE repository_id = '" + repository + "'").isEmpty(),
                "Group migration must preserve the hosted identity and its existing admission state");
        require(frozenPolicy.equals(policyTip()), "The private governance commit changed");
    }

    @Then("the restarted application opens the original repository by its migrated parent and protects the occupied names")
    public void verifyCollection() throws Exception {
        runtime.launch("legacy-groups-migrated", installation);
        String bearer = runtime.authenticate();
        String child = "/api/groups/" + groupId(TOOLS) + "/repositories";
        var listing = runtime.request(child, bearer, null, null);
        require(listing.statusCode() == 200 && JSON.readTree(listing.body()).path("repositories").get(0).path("repositoryId").asText().equals(repository),
                "The first authorized request did not browse the legacy repository through its stable parent");
        var repositoryConflict = runtime.request(child, bearer, UUID.randomUUID().toString(), "{\"name\":\"road-runner\"}");
        require(repositoryConflict.statusCode() == 409,
                "Expected the legacy repository sibling conflict, received " + repositoryConflict.statusCode());
        String siblings = "/api/groups/" + groupId(TEAM) + "/repositories";
        require(runtime.request(siblings, bearer, UUID.randomUUID().toString(), "{\"name\":\"tools\"}").statusCode() == 409,
                "The migrated Group lost its stable sibling claim");
        var detail = runtime.request("/api/repositories/" + repository, bearer, null, null);
        require(detail.statusCode() == 200, "Expected the original hosted repository detail");
        cloneUrl = JSON.readTree(detail.body()).path("_links").path("urn:magrathea-git:rel:clone-ssh").required("href").asText();
    }

    @Then("native Git clones the original commit and pushes to the same hosted repository")
    public void verifyNativeGit() throws Exception {
        Path checkout = work.resolve("migrated-checkout");
        runtime.git(work, "clone", cloneUrl, checkout.toString());
        require(original.equals(runtime.git(checkout, "rev-parse", "HEAD")) && README.equals(Files.readString(checkout.resolve("README.md"))),
                "Native clone did not return the original objects");
        runtime.git(checkout, "commit", "--allow-empty", "-m", "Advance the migrated hosted repository");
        runtime.git(checkout, "push", "origin", "HEAD:" + MAIN);
        require(runtime.git(checkout, "rev-parse", "HEAD").equals(runtime.git(work, "--git-dir=" + hosted(), "rev-parse", MAIN)),
                "Native push did not reach the original UUID-addressed storage");
    }

    @When("the operator backs up the former hosted layout and migrates the restored copy through the packaged commands")
    public void restoreAndAdmit() throws Exception {
        String governed = rows("SELECT repository_id FROM repository_governance_metadata").getFirst();
        String governedTip = runtime.git(work, "--git-dir=" + hosted(governed), "rev-parse", MAIN);
        // Recreate the retained historical catalog shape while keeping the real governed binding and objects.
        try (var db = connection("namespace-catalog.sqlite"); var sql = db.createStatement()) {
            String guard = rows("SELECT sql FROM sqlite_schema WHERE name='no_delete_namespace_repository_catalog'").getFirst();
            db.setAutoCommit(false);
            sql.execute("DROP TRIGGER no_delete_namespace_repository_catalog");
            require(sql.executeUpdate("DELETE FROM namespace_repository_catalog WHERE repository_id='" + governed + "'") == 1,
                    "Expected one existing governed fixture repository");
            sql.executeUpdate("DELETE FROM namespace_stable_sibling_reservation WHERE owner_id='" + governed + "'");
            sql.execute(guard);
            db.commit();
        }
        Files.move(installation.resolve("hosted-repositories"), installation.resolve("repositories"));
        backup = copyInstallation(installation, "release-backup");
        backupFiles = PackagedBackupRehearsalSteps.files(backup);
        installation = copyInstallation(backup, "release-restored");
        require(backupFiles.equals(PackagedBackupRehearsalSteps.files(installation)), "The restored bytes differ from the backup");
        retryMigration();
        verifyCatalog();
        migratedParent = groupId(TOOLS);
        var inventory = catalog("inventory-legacy-repositories", "--limit", "20");
        require(inventory.required("nextAfterRepositoryId").isNull() && inventory.required("entries").size() == 2,
                "Both historical kinds must occur in the restored inventory");
        for (var entry : inventory.required("entries")) {
            String id = entry.required("repositoryId").asText();
            String kind = id.equals(repository) ? "VANILLA" : "GOVERNED";
            require((id.equals(repository) || id.equals(governed)) && kind.equals(entry.required("kind").asText())
                            && "ADMISSIBLE".equals(entry.required("status").asText()), "Invalid restored inventory entry");
            require("ADMITTED".equals(catalog("admit-legacy-repository", "--repository-id", id).required("effect").asText())
                            && "REPLAYED".equals(catalog("admit-legacy-repository", "--repository-id", id).required("effect").asText()),
                    "Historical admission did not replay exactly");
        }
        require(rows("SELECT repository_id FROM vanilla_repository_creation_wal").isEmpty(), "Historical admission wrote an online result");
        runtime.launchOpen("release-development", installation);
        require(Files.notExists(installation.resolve("repositories"))
                        && governedTip.equals(runtime.git(work, "--git-dir=" + hosted(governed), "rev-parse", MAIN))
                        && frozenPolicy.equals(policyTip()), "Runtime convergence changed the former hosted or private policy authority");
    }

    @Then("the no-login browser traverses the migrated hierarchy and displays the original native Git snapshot")
    public void browseRestoredDevelopment() throws Exception {
        browser = runtime.launchBrowser();
        browser.navigate(runtime.origin() + "/");
        for (String name : List.of("foundation", "team", "tools")) openCard(name);
        browser.waitForExpression("location.hash === '#/groups/" + migratedParent + "'", "the migrated stable parent");
        require(Boolean.TRUE.equals(browser.evaluate("Array.from(document.querySelectorAll('[aria-label=\"Context breadcrumbs\"] .crumb'))"
                        + ".map(item => item.textContent.trim()).join('/') === 'Groups/" + TOOLS + "'")),
                "The migrated catalog lost a breadcrumb");
        openCard("road-runner");
        verifyCode(repository, original, README);
        require(browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                        .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent), "Development browsing sent a bearer");
    }

    @Then("a native Git client clones that snapshot through the advertised SSH address and advances the same historical repository")
    public void advanceHistoricalGit() throws Exception {
        cloneUrl = sshLink(repository, null);
        Path checkout = work.resolve("release-historical-checkout");
        runtime.git(work, "clone", cloneUrl, checkout.toString());
        require(original.equals(runtime.git(checkout, "rev-parse", "HEAD")) && README.equals(Files.readString(checkout.resolve("README.md"))),
                "The advertised clone did not preserve the original snapshot");
        historicalTip = publish(checkout, "# Published in the restored installation\n");
        require(historicalTip.equals(runtime.git(work, "--git-dir=" + hosted(), "rev-parse", MAIN)),
                "Native push targeted a replacement repository");
    }

    @When("the operator restarts the restored copy in LOCAL mode and opens the original pinned page")
    public void startAuthenticated() throws Exception {
        runtime.stopRuntime();
        runtime.launch("release-local", installation);
        browser.navigate(pinnedCode(repository, original));
        browser.reload();
    }

    @Then("the page requires sign-in and reopens the same historical commit for the original administrator")
    public void signInToHistorical() throws Exception {
        signInToPinnedCode(repository, original, README);
    }

    @When("the operator creates a VANILLA sibling from the migrated group and publishes to it with native Git")
    public void publishSibling() throws Exception {
        browser.evaluate("location.hash = '#/groups/" + migratedParent + "'");
        String form = "document.querySelector('form[aria-label=\"Create repository\"]')";
        browser.waitForExpression("!!" + form, "the migrated Group creation capability");
        browser.evaluate(form + ".closest('details').open=true; " + form + ".elements.name.value='" + SIBLING + "'");
        browser.physicalClick(form + ".querySelector('button[type=submit]')", "Create a VANILLA sibling");
        openCard(SIBLING);
        var recorded = rows("""
                SELECT r.repository_id || ':' || w.idempotency_key || ':' || w.principal_id || ':' || w.parent_group_id
                FROM namespace_repository_catalog r JOIN vanilla_repository_creation_wal w USING (repository_id)
                WHERE r.repository_name='release-sibling' AND r.repository_state='READY' AND r.repository_kind='VANILLA'
                  AND w.status='COMPLETED' AND w.revision=2
                """);
        require(recorded.size() == 1, "Browser creation did not commit one ready sibling and exact result");
        var tuple = recorded.getFirst().split(":");
        sibling = UUID.fromString(tuple[0]).toString();
        siblingKey = UUID.fromString(tuple[1]).toString();
        require(!sibling.equals(repository) && actor.equals(tuple[2]) && migratedParent.equals(tuple[3]), "The sibling used a different authority");
        String bearer = runtime.authenticate();
        replayBeforeRestart = replaySibling(bearer);
        Path checkout = work.resolve("release-sibling-checkout");
        runtime.git(work, "-c", "init.defaultBranch=other", "-c", "protocol.version=2", "clone", sshLink(sibling, bearer), checkout.toString());
        require("main".equals(runtime.git(checkout, "symbolic-ref", "--short", "HEAD")), "Git did not retain the advertised unborn default");
        siblingTip = publish(checkout, SIBLING_README);
        browser.navigate(pinnedCode(sibling, siblingTip));
        browser.reload();
        signInToPinnedCode(sibling, siblingTip, SIBLING_README);
    }

    @Then("another LOCAL restart retains both Git histories, the exact creation result and the original backup")
    public void verifyCutoverRestart() throws Exception {
        runtime.stopRuntime();
        runtime.launch("release-local-restarted", installation);
        browser.reload();
        signInToPinnedCode(sibling, siblingTip, SIBLING_README);
        String bearer = runtime.authenticate();
        var replay = replaySibling(bearer);
        require(replayBeforeRestart.body().equals(replay.body()) && replayBeforeRestart.headers().firstValue("Location").equals(
                        replay.headers().firstValue("Location")), "LOCAL restart changed the retained creation result");
        Path historical = work.resolve("release-historical-after-restart");
        Path created = work.resolve("release-sibling-after-restart");
        runtime.git(work, "clone", sshLink(repository, bearer), historical.toString());
        runtime.git(work, "clone", sshLink(sibling, bearer), created.toString());
        require(historicalTip.equals(runtime.git(historical, "rev-parse", "HEAD"))
                        && original.equals(runtime.git(historical, "rev-parse", "HEAD^"))
                        && README.stripTrailing().equals(runtime.git(historical, "show", original + ":README.md"))
                        && siblingTip.equals(runtime.git(created, "rev-parse", "HEAD"))
                        && SIBLING_README.equals(Files.readString(created.resolve("README.md"))), "Native clone did not retain both histories");
        require(backupFiles.equals(PackagedBackupRehearsalSteps.files(backup)) && frozenPolicy.equals(policyTip()),
                "The retained backup or private policy changed during cutover");
    }

    private Path copyInstallation(Path source, String name) throws Exception {
        Path copy = Files.createDirectory(work.resolve(name), PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        runtime.run(List.of("cp", "-a", "--", source + "/.", copy.toString()), work, Map.of(), null);
        return copy;
    }

    private JsonNode catalog(String operation, String... options) throws Exception {
        var args = new ArrayList<>(List.of("catalog", operation, "--data-dir", runtime.commandDataDirectory(installation).toString()));
        args.addAll(List.of(options));
        return JSON.readTree(runtime.cli(installation, args, null).lines().filter(line -> line.startsWith("{")).findFirst().orElseThrow());
    }

    private void openCard(String name) {
        String card = "Array.from(document.querySelectorAll('.entity-card')).find(item => item.querySelector('.entity-title')?.textContent.trim()==='" + name + "')";
        browser.waitForExpression("!!(" + card + ")", "catalog entry " + name);
        browser.physicalClick(card, "Open " + name);
    }

    private void verifyCode(String id, String commit, String readme) {
        browser.waitForExpression("location.hash.startsWith('#/repositories/" + id + "/') && !!document.querySelector('[data-latest-commit=\""
                + commit + "\"]') && !!document.querySelector('.repository-readme-content')", "Code from native Git " + commit);
        require(readme.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent"))
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content strong')"
                        + " && !document.querySelector('a[href*=\"/pull-requests\"], a[href*=\"/policy\"], a[href*=\"/governance\"]')"))
                        && List.of("README.md").equals(browser.evaluate("Array.from(document.querySelectorAll('[data-root-entry]')).map(entry=>entry.dataset.rootEntry)")),
                "Code must show the native tree and literal README with admitted VANILLA affordances");
    }

    private String pinnedCode(String id, String commit) {
        return runtime.origin() + "/#/repositories/" + id + "/revision/" + commit + "/code";
    }

    private void signInToPinnedCode(String id, String commit, String readme) throws Exception {
        var discovery = runtime.request("/api", null, null, null);
        var links = JSON.readTree(discovery.body()).required("_links");
        require(discovery.statusCode() == 200 && links.size() == 2 && links.has("urn:magrathea-git:rel:local-credential-exchange")
                        && runtime.request("/api/repositories/" + id, null, null, null).statusCode() == 401,
                "LOCAL anonymous discovery disclosed the migrated repository");
        runtime.signIn(browser);
        verifyCode(id, commit, readme);
        require(pinnedCode(id, commit).equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate(
                "localStorage.length===0 && sessionStorage.length===0 && document.cookie===''")),
                "LOCAL sign-in changed the pinned address or persisted its bearer");
    }

    private String sshLink(String id, String bearer) throws Exception {
        var detail = runtime.request("/api/repositories/" + id, bearer, null, null);
        require(detail.statusCode() == 200, "The packaged catalog must advertise the admitted repository");
        return JSON.readTree(detail.body()).required("_links").required("urn:magrathea-git:rel:clone-ssh").required("href").asText();
    }

    private String publish(Path checkout, String readme) throws Exception {
        Files.writeString(checkout.resolve("README.md"), readme);
        runtime.git(checkout, "add", "README.md");
        runtime.git(checkout, "commit", "-m", "Publish on the restored installation");
        runtime.git(checkout, "push", "origin", "HEAD:" + MAIN);
        return runtime.git(checkout, "rev-parse", "HEAD");
    }

    private HttpResponse<String> replaySibling(String bearer) throws Exception {
        var replay = runtime.request("/api/groups/" + migratedParent + "/repositories", bearer, siblingKey, CREATE_SIBLING);
        require(replay.statusCode() == 201 && replay.headers().firstValue("Location").orElseThrow().equals("/api/repositories/" + sibling),
                "The original key did not return the same sibling UUID");
        return replay;
    }

    @Given("^a stopped path-only catalog has (.*)$")
    public void prepareDefect(String defect) throws Exception {
        prepareLegacy(false);
        try (var db = connection("namespace-catalog.sqlite"); var sql = db.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            switch (defect) {
                case "a legacy parent that disagrees with the child path" -> sql.executeUpdate("UPDATE namespace_group SET parent_path='foundation' WHERE path='foundation/team/tools'");
                case "a repository claiming the same sibling as a subgroup" -> sql.executeUpdate("INSERT INTO catalog_repository VALUES ('20bc8e75-eec4-4cf3-997a-46e75362a9ce', 'foundation/team', 'tools', 'foundation/team/tools')");
                case "an unsupported legacy grant table" -> sql.executeUpdate("ALTER TABLE current_group_permission_grant ADD COLUMN note TEXT");
                default -> throw new AssertionError("Unrecognized migration fixture");
            }
        }
        snapshot = dumpCatalog();
    }

    @When("the operator invokes the packaged Group migration on the rejected catalog")
    public void reject() throws Exception {
        String reply = runtime.rejectedCli(command(), 4);
        require(reply.contains("Legacy Group migration unavailable.") && !reply.contains("foundation") && !reply.contains("SQLITE"),
                "Rejection must be bounded and omit tenant data");
    }

    @Then("the command refuses the installation without changing its Group identities, grant schema or reservations")
    public void verifyUnchanged() throws Exception {
        require(snapshot.equals(dumpCatalog()), "The rejected transaction changed the catalog");
    }

    private List<String> command() {
        return List.of("catalog", "migrate-legacy-groups", "--data-dir", runtime.commandDataDirectory(installation).toString());
    }

    private String groupId(String route) throws Exception {
        return UUID.fromString(rows("SELECT group_id FROM namespace_group_catalog WHERE canonical_route = '" + route + "'").getFirst()).toString();
    }

    private List<String> rows(String query) throws Exception {
        List<String> values = new ArrayList<>();
        try (var db = connection("namespace-catalog.sqlite"); var sql = db.createStatement(); var result = sql.executeQuery(query)) {
            while (result.next()) values.add(result.getString(1));
        }
        return values;
    }

    private java.sql.Connection connection(String filename) throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + installation.resolve(filename).toUri() + "?mode=rw");
    }

    private String dumpCatalog() throws Exception {
        return runtime.run(List.of("python3", "-c", "import sqlite3,sys\nwith sqlite3.connect(sys.argv[1]) as db:\n print('\\n'.join(db.iterdump()))",
                installation.resolve("namespace-catalog.sqlite").toString()), work, Map.of(), null);
    }

    private static void verifyResult(String reply, int groups, boolean grants) throws Exception {
        var outcome = JSON.readTree(reply.lines().filter(line -> line.startsWith("{")).findFirst().orElseThrow());
        require(outcome.required("groupsAssigned").asInt() == groups && outcome.required("grantsMigrated").asBoolean() == grants,
                "Unexpected migration outcome");
    }

    private Path hosted() {
        return hosted(repository);
    }

    private Path hosted(String id) {
        String storage = Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.US_ASCII));
        return installation.resolve("hosted-repositories").resolve(storage + ".git");
    }

    private String policyTip() throws Exception {
        return runtime.git(work, "--git-dir=" + installation.resolve("governance.git"), "rev-parse", "refs/heads/governance");
    }

    @After("@REQ-SQLITE-020 or @REQ-SQLITE-021 or @REQ-WEB-300")
    public void stop() throws Exception {
        try {
            if (browser != null) browser.close();
        } finally {
            runtime.cleanUp();
        }
    }

    private static void require(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
}
