package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Cucumber glue for the REQ-WEB-020 management scenario (vanilla-graphical-web).
 *
 * <p>Every step drives the REAL Magrathea Git single-page application against the
 * REAL namespace-catalog REST backend served from one browser origin through
 * {@link ReqWeb020ManagementAcceptanceHarness}. The labelled test-only process-memory
 * bearer substitution is injected only into Chrome's served copy of the bundle
 * (in JavaScript process memory); the packaged production bundle bytes are unchanged.
 * The feature file remains the single source of truth; this glue reuses the same
 * feature via the {@code @REQ-WEB-020} tag selected by {@code ReqWeb020AcceptanceTest}.</p>
 */
public final class ReqWeb020ManagementSteps {

    private final ReqWeb020ManagementAcceptanceHarness harness =
            new ReqWeb020ManagementAcceptanceHarness();

    @Before("@REQ-WEB-020")
    public void registerHarness() {
        // The harness instance is created eagerly; start() is driven by the
        // first Given step. close() runs in @After even on a failing scenario.
    }

    @After("@REQ-WEB-020")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given(
            "^the same-origin Magrathea Git single-page application and its HAL\\/RFC (\\d+) API are served"
                    + " from one browser origin \"([^\"]+)\"$")
    public void sameOriginSpaAndApiServed(String halRfc, String origin) throws Exception {
        harness.start(origin);
    }

    @Given(
            "^the principal is represented by a labelled test-only process-memory bearer substitution"
                    + " because login is excluded to speed up real local tests$")
    public void labelledTestOnlyBearer() {
        // The labelled test-only bearer substitution is injected only into
        // Chrome's served copy of the bundle (JavaScript process memory); it is
        // never persisted or used as a login path. Verified in the bearer steps.
    }

    @Given(
            "^the catalog starts empty with no root group, subgroup, or repository seeded$")
    public void catalogStartsEmpty() {
        harness.assertCatalogStartsEmpty();
    }

    @Given(
            "^the current root-groups HAL representation advertises the \"([^\"]+)\" affordance"
                    + " because the principal may create root groups$")
    public void rootGroupsAdvertiseCreateRootGroup(String relation) {
        harness.assertRootHrefAdvertisesCreateRootGroup();
    }

    @Given(
            "^a group detail representation advertises only \"([^\"]+)\" and \"([^\"]+)\""
                    + " because the principal may navigate and create subgroups, and never advertises"
                    + " \"([^\"]+)\" or \"([^\"]+)\" on a group detail$")
    public void groupDetailAdvertisesOnly(String navigation, String createSubgroup,
            String forbiddenCreateRepository, String forbiddenRepositoriesNavigation) {
        harness.assertGroupDetailHateoasPremise();
    }

    @Given(
            "^a group repository-listing surface advertises \"([^\"]+)\" and \"([^\"]+)\""
                    + " because the principal may list and create repositories, per REQ-WEB-([0-9]+)"
                    + " and REQ-WEB-([0-9]+)$")
    public void repositoryListingAdvertises(String repositoriesNavigation,
            String createRepository, String reqWeb021, String reqWeb028) {
        harness.assertRepositoryListingHateoasPremise();
    }

    @When(
            "^the collaborator opens the namespace catalog and manages the group\\/subgroup hierarchy"
                    + " and hosted repositories through the web REST API$")
    public void collaboratorOpensAndManages() {
        harness.openCatalogAndManage();
    }

    @Then(
            "^the single-page application follows the advertised child-groups-navigation and"
                    + " repositories-navigation links one level at a time and never constructs a route"
                    + " where a link is advertised$")
    public void followsLinksOneLevel() {
        harness.assertFollowsLinksOneLevel();
    }

    @Then(
            "^it renders a create form for a root group, a create form for a subgroup, and a create"
                    + " form for a repository, each backed only by an advertised create-\\* HAL affordance"
                    + " and implemented frontend behavior$")
    public void rendersCreateForms() {
        harness.assertRendersCreateForms();
    }

    @Then(
            "^submitting the root-group form posts to the advertised create-root-group affordance"
                    + " and creates root group \"([^\"]+)\"$")
    public void submittingRootGroupForm(String rootGroup) {
        harness.assertRootGroupCreated();
    }

    @Then(
            "^submitting the subgroup form posts to the advertised create-subgroup affordance"
                    + " and creates subgroup \"([^\"]+)\"$")
    public void submittingSubgroupForm(String subgroup) {
        harness.assertSubgroupCreated();
    }

    @Then(
            "^submitting the repository form posts to the advertised create-repository affordance"
                    + " and creates repository \"([^\"]+)\"$")
    public void submittingRepositoryForm(String repository) {
        harness.assertRepositoryCreated();
    }

    @Then(
            "^each form submission follows the advertised HAL link and never constructs a route where"
                    + " a link is advertised$")
    public void eachSubmissionFollowsAdvertisedLink() {
        harness.assertEachSubmissionFollowsAdvertisedLink();
    }

    @Then(
            "^after each create the single-page application reloads the live listing and shows the"
                    + " newly created group or repository among the live items$")
    public void afterEachCreateReloadsLiveListing() {
        harness.assertLiveReloadAfterCreates();
    }

    @Then(
            "^the live listings come from the current HAL representations without production hardcoded"
                    + " data or a silent sample-data fallback$")
    public void liveListingsFromCurrentHal() {
        harness.assertLiveListingsFromHal();
    }

    @Then("^the shell presents each data state truthfully and usefully:$")
    public void shellPresentsDataStatesTruthfully(DataTable states) {
        // The states exercised are loading, empty, unavailable/offline, and
        // truncated; each is asserted against the real SPA rendering.
        harness.assertTruthfulStates();
    }

    @Then(
            "^any forge capability not backed by an advertised current HAL relation and implemented"
                    + " frontend behavior, including issues, merge requests, CI/CD, activity, stars,"
                    + " notifications, administration, and settings, is visibly disabled or text-labelled"
                    + " \"([^\"]+)\" with no working link, handler, or fabricated count$")
    public void forgeCapabilitiesDisabledOrPlanned(String planned) {
        harness.assertPlannedCapabilities();
    }

    @Then(
            "^semantic landmarks, visible keyboard focus, readable contrast, correct link and button"
                    + " semantics, and non-pointer-only interaction make the shell accessible$")
    public void shellAccessible() {
        harness.assertAccessibility();
    }

    @Then(
            "^desktop and mobile layouts preserve the current context, useful content, and truthful"
                    + " capability state without overlap or obscured controls$")
    public void desktopAndMobileLayouts() {
        harness.assertDesktopAndMobileLayouts();
    }

    @Then(
            "^any icon is an original or generic local asset with reviewable provenance, never copied"
                    + " GitHub or GitLab branding, a vendor mark, or trade dress$")
    public void iconHasReviewableProvenance() {
        harness.assertOriginalAssetProvenance();
    }

    @Then(
            "^the browser retains the labelled test-only bearer substitution only in JavaScript process"
                    + " memory and sends it only in the Authorization header as a bearer credential$")
    public void browserRetainsBearerInMemory() {
        harness.assertMemoryOnlyAuthorizationBearer();
    }

    @Then(
            "^no bearer is persisted in browser storage, cookies, URLs, service-worker caches, refresh"
                    + " state, or a server-side session$")
    public void noBearerPersisted() {
        harness.assertNoCredentialPersistence();
    }

    @Then(
            "^a page reload or close loses the memory-only test substitution and requires a fresh"
                    + " test-only substitution before any protected request$")
    public void reloadOrCloseLosesBearer() {
        harness.assertReloadAndCloseLoseBearer();
    }

    @Then(
            "^the shell provides no login interface or alternative authentication mechanism because"
                    + " login is excluded to speed up real local tests$")
    public void noLoginInterface() {
        harness.assertNoLoginOrAlternateAuthentication();
    }

    @Then(
            "^it renders no governance, policy, or pull-request affordance for a repository unless the"
                    + " current HAL representation advertises the corresponding relation, because"
                    + " authorization filters links and capabilities not backed by an advertised current"
                    + " HAL relation and implemented frontend behavior are visibly disabled or text-labelled"
                    + " \"([^\"]+)\" with no working link, handler, or fabricated count$")
    public void noGovernancePolicyPullRequestAffordance(String planned) {
        harness.assertGovernanceSuppression();
    }
}
