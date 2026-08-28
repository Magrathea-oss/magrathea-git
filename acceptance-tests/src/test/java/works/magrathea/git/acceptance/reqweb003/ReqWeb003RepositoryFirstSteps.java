package works.magrathea.git.acceptance.reqweb003;

import java.util.List;
import java.util.Map;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber glue for the single repository-first REQ-WEB-003 scenario. */
public final class ReqWeb003RepositoryFirstSteps {

    private final ReqWeb003RepositoryFirstAcceptanceHarness harness =
            new ReqWeb003RepositoryFirstAcceptanceHarness();

    @After("@REQ-WEB-003")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("principal {string} may view group {string}")
    public void principalMayViewGroup(String principal, String groupPath) {
        harness.seedViewableGroup(principal, groupPath);
    }

    @Given("repository {string} belongs to {string}")
    public void repositoryBelongsTo(String repository, String groupPath) {
        harness.seedRepositoryBelongingToGroup(repository, groupPath);
    }

    @Given(
            "the deployed service exposes authorization-filtered repository HAL responses backed by"
                    + " real JGit objects and refs and real SQLite catalog and pull-request records")
    public void deployedServiceUsesRealAuthorizedBoundaries() {
        harness.assertAuthorizationFilteredRepositoryBoundaries();
    }

    @Given(
            "the responses include a complete root tree for ref {string}, a complete bounded commit"
                    + " history, the exact project document {string}, the complete current open"
                    + " pull-request collection, and pull request {string}")
    public void responsesContainCompleteBoundedFacts(
            String ref, String document, String pullRequestId) {
        harness.assertCompleteBoundedRepositoryFacts(ref, document, pullRequestId);
    }

    @Given("no fixture, stub, mock, or client-side replacement supplies those repository facts")
    public void noRepositoryFactSubstitution() {
        harness.assertNoRepositoryFactSubstitution();
    }

    @When(
            "{string} follows repository {string} from the canonical namespace {string} at a {int} by"
                    + " {int} pixel browser viewport")
    public void followsRepositoryFromCanonicalNamespace(
            String principal,
            String repository,
            String namespace,
            int width,
            int height) {
        harness.followRepositoryFromCanonicalNamespace(
                principal, repository, namespace, width, height);
    }

    @Then(
            "the repository link opens the default Code workspace for {string} without an intermediate"
                    + " repository overview")
    public void repositoryLinkOpensDefaultCode(String canonicalPath) {
        harness.assertDefaultCodeWorkspace(canonicalPath);
    }

    @Then(
            "the repository destination and selected Code surface are one semantic browser destination"
                    + " with one canonical URL hash and deep link")
    public void repositoryAndCodeAreOneDestination() {
        harness.assertSingleSemanticCodeDestination();
    }

    @Then(
            "the canonical group and repository identities remain authoritative for authorization,"
                    + " diagnostics, and deep-link restoration through unchanged GroupId and"
                    + " RepositoryId UUID hash routes and advertised HAL links")
    public void canonicalUuidHashesAndHalLinksRemainAuthoritative() {
        harness.assertCanonicalUuidHashesAndHalLinksRemainAuthoritative();
    }

    @Then("the visible breadcrumb reads {string} and never {string}")
    public void visibleBreadcrumbUsesLocalLabels(
            String expectedBreadcrumb, String forbiddenBreadcrumb) {
        harness.assertVisibleBreadcrumbUsesLocalLabels(
                expectedBreadcrumb, forbiddenBreadcrumb);
    }

    @Then("group cards and headings use only these local slugs without an ancestor prefix:")
    public void groupCardsAndHeadingsUseLocalSlugs(DataTable table) {
        harness.assertGroupCardsAndHeadingsUseLocalSlugs(
                table.asMaps(String.class, String.class));
    }

    @Then(
            "repository cards and headings show the local name {string}, with owning namespace"
                    + " {string} presented separately as navigable context")
    public void repositoryCardsAndHeadingsUseLocalName(
            String repositoryName, String owningNamespace) {
        harness.assertRepositoryCardsAndHeadingsUseLocalName(
                repositoryName, owningNamespace);
    }

    @Then(
            "an accessible name may include parent or owning-namespace context for disambiguation,"
                    + " while its visible label remains local")
    public void accessibleNamesDisambiguateLocalLabels() {
        harness.assertAccessibleNamesDisambiguateLocalLabels();
    }

    @Then("the workspace presents this V3 hierarchy:")
    public void workspacePresentsV3Hierarchy(DataTable table) {
        harness.assertV3Hierarchy(table.asMaps(String.class, String.class));
    }

    @Then("the workspace classifies exactly these widgets:")
    public void workspaceClassifiesExactWidgets(DataTable table) {
        harness.assertExactWidgetClassification(table.asMaps(String.class, String.class));
    }

    @Then("every live value and action comes from the current authorized response or an advertised relation")
    public void liveWidgetsUseAuthorizedResponses() {
        harness.assertLiveWidgetsUseAuthorizedResponsesAndRelations();
    }

    @Then(
            "derived-live values and numbers are calculated only from complete, bounded responses whose"
                    + " scope and completeness are disclosed beside the value")
    public void derivedValuesUseCompleteBoundaries() {
        harness.assertDerivedValuesUseCompleteBoundaries();
    }

    @Then(
            "repository pulse counts describe only the complete returned root level, complete bounded"
                    + " history, and complete current open pull-request collection rather than wider"
                    + " repository totals")
    public void pulseUsesBoundedCounts() {
        harness.assertRepositoryPulseBoundaries();
    }

    @Then(
            "a missing, incomplete, forbidden, stale, or unavailable response replaces its affected"
                    + " live or derived-live value with a disclosed state and never retains a stale"
                    + " number")
    public void unavailableResponseClearsStaleValues() {
        harness.assertUnavailableResponseClearsStaleValues();
    }

    @Then(
            "the planned External checks and External artifacts represent Jenkins-like check providers"
                    + " and Nexus-like artifact repositories without displaying either vendor's marks")
    public void externalPlannedWidgetsAreGeneric() {
        harness.assertExternalPlannedWidgetsAreGeneric();
    }

    @Then(
            "every planned widget is inert, visibly labelled {string}, number-free, neither a link nor a"
                    + " button, and explains which backend relation is missing without showing a fake"
                    + " value, URL, command, result, or identity")
    public void plannedWidgetsAreInert(String label) {
        harness.assertPlannedWidgetsAreInertAndReasoned(label);
    }

    @Then(
            "visibility of the seven {string} widgets is gap disclosure only and does not implement"
                    + " those capabilities or count them as complete forge functionality")
    public void plannedWidgetsRemainGapDisclosure(String label) {
        harness.assertPlannedWidgetsRemainGapDisclosure(label);
    }

    @When(
            "at both {int} by {int} and {int} by {int} pixel browser viewports {string} completes each"
                    + " journey action once with a trusted physical pointer at the rendered target and"
                    + " once using only the keyboard:")
    public void completesJourneyWithPointerAndKeyboard(
            int desktopWidth,
            int desktopHeight,
            int narrowWidth,
            int narrowHeight,
            String principal,
            DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        harness.completeJourneyWithPhysicalPointerAndKeyboard(
                desktopWidth, desktopHeight, narrowWidth, narrowHeight, principal, rows);
    }

    @Then(
            "pointer hit testing resolves each activation to its visible labelled control without an"
                    + " overlay or displaced target intercepting it")
    public void pointerHitTestingUsesVisibleTargets() {
        harness.assertJourneyPointerHitTesting();
    }

    @Then(
            "the currently selected Code tab may be non-interactive or may idempotently keep the same"
                    + " canonical URL and context")
    public void selectedCodeUsesHonestSemantics() {
        harness.assertSelectedCodeTabSemantics();
    }

    @Then(
            "every other active journey destination changes both the visible context and the canonical"
                    + " URL hash to its deep link")
    public void activeDestinationsChangeDeepLink() {
        harness.assertActiveJourneyDestinationsChangeDeepLink();
    }

    @Then("each action waits for its destination-specific content before its network and console gates are evaluated")
    public void actionsWaitForDestinationContent() {
        harness.assertDestinationReadinessBeforeGates();
    }

    @Then(
            "after each action the network gate reports no failed, forbidden, or not-found response and"
                    + " the console gate reports no related error")
    public void eachActionPassesNetworkAndConsoleGate() {
        harness.assertJourneyNetworkAndConsoleGates();
    }

    @Then(
            "repository identity, Code, Commits, Pull requests, file content, and pull-request detail"
                    + " agree with their current real HAL, JGit, and SQLite responses")
    public void journeyAgreesWithRealResponses() {
        harness.assertJourneyAgreesWithRealResponses();
    }

    @Then(
            "the Pull requests collection and pull request {string} remain usable and retain the"
                    + " canonical repository identity {string} at both viewport sizes")
    public void pullRequestsRemainUsable(
            String pullRequestId, String canonicalPath) {
        harness.assertPullRequestsUsableAtBothViewports(pullRequestId, canonicalPath);
    }

    @When(
            "{string} uses browser Back and Forward across the journey, reloads every destination, and"
                    + " directly opens every canonical hash deep link")
    public void usesHistoryReloadAndDirectOpen(String principal) {
        harness.exerciseBackForwardReloadAndDirectOpen(principal);
    }

    @Then(
            "the matching repository Code, commit history, pull-request collection, exact file, or"
                    + " pull-request detail is restored from that location")
    public void destinationContentIsRestored() {
        harness.assertRestoredDestinationContent();
    }

    @Then(
            "the canonical repository identity, selected ref, current section, and selected detail are"
                    + " restored without falling back to another view")
    public void repositoryContextIsRestored() {
        harness.assertRestoredRepositoryContext();
    }

    @Then(
            "Back, Forward, reload, and direct-open keep the same UUID hash and HAL identities while"
                    + " restoring the same local breadcrumb, group, and repository labels")
    public void restorationKeepsCanonicalIdentityAndLocalLabels() {
        harness.assertRestorationKeepsCanonicalIdentityAndLocalLabels();
    }

    @Then("every action has a visible text label and a discernible accessible name, role, and state")
    public void actionsAreAccessiblyNamed() {
        harness.assertEveryActionIsVisiblyAndAccessiblyNamed();
    }

    @Then(
            "selection, live state, derived-live state, planned state, and failure state are never"
                    + " communicated by an icon or color alone")
    public void statesAreNotIconOrColorOnly() {
        harness.assertStatesAreNotIconOrColorOnly();
    }

    @Then(
            "every keyboard action has a visible focus indicator, text contrast is at least {double} to"
                    + " {int}, and focus and other non-text indicators contrast by at least {int} to"
                    + " {int}")
    public void focusAndContrastMeetThresholds(
            double textRatio,
            int textDenominator,
            int indicatorRatio,
            int indicatorDenominator) {
        harness.assertKeyboardFocusAndContrast(
                textRatio, textDenominator, indicatorRatio, indicatorDenominator);
    }

    @Then("narrow-layout action targets are at least {int} by {int} CSS pixels wherever the complete target can be enlarged")
    public void narrowTargetsMeetMinimum(int width, int height) {
        harness.assertNarrowJourneyTargets(width, height);
    }

    @Then(
            "at both viewport sizes the hierarchy adapts without overlap, clipping, or horizontal page"
                    + " overflow and without hiding the canonical path, selected ref, current section,"
                    + " visible text labels, or active target")
    public void hierarchyAdaptsAtBothViewports() {
        harness.assertResponsiveHierarchyAndSourceOrder();
    }

    @Then("neither viewport replaces a local group or repository label with its concatenated canonical path")
    public void viewportsKeepLocalLabels() {
        harness.assertViewportsKeepLocalLabels();
    }

    @Then("icons remain legible at their registered intended sizes and when the browser is zoomed")
    public void iconsRemainLegible() {
        harness.assertIconsRemainLegibleAtRegisteredSizesAndZoom();
    }

    @Then(
            "the experience uses exactly five byte-identical generic original Semantic Icons assets"
                    + " and twelve original Magrathea custom forge icons for their registered roles")
    public void exactIconInventoryIsServed() {
        harness.assertExactLocalIconInventory();
    }

    @Then(
            "the asset provenance registry records each source, author, source and local hash,"
                    + " modification, intended role, and declared license status")
    public void provenanceRegistryIsComplete() {
        harness.assertCompleteAssetProvenanceAndAuthorization();
    }

    @Then(
            "the provenance registry marks a missing public license identifier as needing review rather"
                    + " than inventing an SPDX identifier")
    public void missingSpdxRemainsNeedsReview() {
        harness.assertMissingSpdxRemainsNeedsReview();
    }

    @Then(
            "the experience retains the original Magrathea Git identity and the canvas {string}, accent"
                    + " {string}, and night {string} tokens")
    public void originalIdentityAndTokensRemain(
            String canvas, String accent, String night) {
        harness.assertOriginalMagratheaIdentityAndTokens(canvas, accent, night);
    }

    @Then("familiar forge information architecture and interaction conventions do not copy another vendor's protected trade dress")
    public void forgeCompositionRemainsOriginal() {
        harness.assertOriginalForgeCompositionWithoutVendorTradeDress();
    }

    @Then(
            "Magrathea-owned product chrome and icons contain no vendor name, logo, mascot, product"
                    + " lockup, or mark and imply no vendor affiliation, endorsement, or sponsorship")
    public void productChromeAndIconsAreVendorFree() {
        harness.assertVendorFreeProductChromeAndIcons();
    }

    @Given(
            "no fixture, stub, mock, hardcoded repository fact, copied reference value, synthetic"
                    + " total, or client-side Fetch replacement supplies those repository facts")
    public void noFixtureOrCopiedFactSuppliesRepositoryFacts() {
        harness.assertNoRepositoryFactSubstitution();
    }

    @Then(
            "the repository destination and selected Code navigation surface are one semantic browser"
                    + " destination with one canonical URL hash and deep link")
    public void repositoryAndCodeNavigationAreOneDestination() {
        harness.assertSingleSemanticCodeDestination();
    }

    @Then("the workspace uses this content-first compact composition:")
    public void workspaceUsesContentFirstCompactComposition(DataTable table) {
        harness.assertV8ContentFirstComposition(table.asMaps(String.class, String.class));
    }

    @Then(
            "it presents no dashboard, hero, card runway, glossy control tile, or full-width toolbar"
                    + " extending across the sidebar")
    public void workspaceOmitsDecorativeAndFullWidthSurfaces() {
        harness.assertNoDashboardHeroRunwayOrFullWidthToolbar();
    }

    @Then("the primary-column toolbar presents these eventual forms in order:")
    public void toolbarPresentsEventualFormsInOrder(DataTable table) {
        harness.assertV8ToolbarFormsInOrder(table.asMaps(String.class, String.class));
    }

    @Then(
            "each unavailable toolbar form is number-free and structurally inert, with its concise"
                    + " missing-relation reason outside the primary label")
    public void toolbarFormsAreNumberFreeInertAndReasoned() {
        harness.assertV8ToolbarFormsAreNumberFreeInertAndReasoned();
    }

    @Then(
            "no unavailable form is a link, button, focus target, or handled control, and none has"
                    + " pointer, hover, pressed, or enabled interaction semantics")
    public void toolbarFormsHaveNoInteractionSemantics() {
        harness.assertV8ToolbarFormsHaveNoInteractionSemantics();
    }

    @Then(
            "the final Code silhouette is a {int} by {int} CSS pixel solid {string}"
                    + " Magrathea-primary form with the original code icon, the exact label {string},"
                    + " white icon, label, and right-aligned chevron, and no internal divider")
    public void finalCodeSilhouetteMatchesV8(
            int width,
            int height,
            String background,
            String label) {
        harness.assertV8FinalCodeSilhouette(width, height, background, label);
    }

    @Then(
            "its visible {string} disclosure and inert semantics make clear that familiar solid form"
                    + " is not clone, code-access, or completion evidence")
    public void finalCodeDisclosureRemainsTruthful(String disclosure) {
        harness.assertV8FinalCodeDisclosure(disclosure);
    }

    @Then(
            "Refresh is completely absent, including any rendered control, DOM node, icon or sprite"
                    + " symbol, inventory item, action, CSS slot, reserved space, empty spacer, or"
                    + " interaction")
    public void refreshIsCompletelyAbsent() {
        harness.assertRefreshCompletelyAbsent();
    }

    @Then(
            "at the approved {int} by {int} and {int} by {int} pixel desktop comparison viewports the"
                    + " compact geometry reconciles by functional zone:")
    public void desktopGeometryReconcilesByFunctionalZone(
            int referenceWidth,
            int referenceHeight,
            int desktopWidth,
            int desktopHeight,
            DataTable table) {
        harness.assertV8DesktopGeometry(
                referenceWidth,
                referenceHeight,
                desktopWidth,
                desktopHeight,
                table.asMaps(String.class, String.class));
    }

    @Then(
            "every active repository surface shares one centered {int} CSS pixel common content"
                    + " axis derived from the browser's actual CSS client width:")
    public void activeRepositorySurfacesShareCommonAxis(
            int axisWidth, DataTable table) {
        harness.captureV9CommonAxisSurfaceGeometry(
                axisWidth, table.asMaps(String.class, String.class));
    }

    @Then(
            "the common axis left edge equals half the difference between the actual CSS client"
                    + " width and {int} pixels, and its right edge equals that left edge plus {int}"
                    + " pixels")
    public void commonAxisUsesActualClientWidth(
            int axisWidth, int rightEdgeSpan) {
        harness.assertV9CommonAxisFormula(axisWidth, rightEdgeSpan);
    }

    @Then("current Chrome rendering has these expected common-axis coordinates:")
    public void chromeHasExpectedCommonAxisCoordinates(DataTable table) {
        harness.assertV9CommonAxisCoordinates(
                table.asMaps(String.class, String.class));
    }

    @Then(
            "every listed outer surface's left and right bounding edges differ from the common"
                    + " axis by no more than one CSS pixel")
    public void outerSurfaceEdgesStayWithinCommonAxis() {
        harness.assertV9OuterSurfaceEdgesWithinOnePixel();
    }

    @Then(
            "no title, context control, tab, toolbar item, file frame, README surface, or sidebar"
                    + " extends beyond the common axis")
    public void repositorySurfacesStayInsideCommonAxis() {
        harness.assertV9NoSurfaceExtendsBeyondCommonAxis();
    }

    @Then(
            "browser validation compares the actual bounding rectangles of every listed global"
                    + " template surface and of the repository toolbar, file frame, README content,"
                    + " and sidebar; passing only the {int} pixel primary column, {int} pixel gap,"
                    + " and {int} pixel sidebar checks is insufficient")
    public void browserComparesEveryCommonAxisRectangle(
            int expectedPrimaryWidth,
            int expectedGap,
            int expectedSidebarWidth) {
        harness.assertV9BoundingRectangleCoverage(
                expectedPrimaryWidth, expectedGap, expectedSidebarWidth);
    }

    @Then(
            "at {int} by {int} pixels the active product and header inner content, canonical"
                    + " breadcrumb and context bar, repository identity and context, repository"
                    + " tabs, primary content, and sidebar share the same available page gutters")
    public void mobileSurfacesShareAvailablePageGutters(int width, int height) {
        harness.assertV9MobileSharedGutters(width, height);
    }

    @Then(
            "browser rounding differs from each bounded desktop target, aligned edge, or"
                    + " planned-reason baseline by no more than one CSS pixel")
    public void desktopRoundingStaysWithinOnePixel() {
        harness.assertV8DesktopRoundingWithinOnePixel();
    }

    @Then(
            "every available repository value and action comes from the current authorized response"
                    + " or an advertised relation")
    public void availableValuesUseAuthorizedResponsesAndRelations() {
        harness.assertAvailableRepositoryValuesUseAuthorizedResponsesAndRelations();
    }

    @Then(
            "any displayed number is derived only from a complete bounded response whose scope is"
                    + " disclosed, while a missing, incomplete, forbidden, stale, or unavailable"
                    + " response shows a reasoned state and never a retained or fabricated value")
    public void displayedNumbersUseCompleteCurrentResponses() {
        harness.assertDisplayedNumbersUseCompleteCurrentResponses();
    }

    @Then(
            "the integrated commit row and file rows use current repository data, while unsupported"
                    + " per-file actors, messages, and timestamps remain absent")
    public void integratedRowsUseCurrentRepositoryData() {
        harness.assertIntegratedRowsUseCurrentRepositoryData();
    }

    @Then(
            "the unboxed sidebar uses ordinary headings and one-pixel separators, shows only current"
                    + " real response content under About, and reserves these compact eventual"
                    + " positions:")
    public void sidebarIsUnboxedCurrentAndCompact(DataTable table) {
        harness.assertV8UnboxedSidebar(table.asMaps(String.class, String.class));
    }

    @Then(
            "each unavailable sidebar disclosure is visibly {string}, reasoned, number-free, inert,"
                    + " and neither enclosed by a shared card nor presented as implemented"
                    + " functionality")
    public void sidebarDisclosuresAreTruthfullyInert(String plannedLabel) {
        harness.assertV8SidebarDisclosuresAreInert(plannedLabel);
    }

    @When(
            "at both {int} by {int} and {int} by {int} pixel browser viewports {string} completes each"
                    + " available journey once with a trusted physical pointer at the rendered target"
                    + " and once using only the keyboard:")
    public void completesEveryAvailableJourneyWithPointerAndKeyboard(
            int desktopWidth,
            int desktopHeight,
            int narrowWidth,
            int narrowHeight,
            String principal,
            DataTable table) {
        harness.completeJourneyWithPhysicalPointerAndKeyboard(
                desktopWidth,
                desktopHeight,
                narrowWidth,
                narrowHeight,
                principal,
                table.asMaps(String.class, String.class));
    }

    @Then(
            "the selected Code navigation tab may be non-interactive or may idempotently keep the same"
                    + " canonical URL and repository context")
    public void selectedCodeNavigationUsesHonestSemantics() {
        harness.assertSelectedCodeTabSemantics();
    }

    @Then(
            "every other available journey changes both visible context and the canonical URL hash to"
                    + " its deep link")
    public void everyOtherAvailableJourneyChangesDeepLink() {
        harness.assertActiveJourneyDestinationsChangeDeepLink();
    }

    @Then(
            "each action waits for destination-specific content before its network and console gates"
                    + " are evaluated")
    public void actionsWaitForDestinationSpecificContent() {
        harness.assertDestinationReadinessBeforeGates();
    }

    @Then(
            "repository identity, selected ref, Code, Commits, Pull requests, file content, and"
                    + " pull-request detail agree with their current real HAL, JGit, and SQLite"
                    + " responses")
    public void journeysAgreeWithCurrentRealResponses() {
        harness.assertJourneyAgreesWithRealResponses();
    }

    @Then("a stale response cannot replace content for a newer canonical destination")
    public void staleResponseCannotReplaceNewerDestination() {
        harness.assertStaleResponseCannotReplaceNewerDestination();
    }

    @Then(
            "the Pull requests collection and pull request {string} remain usable and retain canonical"
                    + " repository identity {string} at both viewport sizes")
    public void pullRequestsRetainCanonicalIdentity(
            String pullRequestId,
            String canonicalPath) {
        harness.assertPullRequestsUsableAtBothViewports(pullRequestId, canonicalPath);
    }

    @Then(
            "the matching repository Code workspace, commit history, pull-request collection, exact"
                    + " file, or pull-request detail is restored from that location")
    public void matchingDestinationIsRestored() {
        harness.assertRestoredDestinationContent();
    }

    @Then(
            "canonical repository identity, selected ref, current section, and selected detail are"
                    + " restored without falling back to another view")
    public void canonicalRepositoryContextIsRestored() {
        harness.assertRestoredRepositoryContext();
    }

    @Then(
            "every available action has a visible text label and a discernible accessible name, role,"
                    + " and state")
    public void availableActionsAreVisiblyAndAccessiblyNamed() {
        harness.assertEveryActionIsVisiblyAndAccessiblyNamed();
    }

    @Then(
            "selection, available state, planned state, and failure state are never communicated by an"
                    + " icon or color alone")
    public void statesAreNeverIconOrColorOnly() {
        harness.assertAvailableAndPlannedStatesAreTextual();
    }

    @Then("narrow-layout available targets are at least {int} by {int} CSS pixels")
    public void narrowAvailableTargetsMeetMinimum(int width, int height) {
        harness.assertNarrowJourneyTargets(width, height);
    }

    @Then(
            "at each listed physical browser viewport the repository template fits within the"
                    + " browser's actual CSS client width, preserves its shared gutters and normal"
                    + " document flow, and has zero page-level horizontal overflow and no clipped"
                    + " active targets; where the toolbar cannot retain its desktop morphology,"
                    + " only the {string} region labelled {string} may overflow horizontally,"
                    + " never the page:")
    public void responsiveBoundaryFitsActualClientWidth(
            String overflowRegion,
            String overflowLabel,
            DataTable table) {
        harness.assertV9ResponsiveBoundaryAtPhysicalViewports(
                overflowRegion,
                overflowLabel,
                table.asMaps(String.class, String.class));
    }

    @Then(
            "at {int} by {int} pixels primary content precedes the sidebar, visible labels remain"
                    + " present, and the planned-toolbar strip labelled {string} is the only"
                    + " horizontal overflow region")
    public void mobileCompositionHasOneLabelledOverflow(
            int width,
            int height,
            String overflowLabel) {
        harness.assertV8MobileComposition(width, height, overflowLabel);
    }

    @Then(
            "the mobile page has no overlap, clipping, or page-level horizontal overflow and does not"
                    + " hide the canonical path, selected ref, current section, visible text labels,"
                    + " or available target")
    public void mobilePagePreservesVisibleContext() {
        harness.assertV8MobileHasNoOverlapClippingOrHiddenContext();
    }

    @Then(
            "the normal production frontend remains bearer-strict while the separate {string}"
                    + " composition is test-only and excluded from normal static packaging")
    public void productionAndPreviewBuildsRemainSeparated(String previewScriptName) {
        harness.assertProductionAndPreviewBuildSeparation(previewScriptName);
    }

    @Then(
            "the browser carries no credential and only the isolated visual-preview proxy"
                    + " authenticates proxy-to-backend traffic")
    public void browserCarriesNoCredential() {
        harness.assertBrowserCarriesNoCredential();
    }

    @Then(
            "no credential appears in HTML, JavaScript, CSS, URLs, browser request headers, browser"
                    + " storage, screenshots, reports, or committed artifacts")
    public void noCredentialMaterialAppearsInBrowserOrAssets() {
        harness.assertNoCredentialMaterialInBrowserOrPackagedAssets();
    }

    @Then(
            "the experience uses only original Magrathea assets or already-authorized Semantic Icons"
                    + " for their registered roles")
    public void experienceUsesOnlyAuthorizedAssets() {
        harness.assertOnlyAuthorizedOriginalOrSemanticAssets();
    }

    @Then(
            "the asset provenance registry records each source, author, source and local hash,"
                    + " modification, intended role, and declared license status, marking an unknown"
                    + " public license identifier as needing review instead of inventing an SPDX"
                    + " identifier")
    public void assetProvenanceIsCompleteAndTruthful() {
        harness.assertCompleteV8AssetProvenance();
    }

    @Then(
            "every deployed provenance source reference uses stable public text or project-qualified"
                    + " repository-relative text, while built HTML, JavaScript, CSS, JSON, and SVG"
                    + " expose no absolute private machine path, home-directory segment, temporary"
                    + " path, file URI, or Windows user path")
    public void deployedProvenanceReferencesExposeNoPrivatePaths() {
        harness.assertDeployedProvenanceReferencesExposeNoPrivatePaths();
    }

    @Then(
            "it ships no concrete-reference raster, copied repository data, vendor asset, vendor mark,"
                    + " Octicon, name, logo, mascot, product lockup, or implication of vendor"
                    + " affiliation, endorsement, or sponsorship")
    public void experienceShipsNoReferenceOrVendorSurface() {
        harness.assertNoReferenceRasterCopiedDataOrVendorSurface();
    }

    @Then(
            "approved V8 human acceptance permits implementation, but deployed equivalence and status"
                    + " promotion still require current build, browser, real-data, accessibility,"
                    + " credential-isolation, reactor, documentation, and independent-review evidence")
    public void v8ApprovalDoesNotBypassCompletionEvidence() {
        harness.assertV8CompletionEvidenceBoundary();
    }
}
