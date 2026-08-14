package works.magrathea.git.acceptance;

import io.cucumber.java.AfterAll;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber glue for the fixture-bound REQ-WEB-020 packaged-runtime slice. */
public final class ReqWeb020PackagedRuntimeSteps {

    private static final java.util.Set<ReqWeb020PackagedRuntimeHarness> OPEN_HARNESSES =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final ReqWeb020PackagedRuntimeHarness harness = registerHarness();

    @AfterAll
    public static void closeFailedScenarioHarnesses() throws Exception {
        Exception failure = null;
        for (ReqWeb020PackagedRuntimeHarness openHarness : OPEN_HARNESSES) {
            try {
                openHarness.close();
            } catch (Exception closeFailure) {
                if (failure == null) {
                    failure = closeFailure;
                } else {
                    failure.addSuppressed(closeFailure);
                }
            }
        }
        OPEN_HARNESSES.clear();
        if (failure != null) {
            throw failure;
        }
    }

    @Given(
            "^the packaged installation serves the Magrathea Git single-page application and its"
                    + " HAL/RFC 9457 API from the same browser origin \"([^\"]+)\"$")
    public void packagedInstallationServesSameOrigin(String origin) {
        harness.start(origin);
    }

    @Given("the current root-groups HAL representation contains group {string}")
    public void rootGroupsContainCurrentGroup(String group) {
        harness.assertRootFixtureContains(group);
    }

    @Given(
            "the current {string} group representation contains immediate child group {string}"
                    + " and repository summary {string}")
    public void currentGroupContainsImmediateTruth(
            String group, String child, String repository) {
        harness.assertGroupFixtureContains(group, child, repository);
    }

    @Given("repository {string} has kind {string}")
    public void repositoryHasKind(String canonicalPath, String kind) {
        harness.assertRepositoryKind(canonicalPath, kind);
    }

    @When(
            "a collaborator opens the namespace catalog and follows the advertised link to group"
                    + " {string}")
    public void collaboratorFollowsAdvertisedGroup(String group) {
        if (!"engineering".equals(group)) {
            throw new AssertionError("The approved live group changed: " + group);
        }
        harness.openCatalogAndFollowEngineering();
    }

    @Then(
            "an original Magrathea-branded forge shell separates global navigation and search from"
                    + " contextual breadcrumbs and a clear group and repository hierarchy")
    public void shellSeparatesGlobalAndContextualHierarchy() {
        harness.assertOriginalShellHierarchy();
    }

    @Then(
            "deliberate typography, spacing, color, depth, and interaction states provide a"
                    + " coherent application visual system materially more polished than the"
                    + " illustrative preview")
    public void deliberateVisualSystemIsCurrent() {
        harness.assertDeliberateVisualSystem();
    }

    @Then(
            "the available groups, immediate child groups, and repository summaries come from the"
                    + " current HAL representations without production hardcoded data or a silent"
                    + " sample-data fallback")
    public void currentHalRepresentationsDriveTheShell() {
        harness.assertCurrentHalTruthWithoutFallback();
    }

    @Then(
            "namespace navigation follows same-origin HAL links one level at a time, never"
                    + " constructs a route where a link is advertised, and never requests a"
                    + " recursive group tree")
    public void namespaceNavigationFollowsOneLevelHalLinks() {
        harness.assertOneLevelAdvertisedNavigation();
    }

    // NOTE (story-driven): the old graphical-release layout steps that shared
    // identical Then wording with the re-authored REQ-WEB-020 management scenario
    // (truthful-states, forge-capability Planned, accessibility, responsive,
    // provenance) were removed because the management scenario is now the single
    // source of truth and those duplicate step definitions conflicted with the
    // new management glue. The old-layout feature scenarios (REQ-WEB-004..009)
    // were re-authored away by gherkin-writer; the packaged-runtime Given/When
    // steps below remain orphaned and are never matched by a current feature.

    @Then(
            "the browser retains the returned bearer token only in JavaScript process memory and"
                    + " sends it only in the Authorization header as a bearer credential")
    public void bearerIsMemoryOnlyAndHeaderBound() {
        harness.assertMemoryOnlyAuthorizationBearer();
    }

    @Then(
            "no bearer token is persisted in browser storage, cookies, URLs, service-worker caches,"
                    + " refresh state, or a server-side session")
    public void bearerIsNotPersisted() {
        harness.assertNoCredentialPersistence();
    }

    @Then(
            "a page reload or close loses the memory-only bearer and requires sign-in again before"
                    + " any protected request")
    public void reloadAndCloseLoseTheBearer() {
        harness.assertReloadAndCloseLoseBearer();
    }

    @Then("the preview provides no embedded login interface or alternative authentication mechanism")
    public void previewProvidesNoLoginAlternative() {
        harness.assertNoLoginOrAlternateAuthentication();
    }

    @Then(
            "it renders no Governance, Policy, or pull-request link for the {string} repository")
    public void vanillaRepositorySuppressesGovernance(String kind) throws Exception {
        try {
            if (!"VANILLA".equals(kind)) {
                throw new AssertionError("The approved suppression kind changed: " + kind);
            }
            harness.assertVanillaAffordancesSuppressed();
        } finally {
            try {
                harness.close();
            } finally {
                OPEN_HARNESSES.remove(harness);
            }
        }
    }

    private static ReqWeb020PackagedRuntimeHarness registerHarness() {
        ReqWeb020PackagedRuntimeHarness registered =
                new ReqWeb020PackagedRuntimeHarness();
        OPEN_HARNESSES.add(registered);
        return registered;
    }
}
