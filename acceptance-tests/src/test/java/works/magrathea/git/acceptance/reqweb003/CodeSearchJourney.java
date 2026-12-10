package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CodeSearchJourney {
    private static final String SEARCH_RELATION = "urn:magrathea-git:rel:code-search";
    private static final String GUIDE = "search-docs/guide # ü.txt";
    private static final String SCRIPT = "search-tools/help.sh";
    private static final String SCOPE = "search [docs] #";
    private static final String SCOPED_FILE = SCOPE + "/nested/guide.txt";
    private static final String OUTSIDE_FINDER = "outside-finder";
    private static final String TERM = "needle[.] +";
    private static final String WORD = "flag";
    private static final String MATCH = TERM + " <b>literal</b>";
    private static final String NAME_QUERY = "search-";
    private static final String MISSING_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private String pinned;
    private String advanced;
    private String savedSearch;

    CodeSearchJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory, Path hosted, URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.seed = directory.resolve("revision-seed");
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        recordMatches();
        steps.updateComparisonBranch(pinned);
    }

    void seedObjectFaults() throws Exception {
        recordMatches();
        git("checkout", "-b", "search-retry-head");
        git("rm", "--force", "--", SCRIPT);
        advanced = commit("Advance the branch without a matching source file");
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                seed.toUri().toString(), "+refs/heads/main:refs/heads/main",
                "refs/heads/search-retry-head:refs/heads/search-retry-head");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void seedPathScope() throws Exception {
        recordPathScope();
        steps.updateComparisonBranch(pinned);
    }

    void seedWholeWords() throws Exception {
        Files.createDirectories(seed.resolve(SCOPED_FILE).getParent());
        Files.writeString(seed.resolve(SCOPED_FILE), """
                flag_suffix flag2
                xflag
                xflag flag=on
                éflagü
                FLAG
                (needle[.] +)
                prefixneedle[.] + needle[.] +x
                """);
        Files.writeString(seed.resolve(SCOPE + "/summary.txt"), "(flag)\n");
        Files.writeString(seed.resolve(SCOPE + "-sibling.txt"), "flag\n");
        Files.writeString(seed.resolve(SCOPE + "/binary.dat"), "flag\0binary");
        git("add", "--", SCOPE, SCOPE + "-sibling.txt");
        pinned = commit("Record fixed strings and word boundaries");
        steps.updateComparisonBranch(pinned);
    }

    void verifyWholeWords() throws Exception {
        for (String term : List.of(WORD, TERM)) {
            for (String scope : List.of(SCOPE, SCOPED_FILE)) {
                var expected = git("--literal-pathspecs", "grep", "-I", "-n", "-z", "-F", "-w", "--no-textconv",
                        "-e", term, pinned, "--", scope).lines().map(line -> line.split("\\x00", 3))
                        .map(parts -> parts[0].substring(pinned.length() + 1) + ":" + parts[1] + ":" + parts[2]).toList();
                var result = checkedSearch(wholeWordApi(pinned, term, scope));
                require(!expected.isEmpty() && expected.equals(result.path("matches").valueStream()
                                .map(row -> row.path("path").asText() + ":" + row.path("line").asInt() + ":" + row.path("preview").asText()).toList()),
                        "Whole-word paths, lines and previews must match native Git");
                require(result.path("match").asText().equals("whole-word") && result.path("status").asText().equals("COMPLETE")
                                && result.path("q").asText().equals(term) && result.path("path").asText().equals(scope)
                                && result.path("commitId").asText().equals(pinned),
                        "The response must retain the captured whole-word selection");
            }
        }
        var ordinary = checkedSearch(api(pinned, WORD) + "&path=" + encode(SCOPE));
        require(!ordinary.has("match") && ordinary.path("matches").size() == 5,
                "The default search still accepts literal substrings");
        String many = SCOPE + "/many.txt";
        Files.writeString(seed.resolve(many), "flag_suffix\n".repeat(55) + "flag\n".repeat(55));
        git("add", "--", many);
        String crowded = commit("Exceed the whole-word result window");
        steps.updateComparisonBranch(crowded);
        var limited = checkedSearch(wholeWordApi(crowded, WORD, many));
        require(limited.path("status").asText().equals("MORE_MATCHES") && limited.path("matches").size() == 50
                        && limited.path("matches").get(0).path("line").asInt() == 56,
                "Only native whole-word matches count toward the result window");
    }

    void browseWholeWords() throws Exception {
        browser.setViewport(390, 844, true);
        String base = origin + "/#/repositories/" + repository;
        String folder = routePath(SCOPE);
        browser.navigate(base + "/tree/" + pinned + "/" + folder);
        String action = "[...document.querySelectorAll('[data-open-code-search]')].find(link => link.textContent === 'Search this folder')";
        browser.waitForExpression("!!(" + action + ")", "The folder offers code search");
        browser.evaluate("""
                (() => {
                  const fetch = window.fetch.bind(window);
                  let release;
                  const draft = new Promise(resolve => { release = resolve; });
                  window.releaseCodeSearchContext = () => {
                    window.fetch = fetch;
                    release();
                  };
                  window.fetch = async (...args) => {
                    const response = await fetch(...args);
                    const path = new URL(response.url).pathname;
                    if (response.ok && path.startsWith('/api/groups/') && path.split('/').length === 4) {
                      window.codeSearchContextWaiting = true;
                      await draft;
                    }
                    return response;
                  };
                })()
                """);
        browser.keyboardActivate(action, "Search this folder");
        browser.waitForExpression("window.codeSearchContextWaiting === true", "A real namespace reply is pending");
        browser.waitForText("Whole word");
        browser.evaluate("document.querySelector('#code-search-term').value = 'flag'");
        browser.evaluate("document.querySelector('#code-search-whole-word').focus()");
        browser.pressKey(" ", "Space", 32);
        browser.evaluate("window.releaseCodeSearchContext()");
        browser.waitForExpression("document.querySelector('#view-region')?.getAttribute('aria-busy') === 'false'",
                "The repository namespace has loaded");
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('#code-search-term')?.value === 'flag'
                && document.querySelector('#code-search-whole-word')?.checked
                && document.activeElement?.id === 'code-search-whole-word'
                """)), "Namespace loading cleared the search draft, match choice or focus");
        browser.keyboardActivate("document.querySelector('.code-search form button')", "Find whole words in this folder");
        browser.waitForText("3 matching lines.");
        savedSearch = base + "/code-search/" + pinned + "/q/flag/whole-word/path/" + folder;
        require(savedSearch.equals(browser.evaluate("location.href")), "The link lost the whole-word query");
        Files.writeString(seed.resolve(SCOPED_FILE), "Replacement text\n");
        git("rm", "--", SCOPE + "/many.txt");
        git("add", "--", SCOPED_FILE);
        advanced = commit("Advance past the captured whole-word matches");
        steps.updateComparisonBranch(advanced);
        require(checkedSearch(wholeWordApi(advanced, WORD, SCOPE)).path("matches").size() == 1,
                "The advanced ref fixture has a different set of whole words");
        browser.reload();
        browser.waitForText("3 matching lines.");
        require(savedSearch.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.querySelector('#code-search-whole-word').checked"
                                + " && document.documentElement.scrollWidth <= innerWidth")),
                "The reloaded mobile browser lost the match choice or overflowed");
        browser.keyboardActivate("document.querySelector('[data-code-search-result]')", "Open the first captured matching line");
        String line = "/blob/" + pinned + "/" + routePath(SCOPED_FILE) + "#L3";
        browser.waitForExpression("location.hash.endsWith(" + JSON.writeValueAsString(line)
                + ") && document.activeElement?.dataset.sourceLine === '3'", "The result opens the original Git line");
        browser.back();
        browser.waitForText("3 matching lines.");
        require(savedSearch.equals(browser.evaluate("location.href")), "Back lost the whole-word query");
    }

    void denyWholeWords() throws Exception {
        String location = wholeWordApi(pinned, WORD, SCOPE);
        for (String query : List.of(location.replace("whole-word", "regex"), location.replace("whole-word", ""),
                location + "&match=whole-word")) {
            var response = steps.get(query);
            require(response.statusCode() == 400 && !JSON.readTree(response.body()).has("matches"),
                    "Invalid matching modes must disclose no results");
        }
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(location);
        require(denied.statusCode() == 403 && !JSON.readTree(denied.body()).has("matches"),
                "Revoked READ must conceal whole-word results");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-code-search-result]')")),
                "Revoked READ left results visible");
    }

    private String wholeWordApi(String commit, String term, String scope) {
        return api(commit, term) + "&path=" + encode(scope) + "&match=whole-word";
    }

    private void recordPathScope() throws Exception {
        Files.createDirectories(seed.resolve(SCOPE + "/nested"));
        Files.writeString(seed.resolve(SCOPED_FILE), "First line\n" + MATCH + "\n");
        Files.writeString(seed.resolve(SCOPE + "/summary.txt"), MATCH + "\n");
        Files.writeString(seed.resolve(SCOPE + "-sibling.txt"), MATCH + "\n");
        Files.writeString(seed.resolve("unrelated-large.txt"), "x".repeat(1_048_577) + MATCH);
        git("add", "--", SCOPE, SCOPE + "-sibling.txt", "unrelated-large.txt");
        pinned = commit("Record scoped Git search inputs");
    }

    void seedFilenameScope() throws Exception {
        recordPathScope();
        Files.createDirectory(seed.resolve(OUTSIDE_FINDER));
        Files.writeString(seed.resolve(OUTSIDE_FINDER + "/outside.txt"), "Outside the literal selector\n");
        git("add", "--", OUTSIDE_FINDER);
        pinned = commit("Record an unrelated filename search tree");
        git("update-ref", "refs/heads/comparison-pages", pinned);
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                seed.toUri().toString(), "+refs/heads/comparison-pages:refs/heads/comparison-pages");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void verifyFilenameScope() throws Exception {
        for (String scope : List.of(SCOPE, SCOPED_FILE)) {
            var response = steps.get(filenameScope(".TXT", scope));
            require(response.statusCode() == 200, "The pinned filename search must accept a literal path scope");
            var result = JSON.readTree(response.body());
            var nativePaths = git("--literal-pathspecs", "ls-tree", "-r", "--name-only", pinned, "--", scope).lines()
                    .filter(path -> path.endsWith(".txt")).toList();
            require(nativePaths.size() == (scope.equals(SCOPE) ? 2 : 1) && result.path("paths").valueStream().map(JsonNode::asText).toList().equals(nativePaths)
                            && result.path("path").asText().equals(scope) && result.path("commitId").asText().equals(pinned)
                            && result.path("status").asText().equals("COMPLETE")
                            && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                    "Scoped filename results must agree with the exact tree, including a directory and one literal filename");
        }
        var missing = checkedSearch(filenameScope(".txt", SCOPE + "/missing"));
        require(missing.path("status").asText().equals("COMPLETE") && missing.path("paths").isEmpty(),
                "An absent scoped input must yield an exhaustive empty window");
        String otherTree = git("rev-parse", pinned + ":" + OUTSIDE_FINDER).strip();
        withoutObject(otherTree, () -> {
            requireMissingObject(otherTree);
            requireObjectFailure(filenameScope(".txt", null), otherTree);
            var scoped = checkedSearch(filenameScope(".txt", SCOPE));
            require(scoped.path("paths").size() == 2 && scoped.path("status").asText().equals("COMPLETE"),
                    "A missing unrelated Git tree must leave the literal subtree search complete");
        });
        String pathTree = git("rev-parse", pinned + ":" + SCOPE).strip();
        withoutObject(pathTree, () -> requireObjectFailure(filenameScope(".txt", SCOPE), pathTree));
    }

    void browseFilenameScope() throws Exception {
        browser.setViewport(390, 844, true);
        String base = origin + "/#/repositories/" + repository;
        String search = base + "/file-search/" + pinned;
        String submitted = search + "/q/" + encode(SCOPE);
        String folder = routePath(SCOPE);
        String suffix = "/path/" + folder;
        browser.navigate(base + "/tree/" + pinned + "/" + folder);
        browser.waitForExpression("!!document.querySelector('[data-go-to-file]')", "The pinned directory offers a file finder");
        browser.keyboardActivate("document.querySelector('[data-go-to-file]')", "Find by filename inside the directory");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(search + suffix)
                + " && !!document.querySelector('#file-search-term')", "The finder starts in the selected literal directory");
        browser.evaluate("document.querySelector('#file-search-term').value = " + JSON.writeValueAsString(SCOPE));
        browser.keyboardActivate("document.querySelector('.file-finder form button')", "Search the selected folder");
        browser.waitForText("2 matching files.");
        String captured = submitted + suffix;
        git("mv", "--", SCOPED_FILE, SCOPE + "/nested/moved.md");
        advanced = commit("Move the filename after capturing the folder search");
        steps.updateComparisonBranch(advanced);
        OpeningReviewJourney.finishHostedFixture(hosted);
        browser.reload();
        browser.waitForText("2 matching files.");
        require(captured.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Reload must restore the exact scope without mobile overflow");
        browser.keyboardActivate("document.querySelector('[data-file-search-result]')", "Open the captured original filename");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(base + "/blob/" + pinned + "/" + routePath(SCOPED_FILE)),
                "The filename result opens the captured file and commit");
        browser.back();
        browser.waitForText("2 matching files.");
        browser.keyboardActivate("[...document.querySelectorAll('.file-finder a')].find(link => link.textContent === 'Search entire repository')",
                "Search all filenames at the same commit");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(submitted)
                + " && [...document.querySelectorAll('[data-file-search-result]')].some(link => link.textContent === "
                + JSON.writeValueAsString(SCOPE + "-sibling.txt") + ")", "Expanding the scope finds the sibling at the same revision");
        browser.back();
        browser.waitForText("2 matching files.");
    }

    void denyFilenameScope() throws Exception {
        for (String target : List.of(filenameScope(".txt", ""), filenameScope(".txt", "/" + SCOPE),
                filenameScope(".txt", SCOPE + "/../summary.txt"), filenameScope(".txt", SCOPE) + "&path=duplicate")) {
            var response = steps.get(target);
            var body = JSON.readTree(response.body());
            require(response.statusCode() == 400 && !body.has("paths") && !body.has("entries"), "Invalid filename scope leaked matches");
        }
        steps.removeCurrentRepositoryReadGrant();
        for (String target : List.of(filenameScope(".txt", SCOPE), filenameScope(".txt", null))) {
            var response = steps.get(target);
            var body = JSON.readTree(response.body());
            require(response.statusCode() == 403 && !body.has("paths") && !body.has("entries"), "Current READ must govern the filename search");
        }
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result]')")),
                "The denied scope must conceal filenames");
    }

    private String filenameScope(String term, String scope) {
        return "/api/repositories/" + repository + "/file-search?commitId=" + pinned + "&q=" + encode(term)
                + (scope == null ? "" : "&path=" + encode(scope));
    }

    void verifyScopedMatches() throws Exception {
        for (String scope : List.of(SCOPE, SCOPED_FILE)) {
            var result = checkedSearch(scopedApi(scope));
            var nativeLocations = git("--literal-pathspecs", "grep", "-I", "-n", "-z", "-F", "--no-textconv",
                    "-e", TERM, pinned, "--", scope).lines().map(line -> line.split("\\x00", 3))
                    .map(parts -> parts[0].substring(pinned.length() + 1) + ":" + parts[1]).toList();
            require(result.path("path").asText().equals(scope) && result.path("commitId").asText().equals(pinned)
                    && result.path("status").asText().equals("COMPLETE"), "The response must identify a complete scoped read");
            require(nativeLocations.size() == (scope.equals(SCOPE) ? 2 : 1)
                    && nativeLocations.equals(result.path("matches").valueStream()
                            .map(row -> row.path("path").asText() + ":" + row.path("line").asInt()).toList()),
                    "Search paths and lines must agree with Git's literal pathspec");
        }
        require(search(pinned, TERM).path("status").asText().equals("WORK_LIMIT"),
                "The unrelated oversized blob must still affect the repository-wide search");
        var missing = checkedSearch(scopedApi(SCOPE + "/missing"));
        require(missing.path("status").asText().equals("COMPLETE") && missing.path("matches").isEmpty(),
                "A literal path with no entry should give an exhaustive empty result");
    }

    void openScopedSearch() throws Exception {
        browser.setViewport(390, 844, true);
        String base = origin + "/#/repositories/" + repository;
        browser.navigate(base + "/blob/" + pinned + "/" + routePath(SCOPED_FILE));
        submitScopedSearch("Search this file");
        checkScopedPage(SCOPED_FILE, 1);
        browser.navigate(base + "/tree/" + pinned + "/" + routePath(SCOPE));
        submitScopedSearch("Search this folder");
        checkScopedPage(SCOPE, 2);
        savedSearch = (String) browser.evaluate("location.href");
    }

    void advanceScopedSearch() throws Exception {
        Files.writeString(seed.resolve(SCOPED_FILE), "Replacement text\n");
        git("add", "--", SCOPED_FILE);
        advanced = commit("Remove the captured file match from the selected branch");
        steps.updateComparisonBranch(advanced);
        require(!advanced.equals(pinned) && search(advanced, TERM).path("matches").size() == 2,
                "The selected branch must no longer contain the captured file match");
    }

    void restoreScopedSearch() throws Exception {
        browser.reload();
        checkScopedPage(SCOPE, 2);
        require(savedSearch.equals(browser.evaluate("location.href")), "Reload must retain the exact scoped search address");
        try (var reader = ReqWeb003CdpBrowser.launch()) {
            reader.navigate(savedSearch);
            reader.waitForExpression("document.querySelectorAll('[data-code-search-result]').length === 2", "A new browser restores the scoped search");
            reader.keyboardActivate("document.querySelector('[data-code-search-result]')", "Open the original matching line");
            reader.waitForExpression("location.hash.endsWith(" + JSON.writeValueAsString("/blob/" + pinned + "/" + routePath(SCOPED_FILE) + "#L2")
                    + ") && document.activeElement?.dataset.sourceLine === '2'"
                    + " && document.querySelector('[data-line-text=\"2\"]')?.textContent === " + JSON.writeValueAsString(MATCH + "\n"),
                    "The restored scoped result opens and focuses the original Git line");
        }
    }

    void denyScopedSearch() throws Exception {
        for (String location : List.of(api(pinned, TERM) + "&path=", scopedApi(SCOPE) + "&path=duplicate",
                scopedApi(SCOPE + "/../summary.txt"), scopedApi("/" + SCOPE))) {
            var response = steps.get(location);
            require(response.statusCode() == 400 && !JSON.readTree(response.body()).has("matches"), "Invalid paths must disclose no matches");
        }
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(scopedApi(SCOPE));
        require(denied.statusCode() == 403 && !JSON.readTree(denied.body()).has("matches"), "Current READ must govern the scoped search");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-code-search-result]')")),
                "The denied search must clear its matching lines");
    }

    private void submitScopedSearch(String name) throws Exception {
        String action = "[...document.querySelectorAll('[data-open-code-search]')].find(link => link.textContent === "
                + JSON.writeValueAsString(name) + ")";
        browser.waitForExpression("!!(" + action + ")", name + " is available in its captured view");
        browser.keyboardActivate(action, name);
        browser.waitForExpression("!!document.querySelector('#code-search-term')", "The scoped search field is visible");
        browser.evaluate("document.querySelector('#code-search-term').value = " + JSON.writeValueAsString(TERM));
        browser.keyboardActivate("document.querySelector('.code-search form button')", "Submit the scoped fixed-string query");
    }

    private void checkScopedPage(String scope, int matches) throws Exception {
        browser.waitForExpression("location.hash.endsWith(" + JSON.writeValueAsString("/path/" + routePath(scope)) + ")"
                + " && document.querySelectorAll('[data-code-search-result]').length === " + matches
                + " && document.querySelector('.code-search').textContent.includes(" + JSON.writeValueAsString(scope) + ")"
                + " && document.documentElement.scrollWidth <= innerWidth", "The scoped search display retains its literal Git path");
    }

    private String scopedApi(String scope) { return api(pinned, TERM) + "&path=" + encode(scope); }

    private static String routePath(String path) {
        return String.join("/", Arrays.stream(path.split("/")).map(CodeSearchJourney::encode).toList());
    }

    private void recordMatches() throws Exception {
        Files.createDirectories(seed.resolve("search-docs"));
        Files.createDirectories(seed.resolve("search-tools"));
        Files.writeString(seed.resolve(GUIDE), "Needle[.] + is a different case\r\n" + ("unrelated ".repeat(6) + "\r\n").repeat(119)
                + "prefix ".repeat(100) + MATCH + "\r\n");
        Files.writeString(seed.resolve(SCRIPT), "#!/bin/sh\n# " + TERM + " again " + TERM);
        Files.writeString(seed.resolve("search-docs/binary.dat"), "binary" + (char) 0 + TERM);
        Files.createSymbolicLink(seed.resolve("search-docs/ignored-link"), Path.of(TERM));
        git("add", "--", "search-docs", "search-tools");
        git("update-index", "--chmod=+x", "--", SCRIPT);
        pinned = commit("Record the literal search fixture");
    }

    void verifyMatches() throws Exception {
        var response = steps.get(api(pinned, TERM));
        require(response.statusCode() == 200, "The authorized selected commit does not offer code search");
        require(response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                "The response may retain code matches after a permission change");
        var detail = steps.revisionJson("");
        require(detail.path("_links").path(SEARCH_RELATION).path("href").asText().endsWith("/code-search{?commitId,q,path,match}"),
                "The authorized repository did not advertise its code-search relation");
        var result = search(pinned, TERM);
        require(result.path("repositoryId").asText().equals(repository) && result.path("commitId").asText().equals(pinned)
                && result.path("q").asText().equals(TERM) && result.path("status").asText().equals("COMPLETE"),
                "The code results changed their search scope");
        var nativeLocations = git("grep", "-I", "-n", "-z", "-F", "--no-textconv", "-e", TERM, pinned, "--")
                .lines().map(line -> line.split("\\x00", 3))
                .map(parts -> parts[0].substring(pinned.length() + 1) + ":" + parts[1]).toList();
        require(nativeLocations.equals(List.of(GUIDE + ":121", SCRIPT + ":2"))
                && nativeLocations.equals(result.path("matches").valueStream()
                        .map(row -> row.path("path").asText() + ":" + row.path("line").asInt()).toList()),
                "The code search did not match the native Git lines in order");
        var first = result.path("matches").get(0).path("preview").asText();
        require(first.contains(MATCH) && first.codePointCount(0, first.length()) <= 256,
                "An off-screen match was missing from the bounded preview");
    }

    void browse() throws Exception {
        browser.setViewport(390, 844, true);
        String shell = origin + "/#/repositories/" + repository;
        browser.navigate(shell + "/revision/" + pinned + "/code");
        browser.waitForExpression("!!document.querySelector('[data-open-code-search]')", "Code advertises its text search");
        browser.keyboardActivate("document.querySelector('[data-open-code-search]')", "Open code search");
        browser.waitForExpression("!!document.querySelector('#code-search-term')", "The search term field is visible");
        browser.evaluate("document.querySelector('#code-search-term').value='needle[.] +'");
        browser.keyboardActivate("document.querySelector('.code-search form button')", "Search for the literal text");
        waitForResults();
        savedSearch = browser.evaluate("location.href").toString();
        require(savedSearch.contains(pinned) && Boolean.TRUE.equals(browser.evaluate("""
                !document.querySelector('[data-code-search-result] b') && document.documentElement.scrollWidth <= innerWidth
                """)), "The search lost its commit or rendered source markup");
        Files.writeString(seed.resolve(GUIDE), "The branch now contains different text.\n");
        git("add", "--", GUIDE);
        advanced = commit("Advance the branch without the guide match");
        steps.updateComparisonBranch(advanced);
        browser.reload();
        waitForResults();
        var lineRead = browser.markObservations();
        browser.evaluate("document.querySelector('#code-search-term').focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.pressEnter();
        browser.waitForExpression("!!document.querySelector('[data-source-line=\"121\"][aria-current=location]')",
                "The exact source line after the first page is selected");
        require(browser.evaluate("location.hash").toString().contains("/blob/" + pinned + "/")
                && browser.evaluate("location.hash").toString().endsWith("#L121"), "Search opened a mutable or different line");
        require(browser.observationsSince(lineRead).responses().stream().anyMatch(response -> response.status() == 200
                        && response.pathAndQuery().contains("/file-raw?commitId=" + pinned + "&path=")),
                "The search link did not open the pinned large source through the raw-text boundary");
        browser.back();
        waitForResults();
        require(savedSearch.equals(browser.evaluate("location.href")), "Back did not restore the exact search location");
    }

    void verifyLimits() throws Exception {
        var empty = search(pinned, "absent term");
        require(empty.path("status").asText().equals("COMPLETE") && empty.path("matches").isEmpty(),
                "An exhaustive empty search was not identified");
        Files.writeString(seed.resolve("search-docs/many.txt"), "many-match\n".repeat(55));
        git("add", "--", "search-docs/many.txt");
        var many = commit("Exceed the code match count");
        steps.updateComparisonBranch(many);
        var result = search(many, "many-match");
        require(result.path("status").asText().equals("MORE_MATCHES") && result.path("matches").size() == 50,
                "The code search did not disclose its match cap");
        Files.writeString(seed.resolve("search-docs/large.txt"), "x".repeat(1_048_577) + "budget-match\n");
        git("add", "--", "search-docs/large.txt");
        var large = commit("Exceed an individual search blob budget");
        steps.updateComparisonBranch(large);
        var limit = search(large, "budget-match");
        require(limit.path("status").asText().equals("WORK_LIMIT") && limit.path("matches").isEmpty(),
                "An incomplete search claimed to have no matching lines");
    }

    void verifyAdmission() throws Exception {
        require(search(advanced, TERM).path("matches").size() == 1, "The advanced commit did not lose the guide match");
        for (String url : List.of(api(pinned, TERM) + "&q=other", api(pinned, TERM) + "&ref=main",
                api(pinned, ""), api(pinned, "a".repeat(129)))) {
            var invalid = steps.get(url);
            require(invalid.statusCode() == 400, "Invalid search shape returned HTTP " + invalid.statusCode());
        }
        require(steps.get(api("HEAD", TERM)).statusCode() == 404, "A mutable ref was treated as an exact commit");
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(api(pinned, TERM));
        require(denied.statusCode() == 403 && !denied.body().contains(GUIDE), "Revoked READ disclosed code matches");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-code-search-result]')")),
                "The revoked browser retained code matches");
    }

    void recoverFileSearchTree() throws Exception {
        browser.setViewport(390, 844, true);
        verifyMatches();
        String selection = nameApi(pinned, NAME_QUERY);
        var expected = checkedSearch(selection);
        require(gitPaths().equals(expected.path("paths").valueStream().map(JsonNode::asText).toList()),
                "The captured filenames differ from native Git");
        var tree = git("rev-parse", pinned + ":search-tools").strip();
        withoutObject(tree, () -> {
            requireMissingObject(tree);
            requireObjectFailure(selection, tree);
            requireObjectFailure(api(pinned, TERM), tree);
            openFailed("file-search", NAME_QUERY);
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", advanced, pinned);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
        recover("file-search", selection);
        require(expected.equals(checkedSearch(selection)) && checkedSearch(nameApi(advanced, NAME_QUERY)).path("paths").size()
                == expected.path("paths").size() - 1, "The filename retry switched Git revisions");
    }

    void recoverCodeSearchBlob() throws Exception {
        String selection = api(pinned, TERM);
        var expected = checkedSearch(selection);
        var names = checkedSearch(nameApi(pinned, NAME_QUERY));
        var blob = git("rev-parse", pinned + ":" + SCRIPT).strip();
        withoutObject(blob, () -> {
            requireMissingObject(blob);
            var nativePartial = git("--git-dir=" + hosted, "grep", "--threads=1", "-I", "-n", "-z", "-F", "--no-textconv",
                    "-e", TERM, pinned, "--");
            require(nativePartial.contains("unable to read " + blob) && nativePartial.contains(GUIDE + '\0' + "121" + '\0'),
                    "Native Git must detect the missing blob while producing an earlier match");
            require(names.equals(checkedSearch(nameApi(pinned, NAME_QUERY)))
                    && gitPaths().equals(names.path("paths").valueStream().map(JsonNode::asText).toList()),
                    "An unavailable blob changed filename enumeration");
            requireObjectFailure(selection, blob);
            openFailed("code-search", TERM);
        });
        recover("code-search", selection);
        require(expected.equals(checkedSearch(selection)) && checkedSearch(api(advanced, TERM)).path("matches").size() == 1,
                "The code search retry switched Git revisions or changed the matches");
    }

    void checkMissingSelections() throws Exception {
        var emptyNames = checkedSearch(nameApi(pinned, "no-search-match"));
        var emptyCode = checkedSearch(api(pinned, "no-search-match"));
        require(emptyNames.path("paths").isArray() && emptyNames.path("paths").isEmpty()
                && emptyCode.path("matches").isArray() && emptyCode.path("matches").isEmpty()
                && emptyNames.path("status").asText().equals("COMPLETE") && emptyCode.path("status").asText().equals("COMPLETE"),
                    "A complete empty search has a different outcome");
        String unknown = "1".repeat(40);
        String blob = git("rev-parse", pinned + ":" + SCRIPT).strip();
        for (String oid : List.of(unknown, blob)) {
            require(steps.get(nameApi(oid, NAME_QUERY)).statusCode() == 404 && steps.get(api(oid, TERM)).statusCode() == 404,
                    "An unknown commit or a supplied blob is not a search revision");
        }
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void denyObjectRetry() throws Exception {
        var tree = git("rev-parse", pinned + ":search-tools").strip();
        withoutObject(tree, () -> {
            openFailed("file-search", NAME_QUERY);
            steps.removeCurrentRepositoryReadGrant();
            recovery("file-search").denied("You do not have read access to search files in this repository.");
            var denied = steps.get(api(pinned, TERM));
            require(denied.statusCode() == 403 && !denied.body().contains(MISSING_PROBLEM)
                    && !denied.body().contains(tree) && !denied.body().contains(GUIDE), "The denied search disclosed Git information");
        });
    }

    private List<String> gitPaths() throws Exception {
        return Arrays.stream(git("--git-dir=" + hosted, "ls-tree", "-rz", "--name-only", pinned).split("\\x00"))
                .filter(path -> path.startsWith(NAME_QUERY)).toList();
    }

    private void openFailed(String kind, String term) {
        browser.navigate(origin + "/#/repositories/" + repository + "/" + kind + "/" + pinned + "/q/" + encode(term));
        browser.waitForText("Git could not read an object required for this revision.");
        browser.waitForExpression("!!document.querySelector('[data-" + kind + "-retry] button')"
                + " && !document.querySelector('[data-" + kind + "-result]')", "The unavailable search clears matches and offers retry");
    }

    private RepositoryReadRecovery recovery(String kind) {
        return new RepositoryReadRecovery(browser, hosted, kind.equals("file-search") ? ".file-finder" : ".code-search",
                "/" + kind, "[data-" + kind + "-result]", "[data-" + kind + "-retry]");
    }

    private void recover(String kind, String selection) {
        String field = "document.querySelector('#" + kind + "-term')";
        var observed = recovery(kind).recover(selection, field);
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement?.hasAttribute('data-" + kind + "-result')"))
                && observed.requests().stream().allMatch(request -> selection.equals(request.pathAndQuery())),
                "Retry must reach the recovered Git result by keyboard without changing terms or reading another resource");
    }

    private JsonNode checkedSearch(String selection) throws Exception {
        var response = steps.get(selection);
        require(response.statusCode() == 200, "Expected a complete search response");
        return JSON.readTree(response.body());
    }

    private void requireObjectFailure(String selection, String missing) throws Exception {
        var response = steps.get(selection);
        require(response.statusCode() == 503, "Expected an unavailable search input but received HTTP " + response.statusCode());
        var problem = JSON.readTree(response.body());
        require(problem.path("type").asText().equals(MISSING_PROBLEM) && !problem.has("matches") && !problem.has("paths") && !problem.has("entries")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !response.body().contains(missing) && !response.body().contains(hosted.toString()), "Unsafe or partial search failure");
    }

    private void requireMissingObject(String missing) throws Exception {
        var inventory = git("--git-dir=" + hosted, "rev-list", "--objects", "--missing=print", pinned);
        require(inventory.lines().anyMatch(("?" + missing)::equals), "Native Git did not detect the withheld search object");
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-search-object");
        Files.move(object, withheld);
        try {
            action.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    private void waitForResults() {
        browser.waitForExpression("document.querySelectorAll('[data-code-search-result]').length === 2", "Both code matches are shown");
    }

    private JsonNode search(String commit, String term) throws Exception {
        return steps.revisionJson(api(commit, term).substring(("/api/repositories/" + repository).length()));
    }

    private String api(String commit, String term) {
        return "/api/repositories/" + repository + "/code-search?commitId=" + commit + "&q=" + encode(term);
    }

    private String nameApi(String commit, String term) {
        return "/api/repositories/" + repository + "/file-search?commitId=" + commit + "&q=" + encode(term);
    }

    private static String encode(String term) {
        return URLEncoder.encode(term, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String commit(String message) throws Exception {
        git("-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "-qm", message);
        return git("rev-parse", "HEAD").strip();
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1", "LC_ALL", "C"), seed);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
