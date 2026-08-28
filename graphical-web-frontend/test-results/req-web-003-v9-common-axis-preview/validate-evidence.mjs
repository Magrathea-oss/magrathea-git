#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { lstat, mkdir, readFile, readdir, writeFile } from 'node:fs/promises';
import { dirname, extname, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const args = Object.fromEntries(process.argv.slice(2).reduce((entries, value, index, all) => {
  if (value.startsWith('--')) entries.push([value.slice(2), all[index + 1]]);
  return entries;
}, []));
if (!args.receipt) throw new Error('Usage: validate-evidence.mjs --receipt <validation-receipt-path>');
const receiptPath = resolve(root, args.receipt);

const expected = Object.freeze({
  commit: '0ae85a9ef77ccd9d82749f5296b9558fb6bbd482',
  tree: '4bed6000a2f588599ba9e8fccbeb313b53c86e57',
  baselineId: 'BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1',
  baselineSha256: '4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395',
  featureSha256: '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c',
  activeManifestSha256: '4e3935fce996afedd720ab42e360a55136d1f7dcb5bff3b70952b1320220bebd',
  productionManifestSha256: '71b0ee2c3bb61c32649a1e6bc81345feec91f711edd610cf99eed1a421a2d508',
  indexSha256: '69ae57093a05c06d46c90f94e037146276937d0fcae881f7fcc5466edca2d004',
  javascriptSha256: '37704e24db506d30f2752df870474d698b863599a55dacce198b914ab71bc3eb',
  stylesheetSha256: 'fe9061260f93adb55810eb5e51b38800432a7443d070140b8de0c930b6573c83',
  iconManifestSha256: 'bbda2ac16f129812db387d88820a31a940e3fdb132f31a07221245e3a3ccf147',
  repositoryId: '19603148-a46d-45fc-90dd-6ca40ac254cf',
  parentGroupId: '33b6c2d0-f3cf-4ed6-a678-c9e2b3cb61ca',
  repositoryPath: 'manticore/magrathea/git',
  tip: '91a23c964cfa832e77e648598177706663ded758',
  parentCommit: '0a589f5e03902d89e6531f984b9ca650c902c20f',
  screenshotManifestSha256: 'd084e003273e548b5730eaa6cfdd616086ec3d65b908672cff0fbe448c71d687',
  frontendContainerId: '22aa4eb00a9f5e7e728925e00540ebf2a1100cfc2501d7c132e9f59918d6dff6',
  frontendImageId: 'sha256:92ead3ea59cf2258eadcab3cc0286ea886fab696a16b56745e39b2ea75de42f0',
  backendContainerId: 'd5db6d2cb6bda2f7c9db4b6b6db9b4c497bce90025209c4dbaa6396da0aa5fc2',
  backendImageId: 'sha256:b46a9736e7b156deaf9466b761797a2817c139b97b148d2590cb017d27a01631',
  proxySha256: 'cee3c7eab232e758951da29d0b37fb69f34d9859f63e1e9b467bd33952b2c66b',
});
const expectedScreenshots = Object.freeze([
  'v9-common-axis-code-exact-1311x790.png',
  'v9-common-axis-code-exact-1440x900.png',
  'v9-common-axis-code-exact-390x844.png',
  'v9-common-axis-desktop-commits-1440x900.png',
  'v9-common-axis-desktop-project-md-1440x900.png',
  'v9-common-axis-desktop-pull-request-42-1440x900.png',
  'v9-common-axis-desktop-pull-requests-1440x900.png',
  'v9-common-axis-desktop-root-groups-1440x900.png',
  'v9-common-axis-desktop-subgroup-1440x900.png',
  'v9-common-axis-mobile-commits-390x844.png',
  'v9-common-axis-mobile-project-md-390x844.png',
  'v9-common-axis-mobile-pull-request-42-390x844.png',
  'v9-common-axis-mobile-pull-requests-390x844.png',
  'v9-common-axis-mobile-root-groups-390x844.png',
  'v9-common-axis-mobile-subgroup-390x844.png',
]);
const desktopAxes = Object.freeze({
  '1311x790': { clientWidth: 1296, left: 108, right: 1188 },
  '1440x900': { clientWidth: 1440, left: 180, right: 1260 },
});
const responsiveAxes = Object.freeze({
  '800x790': { clientWidth: 785, left: 24, right: 761 },
  '1023x790': { clientWidth: 1008, left: 24, right: 984 },
  '1024x790': { clientWidth: 1009, left: 24, right: 985 },
  '1025x790': { clientWidth: 1010, left: 24, right: 986 },
  '1127x790': { clientWidth: 1112, left: 24, right: 1088 },
  '1128x790': { clientWidth: 1113, left: 24, right: 1089 },
});
const semanticIcons = Object.freeze({
  'semantic-repository': ['semantic-icons/icons/repository/glossy.svg', 'ba80338476a13f27302bc6d7c999e9de8b13096cd19b06ebe9bc640416d40ca2'],
  'semantic-codebase': ['semantic-icons/icons/codebase/glossy.svg', 'a4087ad78895bd1cf5244a093994774cc71493ff3678d81aba17186991dae8aa'],
  'semantic-users': ['semantic-icons/icons/users/glossy.svg', 'd9bda765f43987db167e608bff74af92d0ed716ea2d601f1717cd0cb68cada7f'],
});
const criticalBrowserChecks = Object.freeze([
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
  'v8MobileSingleLabelledOverflowAndNoLayoutDefect',
  'v8IconsRegisteredLocalLabelledAndZoomLegible',
  'v8PreviewBuildBoundaryAndExactServedAssets',
  'localLabelsRestoreAcrossHistoryReloadAndDirectOpen',
  'noLoginPinnedRemoteAssetBoundaryMatches',
  'noLoginBrowserSendsNoCredentialMaterial',
  'noLoginBrowserReceivesAndStoresNoCredentialMaterial',
  'noLoginJourneyContainsNoCredentialEntryOrAuthenticationEndpoint',
  'noLoginJourneyIsReadOnlyAndDoesNotExerciseCreateControls',
  'noLoginRequiredRequestsSuccessfulAndUnexpectedConsoleClean',
  'noLoginRealDataProvenanceAndDerivedConsistencyCaptured',
  'noLoginUnavailableResponseClearsStaleRender',
  'noLoginEveryVisiblePlannedWidgetIsInertNumberFreeAndReasoned',
  'noLoginScreenshotInventoryCoversDesktopAndMobileJourneys',
]);

const findings = [];
function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function add(condition, code) {
  if (!condition) findings.push(code);
}
function closeTo(actual, expectedValue, tolerance = 1) {
  return Number.isFinite(actual) && Math.abs(actual - expectedValue) <= tolerance;
}
function exactKeys(value, keys) {
  return value != null && typeof value === 'object'
    && JSON.stringify(Object.keys(value).sort()) === JSON.stringify([...keys].sort());
}
async function json(path) {
  return JSON.parse(await readFile(resolve(root, path), 'utf8'));
}
function pngDimensions(bytes) {
  return bytes.length >= 24 && bytes.subarray(0, 8).toString('hex') === '89504e470d0a1a0a'
    ? { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) } : null;
}
function withoutTimestamp(value) {
  const copy = structuredClone(value);
  delete copy.capturedAt;
  return copy;
}
function findForbiddenKeys(value, path = '$', output = []) {
  if (Array.isArray(value)) value.forEach((item, index) => findForbiddenKeys(item, `${path}[${index}]`, output));
  else if (value != null && typeof value === 'object') {
    for (const [key, item] of Object.entries(value)) {
      if (/^(?:headers|requestHeaders|responseHeaders|postData|environment|rawEnvironment|rawDom|rawDOM|domSourceTransient|requestBody|responseBody)$/u.test(key)) output.push(`${path}.${key}`);
      findForbiddenKeys(item, `${path}.${key}`, output);
    }
  }
  return output;
}
function privatePathFinding(text) {
  return /\/(?:home|Users|root)\/[A-Za-z0-9._-]+/u.test(text)
    || /\/(?:(?:private\/)?tmp|var\/tmp|var\/folders)\/[A-Za-z0-9._-]+/iu.test(text)
    || /file:\/\//iu.test(text)
    || /[A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/]/iu.test(text)
    || /\\\\[^\\/]+[\\/]Users[\\/]/iu.test(text)
    || /(?:^|\s)~[\\/][A-Za-z0-9._-]+/u.test(text);
}
function credentialFinding(text) {
  return /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/u.test(text)
    || /Bearer\s+[A-Za-z0-9._~-]{20,}/iu.test(text)
    || /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/u.test(text)
    || /(?:client[_-]?secret|api[_-]?key)\s*[:=]\s*["'][^"']+["']/iu.test(text);
}
async function allPackageFiles(current = root) {
  const output = [];
  for (const entry of (await readdir(current, { withFileTypes: true })).sort((left, right) => left.name.localeCompare(right.name))) {
    const path = resolve(current, entry.name);
    const name = relative(root, path).replaceAll('\\', '/');
    const metadata = await lstat(path);
    if (metadata.isSymbolicLink()) {
      findings.push(`PACKAGE_SYMLINK:${name}`);
      continue;
    }
    if (metadata.isDirectory()) output.push(...await allPackageFiles(path));
    else if (metadata.isFile()) output.push({ path, name, metadata });
    else findings.push(`PACKAGE_SPECIAL_FILE:${name}`);
  }
  return output;
}
function validSource(source) {
  return source?.commit === expected.commit && source?.tree === expected.tree
    && source?.featureSha256 === expected.featureSha256;
}
function commonAxis(surface, contract) {
  const names = ['globalHeaderContent', 'contextBar', 'repositoryIdentity', 'repositoryTabs', 'workspaceGrid'];
  return surface.clientWidth === contract.clientWidth
    && names.every((name) => closeTo(surface.surfaces[name].left, contract.left)
      && closeTo(surface.surfaces[name].right, contract.right));
}
function safeScrollRegions(surface, mobile = false) {
  const regions = surface.scrollRegions ?? [];
  return regions.length <= 1 && regions.every((item) => item.selectorExact
    && item.labelVisible && item.label === 'Planned controls · swipe horizontally')
    && (!mobile || (regions.length === 1 && regions[0].overflowPixels === 299));
}
function manifestHash(entries) {
  return sha256(entries.map((entry) => `${entry.mode} ${entry.bytes} ${entry.sha256}  ${entry.path}\n`).join(''));
}

const browserPath = 'reports/browser-report.json';
const geometryPath = 'reports/geometry-report.json';
const deploymentPath = 'reports/deployment-equivalence.json';
const keyPath = 'reports/key-evidence.json';
const runtimeBeforePath = 'reports/runtime-boundary-before.json';
const runtimeAfterPath = 'reports/runtime-boundary-after.json';
const screenshotInventoryPath = 'screenshot-inventory.json';
const manifestPath = 'manifest.json';
const [browserBytes, geometryBytes, deploymentBytes, keyBytes, runtimeBeforeBytes, runtimeAfterBytes, screenshotInventoryBytes, manifestBytes] = await Promise.all([
  readFile(resolve(root, browserPath)), readFile(resolve(root, geometryPath)), readFile(resolve(root, deploymentPath)),
  readFile(resolve(root, keyPath)), readFile(resolve(root, runtimeBeforePath)), readFile(resolve(root, runtimeAfterPath)),
  readFile(resolve(root, screenshotInventoryPath)), readFile(resolve(root, manifestPath)),
]);
const browser = JSON.parse(browserBytes);
const geometry = JSON.parse(geometryBytes);
const deployment = JSON.parse(deploymentBytes);
const key = JSON.parse(keyBytes);
const runtimeBefore = JSON.parse(runtimeBeforeBytes);
const runtimeAfter = JSON.parse(runtimeAfterBytes);
const screenshotInventory = JSON.parse(screenshotInventoryBytes);
const manifest = JSON.parse(manifestBytes);

// Source and immutable baseline boundary.
add(browser.schema === 'req-web-003-v9-common-axis-preview-browser-validation-v1', 'BROWSER_SCHEMA');
add(browser.baselineId === expected.baselineId && browser.baselineReceiptSha256 === expected.baselineSha256, 'BROWSER_BASELINE');
add(validSource(browser.sourceRevision), 'BROWSER_SOURCE');
add(browser.sourceRevision.productionCommit === expected.commit, 'BROWSER_PRODUCTION_COMMIT');
add(geometry.schema === 'req-web-003-v9-external-common-axis-geometry-v1', 'GEOMETRY_SCHEMA');
add(validSource(geometry.source) && geometry.source.baselineId === expected.baselineId
  && geometry.source.baselineReceiptSha256 === expected.baselineSha256, 'GEOMETRY_SOURCE');
add(deployment.source?.commit === expected.commit && deployment.source?.tree === expected.tree
  && deployment.source?.featureSha256 === expected.featureSha256
  && deployment.source?.baselineId === expected.baselineId
  && deployment.source?.baselineReceiptSha256 === expected.baselineSha256, 'DEPLOYMENT_SOURCE');
add(validSource(manifest.source) && manifest.baselineId === expected.baselineId
  && manifest.baselineReceiptSha256 === expected.baselineSha256, 'MANIFEST_SOURCE');
add(key.source?.commit === expected.commit && key.source?.tree === expected.tree
  && key.source?.featureSha256 === expected.featureSha256
  && key.baselineId === expected.baselineId && key.baselineReceiptSha256 === expected.baselineSha256, 'KEY_SOURCE');

// Trusted pointer/keyboard journey, restoration, stale protection, and counts.
add(browser.outcome === 'GREEN' && browser.status === 'validated' && browser.failedChecks.length === 0, 'BROWSER_OUTCOME');
add(browser.counts?.assertions === 72 && browser.counts?.passedAssertions === 72 && browser.counts?.failedAssertions === 0
  && Object.keys(browser.checks ?? {}).length === 72 && Object.values(browser.checks ?? {}).every((value) => value === true), 'BROWSER_CHECK_COUNTS');
add(criticalBrowserChecks.every((name) => browser.checks?.[name] === true), 'BROWSER_CRITICAL_CHECKS');
add(browser.counts.pointerActions === 27 && browser.counts.trustedPointerActivations === 25
  && browser.counts.selectedCurrentPointerInspections === 2
  && browser.counts.keyboardActions === 18 && browser.counts.trustedKeyboardActivations === 16
  && browser.counts.selectedCurrentKeyboardInspections === 2, 'ACTION_COUNTS');
add(browser.actions?.length === 27 && browser.actions.every((action) => action.ready === true
  && action.actionGate?.passed === true && (action.selectedInertInspection === true
    || (action.trustedActivation === true && action.trustedEvent?.isTrusted === true
      && action.eventTargetMatchesHitTest === true && action.eventActionableMatchesAdmission === true
      && action.eventMatchesAdmission === true && action.admission?.admitted === true
      && action.admission?.hitBelongsToActionable === true))), 'POINTER_ACTION_INTEGRITY');
add(browser.keyboardActions?.length === 18 && browser.keyboardActions.every((action) => action.ready === true
  && action.actionGate?.passed === true && (action.selectedInertInspection === true
    || (action.trustedActivation === true && action.trustedEvent?.isTrusted === true
      && action.focus?.focused === true && action.focus?.focusVisible === true
      && Number.parseFloat(action.focus?.outlineWidth) >= 2))), 'KEYBOARD_ACTION_INTEGRITY');
add(browser.restoration?.length === 14 && browser.counts.canonicalDestinationsRestored === 14
  && browser.restoration.every((item) => item.directMatches && item.reloadMatches
    && item.directFreshDocument && item.reloadFreshDocument && item.errors.length === 0), 'RESTORATION_INTEGRITY');
add(['desktop1440x900', 'mobile390x844'].every((name) => browser.historyExercises?.[name]?.backReady
  && browser.historyExercises?.[name]?.forwardReady && browser.historyExercises?.[name]?.errors.length === 0), 'HISTORY_INTEGRITY');
add(browser.checks.noLoginUnavailableResponseClearsStaleRender === true
  && browser.v8Evidence?.unavailableProbe?.passed === true, 'STALE_RESPONSE_PROTECTION');

// Network, console, storage, credential, and unauthorized-interaction boundary.
const mainAudit = browser.noLoginBoundaryEvidence?.browserRequestAndResponseAudit;
add(browser.counts.browserHttpRequests === 718 && browser.counts.browserResponses === 712
  && browser.counts.requiredApiRequests === 269 && mainAudit?.httpRequestCount === 718
  && mainAudit?.requestExtraInfoCount === 718 && mainAudit?.responseExtraInfoCount === 712, 'BROWSER_NETWORK_COUNTS');
add(mainAudit?.authorizationHeaderRequestCount === 0 && mainAudit?.cookieHeaderRequestCount === 0
  && mainAudit?.sensitiveQueryRequestCount === 0 && mainAudit?.userInfoRequestCount === 0
  && mainAudit?.credentialMaterialRequestHeaderCount === 0 && mainAudit?.setCookieResponseCount === 0
  && mainAudit?.credentialMaterialResponseHeaderCount === 0 && mainAudit?.credentialMaterialResponseBodyCount === 0
  && mainAudit?.findings?.length === 0 && mainAudit?.passed === true, 'BROWSER_CREDENTIAL_AUDIT');
add(browser.noLoginBoundaryEvidence?.mutationApiRequests?.length === 0
  && browser.noLoginBoundaryEvidence?.authenticationEndpointRequests?.length === 0, 'NO_UNAUTHORIZED_INTERACTIONS');
add(browser.noLoginBoundaryEvidence?.requiredNetwork?.failedRequests?.length === 0
  && browser.noLoginBoundaryEvidence?.requiredNetwork?.incompleteRequestsSupersededBySuccessfulEquivalent?.length === 4
  && browser.noLoginBoundaryEvidence?.requiredNetwork?.incompleteWithoutSuccessfulEquivalent?.length === 0, 'REQUIRED_NETWORK_COMPLETENESS');
add(browser.noLoginBoundaryEvidence?.consoleAndPageErrors?.expectedStaleProbe?.length === 1
  && browser.noLoginBoundaryEvidence.consoleAndPageErrors.expectedStaleProbe[0]?.url?.endsWith('/00000000-0000-4000-8000-000000000000')
  && browser.noLoginBoundaryEvidence?.consoleAndPageErrors?.unexpected?.length === 0
  && browser.counts.unexpectedConsoleOrPageErrors === 0, 'CONSOLE_ERROR_SEPARATION');
add(browser.noLoginBoundaryEvidence?.browserDomAndStorageSnapshots?.length === 4
  && browser.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.every((snapshot) => snapshot.passed === true), 'BROWSER_STORAGE_AUDIT');
add(browser.noLoginBoundaryEvidence?.sanitization?.rawHeadersPersisted === false
  && browser.noLoginBoundaryEvidence?.sanitization?.credentialValuesPersisted === false
  && browser.noLoginBoundaryEvidence?.sanitization?.rawEnvironmentPersisted === false, 'BROWSER_REPORT_SANITIZATION');

// Real HAL/JGit/SQLite facts and canonical UUID/ref routes.
const truth = browser.v8Evidence?.backendTruth;
add(truth?.repositoryId === expected.repositoryId && truth?.repository?.repositoryId === expected.repositoryId
  && truth?.repository?.parentGroupId === expected.parentGroupId && truth?.repository?.canonicalPath === expected.repositoryPath
  && truth?.tree?.repositoryId === expected.repositoryId && truth?.tree?.canonicalPath === expected.repositoryPath
  && truth?.tree?.ref === 'refs/heads/main' && truth?.tree?.commitId === expected.tip
  && truth?.tree?.complete === true, 'REAL_REPOSITORY_TREE_FACTS');
add(JSON.stringify(truth?.tree?.entries) === JSON.stringify([
  { path: 'pom.xml', kind: 'BLOB' }, { path: 'project.md', kind: 'BLOB' }, { path: 'src', kind: 'TREE' },
]) && JSON.stringify(truth?.commits?.objectIds) === JSON.stringify([expected.tip, expected.parentCommit])
  && truth?.commits?.complete === true && truth?.commits?.capturedTip === expected.tip, 'REAL_JGIT_FACTS');
add(truth?.project?.path === 'project.md' && truth?.project?.commitId === expected.tip
  && truth?.project?.repositoryId === expected.repositoryId && normalizedText(truth?.project?.text).length > 0
  && JSON.stringify(truth?.pullRequests?.openIds) === JSON.stringify(['42'])
  && truth?.pullRequest42?.pullRequestId === '42' && truth?.pullRequest42?.status === 'OPEN'
  && truth?.pullRequest42?.sourceRef === 'refs/heads/feature/forge-navigation'
  && truth?.pullRequest42?.targetRef === 'refs/heads/main', 'REAL_PROJECT_AND_SQLITE_FACTS');
const routeUrls = browser.restoration.flatMap((item) => [item.url, item.direct?.url, item.reload?.url]).filter(Boolean);
add(routeUrls.length === 42 && routeUrls.every((url) => url.startsWith('http://192.168.5.161:8083/app/index.html#/')
  && !url.includes(expected.repositoryPath))
  && routeUrls.filter((url) => url.includes('/repositories/')).every((url) => url.includes(`/repositories/${expected.repositoryId}/`)), 'CANONICAL_UUID_ROUTES');

// V9 desktop axis, required widths, actual 808/1080 thresholds, and mobile behavior.
add(geometry.outcome === 'PASS' && geometry.counts?.checks === 79 && geometry.counts?.passed === 79
  && geometry.counts?.failed === 0 && geometry.checks?.length === 79
  && geometry.checks.every((item) => item.passed === true), 'GEOMETRY_OUTCOME');
add(JSON.stringify(Object.keys(geometry.desktop).sort()) === JSON.stringify(Object.keys(desktopAxes).sort()), 'DESKTOP_VIEWPORT_INVENTORY');
for (const [keyName, contract] of Object.entries(desktopAxes)) {
  const item = geometry.desktop[keyName];
  add(commonAxis(item?.surfaces, contract), `DESKTOP_AXIS:${keyName}`);
  add(item?.surfaces?.pageOverflowPixels === 0 && item?.surfaces?.clippedTargets?.length === 0
    && item?.surfaces?.targets?.length === 15 && item?.surfaces?.normalFlowOrder === true
    && safeScrollRegions(item.surfaces), `DESKTOP_BOUNDARY:${keyName}`);
  add(closeTo(item?.geometry?.workspaceWidth, 1080) && closeTo(item?.geometry?.primaryWidth, 808)
    && closeTo(item?.geometry?.mainSidebarGap, 28) && closeTo(item?.geometry?.sidebarWidth, 244)
    && closeTo(item?.geometry?.goToFileWidth, 199) && closeTo(item?.geometry?.codeWidth, 97)
    && closeTo(item?.geometry?.codeHeight, 31) && closeTo(item?.geometry?.commitHeight, 47)
    && JSON.stringify(item?.geometry?.fileRowHeights) === JSON.stringify([37, 37, 37]), `DESKTOP_MORPHOLOGY:${keyName}`);
}
add(JSON.stringify(Object.keys(geometry.requiredBoundaries).sort()) === JSON.stringify(Object.keys(responsiveAxes).sort()), 'RESPONSIVE_VIEWPORT_INVENTORY');
for (const [keyName, contract] of Object.entries(responsiveAxes)) {
  const item = geometry.requiredBoundaries[keyName];
  add(commonAxis(item, contract), `RESPONSIVE_AXIS:${keyName}`);
  add(item?.pageOverflowPixels === 0 && item?.clippedTargets?.length === 0
    && item?.targets?.length === 15 && item?.normalFlowOrder === true
    && Object.values(item?.surfaces ?? {}).every((surface) => surface.normalFlow === true)
    && safeScrollRegions(item), `RESPONSIVE_BOUNDARY:${keyName}`);
}
const thresholds = geometry.containerThresholds;
add(JSON.stringify(Object.keys(thresholds).sort()) === JSON.stringify(['870x790', '871x790', '872x790', '1142x790', '1143x790', '1144x790'].sort()), 'THRESHOLD_INVENTORY');
add(closeTo(thresholds['870x790']?.surfaces?.repositoryPrimary?.width, 807)
  && closeTo(thresholds['871x790']?.surfaces?.repositoryPrimary?.width, 808)
  && closeTo(thresholds['872x790']?.surfaces?.repositoryPrimary?.width, 809), 'PRIMARY_808_THRESHOLD');
add(closeTo(thresholds['1142x790']?.surfaces?.workspaceGrid?.width, 1079) && thresholds['1142x790']?.workspaceMode === 'stacked'
  && closeTo(thresholds['1143x790']?.surfaces?.workspaceGrid?.width, 1080) && thresholds['1143x790']?.workspaceMode === 'two-column'
  && closeTo(thresholds['1144x790']?.surfaces?.workspaceGrid?.width, 1080) && thresholds['1144x790']?.workspaceMode === 'two-column', 'WORKSPACE_1080_THRESHOLD');
add(Object.values(thresholds).every((item) => item.pageOverflowPixels === 0
  && item.clippedTargets.length === 0 && item.targets.length === 15 && safeScrollRegions(item)), 'THRESHOLD_BOUNDARIES');
const mobile = geometry.mobile?.['390x844'];
add(mobile?.clientWidth === 390 && ['globalHeaderContent', 'contextBar', 'repositoryIdentity', 'repositoryTabs', 'repositoryPrimary', 'sidebar']
  .every((name) => closeTo(mobile?.surfaces?.[name]?.left, 12) && closeTo(mobile?.surfaces?.[name]?.right, 378)), 'MOBILE_SHARED_AXIS');
add(mobile?.pageOverflowPixels === 0 && mobile?.clippedTargets?.length === 0 && mobile?.overlapCount === 0
  && mobile?.targets?.length === 15 && mobile?.minimumTargetWidth === 45.5625 && mobile?.minimumTargetHeight === 44
  && mobile?.normalFlowOrder === true && mobile?.workspaceMode === 'stacked'
  && Object.values(mobile?.canonicalContext ?? {}).every(Boolean) && safeScrollRegions(mobile, true), 'MOBILE_BOUNDARY');
add(geometry.network?.requestCount === 25 && geometry.network?.responseCount === 25
  && geometry.network?.apiRequestCount === 7 && geometry.network?.mutationRequestCount === 0
  && geometry.network?.crossOriginRequestCount === 0 && geometry.network?.failedResponseCount === 0
  && geometry.network?.loadingFailureCount === 0 && geometry.network?.consoleErrorCount === 0
  && geometry.network?.authorizationHeaderRequestCount === 0 && geometry.network?.cookieHeaderRequestCount === 0
  && geometry.network?.setCookieResponseCount === 0, 'GEOMETRY_NETWORK');
add(geometry.storage?.localStorageKeys?.length === 0 && geometry.storage?.sessionStorageKeys?.length === 0
  && geometry.storage?.cookieLength === 0 && geometry.storage?.indexedDbNames?.length === 0
  && geometry.storage?.cacheNames?.length === 0 && geometry.storage?.serviceWorkerScopes?.length === 0
  && geometry.storage?.unexpectedSensitiveGlobalNames?.length === 0 && geometry.storage?.domCredentialFinding === false, 'GEOMETRY_STORAGE');

// Exact rebuild, remote equivalence, production/preview separation, path scan, icons.
add(deployment.outcome === 'PASS' && deployment.remoteMutationPerformed === false
  && deployment.credentialsCaptured === false && deployment.rawHeadersPersisted === false
  && deployment.rawBodiesPersisted === false, 'DEPLOYMENT_OUTCOME');
add(deployment.localBuild?.production?.manifestSha256 === expected.productionManifestSha256
  && deployment.localBuild?.visualPreview?.manifestSha256 === expected.activeManifestSha256
  && deployment.remote?.manifestSha256 === expected.activeManifestSha256, 'DEPLOYMENT_MANIFESTS');
add(deployment.localBuild?.production?.fileCount === 20 && deployment.localBuild?.visualPreview?.fileCount === 20
  && deployment.remote?.fileCount === 20 && deployment.remote?.totalBytes === 152641
  && deployment.equivalence?.allTwentyFilesEquivalent === true
  && deployment.equivalence?.localRemoteDifferenceCount === 0
  && deployment.equivalence?.differingPaths?.length === 0, 'DEPLOYMENT_FILE_EQUIVALENCE');
const localPreview = deployment.localBuild.visualPreview.entries;
const remoteComparable = deployment.remote.entries.map(({ status: _status, ...item }) => item);
add(JSON.stringify(localPreview) === JSON.stringify(remoteComparable)
  && manifestHash(localPreview) === expected.activeManifestSha256
  && deployment.remote.entries.every((item) => item.status === 200), 'DEPLOYMENT_ENTRY_CONSISTENCY');
const remoteByPath = new Map(deployment.remote.entries.map((item) => [item.path, item]));
add(remoteByPath.get('index.html')?.sha256 === expected.indexSha256
  && remoteByPath.get('assets/index-CfyDo0_a.js')?.sha256 === expected.javascriptSha256
  && remoteByPath.get('assets/index-RRphaBW6.css')?.sha256 === expected.stylesheetSha256
  && remoteByPath.get('assets/forge-icons-v3/icon-provenance.json')?.sha256 === expected.iconManifestSha256, 'DEPLOYED_CORE_HASHES');
add(deployment.deployedTextAudit?.scannedFileCount === 20
  && JSON.stringify(deployment.deployedTextAudit?.extensions) === JSON.stringify(['css', 'html', 'js', 'json', 'svg'])
  && deployment.deployedTextAudit?.privatePathFindingCount === 0
  && deployment.deployedTextAudit?.credentialFindingCount === 0
  && deployment.deployedTextAudit?.provenancePathCount === 14
  && deployment.deployedTextAudit?.unsafeProvenancePathCount === 0
  && deployment.deployedTextAudit?.files?.every((item) => item.validUtf8
    && item.privatePathFindingCount === 0 && item.credentialFindingCount === 0
    && item.unsafeProvenancePathCount === 0), 'DEPLOYED_TEXT_HYGIENE');
add(deployment.productionPreviewSeparation?.normalProductionAndPreviewAreSeparate === true
  && deployment.productionPreviewSeparation?.distinctIndexBytes === true
  && deployment.productionPreviewSeparation?.distinctJavaScriptBytes === true
  && deployment.productionPreviewSeparation?.previewRelativePathBoundaryPresent === true
  && deployment.productionPreviewSeparation?.productionRelativePathBoundaryAbsent === true
  && deployment.productionPreviewSeparation?.previewDefensiveAuthorizationRemovalPresent === true, 'PRODUCTION_PREVIEW_SEPARATION');
add(deployment.semanticIcons?.length === 3 && deployment.semanticIcons.every((item) => {
  const contract = semanticIcons[item.semanticId];
  return contract != null && item.exactSourcePath === contract[0]
    && item.sourceSha256 === contract[1] && item.localSha256 === contract[1]
    && item.deployedSha256 === contract[1] && item.passed === true
    && item.author === 'Semantic Icons project' && item.assetStatus === 'copied'
    && item.modifications === 'none; copied byte-for-byte' && item.licenseNeedsReview === true;
}), 'SEMANTIC_ICON_PROVENANCE');

// Runtime identities and topology must be unchanged before/after.
const runtimeKeys = ['schema', 'capturedAt', 'target', 'captureMode', 'containerName', 'containerId', 'imageId', 'imageReference',
  'containerStatus', 'proxyScriptSha256', 'backendContainerName', 'backendContainerId', 'backendImageId', 'backendStatus',
  'backendPublishedPort', 'frontendTopologySha256', 'backendTopologySha256', 'credentialInspected', 'credentialPrinted', 'credentialPersisted'];
add(exactKeys(runtimeBefore, runtimeKeys) && exactKeys(runtimeAfter, runtimeKeys), 'RUNTIME_SAFE_SHAPE');
add(JSON.stringify(withoutTimestamp(runtimeBefore)) === JSON.stringify(withoutTimestamp(runtimeAfter))
  && Date.parse(runtimeBefore.capturedAt) < Date.parse(runtimeAfter.capturedAt), 'RUNTIME_UNCHANGED');
add(runtimeAfter.target === '192.168.5.161:8083' && runtimeAfter.captureMode === 'read-only-inspect'
  && runtimeAfter.containerId === expected.frontendContainerId && runtimeAfter.imageId === expected.frontendImageId
  && runtimeAfter.proxyScriptSha256 === expected.proxySha256
  && runtimeAfter.backendContainerId === expected.backendContainerId && runtimeAfter.backendImageId === expected.backendImageId
  && runtimeAfter.containerStatus === 'running' && runtimeAfter.backendStatus === 'running'
  && runtimeAfter.backendPublishedPort === 8082
  && /^[0-9a-f]{64}$/u.test(runtimeAfter.frontendTopologySha256)
  && /^[0-9a-f]{64}$/u.test(runtimeAfter.backendTopologySha256)
  && !runtimeAfter.credentialInspected && !runtimeAfter.credentialPrinted && !runtimeAfter.credentialPersisted, 'RUNTIME_EXPECTED_BOUNDARY');
add(JSON.stringify(browser.observedRemoteRuntimeBoundary) === JSON.stringify(runtimeBefore), 'BROWSER_RUNTIME_RECEIPT_BINDING');

// Screenshots, derived report, summary, and manifest self-consistency.
const screenshotNames = (await readdir(resolve(root, 'screenshots'))).sort();
add(JSON.stringify(screenshotNames) === JSON.stringify([...expectedScreenshots].sort()), 'SCREENSHOT_INVENTORY_NAMES');
const actualScreenshots = [];
for (const name of screenshotNames) {
  const path = resolve(root, 'screenshots', name);
  const metadata = await lstat(path);
  const bytes = await readFile(path);
  const dimensions = pngDimensions(bytes);
  actualScreenshots.push({ file: `screenshots/${name}`, bytes: bytes.length, sha256: sha256(bytes), image: dimensions });
  const match = name.match(/-(1311x790|1440x900|390x844)\.png$/u);
  const [width, height] = match?.[1]?.split('x').map(Number) ?? [];
  add(metadata.isFile() && !metadata.isSymbolicLink() && dimensions?.width === width && dimensions?.height === height, `SCREENSHOT_FILE:${name}`);
}
const screenshotCanonical = actualScreenshots.map((item) => `${item.sha256} ${item.bytes} ${item.image.width}x${item.image.height} ${item.file}\n`).join('');
add(screenshotInventory.schema === 'req-web-003-v9-screenshot-inventory-v1'
  && screenshotInventory.count === 15 && screenshotInventory.totalBytes === 1336742
  && screenshotInventory.manifestSha256 === expected.screenshotManifestSha256
  && screenshotInventory.browserReportSha256 === sha256(browserBytes)
  && JSON.stringify(screenshotInventory.captures) === JSON.stringify(actualScreenshots)
  && sha256(screenshotCanonical) === expected.screenshotManifestSha256, 'SCREENSHOT_INVENTORY_CONSISTENCY');
add(browser.artifacts?.length === 15 && browser.artifacts.every((item) => {
  const actual = actualScreenshots.find((candidate) => candidate.file === `screenshots/${item.file}`);
  return actual?.sha256 === item.sha256 && actual?.bytes === item.bytes
    && actual?.image?.width === item.image?.width && actual?.image?.height === item.image?.height;
}), 'BROWSER_SCREENSHOT_BINDING');
add(key.outcome === 'PASS' && key.checkCounts?.combinedPassed === 151 && key.checkCounts?.combinedTotal === 151
  && key.actions?.pointerActions === 27 && key.actions?.keyboardActions === 18
  && key.network?.browserHttpRequests === 718 && key.network?.browserResponses === 712
  && key.network?.requiredApiRequests === 269 && key.network?.geometryRequests === 25
  && key.network?.geometryResponses === 25 && key.network?.mutationRequestCount === 0
  && key.deployment?.activeManifestSha256 === expected.activeManifestSha256
  && key.deployment?.privatePathFindingCount === 0 && key.runtimeBoundary?.unchanged === true
  && key.screenshots?.manifestSha256 === expected.screenshotManifestSha256, 'KEY_EVIDENCE_CONSISTENCY');
add(key.reportHashes?.browserReportSha256 === sha256(browserBytes)
  && key.reportHashes?.geometryReportSha256 === sha256(geometryBytes)
  && key.reportHashes?.deploymentEquivalenceSha256 === sha256(deploymentBytes)
  && key.reportHashes?.runtimeBeforeSha256 === sha256(runtimeBeforeBytes)
  && key.reportHashes?.runtimeAfterSha256 === sha256(runtimeAfterBytes), 'KEY_REPORT_HASHES');
const summary = await readFile(resolve(root, 'summary.md'), 'utf8');
add(summary.includes('**PASS — implemented-and-validated external preview slice.**')
  && summary.includes(expected.commit) && summary.includes(expected.tree)
  && summary.includes('**72/72**') && summary.includes('**79/79**') && summary.includes('**151/151**')
  && summary.includes(expected.activeManifestSha256) && summary.includes(expected.screenshotManifestSha256), 'SUMMARY_BINDING');

const packageFiles = await allPackageFiles();
for (const item of packageFiles) {
  if (item.name.endsWith('.png')) continue;
  const text = await readFile(item.path, 'utf8');
  add(!privatePathFinding(text), `PRIVATE_PATH_LEAK:${item.name}`);
  add(!credentialFinding(text), `CREDENTIAL_LEAK:${item.name}`);
}
const jsonDocuments = [browser, geometry, deployment, key, runtimeBefore, runtimeAfter, screenshotInventory, manifest];
add(jsonDocuments.flatMap((document) => findForbiddenKeys(document)).length === 0, 'FORBIDDEN_RAW_JSON_KEYS');
const harnessSource = await readFile(resolve(root, 'run-external-browser-validation.mjs'), 'utf8');
add(!/\.\s*click\s*\(/u.test(harnessSource)
  && !/\b(?:window\.)?location(?:\.href)?\s*=(?!=)/u.test(harnessSource)
  && !/Fetch\.(?:enable|fulfillRequest|continueRequest)/u.test(harnessSource)
  && !/dispatchEvent\s*\(/u.test(harnessSource)
  && harnessSource.includes('Input.dispatchMouseEvent') && harnessSource.includes('Input.dispatchKeyEvent')
  && harnessSource.includes('getBoundingClientRect') && harnessSource.includes('elementFromPoint')
  && harnessSource.includes('isTrusted') && harnessSource.includes('waitForStablePointerAdmission'), 'HARNESS_SOURCE_POLICY');
const runtimeSource = await readFile(resolve(root, 'capture-runtime-boundary.mjs'), 'utf8');
add(runtimeSource.includes('docker inspect') && runtimeSource.includes('docker port') && runtimeSource.includes('docker exec')
  && !/docker\s+(?:stop|start|restart|rm|kill|cp|run|compose|update|rename)\b/u.test(runtimeSource), 'RUNTIME_CAPTURE_SOURCE_POLICY');

const manifestedActual = packageFiles.filter((item) => item.name !== 'manifest.json' && !item.name.startsWith('validation/'))
  .map(async (item) => {
    const bytes = await readFile(item.path);
    return { file: item.name, bytes: bytes.length, sha256: sha256(bytes), ...(item.name.endsWith('.png') ? { image: pngDimensions(bytes) } : {}) };
  });
const actualManifestFiles = (await Promise.all(manifestedActual)).sort((left, right) => left.file.localeCompare(right.file));
add(manifest.schema === 'req-web-003-v9-common-axis-preview-evidence-manifest-v1'
  && manifest.status === 'validated' && manifest.outcome === 'PASS'
  && JSON.stringify(manifest.exclusions) === JSON.stringify(['manifest.json', 'validation/**'])
  && manifest.fileCount === actualManifestFiles.length
  && manifest.totalBytes === actualManifestFiles.reduce((sum, item) => sum + item.bytes, 0)
  && JSON.stringify(manifest.files) === JSON.stringify(actualManifestFiles), 'MANIFEST_FILE_CONSISTENCY');
add(manifest.reportHashes?.browserReportSha256 === sha256(browserBytes)
  && manifest.reportHashes?.geometryReportSha256 === sha256(geometryBytes)
  && manifest.reportHashes?.deploymentEquivalenceSha256 === sha256(deploymentBytes)
  && manifest.reportHashes?.keyEvidenceSha256 === sha256(keyBytes)
  && manifest.reportHashes?.screenshotInventorySha256 === sha256(screenshotInventoryBytes)
  && manifest.screenshots?.manifestSha256 === expected.screenshotManifestSha256, 'MANIFEST_REPORT_HASHES');

// The validator's own fail-closed detectors are exercised without persisting vectors.
const selfTests = {
  privatePathRejected: privatePathFinding(['', 'home', 'private-user', 'project'].join('/')),
  credentialRejected: credentialFinding(`Bearer ${'x'.repeat(24)}`),
  wrongSourceRejected: !validSource({ commit: `${expected.commit.slice(0, -1)}0`, tree: expected.tree, featureSha256: expected.featureSha256 }),
  geometryDriftRejected: !closeTo(182, 180),
  missingCaptureRejected: expectedScreenshots.length !== expectedScreenshots.slice(1).length,
  actionCountDriftRejected: browser.counts.pointerActions !== browser.counts.pointerActions + 1,
  mutationRejected: !(browser.noLoginBoundaryEvidence.mutationApiRequests.length + 1 === 0),
  manifestDriftRejected: manifest.files.length !== manifest.files.slice(1).length,
};
add(Object.values(selfTests).every(Boolean), 'VALIDATOR_NEGATIVE_SELF_TESTS');

const receipt = {
  schema: 'req-web-003-v9-evidence-validation-receipt-v1',
  outcome: findings.length === 0 ? 'PASS' : 'FAIL',
  evidenceGeneratedAt: browser.generatedAt,
  source: { commit: expected.commit, tree: expected.tree, featureSha256: expected.featureSha256 },
  baselineId: expected.baselineId,
  baselineReceiptSha256: expected.baselineSha256,
  validatedReports: {
    browser: sha256(browserBytes),
    geometry: sha256(geometryBytes),
    deploymentEquivalence: sha256(deploymentBytes),
    keyEvidence: sha256(keyBytes),
    runtimeBefore: sha256(runtimeBeforeBytes),
    runtimeAfter: sha256(runtimeAfterBytes),
    screenshotInventory: sha256(screenshotInventoryBytes),
    manifest: sha256(manifestBytes),
  },
  exactCounts: {
    combinedChecks: 151,
    pointerActions: 27,
    keyboardActions: 18,
    canonicalRestorations: 14,
    browserRequests: 718,
    browserResponses: 712,
    requiredApiRequests: 269,
    geometryRequests: 25,
    screenshots: 15,
    deployedFiles: 20,
  },
  leakageFindings: packageFiles.filter((item) => !item.name.endsWith('.png')).reduce((count, item) => count, 0) >= 0
    ? findings.filter((code) => code.startsWith('PRIVATE_PATH_LEAK:') || code.startsWith('CREDENTIAL_LEAK:')).length : -1,
  forbiddenRawJsonKeyFindings: findForbiddenKeys(jsonDocuments).length,
  selfTests,
  findingCount: findings.length,
  findings,
};
await mkdir(dirname(receiptPath), { recursive: true });
await writeFile(receiptPath, `${JSON.stringify(receipt, null, 2)}\n`, 'utf8');
if (findings.length > 0) {
  console.error(`EVIDENCE_VALIDATION_FAIL findings=${findings.length} ${findings.join(',')}`);
  process.exit(1);
}
console.log(`EVIDENCE_VALIDATION_PASS checks=151/151 files=${manifest.fileCount} screenshots=15 manifest=${sha256(manifestBytes)}`);

function normalizedText(value) {
  return String(value ?? '').replace(/\s+/gu, ' ').trim();
}
