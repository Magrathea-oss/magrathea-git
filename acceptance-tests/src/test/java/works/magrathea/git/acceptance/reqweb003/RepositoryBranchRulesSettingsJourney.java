package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryBranchRulesSettingsJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String ALLOWED = "refs/heads/feature/navigation";
    private static final String BLOCKED = "refs/heads/topic/reader's-choice";
    private static final String RULES = "document.querySelector('[data-settings-branch-rules]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path authority;
    private final BranchProtectionJourney fixture;
    private final String selected;
    private String initialRefs;

    RepositoryBranchRulesSettingsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path data, BranchProtectionJourney fixture, String selected) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.authority = data.resolve("governance.git");
        this.fixture = fixture;
        this.selected = selected;
    }

    void inspect() throws Exception {
        initialRefs = git("for-each-ref", "--format=%(refname) %(objectname)");
        require(git("rev-parse", ALLOWED).equals(selected) && git("rev-parse", BLOCKED).equals(selected)
                        && git("for-each-ref", "--merged=HEAD", "--format=%(refname)", ALLOWED).equals(ALLOWED),
                "Native Git did not give the two branches their shared integrated tip");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/branches");
        browser.keyboardActivate("document.querySelector('[data-repository-settings]')", "Open Settings as a repository reader");
        browser.waitForExpression("location.hash.endsWith('/settings') && !!" + RULES, "The repository Settings rule view");
        readRule(MAIN, "Direct push blocked by policy.", "2 approvals and 2 required checks",
                "The current default is protected from web deletion.");
        readRule(ALLOWED, "Direct push permitted by policy.", "Current repository access does not offer web deletion.");
        readRule(BLOCKED, "Direct push blocked by policy.", "The profile blocks web deletion.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + RULES + ".querySelector('button, [data-confirm-branch-delete]')"
                        + " && document.documentElement.scrollWidth <= innerWidth"
                        + " && !document.body.innerText.includes(" + JSON.writeValueAsString(fixture.binding().semanticHash()) + ")")),
                "The mobile rules showed an action or leaked private evidence");
    }

    void checkDeletionAvailability() throws Exception {
        browser.reload();
        readRule(ALLOWED, "Direct push permitted by policy.", "Merged deletion is available in Branches.");
        readRule(BLOCKED, "Direct push blocked by policy.", "The profile blocks web deletion.");
        readRule(MAIN, "The current default is protected from web deletion.");
        String divergent = git("commit-tree", git("rev-parse", "HEAD^{tree}"), "-p", selected, "-m", "Unmerged Settings fixture");
        git("update-ref", ALLOWED, divergent, selected);
        OpeningReviewJourney.finishHostedFixture(fixture.hosted());
        try {
            browser.reload();
            readRule(ALLOWED, "Direct push permitted by policy.", "Git shows commits outside the current default.");
        } finally {
            git("update-ref", ALLOWED, selected, divergent);
            OpeningReviewJourney.finishHostedFixture(fixture.hosted());
        }
    }

    void checkChangedPolicyAndSearch() throws Exception {
        browser.reload();
        readRule(MAIN, "Direct push permitted by policy.", "3 approvals and 2 required checks",
                "The current default is protected from web deletion.");
        browser.evaluate("document.querySelector('#branch-inventory-term').value=\"reader's-choice\"");
        browser.keyboardActivate("document.querySelector('.default-branch-settings form[role=search] button')",
                "Search exact branch rules");
        browser.waitForExpression("!!" + row(BLOCKED) + " && !" + row(ALLOWED) + " && !" + row(MAIN)
                        + " && document.activeElement.matches('[data-branch-page-status]')",
                "Settings displays only the filtered rule window");
        readRule(BLOCKED, "Direct push blocked by policy.", "The profile blocks web deletion.");
        require(initialRefs.equals(git("for-each-ref", "--format=%(refname) %(objectname)")),
                "Reading Settings or changing a profile moved native refs");
    }

    void checkUnavailableAndRevoked() throws Exception {
        Path hidden = authority.resolveSibling("unavailable-settings-governance.git");
        Files.move(authority, hidden);
        try {
            browser.reload();
            browser.waitForExpression("document.querySelector('[data-settings-branch-policy-status]')?.textContent"
                    + "==='Branch rules unavailable.' && !document.querySelector('[data-settings-branch-rule]')",
                    "Unverified Settings displays no stale rules");
            require(!Files.exists(authority), "The read recreated private Governance storage");
        } finally {
            Files.move(hidden, authority);
        }
        fixture.revokeRead();
        var response = steps.get("/api/repositories/" + fixture.repositoryId() + "/branches?branchLimit=64");
        require(response.statusCode() == 404 && !response.body().contains(ALLOWED), "Revoked READ disclosed exact rules");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-settings-branch-rule]')")),
                "Settings retained rules after losing repository access");
    }

    private void readRule(String ref, String... statements) {
        String details = row(ref);
        browser.waitForExpression("!!(" + details + ")?.querySelector('summary')", "The exact branch rule is ready for " + ref);
        browser.keyboardActivate("(" + details + ")?.querySelector('summary')", "Read exact rule for " + ref);
        String condition = details + ".open";
        for (String expected : statements) {
            condition += " && " + details + ".innerText.includes(" + JSON.writeValueAsString(expected) + ")";
        }
        browser.waitForExpression(condition, "Settings shows current facts for " + ref);
    }

    private static String row(String ref) {
        return "document.querySelector(" + JSON.writeValueAsString("[data-settings-branch-rule=\"" + ref + "\"]") + ")";
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", fixture.hosted().toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), fixture.hosted()).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
