package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryLanguagesJourney {
    private static final String RELATION = "urn:magrathea-git:rel:languages";
    private static final String PANEL = "document.querySelector('[aria-label=\"Repository languages\"]')";
    private static final String REFERENCE = "[data-languages-error-reference]";
    private static final String RETRY = "[data-languages-retry]";
    private static final String ANALYTICS_LINK = "document.querySelector('[data-open-repository-analytics]')";
    private static final String ANALYTICS = "[data-repository-analytics]";
    private static final String OBJECT_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String OBJECT_MESSAGE = "Git could not read an object required for this revision.";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String id;
    private final Path seed;
    private final Path hosted;
    private String href;
    private String original;
    private String current;

    RepositoryLanguagesJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String id, Path seed, Path hosted) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.id = id;
        this.seed = seed;
        this.hosted = hosted;
    }

    void checkUnborn() throws Exception {
        var detail = JsonMapper.builder().build().readTree(steps.get("/api/repositories/" + id).body());
        href = detail.path("_links").path(RELATION).path("href").asText("");
        require(!href.isEmpty(), "Repository detail must advertise the authorized Languages read");
        href = URI.create(href).getPath();
        var result = read("unborn");
        require(result.path("commitId").isMissingNode() && !result.has("classifiedBytes") && !result.has("languages"),
                "Unborn default branch was represented as a measured zero");
        browser.waitForExpression(PANEL + "?.textContent.includes('No commits on main')", "unborn default branch disclosure");
    }

    void seed() throws Exception {
        Files.createDirectories(hosted.resolve("info"));
        Files.writeString(hosted.resolve("info/attributes"), "*.java linguist-language=Ruby\n");
        try (var git = Git.init().setInitialBranch("main").setDirectory(seed.toFile()).call()) {
            Files.createDirectories(seed.resolve("src"));
            Files.createDirectories(seed.resolve("vendor"));
            Files.writeString(seed.resolve("Main.java"), "j".repeat(10));
            Files.writeString(seed.resolve("src/app.asset"), "r".repeat(30));
            Files.writeString(seed.resolve("src/tool.py"), "p".repeat(20));
            Files.writeString(seed.resolve("src/gen.java"), "g".repeat(90));
            Files.writeString(seed.resolve("src/cache.py"), "c".repeat(91));
            Files.writeString(seed.resolve("vendor/dep.js"), "v".repeat(92));
            Files.writeString(seed.resolve("README.md"), "# Repository\n");
            Files.createSymbolicLink(seed.resolve("alias.js"), Path.of("Main.java"));
            Files.writeString(seed.resolve(".gitattributes"), """
                    *.asset linguist-language=JavaScript
                    vendor/** linguist-vendored
                    **/gen.java linguist-generated
                    src/cache.py -linguist-detectable
                    """);
            Files.writeString(seed.resolve("src/.gitattributes"), "app.asset linguist-language=Rust\n");
            original = commit(git);
        }
        publish();
    }

    void verifyOriginal() throws Exception { distribution(original, 10); }

    private void distribution(String commit, long javaBytes) throws Exception {
        var result = read("complete");
        require(commit.equals(result.path("commitId").asText()), "Wrong default commit");
        var actual = new LinkedHashMap<String, Long>();
        for (var item : result.path("languages")) {
            require(actual.put(item.path("name").asText(), item.path("bytes").asLong()) == null, "Duplicate language");
        }
        require(actual.equals(Map.of("Java", javaBytes, "Python", 20L, "Rust", 30L))
                        && result.path("classifiedBytes").asLong() == javaBytes + 50, "Incorrect bytes " + actual);
    }

    private JsonNode read(String status) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200, "Languages failed with HTTP " + response.statusCode());
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "A read-authorized measurement allowed HTTP caching");
        var result = JsonMapper.builder().build().readTree(response.body());
        require(id.equals(result.path("repositoryId").asText()) && "refs/heads/main".equals(result.path("branch").asText())
                        && "language-bytes-v1".equals(result.path("algorithm").asText())
                        && status.equals(result.path("status").asText()), "Incorrect language projection " + result);
        Instant.parse(result.path("computedAt").asText());
        return result;
    }

    void checkBrowser() {
        browser.reload();
        for (int width : new int[] {1440, 390}) {
            browser.setViewport(width, 900, width == 390);
            openBreakdown(original, width == 390);
            browser.waitForExpression(rowsEqual("Rust:50%,Python:33.3%,Java:16.7%")
                    + " && document.documentElement.scrollWidth <= document.documentElement.clientWidth",
                    "visible language percentages within the viewport");
            browser.physicalClick(PANEL + ".querySelector('summary')", "Close language breakdown");
        }
    }

    private void openBreakdown(String commitId, boolean keyboard) {
        String summary = PANEL + ".querySelector('summary')";
        browser.waitForExpression(PANEL + "?.querySelector('[title=\"" + commitId + "\"]') != null",
                "measurement for the captured default commit");
        if (keyboard) browser.keyboardActivate(summary, "Open language breakdown");
        else browser.physicalClick(summary, "Open language breakdown");
        browser.waitForExpression(PANEL + ".querySelector('details').open && "
                + PANEL + ".innerText.includes('main') && " + PANEL + ".innerText.includes('" + commitId.substring(0, 12)
                + "') && " + PANEL + ".querySelector('time[datetime]').getBoundingClientRect().height > 0",
                "visible default branch, commit and analysis time");
    }

    private static String rowsEqual(String expected) {
        return "Array.from(" + PANEL + ".querySelectorAll('li'), row => "
                + "Array.from(row.children, cell => cell.innerText).join(':')).join(',') === '" + expected + "'";
    }

    void advance() throws Exception {
        browser.navigate(origin.resolve("/#/repositories/" + id + "/revision/" + original + "/code").toString());
        browser.waitForExpression(PANEL + "?.textContent.includes('" + original.substring(0, 12) + "')", "initial default source");
        advanceDefault();
    }

    private void advanceDefault() throws Exception {
        try (var git = Git.open(seed.toFile())) {
            Files.writeString(seed.resolve("Main.java"), "j".repeat(50));
            current = commit(git);
        }
        publish();
    }

    void publishObjectFaults() throws Exception {
        try (var git = Git.open(seed.toFile())) {
            Files.writeString(seed.resolve("Main.java"), "j".repeat(50));
            Files.writeString(seed.resolve("src/tool.py"), "p".repeat(37));
            Files.writeString(seed.resolve("src/.gitattributes"), "app.asset linguist-language=Kotlin\n");
            current = commit(git);
        }
        hostedGit("-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance",
                seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(hostedGit("rev-parse", "HEAD").equals(current), "Native Git did not publish the expected default commit");
        verifyNativeLanguageInventory();
    }

    void checkRequiredObjects() throws Exception {
        String attributes = oid("src/.gitattributes");
        withoutObject(attributes, () -> {
            require(nativeLanguageForAsset().endsWith(": JavaScript"),
                    "Native Git must demonstrate the parent-scope fallback with the nested attributes unavailable");
            expectObjectFailure(attributes);
        });
        for (var object : List.of(oid("src"), oid("src/tool.py"), current)) {
            withoutObject(object, () -> {
                expectObjectFailure(object);
                var activity = steps.revisionJson("/commit-authors?commitId=" + original);
                require(original.equals(activity.path("commitId").asText()) && !activity.path("authors").isEmpty(),
                        "The older captured author report must remain readable independently");
                if (!object.equals(current)) {
                    require(current.equals(steps.revisionJson("/statistics").path("commitId").asText()),
                            "Statistics must still read the default history commits");
                }
            });
        }
        verifyNativeLanguageInventory();
    }

    void recoverCodeObjects() throws Exception {
        browser.setViewport(390, 844, true);
        withoutObject(oid("src/tool.py"), () -> {
            browser.navigate(pinned("code"));
            awaitObjectProblem();
            browser.waitForExpression("!!document.querySelector('#repository-files [data-root-entry=\"Main.java\"]')",
                    "The captured Code tree is available during a default language inventory failure");
        });
        var retry = recovery().recover(href, "document.querySelector('.repository-languages:has(details)')");
        require(retry.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/tree?")),
                "Languages recovery must retain the loaded Code tree");
        openBreakdown(current, true);
        browser.waitForExpression(rowsEqual("Java:42.7%,Python:31.6%,Kotlin:25.6%"),
                "Recovered Code shares use the real default's committed rules and blob sizes");
        verifyNativeLanguageInventory();
    }

    void recoverAnalyticsObjects() throws Exception {
        String select = "document.querySelector('[data-activity-author]')";
        withoutObject(oid("src/.gitattributes"), () -> {
            browser.navigate(pinned("analytics"));
            awaitObjectProblem();
            browser.waitForExpression(select + " != null && !!document.querySelector(\"[data-commit-authors] a[aria-label='Open history at "
                    + original + "']\") && document.querySelectorAll('[data-activity-count]').length === 12",
                    "Analytics retains the older captured Git activity while default Languages fails");
            browser.evaluate(select + ".focus()");
            browser.pressKey("ArrowDown", "ArrowDown", 40);
            browser.waitForExpression(select + ".value === '0'", "Select a Git author before retrying Languages");
        });
        var retry = recovery().recover(href, "document.querySelector('.repository-languages:has(details[open])')");
        require(retry.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/commit-authors") || read.pathAndQuery().contains("/tree?")),
                "Languages retry must preserve the activity and Code reads");
        browser.waitForExpression(rowsEqual("Java:42.7%,Python:31.6%,Kotlin:25.6%")
                + " && " + select + ".value === '0' && document.activeElement === " + PANEL,
                "Analytics recovers the default shares and keeps the author selection");
    }

    void denyObjectRetry() throws Exception {
        String attributes = oid("src/.gitattributes");
        withoutObject(attributes, () -> {
            browser.reload();
            awaitObjectProblem();
            steps.removeCurrentRepositoryReadGrant();
            var checkpoint = browser.markObservations();
            browser.keyboardActivate("document.querySelector('" + RETRY + " button')", "Retry Languages after READ revocation");
            browser.waitForText("Repository unavailable");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + ANALYTICS + ", " + RETRY + "')")),
                    "The denied retry must clear both Analytics reports and the retry action");
            require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> href.equals(reply.pathAndQuery())
                    && (reply.status() == 403 || reply.status() == 404)), "The browser must recheck the current Languages permission");
            var response = steps.get(href);
            require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains(OBJECT_PROBLEM)
                    && !response.body().contains(attributes) && !response.body().contains("classifiedBytes"),
                    "An unauthorized request disclosed the required input or language data");
        });
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    private void verifyNativeLanguageInventory() throws Exception {
        require(nativeLanguageForAsset().endsWith(": Kotlin"), "Native Git must resolve the nested committed override");
        long javaBytes = nativeBlobSize("Main.java");
        long pythonBytes = nativeBlobSize("src/tool.py");
        long kotlinBytes = nativeBlobSize("src/app.asset");
        var result = read("complete");
        var expected = Map.of("Java", javaBytes, "Python", pythonBytes, "Kotlin", kotlinBytes);
        var actual = new LinkedHashMap<String, Long>();
        result.path("languages").forEach(row -> actual.put(row.path("name").asText(), row.path("bytes").asLong()));
        require(result.path("commitId").asText().equals(current) && result.path("languages").size() == expected.size()
                && result.path("classifiedBytes").asLong() == javaBytes + pythonBytes + kotlinBytes && actual.equals(expected),
                "Measured Languages must agree with the native Git source of bytes and attributes");
    }

    private String nativeLanguageForAsset() throws Exception {
        return hostedGit("check-attr", "--source=" + current, "linguist-language", "--", "src/app.asset");
    }

    private long nativeBlobSize(String path) throws Exception {
        return Long.parseLong(hostedGit("cat-file", "-s", current + ":" + path));
    }

    private void expectObjectFailure(String object) throws Exception {
        var response = steps.get(href);
        var body = JsonMapper.builder().build().readTree(response.body());
        require(response.statusCode() == 503 && OBJECT_PROBLEM.equals(body.path("type").asText()),
                "Expected the typed snapshot problem, received HTTP " + response.statusCode() + " " + body.path("type").asText());
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store") && !body.has("classifiedBytes")
                && !body.has("languages") && !body.has("commitId") && !response.body().contains(object)
                && !response.body().contains(hosted.toString()), "The failure exposed partial language data or an internal object location");
    }

    private void awaitObjectProblem() {
        browser.waitForExpression(PANEL + "?.querySelector('[role=alert]')?.textContent.includes('" + OBJECT_MESSAGE + "')"
                + " && !!document.querySelector('" + RETRY + "') && !document.querySelector('" + REFERENCE + ", .repository-languages details')",
                "Languages explains the unavailable object and withholds the distribution");
    }

    private String oid(String path) throws Exception {
        return hostedGit("rev-parse", current + ":" + path);
    }

    private String hostedGit(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir=" + hosted));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed).strip();
    }

    private void withoutObject(String oid, CheckedRead read) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-language-object");
        Files.move(object, withheld);
        try {
            read.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    @FunctionalInterface
    private interface CheckedRead {
        void run() throws Exception;
    }

    void recoverUnexpected(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        failUnexpected(catalog);
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate("document.querySelector('" + REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REFERENCE + " button')", "Copy the Languages reference");
        browser.waitForExpression("document.querySelector('" + REFERENCE + " .copy-status')?.textContent==='Copied'", "Languages confirms the copy");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The Languages clipboard value must match the log");
        advanceDefault();
        var observed = recovery().recover(href, "document.querySelector('.repository-languages:has(details)')");
        recovery().requireClearedReference(REFERENCE);
        require(observed.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/tree?")), "Languages retry reloaded Code");
        browser.waitForExpression(PANEL + "?.querySelector('[title=\"" + current + "\"]') != null"
                + " && location.href==='" + pinned("code") + "' && !!document.querySelector('#repository-files [data-root-entry=\"Main.java\"]')",
                "Languages measures the new default while Code retains the older selected tree");
        distribution(current, 50);
        openBreakdown(current, true);
        browser.waitForExpression(rowsEqual("Java:50%,Rust:30%,Python:20%"), "Current measured bytes appear as language shares");
    }

    void denyRetry(Path catalog) throws Exception {
        failUnexpected(catalog);
        steps.removeCurrentRepositoryReadGrant();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + RETRY + " button')", "Retry Languages after READ revocation");
        browser.waitForExpression(PANEL + "?.textContent.includes('Language data unavailable') && !document.querySelector('"
                + REFERENCE + ", " + RETRY + ", .repository-languages details')", "Denied Languages clears its reference and distribution");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> href.equals(reply.pathAndQuery())
                && (reply.status() == 403 || reply.status() == 404)), "Languages retry must recheck current repository READ");
    }

    private void failUnexpected(Path catalog) throws Exception {
        browser.navigate(pinned("commits"));
        browser.waitForExpression("!!document.querySelector('.commit-list') && !" + PANEL, "The pinned history has no Languages report");
        recovery().failInternalRead(pinned("code"), () -> browser.evaluate("location.hash='" + URI.create(pinned("code")).getRawFragment() + "'"),
                href, catalog, REFERENCE, "/tree?");
    }

    private RepositoryReadRecovery recovery() {
        return new RepositoryReadRecovery(browser, hosted, ".repository-languages", "/languages", ".repository-languages details", RETRY);
    }

    private String pinned(String section) { return origin + "/#/repositories/" + id + "/revision/" + original + "/" + section; }

    void refreshSelected() throws Exception {
        distribution(current, 50);
        browser.reload();
        openBreakdown(current, false);
        browser.waitForExpression(rowsEqual("Java:50%,Rust:30%,Python:20%") + " && location.hash.includes('/revision/" + original + "/')",
                "refreshed default distribution on the unchanged selected revision");
    }

    void checkHistoryNavigation() {
        browser.physicalClick("document.querySelector('[data-widget-id=\"commits-navigation\"]')", "Selected history");
        browser.reload();
        browser.waitForExpression("document.querySelector('.commit-list')?.innerText.includes('" + original.substring(0, 12) + "')"
                + " && !" + PANEL, "selected history without a default-branch summary");
        browser.physicalClick("document.querySelector('[data-widget-id=\"code-navigation\"]')", "Return to Code");
        browser.waitForExpression(PANEL + "?.textContent.includes('" + current.substring(0, 12) + "')"
                + " && location.hash.endsWith('/revision/" + original + "/code')", "default summary on the selected Code route");
    }

    void checkLimit() throws Exception {
        try (var git = Git.open(seed.toFile())) {
            Files.writeString(seed.resolve(".gitattributes"), "#".repeat(65_537));
            current = commit(git);
        }
        publish();
        var limited = read("limit-reached");
        require(current.equals(limited.path("commitId").asText()) && !limited.has("classifiedBytes") && !limited.has("languages"),
                "Partial distribution escaped a resource limit");
        browser.reload();
        browser.waitForExpression(PANEL + "?.textContent.includes('Analysis limit reached') && !" + PANEL
                + ".textContent.includes('50%')", "previous counts removed after a limited analysis");
    }

    void checkRevoked() throws Exception {
        var response = steps.get(href);
        require((response.statusCode() == 403 || response.statusCode() == 404)
                        && !response.body().contains(current) && !response.body().contains("classifiedBytes"),
                "Denied projection disclosed measurements");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + PANEL)), "Revocation retained the languages panel");
    }

    void checkAnalyticsUnborn() {
        String destination = defaultAnalytics();
        browser.waitForExpression(ANALYTICS_LINK + "?.href === '" + destination + "'",
                "Code advertises Analytics for the authorized empty repository");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(ANALYTICS_LINK, "Open Analytics before the first commit");
        browser.waitForExpression("location.href === '" + destination + "' && document.querySelector('" + ANALYTICS
                + "')?.innerText.includes('No commits on the default branch')"
                + " && " + PANEL + "?.innerText.includes('No commits on main')", "Both panels explain the unborn default");
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(read -> read.pathAndQuery().contains("/commit-authors")),
                "The empty Analytics destination must not request a missing Git commit");
    }

    void checkAnalyticsSources() throws Exception {
        distribution(current, 50);
        browser.setViewport(390, 844, true);
        openPinnedAnalytics();
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        browser.back();
        browser.waitForExpression("location.href === '" + pinned("code") + "' && !!" + ANALYTICS_LINK, "Back restores the selected Code route");
        browser.forward();
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        browser.reload();
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        browser.navigate(defaultAnalytics());
        requireAnalytics(current, defaultAnalytics(), nativeHistorySize(current));
    }

    private void requireAnalytics(String activityCommit, String destination, int sampled) {
        browser.waitForExpression("""
                location.href === '%s'
                  && document.querySelector('%s h2')?.textContent === 'Analytics'
                  && document.querySelector(".repository-languages details[open] [title='%s']") != null
                  && Array.from(document.querySelector(".repository-languages details li")?.children ?? [], cell => cell.innerText).join(':') === 'Java:50%%'
                  && document.querySelector("[data-commit-authors] a[aria-label='Open history at %s']") != null
                  && document.querySelector('[data-commit-authors]').innerText.includes('All %s reachable commits')
                  && document.querySelectorAll('[data-activity-count]').length === 12
                  && document.documentElement.scrollWidth <= innerWidth
                """.formatted(destination, ANALYTICS, current, activityCommit, sampled),
                "Analytics shows independent default-branch bytes and bounded Git activity at the correct commits");
    }

    void recoverAnalyticsLanguages(Path catalog) throws Exception {
        navigateCodeForAnalytics();
        var recovery = new RepositoryReadRecovery(browser, hosted, ".repository-languages", "/languages", ".repository-languages details", RETRY);
        recovery.failInternalRead(pinned("analytics"), this::activatePinnedAnalytics, href, catalog, REFERENCE, "/commit-authors?");
        String select = "document.querySelector('[data-activity-author]')";
        browser.evaluate(select + ".focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.waitForExpression(select + ".value === '0'", "Select the Git author before retrying the other panel");
        var retry = recovery.recover(href, "document.querySelector('.repository-languages:has(details[open])')");
        require(retry.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/commit-authors") || read.pathAndQuery().contains("/tree?")),
                "Retrying Languages must leave the activity and Code requests alone");
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        browser.waitForExpression(select + ".value === '0' && document.activeElement === " + PANEL,
                "Recovery retains the selected author and restores focus to Languages");
    }

    void denyAnalyticsActivity(Path catalog) throws Exception {
        navigateCodeForAnalytics();
        String endpoint = "/api/repositories/" + id + "/commit-authors?commitId=" + original;
        String activityRetry = "[data-commit-authors-retry]";
        String activityReference = "[data-commit-authors-error-reference]";
        var recovery = new RepositoryReadRecovery(browser, hosted, "[data-commit-authors]", "/commit-authors",
                ".commit-author-counts", activityRetry);
        recovery.failInternalRead(pinned("analytics"), this::activatePinnedAnalytics, endpoint, catalog, activityReference, "/languages");
        browser.waitForExpression(PANEL + "?.querySelector('details[open]') != null", "Languages remains visible during an activity failure");
        steps.removeCurrentRepositoryReadGrant();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + activityRetry + " button')", "Retry Analytics after READ revocation");
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + ANALYTICS + ", " + activityReference + "')")),
                "A denied Analytics refresh must conceal both panels and their error references");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> reply.status() == 403
                && endpoint.equals(reply.pathAndQuery())), "The exact captured activity retry must recheck current READ");
    }

    void adoptMeasuredDefault() throws Exception {
        openPinnedAnalytics();
        browser.waitForExpression(PANEL + "?.querySelector('[title=\"" + original + "\"]') != null"
                + " && !!document.querySelector('[data-activity-author]')", "The initial language and activity projections are visible");
        String select = "document.querySelector('[data-activity-author]')";
        browser.evaluate(select + ".focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.waitForExpression(select + ".value === '0'", "Select a Git author in the captured activity");
        var checkpoint = browser.markObservations();
        holdTimedLanguageRead();
        Instant advancedAfter = Instant.now();
        advanceDefault();
        browser.waitForExpression("window.analyticsRefresh?.heldAt > 0", "Analytics schedules a Languages read without user input");
        Instant backgroundDeadline = Instant.ofEpochMilli(((Number) browser.evaluate("window.analyticsRefresh.heldAt")).longValue());
        browser.evaluate("window.analyticsRefresh.release()");
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        Instant measuredAt = Instant.parse((String) browser.evaluate(PANEL + ".querySelector('time[datetime]').dateTime"));
        require(measuredAt.isAfter(advancedAfter) && measuredAt.isBefore(backgroundDeadline),
                "The new default must have been measured in the server background before the browser scheduled its request");
        require(Boolean.TRUE.equals(browser.evaluate(select + ".value === '0' && document.activeElement === " + select)),
                "Automatic language refreshing must preserve the activity selection and focus");
        var requests = browser.observationsSince(checkpoint).requests();
        require(requests.stream().filter(read -> href.equals(read.pathAndQuery())).count() == 1
                && requests.stream().noneMatch(read -> read.pathAndQuery().contains("/commit-authors") || read.pathAndQuery().contains("/tree?")),
                "Background refresh must request only the advertised Languages relation");
        distribution(current, 50);
    }

    void cancelTimedLanguageRead() {
        holdTimedLanguageRead();
        browser.waitForExpression("window.analyticsRefresh?.heldAt > 0", "The next refresh is pending");
        browser.keyboardActivate("document.querySelector('" + ANALYTICS + " header a')", "Leave the captured Analytics view");
        browser.waitForExpression("location.href === '" + pinned("code") + "' && window.analyticsRefresh?.canceled === true",
                "Leaving Analytics aborts the running refresh");
    }

    void recoverTimedLanguageRead() throws Exception {
        holdTimedLanguageRead();
        browser.waitForExpression("window.analyticsRefresh?.heldAt > 0", "The refresh is about to read Git");
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".analytics-offline");
        Files.move(hosted, unavailable);
        try {
            browser.evaluate("window.analyticsRefresh.release()");
            browser.waitForExpression(PANEL + "?.innerText.includes('Git storage is temporarily unavailable.')"
                    + " && !" + PANEL + ".querySelector('details')"
                    + " && document.querySelector('[data-activity-author]')?.value === '0'",
                    "The temporary Git failure clears Languages and keeps captured activity");
        } finally {
            Files.move(unavailable, hosted);
        }
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-activity-author]').value === '0'")),
                "Scheduled recovery must preserve the captured activity filter");
    }

    void revokeDuringLanguageRefresh() throws Exception {
        openPinnedAnalytics();
        requireAnalytics(original, pinned("analytics"), nativeHistorySize(original));
        var checkpoint = browser.markObservations();
        steps.removeCurrentRepositoryReadGrant();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + ANALYTICS + "')")),
                "A denied scheduled read retained an Analytics panel");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> href.equals(reply.pathAndQuery())
                && reply.status() == 403), "The automatic request must recheck current READ");
    }

    private void holdTimedLanguageRead() {
        browser.evaluate("""
                (() => {
                  window.analyticsRefresh = null;
                  const fetch = window.fetch;
                  window.fetch = async (input, options) => {
                    if (new URL(input, location.origin).pathname === '%s') {
                      window.fetch = fetch;
                      const pending = { heldAt: Date.now(), canceled: false };
                      window.analyticsRefresh = pending;
                      await new Promise(resolve => {
                        pending.release = resolve;
                        options?.signal?.addEventListener('abort', () => {
                          pending.canceled = true;
                          resolve();
                        }, { once: true });
                      });
                    }
                    return fetch.call(window, input, options);
                  };
                })()
                """.formatted(href));
    }

    private void openPinnedAnalytics() {
        navigateCodeForAnalytics();
        activatePinnedAnalytics();
    }

    private void navigateCodeForAnalytics() {
        browser.navigate(pinned("code"));
        browser.waitForExpression(ANALYTICS_LINK + "?.href === '" + pinned("analytics") + "'", "Code advertises Analytics at the exact Git commit");
    }

    private void activatePinnedAnalytics() {
        browser.keyboardActivate(ANALYTICS_LINK, "Open the Analytics destination");
    }

    private String defaultAnalytics() { return origin + "/#/repositories/" + id + "/analytics"; }

    private int nativeHistorySize(String commit) throws Exception {
        return Integer.parseInt(steps.runAt(List.of("git", "--git-dir=" + hosted, "rev-list", "--count", commit),
                Map.of("GIT_CONFIG_NOSYSTEM", "1", "GIT_CONFIG_GLOBAL", "/dev/null"), seed).strip());
    }

    private String commit(Git git) throws Exception {
        git.add().addFilepattern(".").call();
        return git.commit().setAuthor("Developer", "dev@example.test").setMessage("Language fixture").call().name();
    }

    private void publish() throws Exception {
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var git = new Git(repo)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
