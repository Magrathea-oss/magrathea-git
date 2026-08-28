#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { lstat, readFile, readdir, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const paths = Object.freeze({
  browser: resolve(root, 'reports/browser-report.json'),
  geometry: resolve(root, 'reports/geometry-report.json'),
  deployment: resolve(root, 'reports/deployment-equivalence.json'),
  runtimeBefore: resolve(root, 'reports/runtime-boundary-before.json'),
  runtimeAfter: resolve(root, 'reports/runtime-boundary-after.json'),
  screenshotDirectory: resolve(root, 'screenshots'),
  inventory: resolve(root, 'screenshot-inventory.json'),
  keyEvidence: resolve(root, 'reports/key-evidence.json'),
});

function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function pngDimensions(bytes) {
  if (bytes.length < 24 || bytes.subarray(0, 8).toString('hex') !== '89504e470d0a1a0a') {
    throw new Error('Screenshot inventory refuses a non-PNG artifact');
  }
  return { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) };
}
async function readJson(path) {
  return JSON.parse(await readFile(path, 'utf8'));
}
function withoutTimestamp(value) {
  const copy = structuredClone(value);
  delete copy.capturedAt;
  return copy;
}
function conciseAxis(surface) {
  return {
    requestedViewport: [surface.innerWidth, surface.innerHeight],
    actualCssClientWidth: surface.clientWidth,
    left: surface.surfaces.globalHeaderContent.left,
    right: surface.surfaces.globalHeaderContent.right,
    pageOverflowPixels: surface.pageOverflowPixels,
    clippedTargetCount: surface.clippedTargets.length,
    visibleTargetCount: surface.targets.length,
    authorizedScrollRegionCount: surface.scrollRegions.length,
  };
}

const browserBytes = await readFile(paths.browser);
const geometryBytes = await readFile(paths.geometry);
const deploymentBytes = await readFile(paths.deployment);
const runtimeBeforeBytes = await readFile(paths.runtimeBefore);
const runtimeAfterBytes = await readFile(paths.runtimeAfter);
const browser = JSON.parse(browserBytes);
const geometry = JSON.parse(geometryBytes);
const deployment = JSON.parse(deploymentBytes);
const runtimeBefore = JSON.parse(runtimeBeforeBytes);
const runtimeAfter = JSON.parse(runtimeAfterBytes);

const screenshotEntries = [];
for (const name of (await readdir(paths.screenshotDirectory)).sort()) {
  if (!name.endsWith('.png')) throw new Error(`Unexpected screenshot artifact: ${name}`);
  const path = resolve(paths.screenshotDirectory, name);
  const metadata = await lstat(path);
  if (!metadata.isFile() || metadata.isSymbolicLink()) throw new Error(`Unsafe screenshot artifact: ${name}`);
  const bytes = await readFile(path);
  screenshotEntries.push({ file: `screenshots/${name}`, bytes: bytes.length, sha256: sha256(bytes), image: pngDimensions(bytes) });
}
const browserArtifacts = new Map(browser.artifacts.map((item) => [item.file, item]));
const screenshotConsistency = screenshotEntries.length === browser.artifacts.length
  && screenshotEntries.every((item) => {
    const browserItem = browserArtifacts.get(item.file.replace('screenshots/', ''));
    return browserItem?.sha256 === item.sha256 && browserItem?.bytes === item.bytes
      && browserItem?.image?.width === item.image.width && browserItem?.image?.height === item.image.height;
  });
if (!screenshotConsistency) throw new Error('Screenshot files do not match the browser report inventory');
const screenshotManifestSha256 = sha256(screenshotEntries
  .map((item) => `${item.sha256} ${item.bytes} ${item.image.width}x${item.image.height} ${item.file}\n`).join(''));
const screenshotInventory = {
  schema: 'req-web-003-v9-screenshot-inventory-v1',
  source: browser.sourceRevision,
  count: screenshotEntries.length,
  totalBytes: screenshotEntries.reduce((sum, item) => sum + item.bytes, 0),
  manifestSha256: screenshotManifestSha256,
  browserReportSha256: sha256(browserBytes),
  captures: screenshotEntries,
};
await writeFile(paths.inventory, `${JSON.stringify(screenshotInventory, null, 2)}\n`, 'utf8');

const runtimeUnchanged = JSON.stringify(withoutTimestamp(runtimeBefore)) === JSON.stringify(withoutTimestamp(runtimeAfter));
const responsiveBoundaries = Object.fromEntries(Object.entries(geometry.requiredBoundaries)
  .map(([key, value]) => [key, conciseAxis(value)]));
const thresholds = Object.fromEntries(Object.entries(geometry.containerThresholds).map(([key, value]) => [key, {
  actualCssClientWidth: value.clientWidth,
  workspaceWidth: value.surfaces.workspaceGrid.width,
  primaryWidth: value.surfaces.repositoryPrimary.width,
  workspaceMode: value.workspaceMode,
  pageOverflowPixels: value.pageOverflowPixels,
  clippedTargetCount: value.clippedTargets.length,
} ]));
const mainAudit = browser.noLoginBoundaryEvidence.browserRequestAndResponseAudit;
const truth = browser.v8Evidence.backendTruth;
const keyEvidence = {
  schema: 'req-web-003-v9-common-axis-preview-key-evidence-v1',
  outcome: browser.outcome === 'GREEN' && geometry.outcome === 'PASS'
    && deployment.outcome === 'PASS' && runtimeUnchanged ? 'PASS' : 'FAIL',
  requirement: 'REQ-WEB-003',
  requirementDeclaredStatus: 'partial',
  validatedSliceStatus: 'implemented-and-validated-external-preview-slice',
  baselineId: browser.baselineId,
  baselineReceiptSha256: browser.baselineReceiptSha256,
  source: browser.sourceRevision,
  target: '192.168.5.161:8083/app/index.html#/groups',
  browser: { product: browser.browser, protocolVersion: browser.protocolVersion },
  reportHashes: {
    browserReportSha256: sha256(browserBytes),
    geometryReportSha256: sha256(geometryBytes),
    deploymentEquivalenceSha256: sha256(deploymentBytes),
    runtimeBeforeSha256: sha256(runtimeBeforeBytes),
    runtimeAfterSha256: sha256(runtimeAfterBytes),
  },
  checkCounts: {
    browser: { passed: browser.passedChecks, total: browser.counts.assertions, failed: browser.counts.failedAssertions },
    geometry: { passed: geometry.counts.passed, total: geometry.counts.checks, failed: geometry.counts.failed },
    combinedPassed: browser.passedChecks + geometry.counts.passed,
    combinedTotal: browser.counts.assertions + geometry.counts.checks,
  },
  actions: {
    pointerActions: browser.counts.pointerActions,
    trustedPointerActivations: browser.counts.trustedPointerActivations,
    selectedCurrentPointerInspections: browser.counts.selectedCurrentPointerInspections,
    keyboardActions: browser.counts.keyboardActions,
    trustedKeyboardActivations: browser.counts.trustedKeyboardActivations,
    selectedCurrentKeyboardInspections: browser.counts.selectedCurrentKeyboardInspections,
    canonicalDestinationsRestored: browser.counts.canonicalDestinationsRestored,
  },
  network: {
    browserHttpRequests: browser.counts.browserHttpRequests,
    browserResponses: browser.counts.browserResponses,
    requiredApiRequests: browser.counts.requiredApiRequests,
    geometryRequests: geometry.network.requestCount,
    geometryResponses: geometry.network.responseCount,
    authorizationHeaderRequestCount: mainAudit.authorizationHeaderRequestCount + geometry.network.authorizationHeaderRequestCount,
    cookieHeaderRequestCount: mainAudit.cookieHeaderRequestCount + geometry.network.cookieHeaderRequestCount,
    sensitiveQueryRequestCount: mainAudit.sensitiveQueryRequestCount + geometry.network.sensitiveQueryRequestCount,
    setCookieResponseCount: mainAudit.setCookieResponseCount + geometry.network.setCookieResponseCount,
    mutationRequestCount: browser.noLoginBoundaryEvidence.mutationApiRequests.length + geometry.network.mutationRequestCount,
    unexpectedConsoleOrPageErrors: browser.counts.unexpectedConsoleOrPageErrors + geometry.network.consoleErrorCount,
    incompleteRequiredWithoutSuccessfulEquivalent: browser.noLoginBoundaryEvidence.requiredNetwork.incompleteWithoutSuccessfulEquivalent.length,
  },
  desktopAxes: Object.fromEntries(Object.entries(geometry.desktop).map(([key, value]) => [key, {
    ...conciseAxis(value.surfaces),
    workspaceWidth: value.geometry.workspaceWidth,
    primaryWidth: value.geometry.primaryWidth,
    gap: value.geometry.mainSidebarGap,
    sidebarWidth: value.geometry.sidebarWidth,
    goToFileWidth: value.geometry.goToFileWidth,
    code: [value.geometry.codeWidth, value.geometry.codeHeight],
    commitHeight: value.geometry.commitHeight,
    fileRowHeights: value.geometry.fileRowHeights,
  } ])),
  responsiveBoundaries,
  containerThresholds: thresholds,
  mobile: {
    ...conciseAxis(geometry.mobile['390x844']),
    minimumTargetWidth: geometry.mobile['390x844'].minimumTargetWidth,
    minimumTargetHeight: geometry.mobile['390x844'].minimumTargetHeight,
    overlapCount: geometry.mobile['390x844'].overlapCount,
    plannedToolbarOverflowPixels: geometry.mobile['390x844'].scrollRegions[0]?.overflowPixels ?? null,
    plannedToolbarLabel: geometry.mobile['390x844'].scrollRegions[0]?.label ?? null,
  },
  realFacts: {
    repositoryId: truth.repositoryId,
    parentGroupId: truth.repository.parentGroupId,
    canonicalPath: truth.repository.canonicalPath,
    ref: truth.tree.ref,
    tip: truth.tree.commitId,
    rootEntries: truth.tree.entries,
    commits: truth.commits.objectIds,
    projectFile: truth.project.path,
    projectFileCommitId: truth.project.commitId,
    openPullRequestIds: truth.pullRequests.openIds,
    pullRequest42: {
      id: truth.pullRequest42.pullRequestId,
      status: truth.pullRequest42.status,
      sourceRef: truth.pullRequest42.sourceRef,
      targetRef: truth.pullRequest42.targetRef,
    },
  },
  deployment: {
    activeManifestSha256: deployment.remote.manifestSha256,
    fileCount: deployment.remote.fileCount,
    totalBytes: deployment.remote.totalBytes,
    indexSha256: deployment.expected.indexSha256,
    javascriptSha256: deployment.expected.javascriptSha256,
    stylesheetSha256: deployment.expected.stylesheetSha256,
    iconManifestSha256: deployment.expected.iconManifestSha256,
    localRemoteDifferenceCount: deployment.equivalence.localRemoteDifferenceCount,
    deployedTextFileCount: deployment.deployedTextAudit.scannedFileCount,
    privatePathFindingCount: deployment.deployedTextAudit.privatePathFindingCount,
    unsafeProvenancePathCount: deployment.deployedTextAudit.unsafeProvenancePathCount,
    semanticIcons: deployment.semanticIcons.map((item) => ({
      semanticId: item.semanticId,
      exactSourcePath: item.exactSourcePath,
      sha256: item.deployedSha256,
      passed: item.passed,
    })),
    productionPreviewSeparate: deployment.productionPreviewSeparation.normalProductionAndPreviewAreSeparate,
  },
  runtimeBoundary: {
    unchanged: runtimeUnchanged,
    frontendContainerId: runtimeAfter.containerId,
    frontendImageId: runtimeAfter.imageId,
    proxyScriptSha256: runtimeAfter.proxyScriptSha256,
    backendContainerId: runtimeAfter.backendContainerId,
    backendImageId: runtimeAfter.backendImageId,
    frontendTopologySha256: runtimeAfter.frontendTopologySha256,
    backendTopologySha256: runtimeAfter.backendTopologySha256,
  },
  screenshots: {
    count: screenshotInventory.count,
    totalBytes: screenshotInventory.totalBytes,
    manifestSha256: screenshotInventory.manifestSha256,
  },
  historicalRedReceipts: {
    commonAxisFocusedRedSha256: '0fb7dd805d7205ac3eada00a0c4b81a04ada63169df4a07eb13cfcd63b91522f',
    responsiveBoundaryFocusedRedSha256: '4addd23dc9c3a0edf36c06d945e51b53df337e209673828332c91f5481f3ff93',
    rawLogsCopied: false,
  },
  datasetRecordingRequested: false,
  datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
};
if (keyEvidence.outcome !== 'PASS') throw new Error('Derived key evidence is not green');
await writeFile(paths.keyEvidence, `${JSON.stringify(keyEvidence, null, 2)}\n`, 'utf8');
console.log(`DERIVED_EVIDENCE_PASS checks=${keyEvidence.checkCounts.combinedPassed}/${keyEvidence.checkCounts.combinedTotal} screenshots=${screenshotInventory.count} screenshotManifest=${screenshotManifestSha256}`);
