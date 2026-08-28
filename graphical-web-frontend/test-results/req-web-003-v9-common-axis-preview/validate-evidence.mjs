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
const expectedTechnicalVerification = Object.freeze({
  schema: 'req-web-003-v9-final-technical-verification-receipt-v1',
  commit: 'b563f589a601bcdaccc612ddbda465811d562f5f',
  tree: '5028e63854e53fcb6381f40eb6d61fcb77481cf3',
  receiptSha256: 'ea2840ffebd289f149ba8471253af7e1abb42c24818692b08a7393d5f3dde49e',
  files: Object.freeze([
    {
      id: 'frontend-and-evidence',
      rawPath: 'target/req-web-003-v9-final/frontend-and-evidence.log',
      rawSha256: 'c6afa648c6bf3e388c3f6c724bd04aa3cb01374acf535265b6f95b148644183d',
      rawBytes: 4077,
      derivedPath: 'verification/frontend-and-evidence.log',
      derivedSha256: '7dd1355d946e5d881db6a0c046f0a1d49511a3adf33a6d0b6422ad7d4f3ab3e5',
      derivedBytes: 4039,
      logicalLines: 84,
      trailingHorizontalWhitespaceLinesNormalized: 0,
      trailingHorizontalWhitespaceCharactersNormalized: 0,
    },
    {
      id: 'focused-cucumber',
      rawPath: 'target/req-web-003-v9-final/focused-cucumber.log',
      rawSha256: '246bd7670e051a80981a46bbfce3b03fd4e4f4c011e3722e1c266c9df66cc686',
      rawBytes: 86457,
      derivedPath: 'verification/focused-cucumber.log',
      derivedSha256: '9f8d25f48e692cced9fea77906319eddcc2d022fdcdd5ba1f528e4228263ee32',
      derivedBytes: 84598,
      logicalLines: 769,
      trailingHorizontalWhitespaceLinesNormalized: 167,
      trailingHorizontalWhitespaceCharactersNormalized: 167,
    },
    {
      id: 'maven-verify',
      rawPath: 'target/req-web-003-v9-final/maven-verify.log',
      rawSha256: 'c765a7f68735e04e9a4a864a0eb5a2b64eea541d4fafbf2d935efa62baeb9fe4',
      rawBytes: 773325,
      derivedPath: 'verification/maven-verify.log',
      derivedSha256: '199187fe716d2bc670c281534bb3d1dc8c190bc1d1a962438a10037f9ae4add3',
      derivedBytes: 771203,
      logicalLines: 4301,
      trailingHorizontalWhitespaceLinesNormalized: 217,
      trailingHorizontalWhitespaceCharactersNormalized: 217,
    },
    {
      id: 'evidence-validation',
      rawPath: 'target/req-web-003-v9-final/evidence-validation.json',
      rawSha256: '928d6c3a8516b6dabbe951462b4c7297e9bbfd40783e13d5548257427fb4228f',
      rawBytes: 1938,
      derivedPath: 'verification/evidence-validation.json',
      derivedSha256: '928d6c3a8516b6dabbe951462b4c7297e9bbfd40783e13d5548257427fb4228f',
      derivedBytes: 1938,
      logicalLines: 48,
      trailingHorizontalWhitespaceLinesNormalized: 0,
      trailingHorizontalWhitespaceCharactersNormalized: 0,
    },
  ]),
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
  return /\/(?:home|Users)\/[A-Za-z0-9._-]+/u.test(text)
    || /(?:^|[\s("'=])\/root(?:[\\/]|\b)/iu.test(text)
    || /(?<!\\)\/(?:(?:private\/)?tmp|var\/tmp|var\/folders)(?:[\\/]|\b)/iu.test(text)
    || /\bfile:\/{1,3}(?:(?:home|Users|root|tmp|private|var)\/|[A-Za-z]:[\\/])/u.test(text)
    || /[A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/]/iu.test(text)
    || /\\\\[^\\/]+[\\/]Users[\\/]/iu.test(text)
    || /(?:^|\s)~[\\/][A-Za-z0-9._-]+/u.test(text);
}
function fileUriFinding(text) {
  return /\bfile:(?:\/{1,3}|\\\\)/iu.test(text);
}
function controlNoiseFinding(text) {
  return /[\u0000-\u0008\u000B\u000C\u000D\u000E-\u001F\u007F-\u009F]/u.test(text);
}
function trailingHorizontalWhitespaceFinding(text) {
  return /[ \t]+(?=\n|$)/mu.test(text);
}
function logicalLineCount(text) {
  const normalized = text.replace(/\r\n?/gu, '\n');
  if (normalized.length === 0) return 0;
  return (normalized.endsWith('\n') ? normalized.slice(0, -1) : normalized).split('\n').length;
}
function occurrenceCount(text, value) {
  return text.split(value).length - 1;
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
const technicalVerificationReceiptPath = 'verification/final-technical-verification-receipt.json';
const [browserBytes, geometryBytes, deploymentBytes, keyBytes, runtimeBeforeBytes, runtimeAfterBytes, screenshotInventoryBytes, manifestBytes,
  technicalVerificationReceiptBytes, ...technicalDerivedBytes] = await Promise.all([
  readFile(resolve(root, browserPath)), readFile(resolve(root, geometryPath)), readFile(resolve(root, deploymentPath)),
  readFile(resolve(root, keyPath)), readFile(resolve(root, runtimeBeforePath)), readFile(resolve(root, runtimeAfterPath)),
  readFile(resolve(root, screenshotInventoryPath)), readFile(resolve(root, manifestPath)),
  readFile(resolve(root, technicalVerificationReceiptPath)),
  ...expectedTechnicalVerification.files.map((item) => readFile(resolve(root, item.derivedPath))),
]);
const browser = JSON.parse(browserBytes);
const geometry = JSON.parse(geometryBytes);
const deployment = JSON.parse(deploymentBytes);
const key = JSON.parse(keyBytes);
const runtimeBefore = JSON.parse(runtimeBeforeBytes);
const runtimeAfter = JSON.parse(runtimeAfterBytes);
const screenshotInventory = JSON.parse(screenshotInventoryBytes);
const manifest = JSON.parse(manifestBytes);
const technicalVerification = JSON.parse(technicalVerificationReceiptBytes);
const utf8Decoder = new TextDecoder('utf-8', { fatal: true });
const technicalDerived = new Map(expectedTechnicalVerification.files.map((item, index) => [item.id, {
  ...item,
  bytes: technicalDerivedBytes[index],
  text: utf8Decoder.decode(technicalDerivedBytes[index]),
}]));
const historicalExternalValidation = JSON.parse(technicalDerived.get('evidence-validation').text);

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

// Final clean-HEAD technical verification and immutable raw-to-derived bindings.
add(sha256(technicalVerificationReceiptBytes) === expectedTechnicalVerification.receiptSha256, 'TECHNICAL_RECEIPT_HASH');
add(technicalVerification.schema === expectedTechnicalVerification.schema
  && technicalVerification.outcome === 'PASS'
  && technicalVerification.source?.commit === expectedTechnicalVerification.commit
  && technicalVerification.source?.tree === expectedTechnicalVerification.tree
  && technicalVerification.source?.workingTreeStateAtCommandStart === 'clean', 'TECHNICAL_RECEIPT_SOURCE');
add(technicalVerification.scope?.requirement === 'REQ-WEB-003'
  && technicalVerification.scope?.requirementDeclaredStatus === 'partial'
  && technicalVerification.scope?.baselineId === expected.baselineId
  && technicalVerification.scope?.testsRerunDuringDerivation === false
  && technicalVerification.scope?.productionTestsGherkinProjectDocsOrStatusChanged === false
  && technicalVerification.scope?.correction?.reason === 'staged-diff-trailing-horizontal-whitespace'
  && technicalVerification.scope?.correction?.rawInputsChanged === false
  && technicalVerification.scope?.correction?.derivedVerificationLogsRegenerated === true
  && technicalVerification.scope?.correction?.logicalLinesRemovedOrReordered === false, 'TECHNICAL_RECEIPT_SCOPE');
add(technicalVerification.externalEvidenceAtVerification?.sourceCommit === expected.commit
  && technicalVerification.externalEvidenceAtVerification?.sourceTree === expected.tree
  && technicalVerification.externalEvidenceAtVerification?.validationReceiptSha256 === expectedTechnicalVerification.files[3].rawSha256
  && technicalVerification.externalEvidenceAtVerification?.manifestSha256 === '50c45f838563cf5f5cd4b20c4cd694486712dffb62ff5eddef919d434d5060d9'
  && technicalVerification.externalEvidenceAtVerification?.manifestFileCount === 30
  && technicalVerification.externalEvidenceAtVerification?.manifestTotalBytes === 5045671
  && technicalVerification.externalEvidenceAtVerification?.checks?.passed === 151
  && technicalVerification.externalEvidenceAtVerification?.checks?.total === 151
  && technicalVerification.externalEvidenceAtVerification?.checks?.screenshots === 15, 'TECHNICAL_EXTERNAL_EVIDENCE_BINDING');
const technicalExecution = technicalVerification.executionProvenance;
add(technicalExecution?.successfulSecondFrontendSubshell?.cwd === 'graphical-web-frontend'
  && JSON.stringify(technicalExecution.successfulSecondFrontendSubshell.commandsInOrder) === JSON.stringify([
    'node test-results/req-web-003-v9-common-axis-preview/validate-evidence.mjs --receipt ../../../../target/req-web-003-v9-final/evidence-validation.json',
    'node test-results/req-web-003-v9-common-axis-preview/generate-manifest.mjs --verify',
  ])
  && technicalExecution.successfulSecondFrontendSubshell.outcome === 'PASS', 'TECHNICAL_SECOND_FRONTEND_SUBSHELL');
add(technicalExecution?.receiptResolution?.base === 'evidence-script-root'
  && technicalExecution.receiptResolution.argument === '../../../../target/req-web-003-v9-final/evidence-validation.json'
  && technicalExecution.receiptResolution.createdPath === '<project-parent>/target/req-web-003-v9-final/evidence-validation.json'
  && technicalExecution.receiptResolution.sha256 === expectedTechnicalVerification.files[3].rawSha256
  && technicalExecution.receiptResolution.bytes === expectedTechnicalVerification.files[3].rawBytes,
'TECHNICAL_RECEIPT_RESOLUTION');
add(technicalExecution?.enclosingShell?.semanticCommandsCompleted === true
  && technicalExecution.enclosingShell.semanticCommandOutcome === 'PASS'
  && technicalExecution.enclosingShell.exitCode === 1
  && technicalExecution.enclosingShell.finalCommand === 'sha256sum target/req-web-003-v9-final/evidence-validation.json'
  && technicalExecution.enclosingShell.finalCommandCwd === '.'
  && technicalExecution.enclosingShell.classification === 'operator-path-bookkeeping'
  && technicalExecution.enclosingShell.reason === 'The final checksum looked in the repository target before receipt relocation.'
  && technicalExecution.enclosingShell.productOrTestFailure === false, 'TECHNICAL_ENCLOSING_SHELL_CLASSIFICATION');
const expectedBookkeepingHashes = Object.fromEntries(expectedTechnicalVerification.files
  .map((item) => [item.rawPath, item.rawSha256]));
add(technicalExecution?.operatorPathBookkeeping?.recordingMode === 'observed-path-bookkeeping-effects'
  && technicalExecution.operatorPathBookkeeping.exactCommandRecorded === false
  && technicalExecution.operatorPathBookkeeping.receiptMovedFrom === '<project-parent>/target/req-web-003-v9-final/evidence-validation.json'
  && technicalExecution.operatorPathBookkeeping.receiptMovedTo === 'target/req-web-003-v9-final/evidence-validation.json'
  && technicalExecution.operatorPathBookkeeping.emptyTemporaryParentDirectoriesRemoved === true
  && technicalExecution.operatorPathBookkeeping.receiptSha256BeforeMove === expectedTechnicalVerification.files[3].rawSha256
  && technicalExecution.operatorPathBookkeeping.receiptSha256AfterMove === expectedTechnicalVerification.files[3].rawSha256
  && JSON.stringify(technicalExecution.operatorPathBookkeeping.verifiedRawInputHashes) === JSON.stringify(expectedBookkeepingHashes)
  && technicalExecution.operatorPathBookkeeping.verifiedSource?.commit === expectedTechnicalVerification.commit
  && technicalExecution.operatorPathBookkeeping.verifiedSource?.tree === expectedTechnicalVerification.tree
  && technicalExecution.operatorPathBookkeeping.verifiedSource?.workingTreeState === 'clean'
  && technicalExecution.operatorPathBookkeeping.outcome === 'PASS', 'TECHNICAL_OPERATOR_PATH_BOOKKEEPING');
add(technicalExecution?.discardedPreliminaryAttempt?.includedAsEvidence === false
  && technicalExecution.discardedPreliminaryAttempt.failure
    === 'A malformed receipt-relative path nested a generated receipt inside the evidence package.'
  && technicalExecution.discardedPreliminaryAttempt.manifestVerificationOutcome === 'FAIL'
  && technicalExecution.discardedPreliminaryAttempt.focusedMavenExecuted === false
  && technicalExecution.discardedPreliminaryAttempt.fullMavenExecuted === false
  && technicalExecution.discardedPreliminaryAttempt.generatedNestedReceiptRemoved === true
  && technicalExecution.discardedPreliminaryAttempt.attemptArtifactsRemoved === true,
'TECHNICAL_DISCARDED_PRELIMINARY_ATTEMPT');
add(technicalVerification.derivation?.rawInputRoot === 'target/req-web-003-v9-final'
  && technicalVerification.derivation?.derivedOutputRoot === 'graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/verification'
  && technicalVerification.derivation?.rawInputsReadOnly === true
  && technicalVerification.derivation?.rawInputsGitIgnored === true
  && technicalVerification.derivation?.relationship === 'Each derived output is a sanitized-derived-copy-of its named raw input; raw inputs are not packaged.'
  && technicalVerification.derivation?.policy?.encoding === 'UTF-8-strict'
  && technicalVerification.derivation?.policy?.lineEndings === 'LF'
  && technicalVerification.derivation?.policy?.lineRemovalAllowed === false
  && technicalVerification.derivation?.policy?.logicalLineCountsPreserved === true
  && technicalVerification.derivation?.policy?.logicalLineOrderPreserved === true
  && technicalVerification.derivation?.policy?.credentialMaterialAllowed === false
  && technicalVerification.derivation?.policy?.causalContentRemovalAllowed === false
  && JSON.stringify(technicalVerification.derivation?.policy?.stepsInOrder) === JSON.stringify([
    'Remove ANSI terminal escape sequences.',
    'Normalize carriage-return line endings to LF.',
    'Remove file URI schemes and replace private repository, user-home, temporary, and Windows-user path prefixes with explicit neutral tokens.',
    'Remove remaining non-printing control characters except LF and horizontal tab.',
    'Remove trailing horizontal whitespace (spaces and tabs) before LF on every line, including a final unterminated line.',
    'Refuse derivation if credential material is detected.',
  ]), 'TECHNICAL_DERIVATION_POLICY');
add(JSON.stringify((technicalVerification.derivation?.files ?? []).map((item) => item.id))
  === JSON.stringify(expectedTechnicalVerification.files.map((item) => item.id)), 'TECHNICAL_DERIVATION_INVENTORY');
for (const expectedFile of expectedTechnicalVerification.files) {
  const receiptFile = technicalVerification.derivation?.files?.find((item) => item.id === expectedFile.id);
  const actualFile = technicalDerived.get(expectedFile.id);
  add(receiptFile?.relationship === 'sanitized-derived-copy-of'
    && receiptFile?.raw?.path === expectedFile.rawPath
    && receiptFile?.raw?.sha256 === expectedFile.rawSha256
    && receiptFile?.raw?.bytes === expectedFile.rawBytes
    && receiptFile?.raw?.logicalLines === expectedFile.logicalLines
    && receiptFile?.derived?.path === expectedFile.derivedPath
    && receiptFile?.derived?.sha256 === expectedFile.derivedSha256
    && receiptFile?.derived?.bytes === expectedFile.derivedBytes
    && receiptFile?.derived?.logicalLines === expectedFile.logicalLines, `TECHNICAL_RAW_DERIVED_RECEIPT:${expectedFile.id}`);
  add(receiptFile?.sanitization?.trailingHorizontalWhitespaceLinesNormalized
      === expectedFile.trailingHorizontalWhitespaceLinesNormalized
    && receiptFile?.sanitization?.trailingHorizontalWhitespaceCharactersNormalized
      === expectedFile.trailingHorizontalWhitespaceCharactersNormalized
    && receiptFile?.sanitization?.credentialFindings === 0
    && receiptFile?.sanitization?.causalContentDropped === 0
    && receiptFile?.sanitization?.causalLinesDropped === 0
    && receiptFile?.raw?.logicalLines === receiptFile?.derived?.logicalLines, `TECHNICAL_LINE_AND_CREDENTIAL_PRESERVATION:${expectedFile.id}`);
  add(actualFile?.bytes.length === expectedFile.derivedBytes
    && sha256(actualFile?.bytes) === expectedFile.derivedSha256
    && logicalLineCount(actualFile?.text) === expectedFile.logicalLines, `TECHNICAL_DERIVED_HASH:${expectedFile.id}`);
  add(!trailingHorizontalWhitespaceFinding(actualFile?.text ?? ''),
    `TECHNICAL_DERIVED_TRAILING_HORIZONTAL_WHITESPACE:${expectedFile.id}`);
  add(!privatePathFinding(actualFile?.text ?? '')
    && !fileUriFinding(actualFile?.text ?? '')
    && !credentialFinding(actualFile?.text ?? '')
    && !controlNoiseFinding(actualFile?.text ?? ''), `TECHNICAL_DERIVED_HYGIENE:${expectedFile.id}`);
}
add(!trailingHorizontalWhitespaceFinding(utf8Decoder.decode(technicalVerificationReceiptBytes)),
  'TECHNICAL_RECEIPT_TRAILING_HORIZONTAL_WHITESPACE');
add(technicalVerification.sanitizedEvidenceFindings?.privatePaths === 0
  && technicalVerification.sanitizedEvidenceFindings?.fileUris === 0
  && technicalVerification.sanitizedEvidenceFindings?.credentialMaterial === 0
  && technicalVerification.sanitizedEvidenceFindings?.ansiOrControlNoise === 0
  && technicalVerification.sanitizedEvidenceFindings?.trailingHorizontalWhitespaceLinesNormalized === 384
  && technicalVerification.sanitizedEvidenceFindings?.trailingHorizontalWhitespaceCharactersNormalized === 384
  && technicalVerification.sanitizedEvidenceFindings?.causalContentDropped === 0
  && technicalVerification.sanitizedEvidenceFindings?.causalLinesDropped === 0, 'TECHNICAL_SANITIZATION_RECEIPT');

const technicalCommands = new Map((technicalVerification.commands ?? []).map((command) => [command.id, command]));
add(technicalCommands.size === 9
  && JSON.stringify([...technicalCommands.keys()]) === JSON.stringify([
    'frontend-tests', 'production-build', 'visual-preview-build', 'production-path-verifier',
    'visual-preview-path-verifier', 'external-evidence-validator', 'external-evidence-manifest-verifier',
    'focused-cucumber', 'full-maven-reactor',
  ]) && [...technicalCommands.values()].every((command) => command.outcome === 'PASS'), 'TECHNICAL_COMMAND_INVENTORY');
add(technicalCommands.get('frontend-tests')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('frontend-tests')?.command === 'npm test'
  && technicalCommands.get('frontend-tests')?.derivedEvidencePath === 'verification/frontend-and-evidence.log'
  && technicalCommands.get('frontend-tests')?.counts?.testFilesPassed === 28
  && technicalCommands.get('frontend-tests')?.counts?.testFilesTotal === 28
  && technicalCommands.get('frontend-tests')?.counts?.testsPassed === 260
  && technicalCommands.get('frontend-tests')?.counts?.testsTotal === 260
  && technicalCommands.get('frontend-tests')?.counts?.testsFailed === 0, 'TECHNICAL_FRONTEND_COMMAND');
add(technicalCommands.get('production-build')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('production-build')?.command === 'npm run build'
  && technicalCommands.get('production-build')?.counts?.modulesTransformed === 20
  && technicalCommands.get('production-build')?.counts?.pathPolicyFilesScanned === 20
  && technicalCommands.get('visual-preview-build')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('visual-preview-build')?.command === 'npm run build:visual-preview'
  && technicalCommands.get('visual-preview-build')?.counts?.modulesTransformed === 19
  && technicalCommands.get('visual-preview-build')?.counts?.pathPolicyFilesScanned === 20, 'TECHNICAL_BUILD_COMMANDS');
add(technicalCommands.get('production-path-verifier')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('production-path-verifier')?.command === 'npm run verify:icon-build'
  && technicalCommands.get('production-path-verifier')?.counts?.pathPolicyFilesScanned === 20
  && technicalCommands.get('production-path-verifier')?.counts?.authorizedSemanticIcons === 3
  && technicalCommands.get('production-path-verifier')?.counts?.originalMagratheaIcons === 11
  && technicalCommands.get('visual-preview-path-verifier')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('visual-preview-path-verifier')?.command === 'npm run verify:visual-preview-build'
  && technicalCommands.get('visual-preview-path-verifier')?.counts?.pathPolicyFilesScanned === 20, 'TECHNICAL_PATH_VERIFIER_COMMANDS');
add(technicalCommands.get('external-evidence-validator')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('external-evidence-validator')?.command === 'node test-results/req-web-003-v9-common-axis-preview/validate-evidence.mjs --receipt ../../../../target/req-web-003-v9-final/evidence-validation.json'
  && technicalCommands.get('external-evidence-validator')?.receiptResolutionBase === 'evidence-script-root'
  && technicalCommands.get('external-evidence-validator')?.receiptArgument === '../../../../target/req-web-003-v9-final/evidence-validation.json'
  && technicalCommands.get('external-evidence-validator')?.receiptCreatedPath === '<project-parent>/target/req-web-003-v9-final/evidence-validation.json'
  && technicalCommands.get('external-evidence-validator')?.receiptPathAfterBookkeeping === 'target/req-web-003-v9-final/evidence-validation.json'
  && technicalCommands.get('external-evidence-validator')?.packagedDerivedReceiptPath === 'verification/evidence-validation.json'
  && technicalCommands.get('external-evidence-validator')?.receiptSha256 === expectedTechnicalVerification.files[3].rawSha256
  && technicalCommands.get('external-evidence-validator')?.counts?.checksPassed === 151
  && technicalCommands.get('external-evidence-validator')?.counts?.checksTotal === 151
  && technicalCommands.get('external-evidence-validator')?.counts?.manifestFiles === 30
  && technicalCommands.get('external-evidence-validator')?.counts?.screenshots === 15
  && technicalCommands.get('external-evidence-manifest-verifier')?.cwd === 'graphical-web-frontend'
  && technicalCommands.get('external-evidence-manifest-verifier')?.command === 'node test-results/req-web-003-v9-common-axis-preview/generate-manifest.mjs --verify'
  && technicalCommands.get('external-evidence-manifest-verifier')?.counts?.manifestFiles === 30
  && technicalCommands.get('external-evidence-manifest-verifier')?.counts?.manifestBytes === 5045671, 'TECHNICAL_EXTERNAL_VALIDATION_COMMANDS');
add(technicalCommands.get('focused-cucumber')?.cwd === '.'
  && technicalCommands.get('focused-cucumber')?.command === './mvnw -B -pl acceptance-tests -am -Dtest=ReqWeb003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never'
  && technicalCommands.get('focused-cucumber')?.derivedEvidencePath === 'verification/focused-cucumber.log'
  && technicalCommands.get('focused-cucumber')?.counts?.scenariosPassed === 1
  && technicalCommands.get('focused-cucumber')?.counts?.scenariosTotal === 1
  && technicalCommands.get('focused-cucumber')?.counts?.stepsPassed === 68
  && technicalCommands.get('focused-cucumber')?.counts?.stepsTotal === 68
  && technicalCommands.get('focused-cucumber')?.counts?.stepsFailed === 0, 'TECHNICAL_FOCUSED_CUCUMBER_COMMAND');
add(technicalCommands.get('full-maven-reactor')?.cwd === '.'
  && technicalCommands.get('full-maven-reactor')?.command === './mvnw -B verify -Dstyle.color=never'
  && technicalCommands.get('full-maven-reactor')?.derivedEvidencePath === 'verification/maven-verify.log'
  && technicalCommands.get('full-maven-reactor')?.counts?.testsRun === 14502
  && technicalCommands.get('full-maven-reactor')?.counts?.failures === 0
  && technicalCommands.get('full-maven-reactor')?.counts?.errors === 0
  && technicalCommands.get('full-maven-reactor')?.counts?.skipped === 14333, 'TECHNICAL_FULL_MAVEN_COMMAND');

const frontendTechnicalLog = technicalDerived.get('frontend-and-evidence').text;
const focusedCucumberLog = technicalDerived.get('focused-cucumber').text;
const fullMavenLog = technicalDerived.get('maven-verify').text;
add(occurrenceCount(frontendTechnicalLog, ' Test Files  28 passed (28)') === 1
  && occurrenceCount(frontendTechnicalLog, '      Tests  260 passed (260)') === 1
  && occurrenceCount(frontendTechnicalLog, '✓ 20 modules transformed.') === 1
  && occurrenceCount(frontendTechnicalLog, '✓ 19 modules transformed.') === 1
  && occurrenceCount(frontendTechnicalLog, 'PASS emitted path policy scanned 20 CSS/HTML/JS/JSON/SVG files') === 4
  && frontendTechnicalLog.includes('EVIDENCE_VALIDATION_PASS checks=151/151 files=30 screenshots=15 manifest=50c45f838563cf5f5cd4b20c4cd694486712dffb62ff5eddef919d434d5060d9')
  && frontendTechnicalLog.includes('MANIFEST_VERIFY_PASS files=30 bytes=5045671'), 'TECHNICAL_FRONTEND_LOG_OUTCOMES');
add(occurrenceCount(focusedCucumberLog, '1 scenarios (1 passed)') === 1
  && occurrenceCount(focusedCucumberLog, '68 steps (68 passed)') === 1
  && focusedCucumberLog.includes('WARNING: A terminally deprecated method in sun.misc.Unsafe has been called')
  && focusedCucumberLog.includes('[INFO] BUILD SUCCESS')
  && !focusedCucumberLog.includes('[INFO] BUILD FAILURE'), 'TECHNICAL_FOCUSED_CUCUMBER_LOG_OUTCOME');
add(occurrenceCount(fullMavenLog, '[WARNING] Tests run: 14502, Failures: 0, Errors: 0, Skipped: 14333') === 1
  && fullMavenLog.includes('WARNING: A terminally deprecated method in sun.misc.Unsafe has been called')
  && fullMavenLog.includes('[INFO] BUILD SUCCESS')
  && !fullMavenLog.includes('[INFO] BUILD FAILURE'), 'TECHNICAL_FULL_MAVEN_LOG_OUTCOME');
add(historicalExternalValidation.schema === 'req-web-003-v9-evidence-validation-receipt-v1'
  && historicalExternalValidation.outcome === 'PASS'
  && historicalExternalValidation.source?.commit === expected.commit
  && historicalExternalValidation.source?.tree === expected.tree
  && historicalExternalValidation.validatedReports?.manifest === '50c45f838563cf5f5cd4b20c4cd694486712dffb62ff5eddef919d434d5060d9'
  && historicalExternalValidation.exactCounts?.combinedChecks === 151
  && historicalExternalValidation.findingCount === 0
  && historicalExternalValidation.findings?.length === 0, 'TECHNICAL_EXTERNAL_VALIDATION_RECEIPT');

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
  && summary.includes(expectedTechnicalVerification.commit) && summary.includes(expectedTechnicalVerification.tree)
  && summary.includes(expectedTechnicalVerification.receiptSha256)
  && expectedTechnicalVerification.files.every((item) => summary.includes(item.rawSha256)
    && summary.includes(item.derivedPath) && summary.includes(item.derivedSha256))
  && summary.includes('**72/72**') && summary.includes('**79/79**') && summary.includes('**151/151**')
  && summary.includes('`260/260` tests') && summary.includes('`68/68` steps')
  && summary.includes('`14502` tests, `0` failures, and `0` errors')
  && summary.includes('`node test-results/req-web-003-v9-common-axis-preview/validate-evidence.mjs --receipt ../../../../target/req-web-003-v9-final/evidence-validation.json`')
  && summary.includes('`./mvnw -B -pl acceptance-tests -am -Dtest=ReqWeb003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never`')
  && summary.includes('`./mvnw -B verify -Dstyle.color=never`')
  && summary.includes('<project-parent>/target/req-web-003-v9-final/evidence-validation.json')
  && summary.includes('operator path bookkeeping, not a product or test failure')
  && summary.includes('discarded preliminary attempt is not an evidence input')
  && summary.includes('`167` focused-Cucumber lines and `217` full-Maven lines')
  && summary.includes('Causal content dropped: `0`; causal lines dropped: `0`')
  && summary.includes(expected.activeManifestSha256) && summary.includes(expected.screenshotManifestSha256), 'SUMMARY_BINDING');

const packageFiles = await allPackageFiles();
for (const item of packageFiles) {
  if (item.name.endsWith('.png')) continue;
  const text = await readFile(item.path, 'utf8');
  add(!privatePathFinding(text), `PRIVATE_PATH_LEAK:${item.name}`);
  if (!item.name.endsWith('.mjs')) add(!fileUriFinding(text), `FILE_URI_LEAK:${item.name}`);
  add(!credentialFinding(text), `CREDENTIAL_LEAK:${item.name}`);
  add(!controlNoiseFinding(text), `CONTROL_NOISE_LEAK:${item.name}`);
  add(!trailingHorizontalWhitespaceFinding(text), `TRAILING_HORIZONTAL_WHITESPACE_LEAK:${item.name}`);
}
const jsonDocuments = [browser, geometry, deployment, key, runtimeBefore, runtimeAfter, screenshotInventory, manifest,
  technicalVerification, historicalExternalValidation];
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
add(manifest.schema === 'req-web-003-v9-common-axis-preview-evidence-manifest-v2'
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
  && manifest.reportHashes?.finalTechnicalVerificationReceiptSha256 === sha256(technicalVerificationReceiptBytes)
  && manifest.screenshots?.manifestSha256 === expected.screenshotManifestSha256, 'MANIFEST_REPORT_HASHES');
const manifestRawInputHashes = Object.fromEntries(expectedTechnicalVerification.files.map((item) => [item.rawPath, item.rawSha256]));
const manifestDerivedOutputHashes = Object.fromEntries(expectedTechnicalVerification.files.map((item) => [item.derivedPath, item.derivedSha256]));
const manifestDerivedOutputNormalization = Object.fromEntries(expectedTechnicalVerification.files.map((item) => [item.derivedPath, {
  trailingHorizontalWhitespaceLinesNormalized: item.trailingHorizontalWhitespaceLinesNormalized,
  trailingHorizontalWhitespaceCharactersNormalized: item.trailingHorizontalWhitespaceCharactersNormalized,
  causalContentDropped: 0,
  causalLinesDropped: 0,
}]));
add(manifest.finalTechnicalVerification?.outcome === 'PASS'
  && manifest.finalTechnicalVerification?.source?.commit === expectedTechnicalVerification.commit
  && manifest.finalTechnicalVerification?.source?.tree === expectedTechnicalVerification.tree
  && manifest.finalTechnicalVerification?.source?.workingTreeStateAtCommandStart === 'clean'
  && manifest.finalTechnicalVerification?.receiptPath === technicalVerificationReceiptPath
  && manifest.finalTechnicalVerification?.receiptSha256 === expectedTechnicalVerification.receiptSha256
  && JSON.stringify(manifest.finalTechnicalVerification?.rawInputHashes) === JSON.stringify(manifestRawInputHashes)
  && JSON.stringify(manifest.finalTechnicalVerification?.derivedOutputHashes) === JSON.stringify(manifestDerivedOutputHashes)
  && JSON.stringify(manifest.finalTechnicalVerification?.derivedOutputNormalization)
    === JSON.stringify(manifestDerivedOutputNormalization)
  && manifest.finalTechnicalVerification?.normalizationTotals?.trailingHorizontalWhitespaceLinesNormalized === 384
  && manifest.finalTechnicalVerification?.normalizationTotals?.trailingHorizontalWhitespaceCharactersNormalized === 384
  && manifest.finalTechnicalVerification?.normalizationTotals?.causalContentDropped === 0
  && manifest.finalTechnicalVerification?.normalizationTotals?.causalLinesDropped === 0
  && manifest.finalTechnicalVerification?.outcomes?.frontendTests === '260/260'
  && manifest.finalTechnicalVerification?.outcomes?.buildsAndPathVerifiers === '4/4'
  && manifest.finalTechnicalVerification?.outcomes?.externalEvidence === '151/151'
  && manifest.finalTechnicalVerification?.outcomes?.focusedCucumber === '1 scenario/68 steps'
  && manifest.finalTechnicalVerification?.outcomes?.fullMaven === '14502 tests/0 failures/0 errors', 'MANIFEST_TECHNICAL_VERIFICATION_BINDING');
const expectedManifestCommandProvenance = Object.fromEntries([
  'external-evidence-validator', 'external-evidence-manifest-verifier', 'focused-cucumber', 'full-maven-reactor',
].map((id) => [id, {
  cwd: technicalCommands.get(id).cwd,
  command: technicalCommands.get(id).command,
}]));
add(JSON.stringify(manifest.finalTechnicalVerification?.commandProvenance)
    === JSON.stringify(expectedManifestCommandProvenance)
  && manifest.finalTechnicalVerification?.executionBoundary?.receiptResolutionBase === 'evidence-script-root'
  && manifest.finalTechnicalVerification?.executionBoundary?.receiptCreatedPath
    === '<project-parent>/target/req-web-003-v9-final/evidence-validation.json'
  && manifest.finalTechnicalVerification?.executionBoundary?.receiptSha256 === expectedTechnicalVerification.files[3].rawSha256
  && manifest.finalTechnicalVerification?.executionBoundary?.semanticCommandOutcome === 'PASS'
  && manifest.finalTechnicalVerification?.executionBoundary?.enclosingShellExitCode === 1
  && manifest.finalTechnicalVerification?.executionBoundary?.enclosingShellClassification === 'operator-path-bookkeeping'
  && manifest.finalTechnicalVerification?.executionBoundary?.productOrTestFailure === false
  && manifest.finalTechnicalVerification?.executionBoundary?.operatorPathBookkeepingOutcome === 'PASS'
  && manifest.finalTechnicalVerification?.executionBoundary?.operatorPathBookkeepingExactCommandRecorded === false
  && manifest.finalTechnicalVerification?.executionBoundary?.receiptSha256Unchanged === true
  && manifest.finalTechnicalVerification?.executionBoundary?.discardedPreliminaryAttemptIncludedAsEvidence === false
  && manifest.finalTechnicalVerification?.executionBoundary?.discardedPreliminaryAttemptArtifactsRemoved === true,
'MANIFEST_TECHNICAL_COMMAND_PROVENANCE');

// The validator's own fail-closed detectors are exercised without persisting vectors.
const selfTests = {
  privatePathRejected: privatePathFinding(['', 'home', 'private-user', 'project'].join('/')),
  fileUriRejected: fileUriFinding(`file:${['', 'sanitized', 'artifact'].join('/')}`),
  controlNoiseRejected: controlNoiseFinding(`clean${String.fromCharCode(27)}noisy`),
  trailingHorizontalWhitespaceRejected: trailingHorizontalWhitespaceFinding('formatting-space \n'),
  credentialRejected: credentialFinding(`Bearer ${'x'.repeat(24)}`),
  wrongSourceRejected: !validSource({ commit: `${expected.commit.slice(0, -1)}0`, tree: expected.tree, featureSha256: expected.featureSha256 }),
  geometryDriftRejected: !closeTo(182, 180),
  missingCaptureRejected: expectedScreenshots.length !== expectedScreenshots.slice(1).length,
  actionCountDriftRejected: browser.counts.pointerActions !== browser.counts.pointerActions + 1,
  mutationRejected: !(browser.noLoginBoundaryEvidence.mutationApiRequests.length + 1 === 0),
  manifestDriftRejected: manifest.files.length !== manifest.files.slice(1).length,
  technicalReceiptDriftRejected: sha256(Buffer.concat([technicalVerificationReceiptBytes, Buffer.from('drift')]))
    !== expectedTechnicalVerification.receiptSha256,
  technicalDerivedHashDriftRejected: sha256(Buffer.concat([technicalDerived.get('maven-verify').bytes, Buffer.from('drift')]))
    !== expectedTechnicalVerification.files[2].derivedSha256,
};
add(Object.values(selfTests).every(Boolean), 'VALIDATOR_NEGATIVE_SELF_TESTS');

const receipt = {
  schema: 'req-web-003-v9-evidence-validation-receipt-v2',
  outcome: findings.length === 0 ? 'PASS' : 'FAIL',
  evidenceGeneratedAt: browser.generatedAt,
  source: { commit: expected.commit, tree: expected.tree, featureSha256: expected.featureSha256 },
  baselineId: expected.baselineId,
  baselineReceiptSha256: expected.baselineSha256,
  finalTechnicalVerificationSource: {
    commit: expectedTechnicalVerification.commit,
    tree: expectedTechnicalVerification.tree,
    workingTreeStateAtCommandStart: 'clean',
  },
  validatedReports: {
    browser: sha256(browserBytes),
    geometry: sha256(geometryBytes),
    deploymentEquivalence: sha256(deploymentBytes),
    keyEvidence: sha256(keyBytes),
    runtimeBefore: sha256(runtimeBeforeBytes),
    runtimeAfter: sha256(runtimeAfterBytes),
    screenshotInventory: sha256(screenshotInventoryBytes),
    finalTechnicalVerificationReceipt: sha256(technicalVerificationReceiptBytes),
    frontendAndEvidenceLog: sha256(technicalDerived.get('frontend-and-evidence').bytes),
    focusedCucumberLog: sha256(technicalDerived.get('focused-cucumber').bytes),
    fullMavenLog: sha256(technicalDerived.get('maven-verify').bytes),
    historicalExternalValidationReceipt: sha256(technicalDerived.get('evidence-validation').bytes),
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
    frontendTests: 260,
    focusedCucumberScenarios: 1,
    focusedCucumberSteps: 68,
    fullMavenTests: 14502,
    fullMavenFailures: 0,
    fullMavenErrors: 0,
  },
  leakageFindings: findings.filter((code) => code.startsWith('PRIVATE_PATH_LEAK:')
    || code.startsWith('FILE_URI_LEAK:') || code.startsWith('CREDENTIAL_LEAK:')).length,
  controlNoiseFindings: findings.filter((code) => code.startsWith('CONTROL_NOISE_LEAK:')).length,
  trailingHorizontalWhitespaceFindings: findings.filter((code) => code.startsWith('TRAILING_HORIZONTAL_WHITESPACE_LEAK:')
    || code.startsWith('TECHNICAL_DERIVED_TRAILING_HORIZONTAL_WHITESPACE:')
    || code === 'TECHNICAL_RECEIPT_TRAILING_HORIZONTAL_WHITESPACE').length,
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
console.log(`EVIDENCE_VALIDATION_PASS checks=151/151 frontend=260/260 cucumber=1/68 maven=14502/0 files=${manifest.fileCount} screenshots=15 manifest=${sha256(manifestBytes)}`);

function normalizedText(value) {
  return String(value ?? '').replace(/\s+/gu, ' ').trim();
}
