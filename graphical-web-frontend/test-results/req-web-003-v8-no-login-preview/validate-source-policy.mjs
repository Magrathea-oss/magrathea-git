#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { readFile, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const evidenceRoot = resolve(fileURLToPath(new URL('.', import.meta.url)));
const frontendRoot = resolve(evidenceRoot, '../..');
const harnessPath = resolve(evidenceRoot, 'browser-e2e-v8-no-login.mjs');
const reportPath = resolve(evidenceRoot, 'green/report.json');
const outputPath = resolve(evidenceRoot, 'source-policy-validation.json');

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

function occurrences(source, pattern) {
  return [...source.matchAll(pattern)].length;
}

function invariant(condition, message) {
  if (!condition) throw new Error(message);
}

const [harnessBytes, reportText, main, previewMain, previewRequest, auth, halClient, vitePreview] = await Promise.all([
  readFile(harnessPath),
  readFile(reportPath, 'utf8'),
  readFile(resolve(frontendRoot, 'src/app/main.js'), 'utf8'),
  readFile(resolve(frontendRoot, 'src/app/preview-main.js'), 'utf8'),
  readFile(resolve(frontendRoot, 'src/app/preview-request.js'), 'utf8'),
  readFile(resolve(frontendRoot, 'src/app/auth.js'), 'utf8'),
  readFile(resolve(frontendRoot, 'src/app/hal-client.js'), 'utf8'),
  readFile(resolve(frontendRoot, 'vite.visual-preview.config.js'), 'utf8'),
]);
const source = harnessBytes.toString('utf8');
const report = JSON.parse(reportText);
const generatedAt = immutableEvidenceTimestamp(report);
const forbidden = {
  domClickCalls: occurrences(source, /\.\s*click\s*\(/gu),
  directLocationAssignments: occurrences(source, /\b(?:window\.)?location(?:\.href)?\s*=(?!=)/gu),
  directLocationMethods: occurrences(source, /\b(?:window\.)?location\.(?:assign|replace)\s*\(/gu),
  syntheticSubmitDispatches: occurrences(source, /dispatchEvent\s*\(\s*new\s+(?:Event|SubmitEvent)\s*\(\s*["']submit["']/gu),
  submitMethodCalls: occurrences(source, /\.(?:requestSubmit|submit)\s*\(/gu),
  fetchInterception: occurrences(source, /Fetch\.(?:enable|fulfillRequest|continueRequest|failRequest)/gu),
  fetchReplacement: occurrences(source, /(?:globalThis|window)\.fetch\s*=|\bfetch\s*=\s*(?:async\s*)?\(/gu),
  routeFulfillment: occurrences(source, /\b(?:route|request)\.(?:fulfill|respond|abort)\s*\(/gu),
  syntheticMouseEvents: occurrences(source, /new\s+(?:MouseEvent|PointerEvent)\s*\(/gu),
  puppeteerOrPlaywright: occurrences(source, /from\s+["'](?:puppeteer|playwright|@playwright\/test)["']/gu),
};
const required = {
  cdpMouse: source.includes("Input.dispatchMouseEvent"),
  onePressedSite: occurrences(source, /type:\s*["']mousePressed["']/gu) === 1,
  oneReleasedSite: occurrences(source, /type:\s*["']mouseReleased["']/gu) === 1,
  physicalKeyboard: source.includes("Input.dispatchKeyEvent"),
  hitTesting: source.includes('getBoundingClientRect') && source.includes('elementFromPoint'),
  stableAdmission: source.includes('waitForStablePointerAdmission')
    && source.includes('sameSemanticActionableTarget'),
  trustedEvidence: source.includes('isTrusted')
    && source.includes('eventMatchesAdmission')
    && source.includes('eventTargetMatchesHitTest')
    && source.includes('eventActionableMatchesAdmission'),
  destinationReadiness: source.includes('destinationReadyExpression')
    && source.includes('waitForDestination')
    && source.includes("document.querySelector('.file-blob-heading')")
    && source.includes("document.querySelector('.pull-request-detail-heading')"),
  networkGate: source.includes('Network.responseReceived')
    && source.includes('Network.loadingFailed')
    && source.includes('evidenceBetween'),
  consoleGate: source.includes('Runtime.exceptionThrown')
    && source.includes('Log.entryAdded'),
  cacheDisabled: source.includes('Network.setCacheDisabled'),
  freshDocument: source.includes('waitForFreshDocument')
    && source.includes('Page.reload')
    && source.includes('Page.navigateToHistoryEntry'),
  credentialAudit: source.includes('inspectBrowserCredentialBoundary')
    && source.includes('Network.requestWillBeSentExtraInfo')
    && source.includes('Network.responseReceivedExtraInfo'),
  v8Assertions: source.includes('inspectV8Surface')
    && source.includes('v8BoundedDesktopGeometry1311And1440')
    && source.includes('v8ToolbarAndSidebarPlannedInventoryExact')
    && source.includes('v8RefreshWhollyAbsent'),
};
invariant(Object.values(forbidden).every((count) => count === 0), `Forbidden harness policy finding: ${JSON.stringify(forbidden)}`);
invariant(Object.values(required).every(Boolean), `Required harness policy missing: ${JSON.stringify(required)}`);

const allActionNames = [...report.actions, ...report.keyboardActions].map((action) => action.name);
invariant(new Set(allActionNames).size === allActionNames.length, 'An action name was retried or duplicated');
invariant(report.actions.every((action) => action.ready
  && action.actionGate.passed
  && (action.trustedActivation || action.selectedInertInspection)), 'A pointer action was retried or admitted without evidence');
invariant(report.keyboardActions.every((action) => action.ready
  && action.actionGate.passed
  && (action.trustedActivation || action.selectedInertInspection)), 'A keyboard action was retried or admitted without evidence');
for (const inventory of [
  report.requiredInventories.desktopActionInventory,
  report.requiredInventories.narrowActionInventory,
  report.requiredInventories.keyboardActionInventory,
  report.requiredInventories.restorationInventory,
]) {
  invariant(inventory.passed && inventory.duplicates.length === 0
    && inventory.missing.length === 0 && inventory.unexpected.length === 0, 'Required lifecycle inventory is not single-execution exact');
}

invariant(main.includes("from './auth.js'") && main.includes('createHalClient({ getToken })'), 'Normal production composition is not bearer-strict');
invariant(auth.includes('process-memory bearer token state')
  && halClient.includes('a non-blank bearer token is required')
  && halClient.includes("headers.set('Authorization', `Bearer ${token}`)"), 'Normal production bearer guard is absent');
invariant(previewMain.includes('createPreviewRequest')
  && !previewMain.includes("./auth.js")
  && !previewMain.includes('test-bearer-bootstrap'), 'Preview composition imports authentication');
invariant(previewRequest.includes("credentials: 'omit'")
  && previewRequest.includes("headers.delete('Authorization')")
  && previewRequest.includes('relative-preview-path.invalid'), 'Preview request boundary is not credential-free');
invariant(vitePreview.includes("outDir: 'dist-visual-preview'")
  && vitePreview.includes('FORBIDDEN_MODULE_SUFFIXES'), 'Preview build is not isolated');

const validation = {
  schema: 'req-web-003-v8-source-policy-validation-v1',
  status: 'PASS',
  generatedAt,
  harnessSha256: sha256(harnessBytes),
  actionCount: allActionNames.length,
  pointerActionCount: report.actions.length,
  keyboardActionCount: report.keyboardActions.length,
  forbidden,
  required,
  retryPolicy: {
    uniqueActionNames: true,
    requiredInventoriesExact: true,
    actionRetryUntilGreen: false,
    readinessPollingDoesNotRepeatActivation: true,
  },
  frontendComposition: {
    normalProductionBearerStrict: true,
    visualPreviewCredentialFree: true,
    buildOutputsSeparated: true,
  },
};
await writeFile(outputPath, `${JSON.stringify(validation, null, 2)}\n`);
console.log(`SOURCE_POLICY_PASS harness=${validation.harnessSha256}`);
console.log(`TRUSTED_INPUT_POLICY_PASS pointerActions=${report.actions.length} keyboardActions=${report.keyboardActions.length}`);
console.log('NO_DOM_CLICK NO_LOCATION_ASSIGNMENT NO_FETCH_INTERCEPTION NO_SYNTHETIC_FORM NO_RETRY_UNTIL_GREEN');
console.log('PRODUCTION_BEARER_STRICT PREVIEW_CREDENTIAL_FREE BUILD_OUTPUTS_SEPARATED');
