package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

final class BranchProtectionJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String MAIN = "refs/heads/main";
    private static final String PERMITTED = "refs/heads/feature/navigation";
    private static final String UNMATCHED = "refs/heads/topic/reader's-choice";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path data;
    private final Path authority;
    private final String vanilla;
    private final String governed = UUID.randomUUID().toString();
    private final String principal;
    private final String tip;
    private final String yaml;
    private RepositoryProfileBinding binding;
    private String continuation;

    BranchProtectionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path data, String vanilla, String principal, String tip) throws Exception {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.data = data;
        this.vanilla = vanilla;
        this.principal = principal;
        this.tip = tip;
        authority = data.resolve("governance.git");
        try (var profile = Objects.requireNonNull(getClass().getResourceAsStream(
                "/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml"))) {
            yaml = new String(profile.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    void prepare(Path source) throws Exception {
        OpeningReviewJourney.finishHostedFixture(source);
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var repository = db.prepareStatement("""
                        INSERT INTO namespace_repository_catalog(repository_id,parent_group_id,repository_name,repository_kind,repository_state)
                        SELECT ?,parent_group_id,'governed-branches','GOVERNED','READY' FROM namespace_repository_catalog WHERE repository_id=?
                        """); var grant = db.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_READ')
                        """)) {
            repository.setString(1, governed);
            repository.setString(2, vanilla);
            require(repository.executeUpdate() == 1, "Missing catalog parent for the governed repository");
            grant.setString(1, principal);
            grant.setString(2, governed);
            require(grant.executeUpdate() == 1, "Missing governed repository READ grant");
        }
        Path git = hosted();
        try (var paths = Files.walk(source)) {
            for (var path : paths.toList()) {
                Path target = git.resolve(source.relativize(path));
                if (Files.isDirectory(path)) Files.createDirectory(target);
                else Files.copy(path, target);
            }
        }
        try (var repository = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            var branch = repository.updateRef(PERMITTED);
            branch.setNewObjectId(ObjectId.fromString(tip));
            require(branch.update() == RefUpdate.Result.NEW, "The shared-tip fixture did not publish its branch");
        }
        OpeningReviewJourney.finishHostedFixture(git);
        try (var store = new LocalBareGovernanceGitStore(authority)) {
            var profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), store)
                    .publish(new PublishProfileVersionCommand("installer", FAMILY, "1.1.0", yaml)).block();
            binding = store.create(new RepositoryProfileBinding(governed, 1, FAMILY, profile.version(), profile.semanticHash())).block();
            require(binding.equals(store.verify(governed).block().binding()), "Governance did not verify the fixture policy");
        }
        OpeningReviewJourney.finishHostedFixture(authority);
    }

    void checkRules() throws Exception {
        JsonNode page = read(branches(governed, 64));
        require(page.path("branchPolicy").asText().equals("profile-applied"),
                "The authorized Branches page did not project verified branch policy");
        var rows = rows(page);
        require(rows.size() == 3 && rows.get(PERMITTED).path("fullCommitOid").asText().equals(tip)
                && rows.get(UNMATCHED).path("fullCommitOid").asText().equals(tip), "The branch fixture lost its shared tip");
        checkMain(rows.get(MAIN), "blocked", 2);
        require(rows.get(PERMITTED).path("policy").path("directPush").asText().equals("permitted")
                && rows.get(UNMATCHED).path("policy").path("directPush").asText().equals("blocked")
                && !rows.get(PERMITTED).path("policy").has("pullRequestMerge")
                && !rows.get(UNMATCHED).path("policy").has("pullRequestMerge"), "Policy was inferred from a shared Git tip or default flag");
        require(!page.toString().contains(FAMILY) && !page.toString().contains(binding.semanticHash()), "Profile provenance leaked into branch rules");
        assertUnverified(read(branches(vanilla, 64)), "no-profile");
        require(!read("/api/repositories/" + governed + "/refs?branchLimit=64&tagLimit=64").has("branchPolicy"),
                "The revision selector unexpectedly exposed branch policy");
        var first = read(branches(governed, 1));
        require(rows(first).size() == 1 && rows(first).containsKey(PERMITTED), "The first policy page exceeded its Git window");
        continuation = first.path("_links").path("next").path("href").asText();
        var next = rows(read(continuation));
        require(next.size() == 1 && next.containsKey(MAIN), "The branch cursor changed the policy scope");
        checkMain(next.get(MAIN), "blocked", 2);
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + governed + "/branches");
        String main = "document.querySelector('[data-branch-row=\"refs/heads/main\"]')";
        String permitted = "document.querySelector('[data-branch-row=\"refs/heads/feature/navigation\"]')";
        String unmatched = """
                document.querySelector(`[data-branch-row="refs/heads/topic/reader's-choice"]`)
                """.strip();
        browser.waitForExpression("!!" + main + "?.querySelector('[data-branch-protected]') && !"
                + permitted + "?.querySelector('[data-branch-protected]') && !!"
                + unmatched + "?.querySelector('[data-branch-protected]')", "different rules on branches sharing a commit");
        browser.keyboardActivate(main + ".querySelector('[data-branch-rules] summary')", "Branch rules for main");
        browser.waitForExpression(main + ".querySelector('[data-branch-rules]').open"
                + " && " + main + ".innerText.includes('Direct push blocked by policy')"
                + " && " + main + ".innerText.includes('2 approvals and 2 required checks')", "review and push rules for main");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Protection details overflowed the mobile viewport");
    }

    void changeBinding() throws Exception {
        String changed = yaml.replace("version: 1.1.0", "version: 1.2.0")
                .replace("minimumApprovals: 2", "minimumApprovals: 3")
                .replace("effect: deny", "effect: allow");
        appendProfile("1.2.0", changed);
    }

    String repositoryId() { return governed; }

    void changeTagBinding(boolean permitted) throws Exception {
        String version = permitted ? "1.2.0" : "1.3.0";
        String changed = yaml.replace("version: 1.1.0", "version: " + version);
        if (permitted) changed += """
                    - effect: allow
                      matcher:
                        branch: refs/tags/selected-lightweight
                """;
        appendProfile(version, changed);
    }

    void admitGovernedTagNames() throws Exception {
        appendProfile("1.2.0", yaml.replace("version: 1.1.0", "version: 1.2.0") + """
                    - effect: allow
                      matcher:
                        branch: refs/tags/web-release
                    - effect: allow
                      matcher:
                        branch: refs/tags/web-light
                    - effect: allow
                      matcher:
                        branch: refs/tags/selected-lightweight
                    - effect: allow
                      matcher:
                        branch: refs/tags/web-denied
                    - effect: deny
                      matcher:
                        branch: refs/tags/web-denied
                    - effect: allow
                      matcher:
                        branch: refs/tags/web-path
                        path: src/main
                """);
    }

    void configureBranchWrites(boolean allow) throws Exception {
        String version = allow ? "1.2.0" : "1.3.0";
        String changed = yaml.replace("version: 1.1.0", "version: " + version);
        if (!allow) changed = changed.replace("effect: allow", "effect: deny");
        if (allow) changed += """
                    - effect: allow
                      matcher:
                        branch: feature/web-created
                    - effect: allow
                      matcher:
                        branch: feature/unmerged
                    - effect: allow
                      matcher:
                        branch: topic/blocked
                    - effect: deny
                      matcher:
                        branch: topic/blocked
                    - effect: allow
                      matcher:
                        branch: topic/path-only
                        path: src/main
                    - effect: allow
                      matcher:
                        branch: refs/tags/release
                """;
        appendProfile(version, changed);
    }

    void configureFileWrites() throws Exception {
        configureFileWrites("");
    }

    void configureFileMoves() throws Exception {
        configureFileWrites("""
                    - effect: allow
                      matcher:
                        branch: topic/reader's-choice
                        path: docs/approved-move.txt
                    - effect: allow
                      matcher:
                        branch: feature/only-path
                        path: docs/approved-move.txt
                    - effect: deny
                      matcher:
                        branch: feature/navigation
                        path: docs/blocked-move.txt
                """);
    }

    void configureFileCopies() throws Exception {
        configureFileWrites("""
                    - effect: allow
                      matcher:
                        branch: topic/reader's-choice
                        path: docs/approved-copy.txt
                    - effect: allow
                      matcher:
                        branch: feature/only-path
                        path: docs/approved-copy.txt
                    - effect: deny
                      matcher:
                        branch: feature/navigation
                        path: docs/blocked-copy.txt
                """);
    }

    void configureUploadBatches() throws Exception {
        configureFileWrites("""
                    - effect: deny
                      matcher:
                        branch: feature/navigation
                        path: docs/approved-batch-empty.txt
                    - effect: allow
                      matcher:
                        branch: topic/reader's-choice
                        path: docs/approved-batch.bin
                    - effect: allow
                      matcher:
                        branch: topic/reader's-choice
                        path: docs/approved-batch-empty.txt
                    - effect: allow
                      matcher:
                        branch: feature/only-path
                        path: docs/approved-batch.bin
                    - effect: allow
                      matcher:
                        branch: feature/only-path
                        path: docs/approved-batch-empty.txt
                """);
    }

    private void configureFileWrites(String additionalRules) throws Exception {
        appendProfile("1.2.0", yaml.replace("version: 1.1.0", "version: 1.2.0") + """
                    - effect: deny
                      matcher:
                        branch: feature/navigation
                        path: README.md
                    - effect: allow
                      matcher:
                        branch: topic/reader's-choice
                        path: docs/guide.txt
                    - effect: allow
                      matcher:
                        branch: feature/web-file
                    - effect: deny
                      matcher:
                        branch: feature/web-file
                        path: README.md
                    - effect: allow
                      matcher:
                        branch: feature/only-path
                        path: docs/guide.txt
                """ + additionalRules);
    }

    RepositoryProfileBinding binding() { return binding; }

    Path hosted() {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(governed.getBytes(StandardCharsets.UTF_8));
        return data.resolve("hosted-repositories").resolve(encoded + ".git");
    }

    private void appendProfile(String version, String changed) throws Exception {
        try (var store = new LocalBareGovernanceGitStore(authority)) {
            var profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), store)
                    .publish(new PublishProfileVersionCommand("installer", FAMILY, version, changed)).block();
            var next = new RepositoryProfileBinding(governed, binding.revision() + 1, FAMILY, profile.version(), profile.semanticHash());
            require(next.equals(store.appendCompatibleUpgrade(governed, binding.revision(), binding.semanticHash(), next).block())
                    && next.equals(store.verify(governed).block().binding()), "The fixture did not publish a new verified binding");
            binding = next;
        }
        OpeningReviewJourney.finishHostedFixture(authority);
    }

    void verifyCurrentBinding() throws Exception {
        var next = rows(read(continuation));
        require(next.size() == 1, "The original Git cursor lost its scope after a policy-only change");
        checkMain(next.get(MAIN), "permitted", 3);
        browser.reload();
        String main = "document.querySelector('[data-branch-row=\"refs/heads/main\"]')";
        browser.waitForExpression("!!" + main + "?.querySelector('[data-branch-rules]') && !"
                + main + "?.querySelector('[data-branch-protected]')", "new protection result at the original ref");
    }

    void checkUnavailableAndDenied() throws Exception {
        Path hidden = authority.resolveSibling("unavailable-governance.git");
        Files.move(authority, hidden);
        try {
            assertUnverified(read(branches(governed, 64)), "unavailable");
            require(!Files.exists(authority), "A branch policy read recreated missing governance storage");
            browser.reload();
            browser.waitForExpression("!!document.querySelector('[data-branch-row]')"
                    + " && document.querySelector('[data-branch-policy-status]')?.textContent==='Branch rules unavailable.'"
                    + " && !document.querySelector('[data-branch-protected], [data-branch-rules]')", "unavailable policy without stale badges");
        } finally {
            Files.move(hidden, authority);
        }
        verifyInconsistentSource();
        checkMain(rows(read(branches(governed, 64))).get(MAIN), "permitted", 3);
        revokeRead();
        var response = steps.get(branches(governed, 64));
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains("branchPolicy")
                && !response.body().contains(MAIN), "A denied request disclosed protection or refs");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-rules], [data-branch-protected]')")),
                "The browser kept previously admitted branch rules after revocation");
    }

    void revokeRead() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var grant = db.prepareStatement("""
                        DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'
                        """)) {
            grant.setString(1, principal);
            grant.setString(2, governed);
            require(grant.executeUpdate() == 1, "The governed READ grant was absent");
        }
    }

    private void verifyInconsistentSource() throws Exception {
        String ref = "refs/heads/governance";
        var checkout = Files.createTempDirectory(data, "governance-source-test-");
        String path = "profiles/" + encoded(FAMILY) + "/" + encoded("1.2.0") + "/profile.yaml";
        try (var fixture = Git.cloneRepository().setURI(authority.toUri().toString()).setBranch(ref)
                .setDirectory(checkout.toFile()).call();
                var target = new FileRepositoryBuilder().setGitDir(authority.toFile()).setBare().build()) {
            // This disposable fixture finalizes file permissions immediately after the push.
            var config = target.getConfig();
            config.setBoolean("receive", null, "autogc", false);
            config.save();
            ObjectId original = target.resolve(ref);
            Path source = checkout.resolve(path);
            Files.writeString(source, Files.readString(source).replace("minimumApprovals: 3", "minimumApprovals: 4"));
            fixture.add().addFilepattern(path).call();
            var changed = fixture.commit().setMessage("Fixture with mismatched source and manifest")
                    .setAuthor("Installer", "installer@example.test").call();
            fixture.push().setRemote("origin").setRefSpecs(new org.eclipse.jgit.transport.RefSpec(ref + ":" + ref)).call();
            target.getRefDatabase().refresh();
            require(changed.equals(target.exactRef(ref).getObjectId()), "The fixture could not publish the inconsistent source");
            OpeningReviewJourney.finishHostedFixture(authority);
            try {
                assertUnverified(read(branches(governed, 64)), "unavailable");
            } finally {
                var restore = target.updateRef(ref);
                restore.setExpectedOldObjectId(changed);
                restore.setNewObjectId(original);
                restore.setForceUpdate(true);
                require(restore.update() == RefUpdate.Result.FORCED, "Could not restore the valid policy fixture");
                OpeningReviewJourney.finishHostedFixture(authority);
            }
        }
    }

    private static String encoded(String segment) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(segment.getBytes(StandardCharsets.UTF_8));
    }

    private String branches(String id, int limit) { return "/api/repositories/" + id + "/branches?branchLimit=" + limit; }

    private JsonNode read(String url) throws Exception {
        var response = steps.get(url);
        require(response.statusCode() == 200, "Branch policy response returned " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private static Map<String, JsonNode> rows(JsonNode page) {
        var rows = new HashMap<String, JsonNode>();
        page.path("branches").path("items").forEach(row -> rows.put(row.path("fullRefName").asText(), row));
        return rows;
    }

    private static void checkMain(JsonNode row, String push, int approvals) {
        var policy = row.path("policy");
        var merge = policy.path("pullRequestMerge");
        require(policy.path("directPush").asText().equals(push) && merge.path("requiredApprovals").asInt() == approvals
                && merge.path("requiredChecks").asInt() == 2 && merge.path("strategies").size() == 1
                && merge.path("strategies").get(0).asText().equals("merge-commit"), "The exact main branch rules differ from the verified policy");
    }

    private static void assertUnverified(JsonNode page, String expected) {
        require(page.path("branchPolicy").asText().equals(expected) && !rows(page).isEmpty()
                && rows(page).values().stream().noneMatch(row -> row.has("policy")), "An unverified policy was disclosed or concealed the Git rows");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
