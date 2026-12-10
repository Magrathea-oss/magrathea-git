package works.magrathea.git.acceptance.reqweb003;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Browser-level V8 morphology, truthfulness, accessibility, and isolation assertions. */
final class ReqWeb003V8BrowserAssertions {

    private static final List<String> TOOLBAR_IDS = List.of(
            "revision-selector",
            "planned-branches-destination",
            "planned-tags-destination",
            "go-to-file",
            "planned-add-file",
            "code-clone");
    private static final List<String> TOOLBAR_LABELS = List.of(
            "main", "Branches", "Tags", "Go to file", "Add file", "Code");
    private static final List<String> TOOLBAR_REASONS = List.of(
            "Fixed commit", "Browse", "Browse", "Selected commit", "No write", "SSH");
    private static final List<String> SIDEBAR_IDS = List.of(
            "planned-releases",
            "planned-packages-artifacts",
            "planned-contributors");
    private static final String MOBILE_OVERFLOW_LABEL =
            "Planned controls · swipe horizontally";
    private static final Pattern NUMBER = Pattern.compile(".*[0-9].*", Pattern.DOTALL);
    private static final Pattern SENSITIVE_URL_PART = Pattern.compile(
            "(?i)(?:authorization|bearer|jwt|token|credential|password|secret|api[-_]?key)");
    private static final Pattern CREDENTIAL_MATERIAL = Pattern.compile(
            "(?is)(?:Bearer\\s+(?:eyJ|[A-Za-z0-9._~-]{20,})"
                    + "|\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"
                    + "\\.[A-Za-z0-9_-]{8,}\\b"
                    + "|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"
                    + "|client[_-]?secret\\s*[:=]\\s*[\"'][^\"']+[\"']"
                    + "|api[_-]?key\\s*[:=]\\s*[\"'][^\"']+[\"'])");
    private static final List<String> V9_COMMON_AXIS_SURFACES = List.of(
            "product and header inner content while the repository destination is active",
            "canonical breadcrumb and context bar",
            "repository identity with its owning-namespace and current-ref context",
            "Code, Commits, and Pull requests tabs",
            "repository workspace enclosing its toolbar, file frame, README content, and sidebar");
    private static final List<String> V9_OUTER_SURFACE_KEYS = List.of(
            "globalHeaderContent",
            "contextBar",
            "repositoryIdentity",
            "repositoryTabs",
            "workspaceGrid");
    private static final List<String> V9_NESTED_SURFACE_KEYS = List.of(
            "repositoryPrimary",
            "repositoryToolbar",
            "fileFrame",
            "readmeSurface",
            "readmeContent",
            "sidebar");
    private static final List<String> V9_NESTED_MOBILE_SURFACE_KEYS = List.of(
            "globalHeaderContent",
            "contextBar",
            "repositoryIdentity",
            "repositoryTabs",
            "primaryContent",
            "sidebar");
    private static final Map<String, List<Integer>> V9_EXPECTED_COMMON_AXES = Map.of(
            "1311x790", List.of(1296, 108, 1188),
            "1440x900", List.of(1440, 180, 1260));
    private static final String V9_RESPONSIVE_OVERFLOW_SELECTOR =
            ".planned-toolbar-scroll";
    private static final List<PhysicalViewport> V9_RESPONSIVE_BOUNDARY_VIEWPORTS = List.of(
            new PhysicalViewport(800, 790),
            new PhysicalViewport(1023, 790),
            new PhysicalViewport(1024, 790),
            new PhysicalViewport(1025, 790),
            new PhysicalViewport(1127, 790),
            new PhysicalViewport(1128, 790));
    private static final List<String> V9_RESPONSIVE_SURFACE_KEYS = List.of(
            "globalHeaderContent",
            "contextBar",
            "repositoryIdentity",
            "repositoryTabs",
            "workspaceGrid",
            "repositoryPrimary",
            "repositoryToolbar",
            "fileFrame",
            "readmeSurface",
            "readmeContent",
            "sidebar");
    private static final List<String> V9_RESPONSIVE_SHARED_GUTTER_KEYS = List.of(
            "globalHeaderContent",
            "contextBar",
            "repositoryIdentity",
            "repositoryTabs",
            "workspaceGrid");

    private final ReqWeb003CdpBrowser browser;
    private final byte[] packagedIndex;
    private final byte[] packagedBundle;
    private final byte[] packagedStyle;
    private final Map<String, Map<String, Object>> desktopGeometry = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> v9CommonAxisDesktop =
            new LinkedHashMap<>();
    private Map<String, Object> mobileLayout = Map.of();
    private int v9CommonAxisWidth;
    private boolean v9CommonAxisFormulaChecked;
    private boolean v9CommonAxisCoordinatesChecked;
    private boolean v9OuterEdgesChecked;
    private boolean contentCompositionChecked;
    private boolean toolbarChecked;
    private boolean geometryChecked;
    private boolean sidebarChecked;
    private boolean mobileChecked;
    private boolean credentialPolicyChecked;

    ReqWeb003V8BrowserAssertions(
            ReqWeb003CdpBrowser browser,
            byte[] packagedIndex,
            byte[] packagedBundle,
            byte[] packagedStyle) {
        this.browser = Objects.requireNonNull(browser, "browser");
        this.packagedIndex = packagedIndex.clone();
        this.packagedBundle = packagedBundle.clone();
        this.packagedStyle = packagedStyle.clone();
    }

    void assertContentFirstComposition(List<Map<String, String>> rows) {
        requireEquals(List.of(
                Map.of(
                        "functional zone", "repository context",
                        "approved content", "Magrathea Git identity, repository collection context,"
                                + " local repository name, separate owning namespace, and visible"
                                + " canonical ref \"refs/heads/main\""),
                Map.of(
                        "functional zone", "primary navigation",
                        "approved content", "available Code, Commits, and Pull requests destinations"),
                Map.of(
                        "functional zone", "primary column",
                        "approved content", "one repository toolbar followed directly by the integrated"
                                + " commit row and live file frame"),
                Map.of(
                        "functional zone", "secondary column",
                        "approved content", "unboxed About information and compact, truthfully planned"
                                + " repository disclosures beginning beside the toolbar")),
                rows,
                "approved V8 content-first composition table");

        Map<String, Object> structure = browser.evaluateMap("""
                (() => {
                  const grid = document.querySelector('.workspace-grid');
                  const primary = document.querySelector('.repository-primary');
                  const toolbar = document.querySelector('.repository-toolbar');
                  const frame = document.querySelector('.code-browser');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const ordered = (left, right) => Boolean(left && right
                    && (left.compareDocumentPosition(right)
                      & Node.DOCUMENT_POSITION_FOLLOWING));
                  const directToolbarThenFrame = Boolean(primary && toolbar && frame
                    && toolbar.parentElement === primary
                    && frame.parentElement === primary
                    && toolbar.nextElementSibling === frame);
                  const gridOwnsColumns = Boolean(grid && primary && sidebar
                    && primary.parentElement === grid && sidebar.parentElement === grid);
                  const text = document.body.innerText.replace(/\\s+/g, ' ').trim();
                  return {
                    grid: Boolean(grid),
                    primary: Boolean(primary),
                    toolbar: Boolean(toolbar),
                    frame: Boolean(frame),
                    sidebar: Boolean(sidebar),
                    directToolbarThenFrame,
                    gridOwnsColumns,
                    primaryBeforeSidebar: ordered(primary, sidebar),
                    magrathea: text.includes('Magrathea'),
                    repositoryName: text.includes('road-runner'),
                    owningNamespace: text.includes('engineering/platform'),
                    canonicalRef: text.includes('refs/heads/main'),
                    navigation: ['Code', 'Commits', 'Pull requests'].every((label) =>
                      [...document.querySelectorAll(
                        'nav[aria-label="Repository sections"] [data-primary-label],'
                        + 'nav[aria-label="Repository sections"] a,'
                        + 'nav[aria-label="Repository sections"] span')]
                        .some((node) => node.textContent.trim() === label))
                  };
                })()
                """);
        require(booleanValue(structure.get("grid"))
                        && booleanValue(structure.get("primary"))
                        && booleanValue(structure.get("toolbar"))
                        && booleanValue(structure.get("frame"))
                        && booleanValue(structure.get("sidebar"))
                        && booleanValue(structure.get("directToolbarThenFrame"))
                        && booleanValue(structure.get("gridOwnsColumns"))
                        && booleanValue(structure.get("primaryBeforeSidebar")),
                "V8 content-first primary-toolbar/file-frame/sidebar composition is absent; observed="
                        + structure);
        for (String key : List.of(
                "magrathea", "repositoryName", "owningNamespace", "canonicalRef", "navigation")) {
            require(booleanValue(structure.get(key)),
                    "V8 repository context is incomplete: " + key + "; observed=" + structure);
        }
        contentCompositionChecked = true;
    }

    void assertNoDashboardHeroRunwayOrFullWidthToolbar() {
        Map<String, Object> evidence = browser.evaluateMap("""
                (() => {
                  const workspace = document.querySelector('.workspace-grid')
                    ?? document.querySelector('.workspace-layout');
                  const toolbar = document.querySelector('.repository-toolbar');
                  const primary = document.querySelector('.repository-primary');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const toolbarBox = toolbar?.getBoundingClientRect();
                  const primaryBox = primary?.getBoundingClientRect();
                  const sidebarBox = sidebar?.getBoundingClientRect();
                  return {
                    dashboard: workspace?.querySelectorAll(
                      '.dashboard,[data-surface="dashboard"]').length ?? -1,
                    hero: workspace?.querySelectorAll(
                      '.hero,.page-heading-artwork,[data-surface="hero"]').length ?? -1,
                    runway: workspace?.querySelectorAll(
                      '.card-runway,.repository-runway,.planned-shelf').length ?? -1,
                    glossyTiles: workspace?.querySelectorAll(
                      '.glossy-control,.glossy-asset,.rail-widget').length ?? -1,
                    toolbarWithinPrimary: Boolean(toolbarBox && primaryBox
                      && toolbarBox.left >= primaryBox.left - 1
                      && toolbarBox.right <= primaryBox.right + 1),
                    toolbarBeforeSidebar: Boolean(toolbarBox && sidebarBox
                      && toolbarBox.right <= sidebarBox.left)
                  };
                })()
                """);
        for (String key : List.of("dashboard", "hero", "runway", "glossyTiles")) {
            require(number(evidence, key) == 0,
                    "V8 content-first workspace retains a forbidden " + key + "; observed="
                            + evidence);
        }
        require(booleanValue(evidence.get("toolbarWithinPrimary"))
                        && booleanValue(evidence.get("toolbarBeforeSidebar")),
                "The repository toolbar extends across or into the sidebar; observed=" + evidence);
    }

    void assertToolbarFormsInOrder(List<Map<String, String>> rows) {
        List<Map<String, String>> expectedRows = new ArrayList<>();
        List<String> forms = List.of(
                "current local ref selector showing \"main\"",
                "Branches destination",
                "Tags destination",
                "Go to file link",
                "Add file dropdown silhouette",
                "final Code primary silhouette");
        List<String> disclosures = List.of(
                "Ready · Fixed commit",
                "Ready · Browse",
                "Ready · Browse",
                "Ready · Selected commit",
                "Planned · No write",
                "Unavailable · SSH");
        for (int index = 0; index < TOOLBAR_IDS.size(); index++) {
            expectedRows.add(Map.of(
                    "position", String.valueOf(index + 1),
                    "form", forms.get(index),
                    "visible disclosure", disclosures.get(index)));
        }
        requireEquals(expectedRows, rows, "approved ordered V8 toolbar table");

        List<Map<String, Object>> controls = mapList(browser.evaluate("""
                (() => {
                  const ids = [
                    'revision-selector',
                    'planned-branches-destination',
                    'planned-tags-destination',
                    'go-to-file',
                    'planned-add-file',
                    'code-clone'
                  ];
                  const byId = (id) => document.querySelector(
                    `[data-control-id="${id}"],[data-widget-id="${id}"]`);
                  return ids.map((id) => {
                    const node = byId(id);
                    const label = node?.querySelector('[data-primary-label]');
                    const status = node?.querySelector(
                      '.control-meta strong,.planned-status,.planned-badge');
                    const reason = node?.querySelector('.planned-reason,.revision-reason');
                    return {
                      id,
                      present: Boolean(node),
                      label: node?.querySelector('select')?.selectedOptions[0]?.textContent.trim() ?? label?.textContent.trim() ?? '',
                      status: status?.textContent.trim() ?? '',
                      reason: reason?.textContent.trim() ?? '',
                      inToolbar: Boolean(node?.closest('.repository-toolbar')),
                      position: node == null ? -1
                        : [...node.closest('.repository-toolbar')
                          .querySelectorAll('[data-control-id],[data-widget-id]')]
                          .filter((candidate) => ids.includes(
                            candidate.getAttribute('data-control-id')
                              ?? candidate.getAttribute('data-widget-id')))
                          .indexOf(node)
                    };
                  });
                })()
                """));
        require(controls.size() == TOOLBAR_IDS.size(),
                "The V8 toolbar inventory could not be measured");
        for (int index = 0; index < controls.size(); index++) {
            Map<String, Object> control = controls.get(index);
            require(booleanValue(control.get("present"))
                            && booleanValue(control.get("inToolbar")),
                    "Missing V8 toolbar form " + TOOLBAR_IDS.get(index) + "; observed=" + control);
            requireEquals(TOOLBAR_LABELS.get(index), control.get("label"),
                    "V8 toolbar primary label " + TOOLBAR_IDS.get(index));
            requireEquals(index < 4 ? "Ready" : index == 5 ? "Unavailable" : "Planned", control.get("status"),
                    "V8 toolbar availability status " + TOOLBAR_IDS.get(index));
            requireEquals(TOOLBAR_REASONS.get(index), control.get("reason"),
                    "V8 toolbar reason " + TOOLBAR_IDS.get(index));
            require(number(control, "position") == index,
                    "V8 toolbar order changed at " + TOOLBAR_IDS.get(index)
                            + "; observed=" + controls);
        }
        require(Boolean.TRUE.equals(browser.evaluate("(() => { const node=document.querySelector('[data-control-id=\"revision-selector\"] select'); return !!node && !node.disabled && node.getAttribute('aria-label')==='Select revision' && node.tabIndex>=0 && [...node.querySelectorAll('optgroup option')].some(option => !option.disabled && option.dataset.commitId?.length===40); })()")),
                "The live revision control lacks its native accessible commit choices");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const link = document.querySelector('[data-control-id="go-to-file"] a[data-go-to-file]');
                  return !!link && link.tabIndex >= 0 && /^#\\/repositories\\/[^/]+\\/file-search\\/[0-9a-f]{40}$/.test(link.hash);
                })()
                """)), "The file finder lacks a native link to the captured commit");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  return ['branches', 'tags'].every(destination => {
                    const link = document.querySelector(`[data-${destination}-link]`);
                    return !!link && link.tabIndex >= 0 && link.hash.endsWith(`/${destination}`)
                      && /^#\\/repositories\\/[^/]+\\/(branches|tags)$/.test(link.hash);
                  });
                })()
                """)), "An authorized ref inventory control lacks a native canonical link");
        toolbarChecked = true;
    }

    void assertToolbarFormsAreNumberFreeInertAndReasoned() {
        List<Map<String, Object>> controls = toolbarSemantics().stream()
                .filter(control -> !Set.of("revision-selector", "planned-branches-destination", "planned-tags-destination",
                        "go-to-file").contains(control.get("id"))).toList();
        for (Map<String, Object> control : controls) {
            String id = string(control, "id");
            require(!NUMBER.matcher(string(control, "text")).matches(),
                    "Unavailable toolbar form contains a number: " + control);
            requireEquals(id.equals("code-clone") ? "Unavailable" : "Planned", control.get("status"),
                    "visible availability status " + id);
            require(!string(control, "reason").isBlank(),
                    "Unavailable toolbar form lacks a concise reason: " + control);
            require(booleanValue(control.get("metaOutsideLabel")),
                    "Toolbar reason is inside the primary label: " + control);
            require(number(control, "interactiveDescendants") == 0
                            && !booleanValue(control.get("rootInteractive"))
                            && !booleanValue(control.get("focusable"))
                            && !booleanValue(control.get("handled")),
                    "Unavailable toolbar form is interactive: " + control);
        }
    }

    void assertToolbarFormsHaveNoInteractionSemantics() {
        List<Map<String, Object>> controls = toolbarSemantics().stream()
                .filter(control -> !Set.of("revision-selector", "planned-branches-destination", "planned-tags-destination",
                        "go-to-file").contains(control.get("id"))).toList();
        String initialHash = String.valueOf(browser.evaluate("location.hash"));
        for (Map<String, Object> control : controls) {
            String id = string(control, "id");
            requireEquals("true", control.get("ariaDisabled"),
                    "planned toolbar disabled state " + id);
            requireEquals("none", control.get("interaction"),
                    "planned toolbar interaction declaration " + id);
            require(string(control, "role").isBlank()
                            && string(control, "ariaPressed").isBlank()
                            && !"pointer".equals(control.get("cursor"))
                            && !string(control, "className").toLowerCase(Locale.ROOT)
                                    .contains("hover"),
                    "Unavailable toolbar form exposes role/pointer/hover/pressed semantics: "
                            + control);
            String expression = controlExpression(id);
            require(browser.directEventListenerCount(expression) == 0,
                    "Unavailable toolbar form has a direct event handler: " + id);
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
            browser.physicalClick(expression, "inspect inert toolbar form " + id);
            ReqWeb003CdpBrowser.ActionObservations observations =
                    browser.observationsSince(checkpoint);
            requireEquals(initialHash, browser.evaluate("location.hash"),
                    "inert toolbar hash after " + id);
            require(observations.requests().isEmpty()
                            && observations.responses().isEmpty()
                            && observations.networkFailures().isEmpty()
                            && observations.consoleErrors().isEmpty(),
                    "Unavailable toolbar form caused browser work: " + id
                            + "; observed=" + observations);
        }
    }

    void assertFinalCodeSilhouette(
            int expectedWidth,
            int expectedHeight,
            String expectedBackground,
            String expectedLabel) {
        require(expectedWidth == 97 && expectedHeight == 31,
                "The approved Code dimensions changed");
        requireEquals("#0c776e", expectedBackground.toLowerCase(Locale.ROOT),
                "approved Code background");
        requireEquals("Code", expectedLabel, "approved Code label");
        Map<String, Object> code = browser.evaluateMap("""
                (() => {
                  const root = document.querySelector(
                    '[data-control-id="code-clone"],'
                    + '[data-widget-id="code-clone"]');
                  const surface = root?.querySelector('[data-control-surface]');
                  const label = root?.querySelector('[data-primary-label]');
                  const icons = [...(surface?.querySelectorAll('[data-icon-id]') ?? [])];
                  const codeIcon = icons.find((node) =>
                    (node.getAttribute('data-icon-id') ?? '').toLowerCase().includes('code'));
                  const chevron = icons.find((node) =>
                    (node.getAttribute('data-icon-id') ?? '').toLowerCase().includes('chevron'));
                  const box = surface?.getBoundingClientRect();
                  const rootBox = root?.getBoundingClientRect();
                  const style = surface == null ? null : getComputedStyle(surface);
                  const order = surface == null ? [] : [...surface.children].map((node) => {
                    if (node.matches('[data-primary-label]')) return node.textContent.trim();
                    const icon = node.matches('[data-icon-id]')
                      ? node : node.querySelector('[data-icon-id]');
                    return icon?.getAttribute('data-icon-id') ?? node.textContent.trim();
                  });
                  const color = (node) => node == null ? '' : getComputedStyle(node).color;
                  const divider = chevron == null ? 0
                    : Number.parseFloat(getComputedStyle(chevron).borderLeftWidth || '0');
                  return {
                    present: Boolean(root && surface && label && codeIcon && chevron),
                    rootWidth: rootBox?.width ?? -1,
                    width: box?.width ?? -1,
                    height: box?.height ?? -1,
                    background: style?.backgroundColor ?? '',
                    label: label?.textContent.trim() ?? '',
                    labelColor: color(label),
                    iconColor: color(codeIcon),
                    chevronColor: color(chevron),
                    chevronRightAligned: Boolean(box && chevron
                      && Math.abs(chevron.getBoundingClientRect().right - (box.right - 8)) <= 2),
                    order,
                    splitBoundaryCount: root?.querySelectorAll('[data-split-boundary]').length ?? -1,
                    divider
                  };
                })()
                """);
        require(booleanValue(code.get("present")),
                "The final Code silhouette lacks its label, original code icon, or chevron; observed="
                        + code);
        require(within(numberValue(code.get("rootWidth")), expectedWidth, 1)
                        && within(numberValue(code.get("width")), expectedWidth, 1)
                        && within(numberValue(code.get("height")), expectedHeight, 1),
                "The final Code silhouette is not 97x31 within one CSS pixel; observed=" + code);
        requireEquals("rgb(12, 119, 110)", code.get("background"),
                "final Code solid background");
        requireEquals(expectedLabel, code.get("label"), "final Code exact label");
        require("rgb(255, 255, 255)".equals(code.get("labelColor"))
                        && "rgb(255, 255, 255)".equals(code.get("iconColor"))
                        && "rgb(255, 255, 255)".equals(code.get("chevronColor")),
                "The final Code icon, label, and chevron are not all white; observed=" + code);
        require(booleanValue(code.get("chevronRightAligned")),
                "The final Code chevron is not right-aligned; observed=" + code);
        require(number(code, "splitBoundaryCount") == 0
                        && numberValue(code.get("divider")) == 0.0,
                "The final Code silhouette retains an internal divider; observed=" + code);
        List<String> order = stringList(code.get("order"));
        require(order.size() == 3
                        && order.get(0).toLowerCase(Locale.ROOT).contains("code")
                        && "Code".equals(order.get(1))
                        && order.get(2).toLowerCase(Locale.ROOT).contains("chevron"),
                "The final Code content order is not icon, Code, chevron; observed=" + order);
    }

    void assertFinalCodeDisclosure(String expectedDisclosure) {
        requireEquals("Unavailable · SSH", expectedDisclosure,
                "approved final Code disclosure");
        Map<String, Object> disclosure = browser.evaluateMap("""
                (() => {
                  const root = document.querySelector(
                    '[data-control-id="code-clone"],'
                    + '[data-widget-id="code-clone"]');
                  const status = root?.querySelector(
                    '.control-meta strong,.planned-status,.planned-badge');
                  const reason = root?.querySelector('.planned-reason,.revision-reason');
                  const meta = status?.closest('.control-meta') ?? status?.parentElement;
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden';
                  };
                  return {
                    status: status?.textContent.trim() ?? '',
                    reason: reason?.textContent.trim() ?? '',
                    visible: visible(status) && visible(reason),
                    outsidePrimaryLabel: Boolean(meta
                      && !root?.querySelector('[data-primary-label]')?.contains(meta)),
                    inert: root?.getAttribute('data-interaction') === 'none'
                      && root?.getAttribute('aria-disabled') === 'true'
                  };
                })()
                """);
        requireEquals("Unavailable", disclosure.get("status"),
                "final Code visible planned state");
        requireEquals("SSH", disclosure.get("reason"),
                "final Code visible missing-link reason");
        require(booleanValue(disclosure.get("visible"))
                        && booleanValue(disclosure.get("outsidePrimaryLabel"))
                        && booleanValue(disclosure.get("inert")),
                "The final Code disclosure does not distinguish familiar form from capability;"
                        + " observed=" + disclosure);
    }

    void assertRefreshAbsent(List<Map<String, Object>> registeredAssets) {
        Map<String, Object> rendered = browser.evaluateMap("""
                (() => {
                  const visibleText = [...document.querySelectorAll(
                    'a,button,[role="button"],[role="link"],[data-control-id],'
                    + '[data-widget-id]')].filter((node) => {
                      const box = node.getBoundingClientRect();
                      const style = getComputedStyle(node);
                      return box.width > 0 && box.height > 0
                        && style.display !== 'none' && style.visibility !== 'hidden';
                    }).map((node) => node.textContent.replace(/\\s+/g, ' ').trim());
                  return {
                    controlNodes: document.querySelectorAll(
                      '[data-control-id*="refresh" i],[data-widget-id*="refresh" i],'
                      + '[data-action*="refresh" i]').length,
                    iconNodes: document.querySelectorAll(
                      '[data-icon-id*="refresh" i],use[href*="refresh" i],'
                      + 'img[src*="refresh" i]').length,
                    slotNodes: document.querySelectorAll(
                      '[class*="refresh-slot" i],[class*="refresh-spacer" i],'
                      + '[data-slot*="refresh" i]').length,
                    visibleLabels: visibleText.filter((text) =>
                      /(?:^|\\s)Refresh(?:\\s|$)/u.test(text)).length
                  };
                })()
                """);
        require(rendered.values().stream().allMatch(value -> ((Number) value).longValue() == 0),
                "Refresh remains in the rendered DOM, icon/sprite use, inventory, slot, or label;"
                        + " observed=" + rendered);
        String staticSurface = (text(packagedIndex) + "\n" + text(packagedBundle)
                + "\n" + text(packagedStyle)).toLowerCase(Locale.ROOT);
        for (String forbidden : List.of(
                "refresh-repository-action", "forge-refresh", "refresh-slot", "refresh-spacer")) {
            require(!staticSurface.contains(forbidden),
                    "Refresh remains in the packaged control/icon/layout surface: " + forbidden);
        }
        require(registeredAssets.stream().noneMatch(asset ->
                        asset.values().stream().map(String::valueOf)
                                .anyMatch(value -> value.toLowerCase(Locale.ROOT)
                                        .contains("refresh"))),
                "Refresh remains in the served asset inventory: " + registeredAssets);
    }

    void assertDesktopGeometry(
            int referenceWidth,
            int referenceHeight,
            int desktopWidth,
            int desktopHeight,
            List<Map<String, String>> rows) {
        require(referenceWidth == 1311 && referenceHeight == 790
                        && desktopWidth == 1440 && desktopHeight == 900,
                "The approved V8 desktop comparison viewports changed");
        requireEquals(List.of(
                Map.of(
                        "functional zone", "repository toolbar",
                        "target morphology", "31 pixel visible controls, 1 pixel borders, 6 pixel"
                                + " radii, compact gaps, and sentence-case labels",
                        "alignment contract", "toolbar and file-frame left and right edges coincide;"
                                + " control edges and secondary text baselines align"),
                Map.of(
                        "functional zone", "commit row",
                        "target morphology", "47 pixel integrated row",
                        "alignment contract", "row begins directly beneath the toolbar inside the"
                                + " file frame"),
                Map.of(
                        "functional zone", "file rows",
                        "target morphology", "approximately 37 pixels each",
                        "alignment contract", "rows remain compact inside the same primary-column"
                                + " frame"),
                Map.of(
                        "functional zone", "primary and sidebar",
                        "target morphology", "28 pixel desktop gap",
                        "alignment contract", "sidebar begins level with the toolbar and no toolbar"
                                + " item intrudes into it"),
                Map.of(
                        "functional zone", "bounded desktop workspace",
                        "target morphology", "two-column workspace is 1080 pixels wide at both"
                                + " viewports: 808 pixel primary column, 28 pixel gap, and 244 pixel"
                                + " sidebar",
                        "alignment contract", "browser rounding differs from each listed width and"
                                + " gap by no more than 1 CSS pixel"),
                Map.of(
                        "functional zone", "Go to file",
                        "target morphology", "199 pixels wide at both viewports",
                        "alignment contract", "browser rounding differs from the width by no more"
                                + " than 1 CSS pixel"),
                Map.of(
                        "functional zone", "Add file and Code",
                        "target morphology", "8 pixel gap followed by the 97 by 31 pixel Code silhouette",
                        "alignment contract", "Code and file-frame right edges coincide, reclaimed space"
                                + " belongs to Go to file, and no trailing slot remains")),
                rows,
                "approved V8 desktop geometry table");

        desktopGeometry.clear();
        for (int[] viewport : List.of(
                new int[] {referenceWidth, referenceHeight},
                new int[] {desktopWidth, desktopHeight})) {
            browser.setViewport(viewport[0], viewport[1], false);
            browser.waitForExpression(
                    "Boolean(document.querySelector('.repository-toolbar'))"
                            + " && Boolean(document.querySelector('.code-browser'))",
                    "V8 desktop toolbar and file frame");
            browser.evaluate("new Promise((resolve) => requestAnimationFrame("
                    + "() => requestAnimationFrame(() => resolve(true))))");
            Map<String, Object> evidence = browser.evaluateMap(geometryExpression());
            assertDesktopTargetBounds(viewport[0] + "x" + viewport[1], evidence);
            desktopGeometry.put(viewport[0] + "x" + viewport[1], evidence);
        }
        browser.setViewport(desktopWidth, desktopHeight, false);
        geometryChecked = true;
    }

    void captureCommonAxisSurfaceGeometry(
            int axisWidth, List<Map<String, String>> rows) {
        require(axisWidth == 1080,
                "The approved V9 common content-axis width changed");
        requireEquals(
                V9_COMMON_AXIS_SURFACES.stream()
                        .map(surface -> Map.of("surface", surface))
                        .toList(),
                rows,
                "approved V9 common-axis surface inventory");

        v9CommonAxisWidth = axisWidth;
        v9CommonAxisFormulaChecked = false;
        v9CommonAxisCoordinatesChecked = false;
        v9OuterEdgesChecked = false;
        v9CommonAxisDesktop.clear();
        for (int[] viewport : List.of(
                new int[] {1311, 790}, new int[] {1440, 900})) {
            browser.setPhysicalViewport(viewport[0], viewport[1]);
            browser.waitForExpression(
                    "Boolean(document.querySelector('.global-bar__inner'))"
                            + " && Boolean(document.querySelector('.workspace-grid'))"
                            + " && Boolean(document.querySelector('.repository-readme-content'))",
                    "V9 global template and repository workspace surfaces");
            browser.evaluate("new Promise((resolve) => requestAnimationFrame("
                    + "() => requestAnimationFrame(() => resolve(true))))");
            String viewportKey = viewport[0] + "x" + viewport[1];
            Map<String, Object> evidence = browser.evaluateMap(
                    v9CommonAxisDesktopExpression());
            assertV9CommonAxisCapture(viewportKey, evidence);
            v9CommonAxisDesktop.put(viewportKey, evidence);
        }
        browser.setViewport(1440, 900, false);
    }

    void assertCommonAxisFormula(int axisWidth, int rightEdgeSpan) {
        require(axisWidth == 1080 && rightEdgeSpan == 1080
                        && v9CommonAxisWidth == 1080,
                "The approved V9 centered-axis formula changed");
        requireEquals(V9_EXPECTED_COMMON_AXES.keySet(), v9CommonAxisDesktop.keySet(),
                "captured V9 common-axis comparison viewports");
        for (Map<String, Object> evidence : v9CommonAxisDesktop.values()) {
            double clientWidth = numberValue(evidence.get("clientWidth"));
            double left = (clientWidth - axisWidth) / 2.0;
            double right = left + rightEdgeSpan;
            require(within(right - left, axisWidth, 0.001)
                            && within(left, clientWidth - right, 0.001),
                    "The V9 axis is not centered from the actual document clientWidth;"
                            + " clientWidth=" + clientWidth + ", left=" + left
                            + ", right=" + right);
        }
        v9CommonAxisFormulaChecked = true;
    }

    void assertExpectedCommonAxisCoordinates(List<Map<String, String>> rows) {
        require(v9CommonAxisFormulaChecked,
                "The V9 client-width-centered axis formula was not checked");
        requireEquals(List.of(
                Map.of(
                        "comparison viewport", "1311 by 790 pixels",
                        "actual CSS client width", "1296 pixels",
                        "expected common axis", "108 through 1188 pixels"),
                Map.of(
                        "comparison viewport", "1440 by 900 pixels",
                        "actual CSS client width", "1440 pixels",
                        "expected common axis", "180 through 1260 pixels")),
                rows,
                "approved V9 Chrome common-axis coordinates");

        for (Map.Entry<String, List<Integer>> entry
                : V9_EXPECTED_COMMON_AXES.entrySet()) {
            Map<String, Object> evidence = v9CommonAxisDesktop.get(entry.getKey());
            List<Integer> expected = entry.getValue();
            double clientWidth = numberValue(evidence.get("clientWidth"));
            double left = (clientWidth - v9CommonAxisWidth) / 2.0;
            double right = left + v9CommonAxisWidth;
            require(within(clientWidth, expected.get(0), 0.001)
                            && within(left, expected.get(1), 0.001)
                            && within(right, expected.get(2), 0.001),
                    "Chrome did not expose the approved V9 client width and derived axis at "
                            + entry.getKey() + "; expected=" + expected
                            + ", observed clientWidth=" + clientWidth
                            + ", axis=" + left + ".." + right);
        }
        v9CommonAxisCoordinatesChecked = true;
    }

    void assertOuterSurfacesWithinCommonAxis() {
        require(v9CommonAxisCoordinatesChecked,
                "The V9 expected Chrome coordinates were not checked");
        Map<String, Object> expectedAxes = new LinkedHashMap<>();
        Map<String, Object> observedAxes = new LinkedHashMap<>();
        Map<String, Object> preservedInternalGrid = new LinkedHashMap<>();
        List<String> violations = new ArrayList<>();

        for (Map.Entry<String, Map<String, Object>> entry
                : v9CommonAxisDesktop.entrySet()) {
            String viewport = entry.getKey();
            Map<String, Object> evidence = entry.getValue();
            List<Integer> expected = V9_EXPECTED_COMMON_AXES.get(viewport);
            double expectedLeft = expected.get(1);
            double expectedRight = expected.get(2);
            expectedAxes.put(viewport, "clientWidth=" + expected.get(0)
                    + " axis=" + expected.get(1) + ".." + expected.get(2));

            Map<String, Object> internal = map(evidence.get("internalGrid"));
            Map<String, Object> internalSummary = new LinkedHashMap<>();
            internalSummary.put("workspace", internal.get("workspaceWidth"));
            internalSummary.put("primary", internal.get("primaryWidth"));
            internalSummary.put("gap", internal.get("gap"));
            internalSummary.put("sidebar", internal.get("sidebarWidth"));
            Map<String, Object> nested = map(evidence.get("nestedSurfaces"));
            internalSummary.put("toolbarAxis",
                    axis(map(nested.get("repositoryToolbar"))));
            internalSummary.put("fileFrameAxis", axis(map(nested.get("fileFrame"))));
            internalSummary.put("readmeSurfaceAxis",
                    axis(map(nested.get("readmeSurface"))));
            internalSummary.put("readmeContentAxis",
                    axis(map(nested.get("readmeContent"))));
            internalSummary.put("sidebarAxis", axis(map(nested.get("sidebar"))));
            preservedInternalGrid.put(viewport, internalSummary);
            require(within(numberValue(internal.get("workspaceWidth")), 1080, 1)
                            && within(numberValue(internal.get("primaryWidth")), 808, 1)
                            && within(numberValue(internal.get("gap")), 28, 1)
                            && within(numberValue(internal.get("sidebarWidth")), 244, 1),
                    "The V9 outer-axis RED is not isolated from the accepted 1080/808/28/244"
                            + " internal grid at " + viewport + "; observed=" + internal);

            Map<String, Object> surfaces = map(evidence.get("outerSurfaces"));
            Map<String, String> viewportObservation = new LinkedHashMap<>();
            for (String surfaceKey : V9_OUTER_SURFACE_KEYS) {
                Map<String, Object> rectangle = map(surfaces.get(surfaceKey));
                double leftDelta = Math.abs(
                        numberValue(rectangle.get("left")) - expectedLeft);
                double rightDelta = Math.abs(
                        numberValue(rectangle.get("right")) - expectedRight);
                viewportObservation.put(surfaceKey,
                        axisSummary(rectangle, leftDelta, rightDelta));
                if (leftDelta > 1 || rightDelta > 1) {
                    violations.add(viewport + " " + surfaceKey
                            + " expected=" + expected.get(1) + ".." + expected.get(2)
                            + " observed=" + axis(rectangle)
                            + " leftDelta=" + cssNumber(leftDelta)
                            + " rightDelta=" + cssNumber(rightDelta));
                }
            }
            observedAxes.put(viewport, viewportObservation);
        }

        require(violations.isEmpty(),
                "V9 common-template outer-axis drift exceeds 1 CSS pixel while the accepted"
                        + " 808/28/244 internal grid remains green; expected=" + expectedAxes
                        + "; observed=" + observedAxes
                        + "; preservedInternalGrid=" + preservedInternalGrid
                        + "; violations=" + violations);
        v9OuterEdgesChecked = true;
    }

    void assertNoSurfaceExtendsBeyondCommonAxis() {
        require(v9CommonAxisCoordinatesChecked,
                "The V9 expected common axis was not established");
        List<String> violations = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry
                : v9CommonAxisDesktop.entrySet()) {
            String viewport = entry.getKey();
            Map<String, Object> evidence = entry.getValue();
            assertV9RectangleCoverage(viewport, evidence);
            List<Integer> expected = V9_EXPECTED_COMMON_AXES.get(viewport);
            double expectedLeft = expected.get(1);
            double expectedRight = expected.get(2);
            for (Map<String, Object> surface
                    : mapList(evidence.get("containedSurfaces"))) {
                double left = numberValue(surface.get("left"));
                double right = numberValue(surface.get("right"));
                if (left < expectedLeft - 1 || right > expectedRight + 1) {
                    violations.add(viewport + " " + surface.get("name")
                            + " expected containment=" + expected.get(1) + ".."
                            + expected.get(2) + " observed=" + cssNumber(left)
                            + ".." + cssNumber(right));
                }
            }
        }
        require(violations.isEmpty(),
                "A V9 title, context control, tab, toolbar item, file frame, README surface,"
                        + " or sidebar extends beyond the common axis; violations="
                        + violations);
    }

    void assertBoundingRectangleCoverage(
            int expectedPrimaryWidth,
            int expectedGap,
            int expectedSidebarWidth) {
        require(expectedPrimaryWidth == 808 && expectedGap == 28
                        && expectedSidebarWidth == 244,
                "The accepted V8 internal-grid comparison values changed");
        require(v9OuterEdgesChecked,
                "Bounding-rectangle coverage cannot replace the V9 outer-axis assertion");

        for (Map.Entry<String, Map<String, Object>> entry
                : v9CommonAxisDesktop.entrySet()) {
            String viewport = entry.getKey();
            Map<String, Object> evidence = entry.getValue();
            assertV9RectangleCoverage(viewport, evidence);
            Map<String, Object> outer = map(evidence.get("outerSurfaces"));
            Map<String, Object> nested = map(evidence.get("nestedSurfaces"));
            Map<String, Object> workspace = map(outer.get("workspaceGrid"));
            Map<String, Object> primary = map(nested.get("repositoryPrimary"));
            Map<String, Object> toolbar = map(nested.get("repositoryToolbar"));
            Map<String, Object> frame = map(nested.get("fileFrame"));
            Map<String, Object> readme = map(nested.get("readmeSurface"));
            Map<String, Object> readmeContent = map(nested.get("readmeContent"));
            Map<String, Object> sidebar = map(nested.get("sidebar"));
            List<Integer> expectedAxis = V9_EXPECTED_COMMON_AXES.get(viewport);

            boolean acceptedInternalGrid =
                    within(numberValue(workspace.get("width")), 1080, 1)
                    && within(numberValue(primary.get("width")), expectedPrimaryWidth, 1)
                    && within(numberValue(sidebar.get("left"))
                                    - numberValue(primary.get("right")), expectedGap, 1)
                    && within(numberValue(sidebar.get("width")), expectedSidebarWidth, 1);
            boolean primarySurfacesAligned = List.of(toolbar, frame, readme, readmeContent)
                    .stream().allMatch(surface ->
                            within(numberValue(surface.get("left")),
                                    numberValue(primary.get("left")), 1)
                            && within(numberValue(surface.get("right")),
                                    numberValue(primary.get("right")), 1));
            boolean workspaceEdgesAligned =
                    within(numberValue(workspace.get("left")), expectedAxis.get(1), 1)
                    && within(numberValue(workspace.get("right")), expectedAxis.get(2), 1)
                    && within(numberValue(sidebar.get("right")),
                            numberValue(workspace.get("right")), 1);
            require(acceptedInternalGrid && primarySurfacesAligned && workspaceEdgesAligned,
                    "V9 bounding-rectangle coverage does not preserve the real"
                            + " toolbar/file/README/sidebar composition at " + viewport
                            + "; outer=" + outer + "; nested=" + nested);
        }
    }

    void assertMobileSharedGutters(int width, int height) {
        require(width == 390 && height == 844,
                "The approved V9 mobile comparison viewport changed");
        browser.setViewport(width, height, true);
        browser.waitForExpression(
                "Boolean(document.querySelector('.global-bar__inner'))"
                        + " && Boolean(document.querySelector('.repository-sidebar'))",
                "V9 mobile global template and repository surfaces");
        browser.evaluate("new Promise((resolve) => requestAnimationFrame("
                + "() => requestAnimationFrame(() => resolve(true))))");
        Map<String, Object> evidence = browser.evaluateMap(v9CommonAxisMobileExpression());
        require(number(evidence, "clientWidth") == width,
                "V9 mobile CSS client width changed; observed=" + evidence.get("clientWidth"));

        Map<String, Object> surfaces = map(evidence.get("surfaces"));
        requireEquals(Set.copyOf(V9_NESTED_MOBILE_SURFACE_KEYS), surfaces.keySet(),
                "V9 mobile shared-gutter surface inventory");
        Map<String, Object> reference = map(surfaces.get("globalHeaderContent"));
        Map<String, String> observedGutters = new LinkedHashMap<>();
        List<String> gutterViolations = new ArrayList<>();
        for (String surfaceKey : V9_NESTED_MOBILE_SURFACE_KEYS) {
            Map<String, Object> surface = map(surfaces.get(surfaceKey));
            double leftDelta = Math.abs(numberValue(surface.get("left"))
                    - numberValue(reference.get("left")));
            double rightDelta = Math.abs(numberValue(surface.get("right"))
                    - numberValue(reference.get("right")));
            observedGutters.put(surfaceKey,
                    axisSummary(surface, leftDelta, rightDelta));
            if (leftDelta > 1 || rightDelta > 1) {
                gutterViolations.add(surfaceKey + " observed=" + axis(surface)
                        + " shared=" + axis(reference)
                        + " leftDelta=" + cssNumber(leftDelta)
                        + " rightDelta=" + cssNumber(rightDelta));
            }
        }
        List<Map<String, Object>> overflowRegions =
                mapList(evidence.get("overflowRegions"));
        boolean onePlannedToolbarOverflow = overflowRegions.size() == 1
                && booleanValue(overflowRegions.getFirst().get("plannedToolbar"));
        require(gutterViolations.isEmpty()
                        && number(evidence, "pageOverflowPixels") == 0
                        && onePlannedToolbarOverflow
                        && booleanValue(evidence.get("primaryBeforeSidebar"))
                        && booleanValue(evidence.get("primaryAboveSidebar")),
                "The 390x844 V9 layout does not share fluid gutters or isolate overflow to"
                        + " the planned toolbar; gutters=" + observedGutters
                        + "; gutterViolations=" + gutterViolations
                        + "; pageOverflowPixels=" + evidence.get("pageOverflowPixels")
                        + "; overflowRegions=" + overflowRegions
                        + "; primaryBeforeSidebar=" + evidence.get("primaryBeforeSidebar")
                        + "; primaryAboveSidebar=" + evidence.get("primaryAboveSidebar"));
    }

    void assertResponsiveBoundaryAtPhysicalViewports(
            String overflowRegion,
            String overflowLabel,
            List<Map<String, String>> rows) {
        requireEquals(V9_RESPONSIVE_OVERFLOW_SELECTOR, overflowRegion,
                "approved V9 responsive overflow region");
        requireEquals(MOBILE_OVERFLOW_LABEL, overflowLabel,
                "approved V9 responsive overflow label");
        requireEquals(
                V9_RESPONSIVE_BOUNDARY_VIEWPORTS.stream()
                        .map(viewport -> Map.of(
                                "physical browser viewport", viewport.tableValue()))
                        .toList(),
                rows,
                "approved V9 responsive physical viewport table");

        Map<String, Map<String, Object>> measurements = new LinkedHashMap<>();
        List<String> violations = new ArrayList<>();
        for (PhysicalViewport viewport : V9_RESPONSIVE_BOUNDARY_VIEWPORTS) {
            try {
                browser.setPhysicalViewport(viewport.width(), viewport.height());
                browser.waitForExpression(
                        "Boolean(document.querySelector('.global-bar__inner'))"
                                + " && Boolean(document.querySelector('.workspace-grid'))"
                                + " && Boolean(document.querySelector('.repository-sidebar'))"
                                + " && Boolean(document.querySelector("
                                + "'.repository-readme-content'))",
                        "V9 responsive repository surfaces at " + viewport.key());
                browser.evaluate("new Promise((resolve) => requestAnimationFrame("
                        + "() => requestAnimationFrame(() => resolve(true))))");
                Map<String, Object> evidence = browser.evaluateMap(
                        v9ResponsiveBoundaryExpression());
                measurements.put(viewport.key(),
                        responsiveBoundaryMeasurement(evidence));
                collectResponsiveBoundaryViolations(
                        viewport, evidence, overflowLabel, violations);
            } catch (AssertionError | RuntimeException captureFailure) {
                Map<String, Object> failure = new LinkedHashMap<>();
                failure.put("captureFailure",
                        captureFailure.getClass().getSimpleName() + ": "
                                + captureFailure.getMessage());
                measurements.put(viewport.key(), failure);
                violations.add(viewport.key() + " capture failed: "
                        + captureFailure.getMessage());
            }
        }
        try {
            browser.setViewport(1440, 900, false);
        } catch (AssertionError | RuntimeException restoreFailure) {
            violations.add("desktop viewport restoration failed: "
                    + restoreFailure.getMessage());
        }

        require(violations.isEmpty(),
                "V9 responsive boundary failed after all " + measurements.size() + "/"
                        + V9_RESPONSIVE_BOUNDARY_VIEWPORTS.size()
                        + " listed physical viewports were measured with a one-CSS-pixel"
                        + " page/edge tolerance; measurements=" + measurements
                        + "; violations=" + violations);
    }

    void assertDesktopRoundingWithinOnePixel(
            String gherkinCommit,
            int expectedWorkspaceWidth,
            int expectedPrimaryWidth,
            int expectedGapWidth,
            int expectedSidebarWidth,
            int expectedGoToFileWidth,
            int roundingTolerance) {
        requireEquals(
                "acbcdde113d6a2db10769b26d950e3a0ef177fb9",
                gherkinCommit,
                "approved V8 bounded desktop geometry Gherkin commit");
        require(expectedWorkspaceWidth == 1080
                        && expectedPrimaryWidth == 808
                        && expectedGapWidth == 28
                        && expectedSidebarWidth == 244
                        && expectedGoToFileWidth == 199
                        && roundingTolerance == 1,
                "The approved V8 bounded desktop geometry targets changed");
        requireEquals(Set.of("1311x790", "1440x900"), desktopGeometry.keySet(),
                "V8 desktop geometry evidence viewports");

        Map<String, Integer> boundedTargets = new LinkedHashMap<>();
        boundedTargets.put("workspaceWidth", expectedWorkspaceWidth);
        boundedTargets.put("primaryWidth", expectedPrimaryWidth);
        boundedTargets.put("mainSidebarGap", expectedGapWidth);
        boundedTargets.put("sidebarWidth", expectedSidebarWidth);
        boundedTargets.put("goToFileWidth", expectedGoToFileWidth);
        Map<String, Map<String, Object>> boundedObservations = new LinkedHashMap<>();
        List<String> boundedViolations = new ArrayList<>();

        for (Map.Entry<String, Map<String, Object>> entry : desktopGeometry.entrySet()) {
            Map<String, Object> evidence = entry.getValue();
            Map<String, Object> observedTargets = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> target : boundedTargets.entrySet()) {
                Object rawObserved = evidence.get(target.getKey());
                double observed = numberValue(rawObserved);
                observedTargets.put(target.getKey(), rawObserved);
                double delta = Math.abs(observed - target.getValue());
                if (!within(observed, target.getValue(), roundingTolerance)) {
                    boundedViolations.add(entry.getKey() + " " + target.getKey()
                            + " expected=" + target.getValue() + " observed=" + observed
                            + " delta=" + delta);
                }
            }
            boundedObservations.put(entry.getKey(), observedTargets);
            for (String delta : List.of(
                    "toolbarFrameLeftDelta",
                    "toolbarFrameRightDelta",
                    "toolbarFrameVerticalDelta",
                    "sidebarTopDelta",
                    "controlTopSpread",
                    "controlHeightSpread",
                    "reasonBaselineSpread",
                    "codeFrameRightDelta")) {
                require(numberValue(evidence.get(delta)) <= roundingTolerance,
                        "V8 desktop edge/baseline drift exceeds one CSS pixel at "
                                + entry.getKey() + ": " + delta + "=" + evidence.get(delta)
                                + "; observed=" + evidence);
            }
            require(numberValue(evidence.get("toolbarSidebarIntrusion")) <= 0.0,
                    "A toolbar item intrudes into the sidebar at " + entry.getKey()
                            + "; observed=" + evidence);
        }
        require(boundedViolations.isEmpty(),
                "V8 bounded desktop geometry from Gherkin commit " + gherkinCommit
                        + " differs from a target by more than " + roundingTolerance
                        + " CSS pixel; expected=" + boundedTargets + "; observed="
                        + boundedObservations + "; violations=" + boundedViolations);
    }

    void assertPlannedSurfacesContainNoNumbers() {
        List<Map<String, Object>> planned = mapList(browser.evaluate("""
                (() => {
                  const nodes = [...document.querySelectorAll(
                    '[data-planned-location="toolbar"],'
                    + '[data-planned-location="sidebar"]')];
                  return nodes.map((node) => ({
                    id: node.getAttribute('data-control-id')
                      ?? node.getAttribute('data-widget-id') ?? '',
                    text: node.textContent.replace(/\\s+/g, ' ').trim()
                  }));
                })()
                """));
        var expected = new ArrayList<>(SIDEBAR_IDS);
        expected.addFirst("planned-add-file");
        requireEquals(expected, planned.stream().map(item -> string(item, "id")).toList(),
                "The planned toolbar and sidebar inventory");
        for (Map<String, Object> item : planned) {
            require(!NUMBER.matcher(string(item, "text")).matches(),
                    "A planned disclosure contains a number: " + item);
        }
    }

    void assertUnboxedSidebar(
            List<Map<String, String>> rows,
            String canonicalPath,
            String canonicalRef,
            String currentAboutText) {
        List<Map<String, String>> expected = List.of(
                Map.of(
                        "sidebar disclosure", "Releases",
                        "truthful missing-data reason", "Release relation unavailable"),
                Map.of(
                        "sidebar disclosure", "Packages / Artifacts",
                        "truthful missing-data reason", "Package or artifact relation unavailable"),
                Map.of(
                        "sidebar disclosure", "Contributors",
                        "truthful missing-data reason", "Contributor relation unavailable"));
        requireEquals(expected, rows, "approved V8 sidebar disclosure table");
        Map<String, Object> sidebar = browser.evaluateMap("""
                (() => {
                  const ids = [
                    'planned-releases',
                    'planned-packages-artifacts',
                    'planned-contributors'
                  ];
                  const root = document.querySelector('.repository-sidebar');
                  const about = root?.querySelector(
                    '.about-section,[data-control-id="about-repository-summary"],'
                    + '[data-widget-id="about-summary"]');
                  const byId = (id) => root?.querySelector(
                    `[data-control-id="${id}"],[data-widget-id="${id}"]`);
                  const style = root == null ? null : getComputedStyle(root);
                  return {
                    present: Boolean(root),
                    about: about?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                    ids: ids.map((id) => {
                      const node = byId(id);
                      const heading = node?.querySelector(
                        '[data-primary-label],h2,h3');
                      return {
                        id,
                        present: Boolean(node),
                        heading: heading?.textContent.trim() ?? '',
                        status: node?.querySelector(
                          '.planned-status,.planned-badge,.control-meta strong')
                          ?.textContent.trim() ?? '',
                        reason: node?.querySelector('.planned-reason')
                          ?.textContent.trim() ?? '',
                        separator: node == null ? -1 : Math.max(
                          Number.parseFloat(getComputedStyle(node).borderTopWidth || '0'),
                          Number.parseFloat(getComputedStyle(node).borderBottomWidth || '0')),
                        order: node == null ? -1 : [...root.querySelectorAll(
                          '[data-planned-location="sidebar"]')].indexOf(node)
                      };
                    }),
                    border: style == null ? -1 : Math.max(
                      Number.parseFloat(style.borderTopWidth || '0'),
                      Number.parseFloat(style.borderRightWidth || '0'),
                      Number.parseFloat(style.borderBottomWidth || '0'),
                      Number.parseFloat(style.borderLeftWidth || '0')),
                    background: style?.backgroundColor ?? '',
                    shadow: style?.boxShadow ?? '',
                    sharedCard: Boolean(root?.closest('.card,.rail-widget')
                      || root?.querySelector(':scope > .card,:scope > .rail-widget'))
                  };
                })()
                """);
        require(booleanValue(sidebar.get("present")), "The V8 unboxed sidebar is absent");
        String about = string(sidebar, "about");
        require(about.contains(canonicalPath)
                        && about.contains(canonicalRef)
                        && about.contains(currentAboutText),
                "About does not show only current real route/ref/document content; observed=" + about);
        require(numberValue(sidebar.get("border")) == 0.0
                        && Set.of("rgba(0, 0, 0, 0)", "transparent")
                                .contains(sidebar.get("background"))
                        && "none".equals(sidebar.get("shadow"))
                        && !booleanValue(sidebar.get("sharedCard")),
                "The repository sidebar is boxed or card-like; observed=" + sidebar);
        List<Map<String, Object>> observed = mapList(sidebar.get("ids"));
        for (int index = 0; index < observed.size(); index++) {
            Map<String, Object> item = observed.get(index);
            require(booleanValue(item.get("present")),
                    "Missing V8 sidebar disclosure " + SIDEBAR_IDS.get(index));
            requireEquals(expected.get(index).get("sidebar disclosure"), item.get("heading"),
                    "V8 sidebar heading " + SIDEBAR_IDS.get(index));
            requireEquals("Planned", item.get("status"),
                    "V8 sidebar planned status " + SIDEBAR_IDS.get(index));
            requireEquals(expected.get(index).get("truthful missing-data reason"),
                    item.get("reason"), "V8 sidebar reason " + SIDEBAR_IDS.get(index));
            require(number(item, "order") == index
                            && within(numberValue(item.get("separator")), 1, 0.25),
                    "V8 sidebar order/separator changed: " + item);
        }
        browser.waitForExpression("document.querySelector('[aria-label=\"Repository languages\"] time[datetime]') !== null",
                "Languages shows its measured, dated default-branch result");
        sidebarChecked = true;
    }

    void assertSidebarDisclosuresAreInert(String plannedLabel) {
        requireEquals("Planned", plannedLabel, "approved sidebar planned label");
        String initialHash = String.valueOf(browser.evaluate("location.hash"));
        for (String id : SIDEBAR_IDS) {
            Map<String, Object> item = browser.evaluateMap("""
                    (() => {
                      const node = %s;
                      return {
                        present: Boolean(node),
                        text: node?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                        status: node?.querySelector(
                          '.planned-status,.planned-badge,.control-meta strong')
                          ?.textContent.trim() ?? '',
                        reason: node?.querySelector('.planned-reason')
                          ?.textContent.trim() ?? '',
                        tag: node?.tagName ?? '',
                        rootInteractive: Boolean(node?.matches(
                          'a[href],button,input,select,textarea,[role="button"],'
                          + '[role="link"],[tabindex]:not([tabindex="-1"])')),
                        nestedInteractive: node?.querySelectorAll(
                          'a[href],button,input,select,textarea,[role="button"],'
                          + '[role="link"],[tabindex]:not([tabindex="-1"])').length ?? -1,
                        interaction: node?.getAttribute('data-interaction') ?? '',
                        ariaDisabled: node?.getAttribute('aria-disabled') ?? '',
                        sharedCard: Boolean(node?.closest('.card,.rail-widget'))
                      };
                    })()
                    """.formatted(controlExpression(id)));
            require(booleanValue(item.get("present"))
                            && plannedLabel.equals(item.get("status"))
                            && !string(item, "reason").isBlank()
                            && !NUMBER.matcher(string(item, "text")).matches()
                            && !booleanValue(item.get("rootInteractive"))
                            && number(item, "nestedInteractive") == 0
                            && "none".equals(item.get("interaction"))
                            && "true".equals(item.get("ariaDisabled"))
                            && !booleanValue(item.get("sharedCard")),
                    "Sidebar disclosure is numbered, interactive, boxed, or unreasoned: " + item);
            require(browser.directEventListenerCount(controlExpression(id)) == 0,
                    "Sidebar disclosure has a direct event handler: " + id);
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
            browser.physicalClick(controlExpression(id), "inspect inert sidebar " + id);
            ReqWeb003CdpBrowser.ActionObservations observations =
                    browser.observationsSince(checkpoint);
            requireEquals(initialHash, browser.evaluate("location.hash"),
                    "inert sidebar hash after " + id);
            require(observations.requests().isEmpty()
                            && observations.responses().isEmpty()
                            && observations.networkFailures().isEmpty()
                            && observations.consoleErrors().isEmpty(),
                    "Inert sidebar disclosure caused browser work: " + id);
        }
    }

    void assertAvailableAndPlannedStatesAreTextual() {
        Map<String, Object> states = browser.evaluateMap("""
                (() => {
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden';
                  };
                  const actions = [...document.querySelectorAll('a[href],button')]
                    .filter(visible).map((node) => ({
                      text: node.textContent.replace(/\\s+/g, ' ').trim(),
                      name: node.getAttribute('aria-label')
                        ?? node.textContent.replace(/\\s+/g, ' ').trim(),
                      role: node.getAttribute('role')
                        ?? (node.tagName === 'A' ? 'link' : 'button'),
                      state: node.getAttribute('aria-current')
                        ?? node.getAttribute('aria-expanded')
                        ?? node.getAttribute('aria-pressed') ?? ''
                    }));
                  const planned = [...document.querySelectorAll(
                    '[data-planned-location="toolbar"],'
                    + '[data-planned-location="sidebar"]')]
                    .map((node) => node.textContent.replace(/\\s+/g, ' ').trim());
                  const current = document.querySelector(
                    '[data-widget-id="code-navigation"],'
                    + '[data-control-id="code-navigation"]');
                  const failures = [...document.querySelectorAll(
                    '[role="alert"],.status-panel--danger,.widget-availability')]
                    .filter(visible).map((node) => node.textContent.trim());
                  return {
                    actions,
                    planned,
                    selectionText: current?.textContent.trim() ?? '',
                    selectionState: current?.getAttribute('aria-current') ?? '',
                    failures
                  };
                })()
                """);
        List<Map<String, Object>> actions = mapList(states.get("actions"));
        require(!actions.isEmpty(), "The V8 workspace exposes no available actions");
        for (Map<String, Object> action : actions) {
            require(!string(action, "text").isBlank()
                            && !string(action, "name").isBlank()
                            && Set.of("link", "button").contains(action.get("role")),
                    "An available state is icon/color-only or unnamed: " + action);
        }
        require("Code".equals(states.get("selectionText"))
                        && "page".equals(states.get("selectionState")),
                "Selection is not conveyed by text and state; observed=" + states);
        List<String> planned = stringList(states.get("planned"));
        require(planned.size() == 1 + SIDEBAR_IDS.size()
                        && planned.stream().allMatch(text -> text.contains("Planned")),
                "A planned state is communicated only by icon/color; observed=" + planned);
        require(stringList(states.get("failures")).stream().allMatch(text -> !text.isBlank()),
                "A visible failure state lacks text");
    }

    void assertMobileComposition(int width, int height, String expectedOverflowLabel) {
        require(width == 390 && height == 844,
                "The approved V8 mobile viewport changed");
        requireEquals(MOBILE_OVERFLOW_LABEL, expectedOverflowLabel,
                "approved mobile overflow label");
        browser.setViewport(width, height, true);
        browser.waitForExpression(
                "Boolean(document.querySelector('.repository-sidebar'))"
                        + " && Boolean(document.querySelector('.code-browser'))",
                "V8 mobile repository workspace");
        browser.evaluate("new Promise((resolve) => requestAnimationFrame("
                + "() => requestAnimationFrame(() => resolve(true))))");
        mobileLayout = browser.evaluateMap(mobileExpression());
        require(!booleanValue(mobileLayout.get("pageOverflow"))
                        && booleanValue(mobileLayout.get("primaryBeforeSidebar"))
                        && booleanValue(mobileLayout.get("primaryAboveSidebar"))
                        && booleanValue(mobileLayout.get("labelsVisible"))
                        && number(mobileLayout, "overflowCount") == 1
                        && booleanValue(mobileLayout.get("plannedToolbarOnlyOverflow"))
                        && number(mobileLayout, "overflowLabelCount") == 1
                        && expectedOverflowLabel.equals(mobileLayout.get("overflowLabel")),
                "The 390x844 layout does not have one labelled planned-toolbar overflow with"
                        + " primary content first; observed=" + mobileLayout);
        mobileChecked = true;
    }

    void assertMobileHasNoOverlapClippingOrHiddenContext() {
        require(!mobileLayout.isEmpty(), "The V8 mobile layout was not captured");
        require(number(mobileLayout, "overlapCount") == 0
                        && number(mobileLayout, "clippedCount") == 0
                        && !booleanValue(mobileLayout.get("pageOverflow"))
                        && booleanValue(mobileLayout.get("canonicalPathVisible"))
                        && booleanValue(mobileLayout.get("selectedRefVisible"))
                        && booleanValue(mobileLayout.get("currentSectionVisible"))
                        && booleanValue(mobileLayout.get("availableTargetVisible")),
                "The mobile workspace overlaps, clips, overflows, or hides canonical context;"
                        + " observed=" + mobileLayout);
    }

    void assertProductionAndPreviewBuildSeparation(String previewScriptName) {
        requireEquals("build:visual-preview", previewScriptName,
                "approved visual-preview build script");
        Path root = repositoryRoot();
        String packageJson = read(root.resolve("graphical-web-frontend/package.json"));
        String main = read(root.resolve("graphical-web-frontend/src/app/main.js"));
        String preview = read(root.resolve("graphical-web-frontend/src/app/preview-main.js"));
        String previewRequest = read(
                root.resolve("graphical-web-frontend/src/app/preview-request.js"));
        String previewConfig = read(
                root.resolve("graphical-web-frontend/vite.visual-preview.config.js"));
        String packaging = read(
                root.resolve("graphical-web-frontend/scripts/copy-dist.mjs"));
        String productionBundle = text(packagedBundle);
        String productionIndex = text(packagedIndex);
        require(packageJson.contains("\"build:visual-preview\"")
                        && packageJson.contains("vite.visual-preview.config.js"),
                "The separate visual-preview build composition is absent");
        require(main.contains("from './auth.js'")
                        && main.contains("createHalClient({ getToken })")
                        && productionBundle.contains("a non-blank bearer token is required"),
                "The normal production frontend is not bearer-strict");
        require(preview.contains("createPreviewRequest")
                        && !preview.contains("./auth.js")
                        && !preview.contains("test-bearer-bootstrap")
                        && previewRequest.contains("credentials: 'omit'")
                        && previewRequest.contains("headers.delete('Authorization')"),
                "The visual-preview entry is not credential-free and isolated");
        require(previewConfig.contains("outDir: 'dist-visual-preview'")
                        && previewConfig.contains("FORBIDDEN_MODULE_SUFFIXES")
                        && packaging.contains("/dist")
                        && !packaging.contains("dist-visual-preview"),
                "Visual-preview output is not excluded from normal static packaging");
        require(!productionBundle.contains("relative-preview-path.invalid")
                        && !productionBundle.contains(
                                "preview requests require a relative /api/** path")
                        && !productionIndex.contains("preview-main"),
                "The test-only visual-preview composition leaked into normal static packaging");
        credentialPolicyChecked = true;
    }

    void assertBrowserCarriesNoCredential() {
        List<ReqWeb003CdpBrowser.BrowserRequest> requests = browser.requests();
        require(!requests.isEmpty(), "The browser made no observable requests");
        require(requests.stream().noneMatch(
                        ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "The browser carried an Authorization credential instead of relying on the"
                        + " isolated preview proxy; observed protected headers on "
                        + requests.stream().filter(
                                ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent)
                                .map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery).toList());
        Map<String, Object> browserState = browser.evaluateMap("""
                (() => ({
                  cookie: document.cookie,
                  localStorage: Object.fromEntries(Object.entries(localStorage)),
                  sessionStorage: Object.fromEntries(Object.entries(sessionStorage)),
                  html: document.documentElement.outerHTML,
                  url: location.href
                }))()
                """);
        require(string(browserState, "cookie").isBlank()
                        && map(browserState.get("localStorage")).isEmpty()
                        && map(browserState.get("sessionStorage")).isEmpty(),
                "The browser retained credential-bearing cookie or storage state: " + browserState);
    }

    void assertNoCredentialMaterialInBrowserOrPackagedAssets() {
        String packaged = text(packagedIndex) + "\n" + text(packagedBundle)
                + "\n" + text(packagedStyle);
        require(!CREDENTIAL_MATERIAL.matcher(packaged).find(),
                "A packaged HTML/JavaScript/CSS asset contains credential material");
        String html = String.valueOf(browser.evaluate("document.documentElement.outerHTML"));
        require(!CREDENTIAL_MATERIAL.matcher(html).find(),
                "Rendered HTML contains credential material");
        for (ReqWeb003CdpBrowser.BrowserRequest request : browser.requests()) {
            require(!request.authorizationPresent(),
                    "A browser request contains an Authorization credential: "
                            + request.pathAndQuery());
            require(!SENSITIVE_URL_PART.matcher(request.url()).find(),
                    "A browser URL exposes a credential-like query/name: " + request.url());
        }
        for (String url : browser.resourceUrls()) {
            require(!SENSITIVE_URL_PART.matcher(url).find(),
                    "A browser resource URL exposes credential-like material: " + url);
        }
    }

    void assertAuthorizedAssetRoles(List<Map<String, Object>> registeredAssets) {
        require(!registeredAssets.isEmpty(), "The served asset provenance registry is empty");
        Set<String> ids = new LinkedHashSet<>();
        for (Map<String, Object> asset : registeredAssets) {
            String id = String.valueOf(asset.get("semanticId"));
            require(ids.add(id), "Duplicate registered asset role: " + id);
            require(asset.get("source") instanceof String source && !source.isBlank()
                            && asset.get("author") instanceof String author && !author.isBlank()
                            && asset.get("localSha256") instanceof String localHash
                            && localHash.matches("[0-9a-f]{64}")
                            && asset.get("sourceSha256") instanceof String sourceHash
                            && sourceHash.matches("[0-9a-f]{64}")
                            && asset.get("intendedUiRoles") instanceof List<?> roles
                            && !roles.isEmpty()
                            && asset.get("licenseStatus") instanceof String license
                            && license.contains("authorized for Magrathea production use"),
                    "An asset lacks authorized provenance or a registered role: " + asset);
            require(!id.toLowerCase(Locale.ROOT).contains("refresh"),
                    "The removed Refresh icon remains registered: " + id);
        }
        @SuppressWarnings("unchecked")
        List<String> rendered = (List<String>) browser.evaluate("""
                [...new Set([...document.querySelectorAll('[data-icon-id]')]
                  .map((node) => node.getAttribute('data-icon-id')).filter(Boolean))]
                """);
        require(!rendered.isEmpty()
                        && rendered.stream().allMatch(id -> ids.contains(id)
                                || ids.stream().anyMatch(registered ->
                                        registered.endsWith(id) || id.endsWith(registered))),
                "A rendered icon has no authorized registered role: rendered=" + rendered
                        + ", registered=" + ids);
    }

    void assertNoReferenceRasterCopiedDataOrVendorSurface(
            String repositoryId, String mainCommitId, String canonicalPath) {
        String searchable = (text(packagedIndex) + "\n" + text(packagedBundle)
                + "\n" + text(packagedStyle) + "\n"
                + browser.evaluate("document.documentElement.outerHTML"))
                .toLowerCase(Locale.ROOT);
        for (String dynamicFact : List.of(
                repositoryId.toLowerCase(Locale.ROOT),
                mainCommitId.toLowerCase(Locale.ROOT))) {
            require(!text(packagedBundle).toLowerCase(Locale.ROOT).contains(dynamicFact),
                    "The packaged frontend embeds a runtime repository fact: " + dynamicFact);
        }
        require(!searchable.contains("91a23c964cfa832e77e648598177706663ded758")
                        && !searchable.contains("manticore/magrathea/git")
                        && !searchable.contains("repository-code-reference-1311x790")
                        && browser.resourceUrls().stream().noneMatch(url ->
                                url.contains("ux-proposals") || url.contains("captures/")),
                "The production workspace ships the concrete-reference raster or copied proposal facts");
        for (String vendor : List.of(
                "github", "gitlab", "octicon", "octocat", "invertocat", "tanuki")) {
            require(!searchable.contains(vendor),
                    "The production workspace ships a vendor asset, name, or mark: " + vendor);
        }
        require(searchable.contains(canonicalPath.toLowerCase(Locale.ROOT)),
                "The rendered workspace lost the current real canonical repository path");
    }

    void assertInternalV8EvidenceComplete() {
        require(contentCompositionChecked
                        && toolbarChecked
                        && geometryChecked
                        && sidebarChecked
                        && mobileChecked
                        && credentialPolicyChecked,
                "V8 human approval alone cannot promote status; current internal evidence checks"
                        + " are incomplete: composition=" + contentCompositionChecked
                        + ", toolbar=" + toolbarChecked
                        + ", geometry=" + geometryChecked
                        + ", sidebar=" + sidebarChecked
                        + ", mobile=" + mobileChecked
                        + ", credentialPolicy=" + credentialPolicyChecked);
    }

    private List<Map<String, Object>> toolbarSemantics() {
        return mapList(browser.evaluate("""
                (() => {
                  const ids = [
                    'revision-selector',
                    'planned-branches-destination',
                    'planned-tags-destination',
                    'go-to-file',
                    'planned-add-file',
                    'code-clone'
                  ];
                  const byId = (id) => document.querySelector(
                    `[data-control-id="${id}"],[data-widget-id="${id}"]`);
                  return ids.map((id) => {
                    const node = byId(id);
                    const label = node?.querySelector('[data-primary-label]');
                    const meta = node?.querySelector('.control-meta');
                    return {
                      id,
                      text: node?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                      status: node?.querySelector(
                        '.control-meta strong,.planned-status,.planned-badge')
                        ?.textContent.trim() ?? '',
                      reason: node?.querySelector('.planned-reason')
                        ?.textContent.trim() ?? '',
                      metaOutsideLabel: Boolean(label && meta && !label.contains(meta)),
                      rootInteractive: Boolean(node?.matches(
                        'a[href],button,input,select,textarea,[role="button"],'
                        + '[role="link"]')),
                      interactiveDescendants: node?.querySelectorAll(
                        'a[href],button,input,select,textarea,[role="button"],'
                        + '[role="link"],[tabindex]:not([tabindex="-1"])').length ?? -1,
                      focusable: Boolean(node && node.tabIndex >= 0),
                      handled: Boolean(node && (node.hasAttribute('onclick')
                        || node.onclick != null || node.hasAttribute('data-action'))),
                      role: node?.getAttribute('role') ?? '',
                      ariaPressed: node?.getAttribute('aria-pressed') ?? '',
                      ariaDisabled: node?.getAttribute('aria-disabled') ?? '',
                      interaction: node?.getAttribute('data-interaction') ?? '',
                      cursor: node == null ? '' : getComputedStyle(node).cursor,
                      className: node?.className ?? ''
                    };
                  });
                })()
                """));
    }

    private static String v9CommonAxisDesktopExpression() {
        return """
                (() => {
                  const numeric = (value) => Number.parseFloat(value || '0');
                  const rectangle = (node) => {
                    if (!node) return null;
                    const box = node.getBoundingClientRect();
                    return { left: box.left, right: box.right, top: box.top,
                      bottom: box.bottom, width: box.width, height: box.height };
                  };
                  const contentRectangle = (node) => {
                    const box = rectangle(node);
                    if (!box) return null;
                    const style = getComputedStyle(node);
                    const left = box.left + numeric(style.borderLeftWidth)
                      + numeric(style.paddingLeft);
                    const right = box.right - numeric(style.borderRightWidth)
                      - numeric(style.paddingRight);
                    return { left, right, top: box.top, bottom: box.bottom,
                      width: right - left, height: box.height };
                  };
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden';
                  };
                  const globalHeader = document.querySelector('.global-bar__inner');
                  const contextBar = document.querySelector('.context-bar');
                  const identity = document.querySelector('.repository-identity');
                  const tabs = document.querySelector('.repository-tabs');
                  const workspace = document.querySelector('.workspace-grid');
                  const primary = document.querySelector('.repository-primary');
                  const toolbar = document.querySelector('.repository-toolbar');
                  const frame = document.querySelector('.code-browser');
                  const readme = document.querySelector('.project-document');
                  const readmeContent = document.querySelector(
                    '.repository-readme-content');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const toolbarItems = [...document.querySelectorAll(
                    '.repository-toolbar [data-control-id]')].filter(visible);
                  const repositoryTabs = [...document.querySelectorAll(
                    '.repository-tab')].filter(visible);
                  const identityControls = [...document.querySelectorAll(
                    '.repository-namespace-context,.repository-current-ref')]
                    .filter(visible);
                  const contextItems = [...new Set([...document.querySelectorAll(
                    '.context-bar .context-label,.context-bar .crumb,'
                    + '.context-bar a[href],.context-bar button')])].filter(visible);
                  const contained = [];
                  const addContained = (name, node) => {
                    const box = rectangle(node);
                    if (box) contained.push({ name, ...box });
                  };
                  addContained('repositoryTitle', identity?.querySelector('h1'));
                  contextItems.forEach((node, index) => addContained(
                    `context:${node.textContent.replace(/\\s+/g, ' ').trim() || index}`,
                    node));
                  identityControls.forEach((node, index) => addContained(
                    `identityContext:${node.className || index}`, node));
                  repositoryTabs.forEach((node, index) => addContained(
                    `tab:${node.textContent.replace(/\\s+/g, ' ').trim() || index}`,
                    node));
                  toolbarItems.forEach((node, index) => addContained(
                    `toolbar:${node.getAttribute('data-control-id')
                      ?? node.getAttribute('data-widget-id') ?? index}`, node));
                  addContained('fileFrame', frame);
                  addContained('readmeSurface', readme);
                  addContained('readmeContent', readmeContent);
                  addContained('sidebar', sidebar);
                  const primaryBox = rectangle(primary);
                  const sidebarBox = rectangle(sidebar);
                  const workspaceBox = rectangle(workspace);
                  return {
                    outerWidth,
                    outerHeight,
                    innerWidth,
                    innerHeight,
                    clientWidth: document.documentElement.clientWidth,
                    outerSurfaces: {
                      globalHeaderContent: contentRectangle(globalHeader),
                      contextBar: rectangle(contextBar),
                      repositoryIdentity: rectangle(identity),
                      repositoryTabs: rectangle(tabs),
                      workspaceGrid: workspaceBox
                    },
                    nestedSurfaces: {
                      repositoryPrimary: primaryBox,
                      repositoryToolbar: rectangle(toolbar),
                      fileFrame: rectangle(frame),
                      readmeSurface: rectangle(readme),
                      readmeContent: rectangle(readmeContent),
                      sidebar: sidebarBox
                    },
                    containedSurfaces: contained,
                    coverage: {
                      title: visible(identity?.querySelector('h1')) ? 1 : 0,
                      contextItems: contextItems.length,
                      identityControls: identityControls.length,
                      tabs: repositoryTabs.length,
                      toolbarItems: toolbarItems.length,
                      fileFrame: visible(frame) ? 1 : 0,
                      readmeSurface: visible(readme) ? 1 : 0,
                      readmeContent: visible(readmeContent) ? 1 : 0,
                      sidebar: visible(sidebar) ? 1 : 0
                    },
                    internalGrid: {
                      workspaceWidth: workspaceBox?.width ?? -1,
                      primaryWidth: primaryBox?.width ?? -1,
                      gap: primaryBox && sidebarBox
                        ? sidebarBox.left - primaryBox.right : -1,
                      sidebarWidth: sidebarBox?.width ?? -1
                    }
                  };
                })()
                """;
    }

    private static String v9CommonAxisMobileExpression() {
        return """
                (() => {
                  const numeric = (value) => Number.parseFloat(value || '0');
                  const rectangle = (node) => {
                    if (!node) return null;
                    const box = node.getBoundingClientRect();
                    return { left: box.left, right: box.right, top: box.top,
                      bottom: box.bottom, width: box.width, height: box.height };
                  };
                  const contentRectangle = (node) => {
                    const box = rectangle(node);
                    if (!box) return null;
                    const style = getComputedStyle(node);
                    const left = box.left + numeric(style.borderLeftWidth)
                      + numeric(style.paddingLeft);
                    const right = box.right - numeric(style.borderRightWidth)
                      - numeric(style.paddingRight);
                    return { left, right, top: box.top, bottom: box.bottom,
                      width: right - left, height: box.height };
                  };
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden';
                  };
                  const globalHeader = document.querySelector('.global-bar__inner');
                  const contextBar = document.querySelector('.context-bar');
                  const identity = document.querySelector('.repository-identity');
                  const tabs = document.querySelector('.repository-tabs');
                  const primary = document.querySelector('.repository-primary');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const primaryBox = rectangle(primary);
                  const sidebarBox = rectangle(sidebar);
                  const overflowRegions = [...document.querySelectorAll('body *')]
                    .filter(visible).filter((node) => {
                      const style = getComputedStyle(node);
                      return node.scrollWidth > node.clientWidth + 1
                        && ['auto', 'scroll'].includes(style.overflowX);
                    }).map((node) => ({
                      className: node.className,
                      scrollWidth: node.scrollWidth,
                      clientWidth: node.clientWidth,
                      plannedToolbar: node.classList.contains('planned-toolbar-scroll')
                    }));
                  const clientWidth = document.documentElement.clientWidth;
                  const scrollWidth = Math.max(
                    document.documentElement.scrollWidth, document.body.scrollWidth);
                  return {
                    clientWidth,
                    surfaces: {
                      globalHeaderContent: contentRectangle(globalHeader),
                      contextBar: rectangle(contextBar),
                      repositoryIdentity: rectangle(identity),
                      repositoryTabs: rectangle(tabs),
                      primaryContent: primaryBox,
                      sidebar: sidebarBox
                    },
                    pageOverflowPixels: Math.max(0, scrollWidth - clientWidth),
                    overflowRegions,
                    primaryBeforeSidebar: Boolean(primary && sidebar
                      && (primary.compareDocumentPosition(sidebar)
                        & Node.DOCUMENT_POSITION_FOLLOWING)),
                    primaryAboveSidebar: Boolean(primaryBox && sidebarBox
                      && primaryBox.top < sidebarBox.top)
                  };
                })()
                """;
    }

    private static String v9ResponsiveBoundaryExpression() {
        return """
                (() => {
                  const numeric = (value) => Number.parseFloat(value || '0');
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0;
                  };
                  const surface = (node, content = false) => {
                    if (!node) return { present: false, visible: false,
                      left: -1, right: -1, width: -1, position: '',
                      transform: '', normalFlow: false };
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    const left = content ? box.left + numeric(style.borderLeftWidth)
                      + numeric(style.paddingLeft) : box.left;
                    const right = content ? box.right - numeric(style.borderRightWidth)
                      - numeric(style.paddingRight) : box.right;
                    return {
                      present: true,
                      visible: visible(node),
                      left,
                      right,
                      width: right - left,
                      position: style.position,
                      transform: style.transform,
                      normalFlow: node.isConnected
                        && !['absolute', 'fixed'].includes(style.position)
                        && style.transform === 'none'
                    };
                  };
                  const labelFor = (node) => node.closest('.planned-toolbar-region')
                    ?.querySelector('.planned-overflow-label') ?? null;
                  const clientWidth = document.documentElement.clientWidth;
                  const documentScrollWidth = document.documentElement.scrollWidth;
                  const bodyScrollWidth = document.body.scrollWidth;
                  const pageScrollWidth = Math.max(
                    documentScrollWidth, bodyScrollWidth);
                  const activeTargets = [...new Set([...document.querySelectorAll(
                    'a[href],button:not(:disabled),input:not(:disabled),'
                    + 'select:not(:disabled),textarea:not(:disabled),summary,'
                    + '[role="button"]:not([aria-disabled="true"]),[role="link"]')])]
                    .filter(visible).map((node) => {
                      const box = node.getBoundingClientRect();
                      const text = node.textContent.replace(/\\s+/g, ' ').trim();
                      return {
                        name: node.getAttribute('aria-label') || text.slice(0, 80)
                          || `${node.tagName.toLowerCase()}${node.id ? `#${node.id}` : ''}`,
                        left: box.left,
                        right: box.right,
                        width: box.width,
                        clipped: box.left < -1 || box.right > clientWidth + 1
                      };
                    });
                  const globalHeader = document.querySelector('.global-bar__inner');
                  const contextBar = document.querySelector('.context-bar');
                  const identity = document.querySelector('.repository-identity');
                  const tabs = document.querySelector('.repository-tabs');
                  const workspace = document.querySelector('.workspace-grid');
                  const primary = document.querySelector('.repository-primary');
                  const toolbar = document.querySelector('.repository-toolbar');
                  const frame = document.querySelector('.code-browser');
                  const readme = document.querySelector('.project-document');
                  const readmeContent = document.querySelector(
                    '.repository-readme-content');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const follows = (left, right) => Boolean(left && right
                    && (left.compareDocumentPosition(right)
                      & Node.DOCUMENT_POSITION_FOLLOWING));
                  const horizontalScrollRegions = [...document.querySelectorAll('body *')]
                    .filter(visible).filter((node) => {
                      const style = getComputedStyle(node);
                      return node.scrollWidth > node.clientWidth + 1
                        && ['auto', 'scroll'].includes(style.overflowX);
                    }).map((node) => {
                      const label = labelFor(node);
                      return {
                        className: String(node.className),
                        scrollWidth: node.scrollWidth,
                        clientWidth: node.clientWidth,
                        overflowPixels: node.scrollWidth - node.clientWidth,
                        overflowX: getComputedStyle(node).overflowX,
                        selectorExact: node.matches('.planned-toolbar-scroll')
                          && node.classList.length === 1,
                        label: label?.textContent.trim() ?? '',
                        labelVisible: visible(label)
                      };
                    });
                  return {
                    outerWidth,
                    outerHeight,
                    innerWidth,
                    innerHeight,
                    clientWidth,
                    documentScrollWidth,
                    bodyScrollWidth,
                    pageScrollWidth,
                    documentOverflowPixels: Math.max(
                      0, documentScrollWidth - clientWidth),
                    pageOverflowPixels: Math.max(0, pageScrollWidth - clientWidth),
                    activeTargets,
                    surfaces: {
                      globalHeaderContent: surface(globalHeader, true),
                      contextBar: surface(contextBar),
                      repositoryIdentity: surface(identity),
                      repositoryTabs: surface(tabs),
                      workspaceGrid: surface(workspace),
                      repositoryPrimary: surface(primary),
                      repositoryToolbar: surface(toolbar),
                      fileFrame: surface(frame),
                      readmeSurface: surface(readme),
                      readmeContent: surface(readmeContent),
                      sidebar: surface(sidebar)
                    },
                    normalFlowOrder: follows(identity, tabs)
                      && follows(tabs, workspace) && follows(primary, sidebar),
                    horizontalScrollRegions
                  };
                })()
                """;
    }

    private static void collectResponsiveBoundaryViolations(
            PhysicalViewport viewport,
            Map<String, Object> evidence,
            String expectedOverflowLabel,
            List<String> violations) {
        String key = viewport.key();
        if (number(evidence, "outerWidth") != viewport.width()
                || number(evidence, "outerHeight") != viewport.height()) {
            violations.add(key + " physical viewport mismatch: outer="
                    + evidence.get("outerWidth") + "x" + evidence.get("outerHeight"));
        }
        double clientWidth = numberValue(evidence.get("clientWidth"));
        double documentOverflow = numberValue(evidence.get("documentOverflowPixels"));
        double pageOverflow = numberValue(evidence.get("pageOverflowPixels"));
        if (documentOverflow > 1 || pageOverflow > 1) {
            violations.add(key + " page overflow: clientWidth="
                    + cssNumber(clientWidth) + " documentScrollWidth="
                    + evidence.get("documentScrollWidth")
                    + " documentOverflowPixels=" + cssNumber(documentOverflow)
                    + " bodyScrollWidth=" + evidence.get("bodyScrollWidth")
                    + " pageScrollWidth=" + evidence.get("pageScrollWidth")
                    + " pageOverflowPixels=" + cssNumber(pageOverflow));
        }

        List<Map<String, Object>> clippedTargets = mapList(evidence.get("activeTargets"))
                .stream().filter(target -> booleanValue(target.get("clipped"))).toList();
        if (!clippedTargets.isEmpty()) {
            violations.add(key + " clipped active targets=" + clippedTargets.stream()
                    .map(target -> string(target, "name") + "@" + axis(target))
                    .toList());
        }

        Map<String, Object> surfaces = map(evidence.get("surfaces"));
        for (String surfaceKey : V9_RESPONSIVE_SURFACE_KEYS) {
            Object rawSurface = surfaces.get(surfaceKey);
            if (!(rawSurface instanceof Map<?, ?>)) {
                violations.add(key + " missing shared repository surface " + surfaceKey);
                continue;
            }
            Map<String, Object> measured = map(rawSurface);
            if (!booleanValue(measured.get("present"))
                    || !booleanValue(measured.get("visible"))) {
                violations.add(key + " absent/hidden shared repository surface "
                        + surfaceKey + "=" + measured);
                continue;
            }
            double left = numberValue(measured.get("left"));
            double right = numberValue(measured.get("right"));
            if (left < -1 || right > clientWidth + 1) {
                violations.add(key + " shared repository surface outside client width: "
                        + surfaceKey + "=" + axis(measured)
                        + " clientWidth=" + cssNumber(clientWidth));
            }
            if (!booleanValue(measured.get("normalFlow"))) {
                violations.add(key + " shared repository surface left normal flow: "
                        + surfaceKey + " position=" + measured.get("position")
                        + " transform=" + measured.get("transform"));
            }
        }
        if (!booleanValue(evidence.get("normalFlowOrder"))) {
            violations.add(key + " repository identity/tabs/workspace/primary/sidebar"
                    + " source order is not normal flow");
        }

        Object rawReference = surfaces.get("globalHeaderContent");
        if (rawReference instanceof Map<?, ?>) {
            Map<String, Object> reference = map(rawReference);
            for (String surfaceKey : V9_RESPONSIVE_SHARED_GUTTER_KEYS) {
                Object rawSurface = surfaces.get(surfaceKey);
                if (!(rawSurface instanceof Map<?, ?>)) continue;
                Map<String, Object> measured = map(rawSurface);
                double leftDelta = Math.abs(numberValue(measured.get("left"))
                        - numberValue(reference.get("left")));
                double rightDelta = Math.abs(numberValue(measured.get("right"))
                        - numberValue(reference.get("right")));
                if (leftDelta > 1 || rightDelta > 1) {
                    violations.add(key + " shared-gutter drift: " + surfaceKey
                            + "=" + axis(measured) + " shared=" + axis(reference)
                            + " leftDelta=" + cssNumber(leftDelta)
                            + " rightDelta=" + cssNumber(rightDelta));
                }
            }
        }

        List<Map<String, Object>> scrollRegions =
                mapList(evidence.get("horizontalScrollRegions"));
        if (scrollRegions.size() > 1) {
            violations.add(key + " has more than one horizontal scroll region: "
                    + scrollRegions);
        }
        for (Map<String, Object> region : scrollRegions) {
            if (!booleanValue(region.get("selectorExact"))
                    || !booleanValue(region.get("labelVisible"))
                    || !expectedOverflowLabel.equals(region.get("label"))) {
                violations.add(key + " unauthorized or unlabelled horizontal scroll region: "
                        + region);
            }
        }
    }

    private static Map<String, Object> responsiveBoundaryMeasurement(
            Map<String, Object> evidence) {
        Map<String, Object> measurement = new LinkedHashMap<>();
        measurement.put("outer", evidence.get("outerWidth") + "x"
                + evidence.get("outerHeight"));
        measurement.put("innerWidth", evidence.get("innerWidth"));
        measurement.put("clientWidth", evidence.get("clientWidth"));
        measurement.put("documentScrollWidth", evidence.get("documentScrollWidth"));
        measurement.put("bodyScrollWidth", evidence.get("bodyScrollWidth"));
        measurement.put("pageScrollWidth", evidence.get("pageScrollWidth"));
        measurement.put("documentOverflowPixels",
                evidence.get("documentOverflowPixels"));
        measurement.put("pageOverflowPixels", evidence.get("pageOverflowPixels"));
        List<Map<String, Object>> activeTargets = mapList(evidence.get("activeTargets"));
        measurement.put("visibleActiveTargets", activeTargets.size());
        measurement.put("clippedActiveTargets", activeTargets.stream()
                .filter(target -> booleanValue(target.get("clipped")))
                .map(target -> string(target, "name") + "@" + axis(target)).toList());
        Map<String, Object> surfaces = map(evidence.get("surfaces"));
        Map<String, String> surfaceAxes = new LinkedHashMap<>();
        for (String surfaceKey : V9_RESPONSIVE_SURFACE_KEYS) {
            Map<String, Object> measured = map(surfaces.get(surfaceKey));
            surfaceAxes.put(surfaceKey, axis(measured) + ",position="
                    + measured.get("position") + ",normalFlow="
                    + measured.get("normalFlow"));
        }
        measurement.put("surfaceAxes", surfaceAxes);
        measurement.put("normalFlowOrder", evidence.get("normalFlowOrder"));
        measurement.put("horizontalScrollRegions",
                evidence.get("horizontalScrollRegions"));
        return measurement;
    }

    private static void assertV9CommonAxisCapture(
            String viewport, Map<String, Object> evidence) {
        Map<String, Object> outer = map(evidence.get("outerSurfaces"));
        Map<String, Object> nested = map(evidence.get("nestedSurfaces"));
        requireEquals(Set.copyOf(V9_OUTER_SURFACE_KEYS), outer.keySet(),
                "V9 outer-surface capture at " + viewport);
        requireEquals(Set.copyOf(V9_NESTED_SURFACE_KEYS), nested.keySet(),
                "V9 nested-surface capture at " + viewport);
        for (String key : V9_OUTER_SURFACE_KEYS) {
            require(outer.get(key) instanceof Map<?, ?>,
                    "Missing V9 outer bounding rectangle " + key + " at " + viewport);
        }
        for (String key : V9_NESTED_SURFACE_KEYS) {
            require(nested.get(key) instanceof Map<?, ?>,
                    "Missing V9 nested bounding rectangle " + key + " at " + viewport);
        }
        String[] dimensions = viewport.split("x", -1);
        require(number(evidence, "outerWidth") == Integer.parseInt(dimensions[0])
                        && number(evidence, "outerHeight") == Integer.parseInt(dimensions[1]),
                "Chrome did not expose the requested V9 physical comparison viewport at "
                        + viewport + "; observed outer=" + evidence.get("outerWidth")
                        + "x" + evidence.get("outerHeight"));
        require(number(evidence, "clientWidth") > 1080,
                "The V9 desktop document client width is not wider than its bounded axis at "
                        + viewport);
        assertV9RectangleCoverage(viewport, evidence);
    }

    private static void assertV9RectangleCoverage(
            String viewport, Map<String, Object> evidence) {
        Map<String, Object> coverage = map(evidence.get("coverage"));
        require(number(coverage, "title") == 1
                        && number(coverage, "contextItems") > 0
                        && number(coverage, "identityControls") == 2
                        && number(coverage, "tabs") == 3
                        && number(coverage, "toolbarItems") == 6
                        && number(coverage, "fileFrame") == 1
                        && number(coverage, "readmeSurface") == 1
                        && number(coverage, "readmeContent") == 1
                        && number(coverage, "sidebar") == 1,
                "V9 browser bounding-rectangle coverage is incomplete at " + viewport
                        + "; observed=" + coverage);
    }

    private static String axisSummary(
            Map<String, Object> rectangle, double leftDelta, double rightDelta) {
        return axis(rectangle) + " (leftDelta=" + cssNumber(leftDelta)
                + ",rightDelta=" + cssNumber(rightDelta) + ")";
    }

    private static String axis(Map<String, Object> rectangle) {
        return cssNumber(numberValue(rectangle.get("left"))) + ".."
                + cssNumber(numberValue(rectangle.get("right")));
    }

    private static String cssNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.000_001) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String geometryExpression() {
        return """
                (() => {
                  const ids = [
                    'revision-selector',
                    'planned-branches-destination',
                    'planned-tags-destination',
                    'go-to-file',
                    'planned-add-file',
                    'code-clone'
                  ];
                  const byId = (id) => document.querySelector(
                    `[data-control-id="${id}"],[data-widget-id="${id}"]`);
                  const rect = (node) => {
                    const box = node.getBoundingClientRect();
                    return { left: box.left, right: box.right, top: box.top,
                      bottom: box.bottom, width: box.width, height: box.height };
                  };
                  const workspace = document.querySelector('.workspace-grid');
                  const toolbar = document.querySelector('.repository-toolbar');
                  const frame = document.querySelector('.code-browser');
                  const primary = document.querySelector('.repository-primary');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const commit = frame?.querySelector(
                    '.commit-row,[data-control-id="captured-commit-summary"],'
                    + '[data-widget-id="captured-commit-summary"]');
                  const fileRows = [...(frame?.querySelectorAll(
                    '[data-root-entry] .file-row,[data-entry-name]') ?? [])]
                    .map((node) => node.closest('.file-row,tr,li') ?? node)
                    .filter((node, index, all) => all.indexOf(node) === index);
                  const controls = ids.map((id) => {
                    const root = byId(id);
                    const surface = root?.querySelector('[data-control-surface]');
                    const reason = root?.querySelector('.planned-reason,.revision-reason');
                    const box = rect(surface);
                    const style = getComputedStyle(surface);
                    const range = document.createRange();
                    range.selectNodeContents(reason);
                    return {
                      id, ...box,
                      border: Math.max(
                        Number.parseFloat(style.borderTopWidth || '0'),
                        Number.parseFloat(style.borderRightWidth || '0'),
                        Number.parseFloat(style.borderBottomWidth || '0'),
                        Number.parseFloat(style.borderLeftWidth || '0')),
                      radius: Number.parseFloat(style.borderTopLeftRadius || '0'),
                      reasonBaseline: range.getBoundingClientRect().bottom
                    };
                  });
                  const workspaceBox = rect(workspace);
                  const toolbarBox = rect(toolbar);
                  const frameBox = rect(frame);
                  const primaryBox = rect(primary);
                  const sidebarBox = rect(sidebar);
                  const commitBox = rect(commit);
                  const rowBoxes = fileRows.map(rect);
                  const goToFile = controls.find((control) =>
                    control.id === 'go-to-file');
                  const code = controls.at(-1);
                  const add = controls.at(-2);
                  const tops = controls.map((control) => control.top);
                  const heights = controls.map((control) => control.height);
                  const baselines = controls.map((control) => control.reasonBaseline);
                  const max = (values) => Math.max(...values);
                  const min = (values) => Math.min(...values);
                  return {
                    controls,
                    workspaceWidth: workspaceBox.width,
                    primaryWidth: primaryBox.width,
                    sidebarWidth: sidebarBox.width,
                    goToFileWidth: goToFile.width,
                    commitHeight: commitBox.height,
                    fileRowHeights: rowBoxes.map((row) => row.height),
                    mainSidebarGap: sidebarBox.left - primaryBox.right,
                    toolbarFrameLeftDelta: Math.abs(toolbarBox.left - frameBox.left),
                    toolbarFrameRightDelta: Math.abs(toolbarBox.right - frameBox.right),
                    toolbarFrameVerticalDelta: Math.abs(toolbarBox.bottom - frameBox.top),
                    sidebarTopDelta: Math.abs(sidebarBox.top - toolbarBox.top),
                    controlTopSpread: max(tops) - min(tops),
                    controlHeightSpread: max(heights) - min(heights),
                    reasonBaselineSpread: max(baselines) - min(baselines),
                    toolbarSidebarIntrusion: Math.max(0,
                      max(controls.map((control) => control.right)) - sidebarBox.left),
                    addCodeGap: code.left - add.right,
                    codeFrameRightDelta: Math.abs(code.right - frameBox.right),
                    codeWidth: code.width,
                    trailingSlot: Math.max(0, frameBox.right - code.right)
                  };
                })()
                """;
    }

    private static String mobileExpression() {
        return """
                (() => {
                  const visible = (node) => {
                    if (!node) return false;
                    const box = node.getBoundingClientRect();
                    const style = getComputedStyle(node);
                    return box.width > 0 && box.height > 0
                      && style.display !== 'none' && style.visibility !== 'hidden';
                  };
                  const primary = document.querySelector('.repository-primary');
                  const sidebar = document.querySelector('.repository-sidebar');
                  const overflow = [...document.querySelectorAll('body *')]
                    .filter(visible).filter((node) => {
                      const style = getComputedStyle(node);
                      return node.scrollWidth > node.clientWidth + 1
                        && ['auto', 'scroll'].includes(style.overflowX);
                    });
                  const labels = [...document.querySelectorAll('.planned-overflow-label')]
                    .filter(visible);
                  const targets = [...document.querySelectorAll('a[href],button')]
                    .filter(visible);
                  const boxes = targets.map((node) => {
                    const box = node.getBoundingClientRect();
                    return { node, left: box.left, right: box.right,
                      top: box.top, bottom: box.bottom };
                  });
                  let overlaps = 0;
                  for (let left = 0; left < boxes.length; left += 1) {
                    for (let right = left + 1; right < boxes.length; right += 1) {
                      const a = boxes[left]; const b = boxes[right];
                      if (a.node.contains(b.node) || b.node.contains(a.node)) continue;
                      const width = Math.max(0,
                        Math.min(a.right, b.right) - Math.max(a.left, b.left));
                      const height = Math.max(0,
                        Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top));
                      if (width * height > 4) overlaps += 1;
                    }
                  }
                  const primaryBox = primary?.getBoundingClientRect();
                  const sidebarBox = sidebar?.getBoundingClientRect();
                  const textVisible = (selector, expected = null) => {
                    const node = document.querySelector(selector);
                    return visible(node) && (expected == null
                      || node.textContent.includes(expected));
                  };
                  return {
                    pageOverflow: document.documentElement.scrollWidth > innerWidth + 1
                      || document.body.scrollWidth > innerWidth + 1,
                    primaryBeforeSidebar: Boolean(primary && sidebar
                      && (primary.compareDocumentPosition(sidebar)
                        & Node.DOCUMENT_POSITION_FOLLOWING)),
                    primaryAboveSidebar: Boolean(primaryBox && sidebarBox
                      && primaryBox.top < sidebarBox.top),
                    labelsVisible: targets.every((node) =>
                      node.textContent.replace(/\\s+/g, ' ').trim() !== ''),
                    overflowCount: overflow.length,
                    plannedToolbarOnlyOverflow: overflow.length === 1
                      && overflow[0].classList.contains('planned-toolbar-scroll'),
                    overflowLabelCount: labels.length,
                    overflowLabel: labels[0]?.textContent.trim() ?? '',
                    overlapCount: overlaps,
                    clippedCount: boxes.filter((box) =>
                      box.left < -0.5 || box.right > innerWidth + 0.5).length,
                    canonicalPathVisible: textVisible(
                      '.repository-identity', 'engineering/platform/road-runner'),
                    selectedRefVisible: textVisible(
                      '[data-control-id="revision-selector"],'
                      + '[data-widget-id="current-ref"]', 'main'),
                    currentSectionVisible: textVisible(
                      '[data-widget-id="code-navigation"],'
                      + '[data-control-id="code-navigation"]', 'Code'),
                    availableTargetVisible: targets.length > 0
                  };
                })()
                """;
    }

    private static void assertDesktopTargetBounds(
            String viewport, Map<String, Object> evidence) {
        List<Map<String, Object>> controls = mapList(evidence.get("controls"));
        require(controls.size() == 6,
                "V8 desktop toolbar control inventory at " + viewport);
        for (Map<String, Object> control : controls) {
            require(within(numberValue(control.get("height")), 31, 1)
                            && within(numberValue(control.get("border")), 1, 0.25)
                            && within(numberValue(control.get("radius")), 6, 1),
                    "V8 31px/1px/6px control grammar mismatch at " + viewport
                            + ": " + control);
        }
        require(within(numberValue(evidence.get("commitHeight")), 47, 1),
                "V8 commit row is not 47px within one CSS pixel at " + viewport
                        + "; observed=" + evidence);
        List<?> fileHeights = list(evidence.get("fileRowHeights"));
        require(!fileHeights.isEmpty()
                        && fileHeights.stream().allMatch(height ->
                                within(numberValue(height), 37, 1)),
                "V8 file rows are not approximately 37px at " + viewport
                        + "; observed=" + fileHeights);
        require(within(numberValue(evidence.get("mainSidebarGap")), 28, 1)
                        && within(numberValue(evidence.get("addCodeGap")), 8, 1)
                        && within(numberValue(evidence.get("codeWidth")), 97, 1)
                        && numberValue(evidence.get("trailingSlot")) <= 1,
                "V8 28px column gap or final Add-file/Code geometry mismatch at " + viewport
                        + "; observed=" + evidence);
    }

    private record PhysicalViewport(int width, int height) {
        String key() {
            return width + "x" + height;
        }

        String tableValue() {
            return width + " by " + height + " pixels";
        }
    }

    private static String controlExpression(String id) {
        return "document.querySelector('[data-control-id=\"" + id
                + "\"],[data-widget-id=\"" + id + "\"]')";
    }

    private static Path repositoryRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.isRegularFile(current.resolve("graphical-web-frontend/package.json"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new AssertionError("Cannot locate the repository root for frontend policy checks");
    }

    private static String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new AssertionError("Cannot read frontend policy artifact " + path.getFileName(),
                    failure);
        }
    }

    private static String text(byte[] value) {
        return new String(value, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new AssertionError("Expected a map but observed " + value);
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?>)) {
            throw new AssertionError("Expected a list of maps but observed " + value);
        }
        return (List<Map<String, Object>>) value;
    }

    private static List<?> list(Object value) {
        if (!(value instanceof List<?> result)) {
            throw new AssertionError("Expected a list but observed " + value);
        }
        return result;
    }

    private static List<String> stringList(Object value) {
        return list(value).stream().map(String::valueOf).toList();
    }

    private static String string(Map<String, Object> value, String key) {
        Object actual = value.get(key);
        return actual == null ? "" : String.valueOf(actual);
    }

    private static long number(Map<String, Object> value, String key) {
        Object actual = value.get(key);
        if (!(actual instanceof Number number)) {
            throw new AssertionError("Expected numeric " + key + " but observed " + actual);
        }
        return number.longValue();
    }

    private static double numberValue(Object value) {
        if (!(value instanceof Number number)) {
            throw new AssertionError("Expected a number but observed " + value);
        }
        return number.doubleValue();
    }

    private static boolean booleanValue(Object value) {
        return Boolean.TRUE.equals(value);
    }

    private static boolean within(double observed, double target, double tolerance) {
        return Math.abs(observed - target) <= tolerance;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }
}
