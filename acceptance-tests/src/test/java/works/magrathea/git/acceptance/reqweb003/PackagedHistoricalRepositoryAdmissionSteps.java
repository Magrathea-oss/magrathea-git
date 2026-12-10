package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedHistoricalRepositoryAdmissionSteps {
    private static final String VANILLA_PATH = "development/historical-vanilla";
    private static final String MAIN = "refs/heads/main";
    private static final String README = "Existing native Git history.\n";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path data;
    private Path work;
    private Path policy;
    private Path vanillaStorage;
    private String vanilla;
    private String governed;
    private String parent;
    private String selected;
    private String vanillaTip;
    private String governedTip;
    private String policyTip;
    private String originalCatalog;
    private List<String> originalGrants;
    private List<String> originalWal;
    private List<String> faultRefs;
    private List<JsonNode> inventory;

    @Given("a stopped LOCAL installation has native Git history and exact legacy records for a VANILLA and a GOVERNED repository")
    public void preparePositive() throws Exception {
        prepare(true);
    }

    private void prepare(boolean populate) throws Exception {
        runtime.prepareInstallation(true);
        data = runtime.dataDirectory();
        work = data.getParent();
        policy = data.resolve("governance.git");
        parent = rows("SELECT group_id FROM namespace_group_catalog WHERE canonical_route='development'").getFirst();
        governed = rows("SELECT repository_id FROM repository_governance_metadata").getFirst();
        String actor;
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("identity-access.sqlite").toUri() + "?mode=ro");
                var sql = db.createStatement(); var principal = sql.executeQuery("SELECT principal_id FROM local_principal")) {
            require(principal.next(), "Missing LOCAL administrator");
            actor = principal.getString(1);
        }
        String prefix = "Repository provisioned: ";
        vanilla = runtime.cli(List.of("ssh-git", "provision", "--data-dir", data.toString(), "--repository-path", VANILLA_PATH,
                        "--principal", actor, "--public-key-file", work.resolve("client-key.pub").toString()), null)
                .lines().filter(line -> line.startsWith(prefix)).findFirst().orElseThrow().substring(prefix.length());
        vanillaStorage = storage(vanilla);
        if (populate) {
            runtime.launch("historical-legacy", data);
            Path writer = work.resolve("legacy-writer");
            runtime.git(work, "clone", runtime.sshAddress(VANILLA_PATH), writer.toString());
            Files.writeString(writer.resolve("README.md"), README);
            runtime.git(writer, "add", "README.md");
            runtime.git(writer, "commit", "-m", "Publish before historical admission");
            vanillaTip = runtime.git(writer, "rev-parse", "HEAD");
            runtime.git(writer, "push", "origin", "HEAD:" + MAIN);
            runtime.stopRuntime();
        }
        governedTip = ref(storage(governed), MAIN);
        policyTip = ref(policy, "refs/heads/governance");
        String trigger = rows("SELECT sql FROM sqlite_schema WHERE name='no_delete_namespace_repository_catalog'").getFirst();
        // Replay the older catalog shape in this isolated fixture while preserving its real published policy and Git data.
        try (var db = connect(); var sql = db.createStatement()) {
            db.setAutoCommit(false);
            sql.execute("DROP TRIGGER no_delete_namespace_repository_catalog");
            sql.executeUpdate("DELETE FROM namespace_repository_catalog WHERE repository_id='" + governed + "'");
            sql.executeUpdate("DELETE FROM namespace_stable_sibling_reservation WHERE owner_id='" + governed + "'");
            sql.execute(trigger);
            db.commit();
        }
        originalGrants = grants();
        originalWal = wal();
    }

    @When("the operator admits each legacy Repository UUID through the packaged command and repeats it")
    public void admitBoth() throws Exception {
        admit(vanilla, "VANILLA", "ADMITTED");
        admit(governed, "GOVERNED", "ADMITTED");
        String admitted = dumpCatalog();
        admit(vanilla, "VANILLA", "REPLAYED");
        admit(governed, "GOVERNED", "REPLAYED");
        require(admitted.equals(dumpCatalog()), "Exact admission replay mutated the catalog");
    }

    @Then("both repositories retain their parents and grants with exact stable reservations and verified READY state")
    public void verifyReady() throws Exception {
        require(rows("""
                SELECT coalesce(r.repository_kind, '') || ':' || r.repository_state || ':' || r.parent_group_id || ':' || s.owner_id
                FROM namespace_repository_catalog r JOIN namespace_stable_sibling_reservation s
                  ON s.parent_group_id=r.parent_group_id AND s.admitted_name=r.repository_name AND s.owner_type='REPOSITORY'
                ORDER BY r.repository_kind
                """).equals(List.of("GOVERNED:READY:" + parent + ":" + governed, "VANILLA:READY:" + parent + ":" + vanilla)),
                "Stable readiness or sibling identity differs from the legacy claims");
        require(originalGrants.equals(grants()), "Historical admission changed current repository grants");
        require(vanillaTip.equals(ref(vanillaStorage, MAIN)) && governedTip.equals(ref(storage(governed), MAIN))
                        && policyTip.equals(ref(policy, "refs/heads/governance")), "Historical admission modified native Git or the private policy");
    }

    @Then("the migration records its historical evidence without writing an online creation WAL result")
    public void verifyProvenance() throws Exception {
        require(rows("SELECT repository_kind || ':' || repository_id FROM legacy_repository_readiness ORDER BY repository_kind")
                        .equals(List.of("GOVERNED:" + governed, "VANILLA:" + vanilla)), "Expected independent historical readiness evidence");
        require(originalWal.equals(wal()), "Historical admission wrote an online creation result");
    }

    @Then("the restarted application browses the original governed commit and native Git clones and pushes to the original VANILLA UUID")
    public void verifyRuntime() throws Exception {
        runtime.launch("historical-admitted", data);
        String bearer = runtime.authenticate();
        var tree = runtime.request("/api/repositories/" + governed + "/tree?commitId=" + governedTip, bearer, null, null);
        require(tree.statusCode() == 200 && governedTip.equals(JSON.readTree(tree.body()).path("commitId").asText()),
                "The packaged application did not browse the preserved governed commit");
        var detail = runtime.request("/api/repositories/" + vanilla, bearer, null, null);
        require(detail.statusCode() == 200, "Expected the migrated VANILLA detail");
        String cloneUrl = JSON.readTree(detail.body()).path("_links").path("urn:magrathea-git:rel:clone-ssh").required("href").asText();
        Path checkout = work.resolve("admitted-vanilla-checkout");
        runtime.git(work, "clone", cloneUrl, checkout.toString());
        require(vanillaTip.equals(runtime.git(checkout, "rev-parse", "HEAD")) && README.equals(Files.readString(checkout.resolve("README.md"))),
                "Native clone did not return the original history");
        runtime.git(checkout, "commit", "--allow-empty", "-m", "Push after historical admission");
        runtime.git(checkout, "push", "origin", "HEAD:" + MAIN);
        require(runtime.git(checkout, "rev-parse", "HEAD").equals(ref(vanillaStorage, MAIN)), "Push targeted different hosted storage");
    }

    @Given("^a stopped legacy repository has (.*)$")
    public void prepareFault(String fault) throws Exception {
        prepare("a hosted ref with missing objects".equals(fault));
        selected = vanilla;
        try (var db = connect(); var sql = db.createStatement()) {
            switch (fault) {
                case "no UUID-addressed hosted Git directory" -> vanillaStorage = Files.move(vanillaStorage, work.resolve("detached-vanilla.git"));
                case "a hosted ref with missing objects" -> {
                    removeVanillaObjects();
                }
                case "conflicting VANILLA and GOVERNED claims" -> sql.executeUpdate("""
                        INSERT INTO repository_governance_metadata(repository_id, lifetime_governance_family, write_state)
                        SELECT '%s', lifetime_governance_family, write_state FROM repository_governance_metadata WHERE repository_id='%s'
                        """.formatted(vanilla, governed));
                case "an unavailable private governed binding" -> {
                    selected = governed;
                    policy = Files.move(policy, work.resolve("detached-governance.git"));
                }
                case "a private binding on a VANILLA claim" -> {
                    selected = governed;
                    sql.executeUpdate("DELETE FROM repository_governance_metadata WHERE repository_id='" + governed + "'");
                    sql.executeUpdate("""
                            INSERT INTO vanilla_repository_provisioning(repository_id, canonical_path, principal_id, key_fingerprint)
                            SELECT c.repository_id, c.canonical_path, v.principal_id, v.key_fingerprint
                            FROM catalog_repository c, vanilla_repository_provisioning v
                            WHERE c.repository_id='%s' AND v.repository_id='%s'
                            """.formatted(governed, vanilla));
                }
                default -> throw new AssertionError("Unrecognized admission fixture");
            }
        }
        originalCatalog = dumpCatalog();
        faultRefs = refs();
    }

    @When("the operator attempts its packaged historical admission")
    public void refuseFault() throws Exception {
        String output = runtime.rejectedCli(command(selected), 4);
        require(output.contains("Historical repository admission unavailable.") && !output.contains(selected) && !output.contains("SQLITE"),
                "The rejected command must report only a bounded operator diagnostic");
    }

    @Then("the command refuses admission and preserves the original catalog and selected refs")
    public void verifyUnchanged() throws Exception {
        require(originalCatalog.equals(dumpCatalog()) && faultRefs.equals(refs()), "Rejected historical admission changed a source authority");
        if (!storage(vanilla).equals(vanillaStorage)) {
            require(Files.notExists(storage(vanilla)), "Rejected migration provisioned a missing repository");
        }
    }

    @When("the operator inventories the legacy catalog one Repository UUID per page")
    public void inventoryInPages() throws Exception {
        String before = dumpCatalog();
        List<String> nativeRefs = refs();
        inventory = new ArrayList<>();
        String after = null;
        do {
            var args = inventoryCommand();
            if (after != null) args.addAll(List.of("--after-repository-id", after));
            var page = JSON.readTree(runtime.cli(args, null).lines().filter(line -> line.startsWith("{")).findFirst().orElseThrow());
            var entries = page.required("entries");
            require(entries.isArray() && entries.size() == 1, "Expected exactly one entry per page");
            var entry = entries.get(0);
            inventory.add(entry);
            after = page.required("nextAfterRepositoryId").asText(null);
            require(after == null || (inventory.size() < 2 && after.equals(entry.required("repositoryId").asText())),
                    "The continuation must follow the last UUID on a nonterminal page");
        } while (after != null);
        require(inventory.stream().map(entry -> entry.required("repositoryId").asText()).toList()
                        .equals(Stream.of(vanilla, governed).sorted().toList()),
                "Expected exactly the historical UUIDs in catalog order");
        require(before.equals(dumpCatalog()) && nativeRefs.equals(refs()), "Inventory changed the catalog or Git refs");
    }

    @Then("the inventory returns each historical UUID once in order with its proven kind and admission eligibility")
    public void verifyInventoryEligibility() {
        verifyInventoryEntry(vanilla, "VANILLA", "ADMISSIBLE");
        verifyInventoryEntry(governed, "GOVERNED", "ADMISSIBLE");
    }

    @When("the operator admits the GOVERNED repository and discovers missing VANILLA objects on the stopped installation")
    public void changeAdmissionEvidence() throws Exception {
        admit(governed, "GOVERNED", "ADMITTED");
        removeVanillaObjects();
        inventoryInPages();
    }

    @Then("the inventory distinguishes the existing admission from unverified native Git authority without changing either source")
    public void verifyChangedInventory() {
        verifyInventoryEntry(governed, "GOVERNED", "ALREADY_ADMITTED");
        verifyInventoryEntry(vanilla, "VANILLA", "AUTHORITY_UNVERIFIED");
    }

    @Then("the inventory reports the unresolved catalog evidence and still includes the independent eligible repository")
    public void verifyConflictingInventory() {
        verifyInventoryEntry(vanilla, null, "CATALOG_UNVERIFIED");
        verifyInventoryEntry(governed, "GOVERNED", "ADMISSIBLE");
    }

    @Then("the same inventory refuses a live LOCAL installation")
    public void verifyLiveRefusal() throws Exception {
        runtime.launch("historical-inventory-live", data);
        String rejected = runtime.rejectedCli(inventoryCommand(), 4);
        require(rejected.contains("Historical repository inventory unavailable.") && !rejected.contains("\"entries\""),
                "Live inspection did not fail closed");
    }

    private ArrayList<String> inventoryCommand() {
        return new ArrayList<>(List.of("catalog", "inventory-legacy-repositories", "--data-dir", data.toString(), "--limit", "1"));
    }

    private void verifyInventoryEntry(String id, String kind, String status) {
        var entry = inventory.stream().filter(row -> id.equals(row.required("repositoryId").asText())).findFirst().orElseThrow();
        require(Objects.equals(kind, entry.required("kind").asText(null)) && status.equals(entry.required("status").asText()),
                "Unexpected inventory assessment " + entry);
    }

    private void removeVanillaObjects() throws Exception {
        Path objects = vanillaStorage.resolve("objects");
        Files.move(objects, work.resolve("detached-objects"));
        for (Path directory : List.of(objects, objects.resolve("pack"), objects.resolve("info"))) {
            Files.createDirectory(directory, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        }
    }

    private List<String> refs() throws Exception {
        return List.of(runtime.git(work, "--git-dir=" + vanillaStorage, "for-each-ref", "--format=%(objectname) %(refname)"),
                ref(storage(governed), MAIN), ref(policy, "refs/heads/governance"));
    }

    private List<String> grants() throws Exception {
        return rows("SELECT principal_id || ':' || repository_id || ':' || permission FROM current_repository_permission_grant ORDER BY 1");
    }

    private List<String> wal() throws Exception {
        return rows("SELECT idempotency_key || ':' || repository_id || ':' || status FROM vanilla_repository_creation_wal ORDER BY 1");
    }

    private List<String> command(String id) {
        return List.of("catalog", "admit-legacy-repository", "--data-dir", data.toString(), "--repository-id", id);
    }

    private void admit(String id, String kind, String effect) throws Exception {
        String output = runtime.cli(command(id), null);
        var result = JSON.readTree(output.lines().filter(line -> line.startsWith("{")).findFirst().orElseThrow());
        require(id.equals(result.path("repositoryId").asText()) && kind.equals(result.path("kind").asText())
                        && effect.equals(result.path("effect").asText()), "Unexpected historical admission result");
    }

    private Path storage(String id) {
        String name = Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.US_ASCII));
        return data.resolve("hosted-repositories").resolve(name + ".git");
    }

    private String ref(Path directory, String name) throws Exception {
        return runtime.git(work, "--git-dir=" + directory, "rev-parse", name);
    }

    private List<String> rows(String query) throws Exception {
        var values = new ArrayList<String>();
        try (var db = connect(); var sql = db.createStatement(); var result = sql.executeQuery(query)) {
            while (result.next()) values.add(result.getString(1));
        }
        return values;
    }

    private java.sql.Connection connect() throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite").toUri() + "?mode=rw");
    }

    private String dumpCatalog() throws Exception {
        return runtime.run(List.of("python3", "-c", "import sqlite3,sys\nwith sqlite3.connect(sys.argv[1]) as db:\n print('\\n'.join(db.iterdump()))",
                data.resolve("namespace-catalog.sqlite").toString()), work, Map.of(), null);
    }

    @After("@REQ-SQLITE-022 or @REQ-SQLITE-023 or @REQ-SQLITE-024 or @REQ-SQLITE-025")
    public void stop() throws Exception { runtime.cleanUp(); }

    private static void require(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
}
