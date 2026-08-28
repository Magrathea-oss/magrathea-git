#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { readFile, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const evidenceRoot = resolve(fileURLToPath(new URL('.', import.meta.url)));
const greenRoot = resolve(evidenceRoot, 'green');
const redRoot = resolve(evidenceRoot, 'red');
const greenReportPath = resolve(greenRoot, 'report.json');
const redReportPath = resolve(redRoot, 'report.json');
const harnessPath = resolve(evidenceRoot, 'browser-e2e-v8-no-login.mjs');
const deploymentManifestPath = resolve(evidenceRoot, 'local-deployment-manifest.json');
const remoteStageCommandPath = resolve(evidenceRoot, 'commands', 'remote-stage-command.txt');
const remoteAtomicReplaceCommandPath = resolve(evidenceRoot, 'commands', 'remote-atomic-replace-command.txt');
const validationPath = resolve(evidenceRoot, 'report-validation.json');
const selfTestPath = resolve(evidenceRoot, 'validator-self-test.json');

const BASELINE_ID = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';
const BASELINE_SHA256 = 'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9';
const SOURCE_COMMIT = '5dc85c6fa5aa530e783a121267d291459a22b000';
const SOURCE_TREE = '90e5764d56039ce9a8db1ccd266676c4117f8a71';
const GHERKIN_COMMIT = 'acbcdde113d6a2db10769b26d950e3a0ef177fb9';
const PRODUCTION_COMMIT = '2b166dc1d8ba6c25861b84510bb1e9f40909746f';
const OLD_ASSETS = Object.freeze({
  index: '641facdc9c1a561ebf9d1187cf9b1c3af22d9d05801548a21d6ea5c264815a2c',
  javascript: '2013d9400ba197cfc7bae95c74101fe1d5dcf225d08962934ea15ced43406d31',
  stylesheet: 'fb2cbbaaccaebceb1dd3b0ef1016b2368d3b8b4b41fff6e6bdc29a7935c398bf',
  iconManifest: 'a77426caa85b1d8555c3afb12c2b73778817a2ba8af1f7a8cc3d7b0c24780f9d',
});
const EXPECTED_TOOLBAR = Object.freeze([
  ['planned-branch-selector', 'main', 'No selection'],
  ['planned-branches-destination', 'Branches', 'Absent'],
  ['planned-tags-destination', 'Tags', 'Absent'],
  ['planned-go-to-file', 'Go to file', 'No browser'],
  ['planned-add-file', 'Add file', 'No write'],
  ['planned-code', 'Code', 'No link'],
]);
const EXPECTED_SIDEBAR = Object.freeze([
  ['planned-releases', 'Releases', 'Release relation unavailable'],
  ['planned-packages-artifacts', 'Packages / Artifacts', 'Package or artifact relation unavailable'],
  ['planned-contributors', 'Contributors', 'Contributor relation unavailable'],
  ['planned-languages', 'Languages', 'Language data unavailable'],
]);
const CRITICAL_CHECKS = Object.freeze([
  'harnessRejectsSyntheticActivation',
  'remoteRuntimeBoundaryCorroboratedWithoutCredentialInspection',
  'harnessRequiredActionInventoriesComplete',
  'desktopPhysicalPointerAdmission',
  'narrowPhysicalPointerAdmission',
  'allPointerEventsTrusted',
  'canonicalNamespaceJourneyDesktop',
  'canonicalNamespaceJourneyNarrow',
  'repositoryCodeShowsMainLatestCommitAndProjectFile',
  'commitsDestinationUsable',
  'projectFileDestinationUsable',
  'pullRequestsCollectionUsable',
  'pullRequest42Usable',
  'canonicalDeepLinkRoutes',
  'browserBackRestoresPreviousDestination',
  'browserForwardRestoresNextDestination',
  'directOpenRestoresEveryDestination',
  'reloadRestoresEveryDestination',
  'keyboardJourneyOperable',
  'visibleKeyboardFocus',
  'accessibleActionNamesRolesAndStates',
  'v8ContentFirstCompositionAndSourceOrder',
  'v8ToolbarAndSidebarPlannedInventoryExact',
  'v8FinalCodeSilhouetteExactAndInert',
  'v8RefreshWhollyAbsent',
  'v8BoundedDesktopGeometry1311And1440',
  'v8UnboxedSidebarTruthAndSeparators',
  'v8RealRouteRefCommitRootEntriesTwoCommitsAndPr42',
  'v8NumbersOnlyFromCompleteBoundedResponses',
  'v8MobileSingleLabelledOverflowAndNoLayoutDefect',
  'v8AccessibleTextStateFocusAndContrast',
  'v8IconsRegisteredLocalLabelledAndZoomLegible',
  'v8OriginalAssetsTokensAndVendorBoundary',
  'v8PreviewBuildBoundaryAndExactServedAssets',
  'localLabelsRestoreAcrossHistoryReloadAndDirectOpen',
  'noLoginPinnedRemoteAssetBoundaryMatches',
  'noLoginBrowserSendsNoCredentialMaterial',
  'noLoginBrowserReceivesAndStoresNoCredentialMaterial',
  'noLoginJourneyContainsNoCredentialEntryOrAuthenticationEndpoint',
  'noLoginJourneyIsReadOnlyAndDoesNotExerciseCreateControls',
  'noLoginRequiredRequestsSuccessfulAndUnexpectedConsoleClean',
  'noLoginRealDataProvenanceAndDerivedConsistencyCaptured',
  'noLoginEveryVisiblePlannedWidgetIsInertNumberFreeAndReasoned',
  'noLoginScreenshotInventoryCoversDesktopAndMobileJourneys',
]);
const EXPECTED_SNAPSHOTS = Object.freeze([
  'initial-direct-root',
  'desktop-repository-code',
  'mobile-repository-code',
  'final-after-restoration-keyboard-and-stale-probe',
]);
const EXACT_CODE_CAPTURES = Object.freeze([
  ['v8-no-login-code-exact-1311x790.png', 1311, 790],
  ['v8-no-login-code-exact-1440x900.png', 1440, 900],
  ['v8-no-login-code-exact-390x844.png', 390, 844],
]);

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

function immutableEvidenceTimestamp(report) {
  const timestamp = report?.generatedAt;
  if (typeof timestamp !== 'string'
    || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/u.test(timestamp)
    || !Number.isFinite(Date.parse(timestamp))) {
    throw new Error('Green report does not contain a canonical immutable evidence timestamp');
  }
  return timestamp;
}

function clone(value) {
  return structuredClone(value);
}

function pngDimensions(bytes) {
  if (bytes.length < 24 || bytes.subarray(1, 4).toString('ascii') !== 'PNG') return null;
  return { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) };
}

function sameList(actual, expected) {
  return Array.isArray(actual)
    && actual.length === expected.length
    && actual.every((value, index) => value === expected[index]);
}

function within(actual, expected, tolerance = 1) {
  return typeof actual === 'number' && Number.isFinite(actual)
    && Math.abs(actual - expected) <= tolerance;
}

function add(findings, condition, code) {
  if (!condition) findings.push(code);
}

function collectForbiddenKeys(value, path = '$', findings = []) {
  if (Array.isArray(value)) {
    value.forEach((child, index) => collectForbiddenKeys(child, `${path}[${index}]`, findings));
    return findings;
  }
  if (value == null || typeof value !== 'object') return findings;
  for (const [key, child] of Object.entries(value)) {
    if (/^(?:headers|requestHeaders|responseHeaders|postData|environment|rawEnvironment|domSourceTransient|rawDom|rawDOM)$/u.test(key)) {
      findings.push(`${path}.${key}`);
    }
    collectForbiddenKeys(child, `${path}.${key}`, findings);
  }
  return findings;
}

function hasSensitiveValue(text) {
  return /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/u.test(text)
    || /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/iu.test(text)
    || /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/u.test(text)
    || /(?:client[_-]?secret|api[_-]?key)\s*[:=]\s*["'][^"']+["']/iu.test(text);
}

function validateSourceRevision(report, findings) {
  add(findings, report.baselineId === BASELINE_ID, 'BASELINE_ID');
  add(findings, report.baselineReceiptSha256 === BASELINE_SHA256, 'BASELINE_SHA256');
  add(findings, report.sourceRevision?.commit === SOURCE_COMMIT, 'SOURCE_COMMIT');
  add(findings, report.sourceRevision?.tree === SOURCE_TREE, 'SOURCE_TREE');
  add(findings, report.sourceRevision?.gherkinWidthRefinementCommit === GHERKIN_COMMIT, 'GHERKIN_COMMIT');
  add(findings, report.sourceRevision?.productionCommit === PRODUCTION_COMMIT, 'PRODUCTION_COMMIT');
}

function validateCounts(report, findings) {
  const checks = report.checks ?? {};
  const passed = Object.values(checks).filter(Boolean).length;
  const failed = Object.values(checks).filter((value) => value !== true).length;
  add(findings, report.checkInventory?.total === Object.keys(checks).length, 'CHECK_TOTAL');
  add(findings, report.checkInventory?.passed === passed, 'CHECK_PASSED');
  add(findings, report.checkInventory?.failed === failed, 'CHECK_FAILED');
  add(findings, report.counts?.assertions === Object.keys(checks).length, 'COUNT_ASSERTIONS');
  add(findings, report.counts?.passedAssertions === passed, 'COUNT_PASSED');
  add(findings, report.counts?.failedAssertions === failed, 'COUNT_FAILED');
  add(findings, report.failedChecks?.length === failed, 'FAILED_CHECK_NAMES_COUNT');
  add(findings, report.failedChecks?.every((name) => checks[name] === false), 'FAILED_CHECK_NAMES_TRUTH');
}

function validateRemoteBoundary(report, findings) {
  const remote = report.observedRemoteRuntimeBoundary;
  add(findings, remote?.target === 'pop@192.168.5.161', 'REMOTE_TARGET');
  add(findings, remote?.containerName === 'magrathea-spa-visual', 'REMOTE_CONTAINER_NAME');
  add(findings, remote?.containerId === '22aa4eb00a9f5e7e728925e00540ebf2a1100cfc2501d7c132e9f59918d6dff6', 'REMOTE_CONTAINER_ID');
  add(findings, remote?.imageId === 'sha256:92ead3ea59cf2258eadcab3cc0286ea886fab696a16b56745e39b2ea75de42f0', 'REMOTE_IMAGE_ID');
  add(findings, remote?.imageReference === 'magrathea-spa-visual:no-login-preview-v1', 'REMOTE_IMAGE_REFERENCE');
  add(findings, remote?.proxyScriptSha256 === 'cee3c7eab232e758951da29d0b37fb69f34d9859f63e1e9b467bd33952b2c66b', 'REMOTE_PROXY_SHA256');
  add(findings, remote?.backendContainerName === 'magrathea-git-reqweb020-final', 'REMOTE_CURRENT_BACKEND_NAME');
  add(findings, remote?.backendPublishedPort === 8082, 'REMOTE_CURRENT_BACKEND_PORT');
  add(findings, remote?.hostAssetRoot === '/home/pop/magrathea-spa-visual', 'REMOTE_ASSET_ROOT');
  add(findings, remote?.servedAssetDirectory === 'app', 'REMOTE_SERVED_DIRECTORY');
  add(findings, remote?.credentialInspected === false
    && remote?.credentialPrinted === false
    && remote?.credentialPersisted === false, 'REMOTE_CREDENTIAL_SAFETY');
  add(findings, remote?.containerTouched === false
    && remote?.imageTouched === false
    && remote?.proxyScriptTouched === false, 'REMOTE_FRONTEND_IMMUTABLE_BOUNDARY');
}

function validateSecurity(report, findings) {
  const boundary = report.noLoginBoundaryEvidence ?? {};
  const audit = boundary.browserRequestAndResponseAudit ?? {};
  add(findings, audit.httpRequestCount > 0, 'SECURITY_REQUEST_COUNT');
  for (const field of [
    'authorizationHeaderRequestCount',
    'cookieHeaderRequestCount',
    'sensitiveQueryRequestCount',
    'userInfoRequestCount',
    'credentialMaterialRequestHeaderCount',
    'setCookieResponseCount',
    'credentialMaterialResponseHeaderCount',
    'credentialMaterialResponseBodyCount',
  ]) add(findings, audit[field] === 0, `SECURITY_${field}`);
  add(findings, audit.passed === true && audit.findings?.length === 0, 'SECURITY_AUDIT_PASS');
  const inventory = boundary.sanitizedBrowserNetworkInventory ?? [];
  add(findings, inventory.length === audit.httpRequestCount, 'SECURITY_NETWORK_INVENTORY');
  add(findings, inventory.every((item) => /^https?:/u.test(item.url)
    && !/(?:authorization|bearer|jwt|token|credential|password|secret|api[-_]?key)=/iu.test(item.url)
    && ['GET', 'HEAD', 'OPTIONS'].includes(item.method)), 'SECURITY_NETWORK_SANITIZED_READ_ONLY');
  const expectedUnavailableId = '00000000-0000-4000-8000-000000000000';
  add(findings, inventory.filter((item) => Number(item.status) >= 400)
    .every((item) => item.url.includes(expectedUnavailableId) && item.status === 404), 'SECURITY_RESPONSE_STATUS');
  const expectedStaleProbe = boundary.consoleAndPageErrors?.expectedStaleProbe ?? [];
  add(findings, expectedStaleProbe.length === 1
    && expectedStaleProbe[0]?.kind === 'console-error'
    && expectedStaleProbe[0]?.source === 'network'
    && expectedStaleProbe[0]?.url?.includes(expectedUnavailableId)
    && expectedStaleProbe[0]?.text?.includes('404'), 'SECURITY_EXPECTED_STALE_PROBE_CONSOLE_EVENT');
  add(findings, boundary.authenticationEndpointRequests?.length === 0, 'SECURITY_AUTH_ENDPOINTS');
  add(findings, boundary.mutationApiRequests?.length === 0, 'SECURITY_MUTATIONS');
  add(findings, boundary.requiredNetwork?.failedRequests?.length === 0, 'SECURITY_REQUIRED_FAILURES');
  add(findings, boundary.requiredNetwork?.incompleteWithoutSuccessfulEquivalent?.length === 0, 'SECURITY_INCOMPLETE_REQUIRED');
  add(findings, boundary.consoleAndPageErrors?.unexpected?.length === 0, 'SECURITY_UNEXPECTED_ERRORS');
  add(findings, boundary.proxyToBackendAuthenticationInference?.assertedWithoutCredentialCapture === true
    && boundary.proxyToBackendAuthenticationInference?.credentialCaptured === false, 'SECURITY_PROXY_INFERENCE');
  const snapshots = boundary.browserDomAndStorageSnapshots ?? [];
  add(findings, sameList(snapshots.map((snapshot) => snapshot.stage), EXPECTED_SNAPSHOTS), 'SECURITY_SNAPSHOT_LIFECYCLE');
  add(findings, snapshots.every((snapshot) => snapshot.passed
    && /^[0-9a-f]{64}$/u.test(snapshot.domSha256 ?? '')
    && snapshot.domBytes > 0
    && snapshot.sensitiveStorageFindingCount === 0
    && snapshot.visibleCookieCount === 0
    && snapshot.cookieMaterialFindingCount === 0
    && snapshot.domCredentialMaterialFindingCount === 0
    && snapshot.testBearerBootstrapGlobalPresent === false
    && snapshot.globalCredentialPropertyCount === 0
    && snapshot.globalPrimitiveMaterialFindingCount === 0
    && snapshot.sensitiveIndexedDbNameCount === 0
    && snapshot.sensitiveCacheNameCount === 0
    && snapshot.sensitiveCacheEntryUrlCount === 0
    && snapshot.cacheCredentialMaterialBodyCount === 0
    && snapshot.sensitiveServiceWorkerRegistrationCount === 0
    && snapshot.externalPerformanceUrlCount === 0
    && snapshot.sensitivePerformanceUrlCount === 0
    && snapshot.passwordInputCount === 0
    && snapshot.loginOrCredentialControlCount === 0
    && snapshot.currentUrlSensitive === false
    && snapshot.browserCookieCount === 0
    && snapshot.browserCookieInspectionError == null), 'SECURITY_SNAPSHOT_CONTENT');
  add(findings, boundary.sanitization?.rawHeadersPersisted === false
    && boundary.sanitization?.credentialValuesPersisted === false
    && boundary.sanitization?.sensitiveQueryValuesPersisted === false
    && boundary.sanitization?.rawEnvironmentPersisted === false, 'SECURITY_SANITIZATION_DECLARATION');
}

function validateGeometry(surface, width, height, findings, prefix) {
  add(findings, surface?.viewport?.width === width && surface?.viewport?.height === height, `${prefix}_VIEWPORT`);
  const geometry = surface?.geometry ?? {};
  for (const [field, expected] of Object.entries({
    workspaceWidth: 1080,
    primaryWidth: 808,
    mainSidebarGap: 28,
    sidebarWidth: 244,
    goToFileWidth: 199,
    commitHeight: 47,
    addCodeGap: 8,
    codeWidth: 97,
  })) add(findings, within(geometry[field], expected), `${prefix}_${field}`);
  add(findings, geometry.fileRowHeights?.length > 0
    && geometry.fileRowHeights.every((value) => within(value, 37)), `${prefix}_FILE_ROWS`);
  add(findings, geometry.controls?.length === 6
    && geometry.controls.every((control) => control.present
      && within(control.height, 31)
      && within(control.border, 1, 0.25)
      && within(control.radius, 6)), `${prefix}_CONTROLS`);
  add(findings, [
    'toolbarFrameLeftDelta', 'toolbarFrameRightDelta', 'toolbarFrameVerticalDelta',
    'sidebarTopDelta', 'controlTopSpread', 'controlHeightSpread',
    'reasonBaselineSpread', 'codeFrameRightDelta',
  ].every((field) => geometry[field] <= 1), `${prefix}_ALIGNMENT`);
  add(findings, geometry.toolbarSidebarIntrusion === 0 && geometry.trailingSlot <= 1, `${prefix}_INTRUSION_SLOT`);
}

function validateV8(report, findings) {
  const evidence = report.v8Evidence ?? {};
  const reference = evidence.reference1311x790Surface;
  const desktop = evidence.desktop1440x900Surface;
  const mobile = evidence.mobile390x844Surface;
  validateGeometry(reference, 1311, 790, findings, 'GEOMETRY_1311');
  validateGeometry(desktop, 1440, 900, findings, 'GEOMETRY_1440');
  const planned = desktop?.planned ?? [];
  const expected = [...EXPECTED_TOOLBAR, ...EXPECTED_SIDEBAR];
  add(findings, planned.length === 10 && planned.every((item, index) => (
    item.id === expected[index][0]
      && item.label === expected[index][1]
      && item.status === 'Planned'
      && item.reason === expected[index][2]
      && item.numberFree
      && !item.rootInteractive
      && item.interactiveDescendantCount === 0
      && item.hrefCount === 0
      && item.handlerAttributes.length === 0
      && item.ariaDisabled === 'true'
      && item.interaction === 'none'
  )), 'V8_PLANNED_EXACT_INERT');
  const code = desktop?.codeMorphology ?? {};
  add(findings, code.present
    && within(code.rootRect?.width, 97)
    && within(code.surfaceRect?.width, 97)
    && within(code.surfaceRect?.height, 31)
    && code.background === 'rgb(12, 119, 110)'
    && code.label === 'Code'
    && code.labelColor === 'rgb(255, 255, 255)'
    && code.iconColor === 'rgb(255, 255, 255)'
    && code.chevronColor === 'rgb(255, 255, 255)'
    && sameList(code.order, ['forge-code', 'Code', 'forge-chevron'])
    && code.splitBoundaryCount === 0
    && code.chevronDividerWidth === 0, 'V8_CODE_MORPHOLOGY');
  add(findings, [desktop?.refresh, reference?.refresh, mobile?.refresh]
    .every((refresh) => Object.values(refresh ?? {}).every((count) => count === 0)), 'V8_REFRESH_ABSENCE');
  const sidebar = desktop?.sidebarMorphology ?? {};
  add(findings, sidebar.present && sidebar.borderWidth === 0
    && ['transparent', 'rgba(0, 0, 0, 0)'].includes(sidebar.background)
    && sidebar.boxShadow === 'none' && sidebar.sharedCard === false
    && sidebar.separatorWidths?.length === 4
    && sidebar.separatorWidths.every((width) => within(width, 1, 0.25)), 'V8_SIDEBAR_UNBOXED');
  const mobileLayout = mobile?.mobile ?? {};
  add(findings, mobile?.viewport?.width === 390 && mobile?.viewport?.height === 844
    && mobileLayout.pageOverflow === false
    && mobileLayout.primaryBeforeSidebar && mobileLayout.primaryAboveSidebar
    && mobileLayout.horizontalOverflowRegions?.length === 1
    && /(?:^|\s)planned-toolbar-scroll(?:\s|$)/u.test(mobileLayout.horizontalOverflowRegions[0].className)
    && sameList(mobileLayout.overflowLabels, ['Planned controls · swipe horizontally'])
    && mobileLayout.undersizedAvailableTargets?.length === 0
    && mobileLayout.overlapPairs?.length === 0
    && mobileLayout.clippedAvailableTargets?.length === 0
    && mobileLayout.canonicalPathVisible && mobileLayout.selectedRefVisible
    && mobileLayout.currentSectionVisible && mobileLayout.visibleLabelsPresent, 'V8_MOBILE_LAYOUT');
  const truth = evidence.backendTruth ?? {};
  add(findings, truth.repository?.canonicalPath === 'manticore/magrathea/git'
    && truth.tree?.ref === 'refs/heads/main'
    && truth.tree?.complete === true
    && truth.tree?.entries?.length > 0
    && truth.commits?.complete === true
    && truth.commits?.objectIds?.length === 2
    && truth.pullRequests?.openIds?.length === 1
    && String(truth.pullRequests.openIds[0]) === '42'
    && truth.pullRequest42?.pullRequestId === '42', 'V8_REAL_TRUTH');
  add(findings, evidence.iconProvenance?.passed === true
    && evidence.iconProvenance?.assets?.length === 14, 'V8_ICON_PROVENANCE');
  const deployment = evidence.deployment ?? {};
  add(findings, deployment.passed
    && deployment.contentHashedJavascriptAndStylesheet
    && Object.values(deployment.bundle?.forbiddenRefreshMarkers ?? { missing: 1 }).every((count) => count === 0)
    && Object.values(deployment.bundle?.forbiddenVendorIdentifiers ?? { missing: 1 }).every((count) => count === 0), 'V8_DEPLOYMENT_ASSETS');
}

function validateJourneys(report, findings) {
  add(findings, report.counts?.canonicalDestinationsRestored === 14, 'JOURNEY_RESTORATION_COUNT');
  add(findings, report.counts?.pointerActions === 27
    && report.counts?.trustedPointerActivations === 25
    && report.counts?.selectedCurrentPointerInspections === 2, 'JOURNEY_POINTER_COUNTS');
  add(findings, report.counts?.keyboardActions === 18
    && report.counts?.trustedKeyboardActivations === 16
    && report.counts?.selectedCurrentKeyboardInspections === 2, 'JOURNEY_KEYBOARD_COUNTS');
  add(findings, report.actions?.every((action) => action.ready
    && action.admission?.admitted
    && action.actionGate?.passed
    && (action.trustedActivation || action.selectedInertInspection)), 'JOURNEY_POINTER_ACTIONS');
  add(findings, report.keyboardActions?.every((action) => action.ready
    && action.actionGate?.passed
    && (action.trustedActivation || action.selectedInertInspection)), 'JOURNEY_KEYBOARD_ACTIONS');
  add(findings, report.requiredInventories?.desktopActionInventory?.passed
    && report.requiredInventories?.narrowActionInventory?.passed
    && report.requiredInventories?.keyboardActionInventory?.passed
    && report.requiredInventories?.restorationInventory?.passed, 'JOURNEY_INVENTORIES');
  const historyExercises = Object.values(report.historyExercises ?? {});
  add(findings, historyExercises.length === 2
    && historyExercises.every((exercise) => exercise.backReady && exercise.forwardReady
      && exercise.expectedBackKey === 'pull-requests'
      && exercise.expectedForwardKey === 'pull-request-42'
      && exercise.errors?.length === 0), 'JOURNEY_HISTORY');
  add(findings, report.restoration?.length === 14
    && new Set(report.restoration.map((item) => item.viewport)).size === 2
    && report.restoration.every((item) => item.directMatches && item.reloadMatches
      && item.directFreshDocument && item.reloadFreshDocument
      && item.errors.length === 0), 'JOURNEY_RESTORATION');
  add(findings, report.localLabelEvidence?.restoration?.destinations?.length === 14
    && report.localLabelEvidence.restoration.destinations.every((item) => (
      item.directLocalLabels && item.reloadLocalLabels
    )), 'JOURNEY_LOCAL_LABEL_RESTORATION');
}

function validateGreenModel(report) {
  const findings = [];
  add(findings, report.schema === 'req-web-003-v8-no-login-preview-browser-validation-v1', 'SCHEMA');
  validateSourceRevision(report, findings);
  add(findings, report.executionPhase === 'green', 'GREEN_PHASE');
  add(findings, report.status === 'validated' && report.outcome === 'GREEN', 'GREEN_STATUS');
  add(findings, report.requirement === 'REQ-WEB-003', 'GREEN_REQUIREMENT');
  add(findings, report.requirementStatus?.['REQ-WEB-003'] === 'implemented-and-validated-external-preview-slice', 'GREEN_REQUIREMENT_STATUS');
  validateCounts(report, findings);
  add(findings, Object.keys(report.checks ?? {}).length === 72
    && Object.values(report.checks ?? {}).every(Boolean)
    && report.failedChecks?.length === 0, 'GREEN_ALL_CHECKS');
  add(findings, CRITICAL_CHECKS.every((name) => report.checks?.[name] === true), 'GREEN_CRITICAL_CHECKS');
  validateRemoteBoundary(report, findings);
  add(findings, typeof report.observedRemoteRuntimeBoundary?.rollbackDirectory === 'string'
    && report.observedRemoteRuntimeBoundary.rollbackDirectory
      .startsWith('/home/pop/magrathea-spa-visual/.rollback-req-web-003-v3-'), 'GREEN_ROLLBACK');
  validateSecurity(report, findings);
  validateV8(report, findings);
  validateJourneys(report, findings);
  add(findings, report.datasetRecordingRequested === false
    && report.datasetWriterStatus === 'NOT_APPLICABLE_FRONTEND', 'GREEN_DATASET_BOUNDARY');
  add(findings, collectForbiddenKeys(report).length === 0, 'GREEN_FORBIDDEN_RAW_KEYS');
  add(findings, !hasSensitiveValue(JSON.stringify(report)), 'GREEN_SENSITIVE_VALUES');
  return findings;
}

function validateRedModel(report) {
  const findings = [];
  add(findings, report.schema === 'req-web-003-v8-no-login-preview-browser-validation-v1', 'RED_SCHEMA');
  validateSourceRevision(report, findings);
  add(findings, report.executionPhase === 'red', 'RED_PHASE');
  add(findings, report.status === 'partial' && report.outcome === 'RED', 'RED_STATUS');
  validateCounts(report, findings);
  add(findings, report.failedChecks?.length > 0
    && report.checks?.v8ContentFirstCompositionAndSourceOrder === false
    && report.checks?.v8ToolbarAndSidebarPlannedInventoryExact === false
    && report.checks?.v8FinalCodeSilhouetteExactAndInert === false
    && report.checks?.v8RefreshWhollyAbsent === false
    && report.checks?.v8BoundedDesktopGeometry1311And1440 === false
    && report.checks?.v8PreviewBuildBoundaryAndExactServedAssets === false, 'RED_MEANINGFUL_V8_FAILURES');
  const deployment = report.noLoginBoundaryEvidence?.deployment;
  add(findings, deployment?.index?.sha256 === OLD_ASSETS.index
    && deployment?.bundle?.sha256 === OLD_ASSETS.javascript
    && deployment?.stylesheet?.sha256 === OLD_ASSETS.stylesheet
    && deployment?.iconManifest?.sha256 === OLD_ASSETS.iconManifest
    && deployment?.index?.hashMatches === false
    && deployment?.bundle?.hashMatches === false
    && deployment?.stylesheet?.hashMatches === false
    && deployment?.iconManifest?.hashMatches === false
    && deployment?.bundle?.forbiddenRefreshMarkers?.['refresh-repository-action'] > 0
    && deployment?.bundle?.forbiddenRefreshMarkers?.['forge-refresh'] > 0, 'RED_OLD_V3_ASSETS');
  validateRemoteBoundary(report, findings);
  validateSecurity(report, findings);
  add(findings, report.counts?.screenshots === 15
    && report.artifacts?.every((artifact) => artifact.file.startsWith('v8-no-login-red-')), 'RED_SCREENSHOTS');
  add(findings, report.datasetRecordingRequested === false
    && report.datasetWriterStatus === 'NOT_APPLICABLE_FRONTEND', 'RED_DATASET_BOUNDARY');
  add(findings, collectForbiddenKeys(report).length === 0, 'RED_FORBIDDEN_RAW_KEYS');
  add(findings, !hasSensitiveValue(JSON.stringify(report)), 'RED_SENSITIVE_VALUES');
  return findings;
}

function validateLifecycle(red, green) {
  const findings = [];
  add(findings, Date.parse(red.generatedAt) < Date.parse(green.generatedAt), 'LIFECYCLE_ORDER');
  add(findings, red.sourceRevision?.commit === green.sourceRevision?.commit
    && red.baselineReceiptSha256 === green.baselineReceiptSha256, 'LIFECYCLE_AUTHORITY_STABLE');
  add(findings, red.noLoginBoundaryEvidence?.deployment?.index?.sha256 === OLD_ASSETS.index
    && green.noLoginBoundaryEvidence?.deployment?.index?.sha256
      === green.noLoginBoundaryEvidence?.deployment?.index?.expectedSha256
    && red.noLoginBoundaryEvidence.deployment.index.sha256
      !== green.noLoginBoundaryEvidence.deployment.index.sha256, 'LIFECYCLE_ASSET_TRANSITION');
  add(findings, red.outcome === 'RED' && green.outcome === 'GREEN', 'LIFECYCLE_RED_GREEN');
  add(findings, red.noLoginBoundaryEvidence?.browserRequestAndResponseAudit?.passed
    && green.noLoginBoundaryEvidence?.browserRequestAndResponseAudit?.passed, 'LIFECYCLE_SECURITY_STABLE');
  return findings;
}

async function validateArtifacts(report, root, prefix) {
  const findings = [];
  const artifacts = report.artifacts ?? [];
  add(findings, artifacts.length === 15, `${prefix}_ARTIFACT_COUNT`);
  add(findings, new Set(artifacts.map((artifact) => artifact.file)).size === 15, `${prefix}_ARTIFACT_UNIQUE`);
  for (const artifact of artifacts) {
    const bytes = await readFile(resolve(root, artifact.file));
    const dimensions = pngDimensions(bytes);
    add(findings, sha256(bytes) === artifact.sha256, `${prefix}_ARTIFACT_HASH:${artifact.file}`);
    add(findings, bytes.length === artifact.bytes, `${prefix}_ARTIFACT_BYTES:${artifact.file}`);
    add(findings, dimensions?.width === artifact.image?.width
      && dimensions?.height === artifact.image?.height
      && dimensions?.width === artifact.viewport?.width
      && dimensions?.height === artifact.viewport?.height, `${prefix}_ARTIFACT_DIMENSIONS:${artifact.file}`);
  }
  return findings;
}

function runNegativeSelfTests(green, red) {
  const cases = [];
  const rejected = (name, base, mutate, validator) => {
    const candidate = clone(base);
    mutate(candidate);
    const findings = validator(candidate);
    if (findings.length === 0) throw new Error(`Negative validator self-test was admitted: ${name}`);
    cases.push({ name, result: 'REJECTED_AS_EXPECTED', findingCount: findings.length, firstFinding: findings[0] });
  };
  rejected('green-outcome-downgrade', green, (value) => { value.outcome = 'RED'; }, validateGreenModel);
  rejected('authorization-header-observed', green, (value) => {
    value.noLoginBoundaryEvidence.browserRequestAndResponseAudit.authorizationHeaderRequestCount = 1;
  }, validateGreenModel);
  rejected('mutation-request-observed', green, (value) => {
    value.noLoginBoundaryEvidence.mutationApiRequests.push({ method: 'POST', url: '/api/repositories' });
  }, validateGreenModel);
  rejected('credential-snapshot-removed', green, (value) => {
    value.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.pop();
  }, validateGreenModel);
  rejected('credential-snapshot-reordered', green, (value) => {
    value.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.reverse();
  }, validateGreenModel);
  rejected('desktop-width-drift', green, (value) => {
    value.v8Evidence.desktop1440x900Surface.geometry.workspaceWidth = 1078;
  }, validateGreenModel);
  rejected('planned-control-made-interactive', green, (value) => {
    value.v8Evidence.desktop1440x900Surface.planned[0].interactiveDescendantCount = 1;
  }, validateGreenModel);
  rejected('refresh-marker-reintroduced', green, (value) => {
    value.v8Evidence.deployment.bundle.forbiddenRefreshMarkers['forge-refresh'] = 1;
  }, validateGreenModel);
  rejected('mobile-overflow-unlabelled', green, (value) => {
    value.v8Evidence.mobile390x844Surface.mobile.overflowLabels = [];
  }, validateGreenModel);
  rejected('unexpected-console-error', green, (value) => {
    value.noLoginBoundaryEvidence.consoleAndPageErrors.unexpected.push({ kind: 'console-error' });
  }, validateGreenModel);
  rejected('expected-stale-probe-console-event-removed', green, (value) => {
    value.noLoginBoundaryEvidence.consoleAndPageErrors.expectedStaleProbe = [];
  }, validateGreenModel);
  rejected('rollback-missing', green, (value) => {
    value.observedRemoteRuntimeBoundary.rollbackDirectory = null;
  }, validateGreenModel);
  rejected('red-falsely-promoted', red, (value) => {
    value.status = 'validated';
    value.outcome = 'GREEN';
  }, validateRedModel);
  rejected('red-old-asset-proof-removed', red, (value) => {
    value.noLoginBoundaryEvidence.deployment.index.sha256 = value.noLoginBoundaryEvidence.deployment.index.expectedSha256;
  }, validateRedModel);
  return cases;
}

const [
  greenBytes,
  redBytes,
  harnessBytes,
  deploymentManifestBytes,
  remoteStageCommandBytes,
  remoteAtomicReplaceCommandBytes,
] = await Promise.all([
  readFile(greenReportPath),
  readFile(redReportPath),
  readFile(harnessPath),
  readFile(deploymentManifestPath),
  readFile(remoteStageCommandPath),
  readFile(remoteAtomicReplaceCommandPath),
]);
const green = JSON.parse(greenBytes);
const red = JSON.parse(redBytes);
const deploymentManifest = JSON.parse(deploymentManifestBytes);
const generatedAt = immutableEvidenceTimestamp(green);
const greenFindings = validateGreenModel(green);
const redFindings = validateRedModel(red);
const lifecycleFindings = validateLifecycle(red, green);
const [greenArtifactFindings, redArtifactFindings] = await Promise.all([
  validateArtifacts(green, greenRoot, 'GREEN'),
  validateArtifacts(red, redRoot, 'RED'),
]);
const integrityFindings = [];
add(integrityFindings, green.harnessSource?.sha256 === sha256(harnessBytes), 'INTEGRITY_GREEN_HARNESS_HASH');
add(integrityFindings, deploymentManifest.baselineId === BASELINE_ID
  && deploymentManifest.baselineReceiptSha256 === BASELINE_SHA256
  && deploymentManifest.fileCount === 20
  && deploymentManifest.credentialHygiene?.findingCount === 0
  && deploymentManifest.pathHygiene?.symlinkCount === 0, 'INTEGRITY_DEPLOYMENT_MANIFEST');
add(integrityFindings, green.noLoginBoundaryEvidence?.deployment?.index?.sha256
  === deploymentManifest.index?.sha256
  && green.noLoginBoundaryEvidence?.deployment?.bundle?.sha256
    === deploymentManifest.contentHashedEntries?.javascript?.sha256
  && green.noLoginBoundaryEvidence?.deployment?.stylesheet?.sha256
    === deploymentManifest.contentHashedEntries?.stylesheet?.sha256
  && green.noLoginBoundaryEvidence?.deployment?.iconManifest?.sha256
    === deploymentManifest.iconManifest?.sha256, 'INTEGRITY_SERVED_LOCAL_HASHES');
const deploymentCommandEvidence = `${remoteStageCommandBytes.toString('utf8')}\n${remoteAtomicReplaceCommandBytes.toString('utf8')}`;
const deploymentCommandsTargetedBackend = /magrathea-git-reqweb020-final|backendPublishedPort|\b8082\b/iu
  .test(deploymentCommandEvidence);
add(integrityFindings, deploymentCommandsTargetedBackend === false
  && deploymentCommandEvidence.includes('/home/pop/magrathea-spa-visual/.staging-')
  && deploymentCommandEvidence.includes('/home/pop/magrathea-spa-visual/.rollback-'),
'INTEGRITY_BACKEND_OUT_OF_DEPLOYMENT_COMMAND_SCOPE');
const selfTestCases = runNegativeSelfTests(green, red);
const allFindings = [
  ...greenFindings,
  ...redFindings,
  ...lifecycleFindings,
  ...greenArtifactFindings,
  ...redArtifactFindings,
  ...integrityFindings,
];
if (allFindings.length > 0) {
  throw new Error(`REPORT_VALIDATION_FAILED ${allFindings.join(',')}`);
}

const selfTest = {
  schema: 'req-web-003-v8-validator-self-test-v1',
  status: 'PASS',
  generatedAt,
  caseCount: selfTestCases.length,
  cases: selfTestCases,
};
await writeFile(selfTestPath, `${JSON.stringify(selfTest, null, 2)}\n`);
const validation = {
  schema: 'req-web-003-v8-report-validation-v1',
  status: 'PASS',
  generatedAt,
  baselineId: BASELINE_ID,
  greenReportSha256: sha256(greenBytes),
  redReportSha256: sha256(redBytes),
  harnessSha256: sha256(harnessBytes),
  deploymentManifestSha256: sha256(deploymentManifestBytes),
  greenAssertionCount: green.counts.assertions,
  redAssertionCount: red.counts.assertions,
  greenScreenshotCount: green.artifacts.length,
  redScreenshotCount: red.artifacts.length,
  negativeSelfTestCount: selfTestCases.length,
  lifecycleChecks: 5,
  consolePageEvidence: {
    wording: 'zero unexpected console/page errors',
    unexpectedCount: green.noLoginBoundaryEvidence.consoleAndPageErrors.unexpected.length,
    expectedStaleRepositoryProbe404Count: green.noLoginBoundaryEvidence.consoleAndPageErrors.expectedStaleProbe.length,
    expectedEventIsJourneyFailure: false,
  },
  backendEvidenceBoundary: {
    currentContainerName: green.observedRemoteRuntimeBoundary.backendContainerName,
    currentPublishedPort: green.observedRemoteRuntimeBoundary.backendPublishedPort,
    deploymentCommandsTargetedBackend,
    preDeployFullContainerIdCaptured: false,
    prePostIdentityClaimed: false,
  },
  exactCodeCaptures: EXACT_CODE_CAPTURES.map(([file, width, height]) => ({ file, width, height })),
};
for (const [file, width, height] of EXACT_CODE_CAPTURES) {
  const artifact = green.artifacts.find((candidate) => candidate.file === file);
  if (artifact == null || artifact.image.width !== width || artifact.image.height !== height) {
    throw new Error(`Exact Code capture is absent or has wrong dimensions: ${file}`);
  }
}
await writeFile(validationPath, `${JSON.stringify(validation, null, 2)}\n`);
console.log(`REPORT_VALIDATION_PASS green=${green.counts.assertions}/${green.counts.assertions} red=${red.passedChecks}/${red.counts.assertions}`);
console.log(`LIFECYCLE_VALIDATION_PASS red=${red.outcome} green=${green.outcome}`);
console.log(`NEGATIVE_SELF_TESTS_PASS cases=${selfTestCases.length}`);
console.log('CONSOLE_PAGE_AUDIT_PASS zero unexpected console/page errors expectedStaleRepositoryProbe404=1 journeyFailures=0');
console.log('BACKEND_EVIDENCE_BOUNDARY_PASS currentName=magrathea-git-reqweb020-final currentPort=8082 deploymentCommandsTargetedBackend=0 preDeployFullIdCaptured=0 prePostIdentityClaimed=0');
console.log(`SCREENSHOT_INTEGRITY_PASS green=${green.artifacts.length} red=${red.artifacts.length}`);
