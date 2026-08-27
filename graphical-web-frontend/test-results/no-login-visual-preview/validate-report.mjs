#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { readFile, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const outputDir = resolve(fileURLToPath(new URL('.', import.meta.url)));
const reportPath = resolve(outputDir, 'report.json');
const harnessPath = resolve(outputDir, 'browser-e2e-no-login.mjs');
const validationPath = resolve(outputDir, 'report-validation.json');
const summaryPath = resolve(outputDir, 'summary.md');

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

function invariant(condition, message) {
  if (!condition) throw new Error(message);
}

function pngDimensions(bytes) {
  invariant(bytes.length >= 24 && bytes.subarray(1, 4).toString('ascii') === 'PNG', 'Artifact is not a PNG');
  return { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) };
}

function collectForbiddenKeys(value, path = '$', findings = []) {
  if (Array.isArray(value)) {
    value.forEach((item, index) => collectForbiddenKeys(item, `${path}[${index}]`, findings));
    return findings;
  }
  if (value == null || typeof value !== 'object') return findings;
  for (const [key, child] of Object.entries(value)) {
    if (/^(?:headers|requestHeaders|responseHeaders|postData|environment|rawEnvironment)$/u.test(key)) {
      findings.push(`${path}.${key}`);
    }
    collectForbiddenKeys(child, `${path}.${key}`, findings);
  }
  return findings;
}

const [reportBytes, harnessBytes] = await Promise.all([
  readFile(reportPath),
  readFile(harnessPath),
]);
const reportText = reportBytes.toString('utf8');
const report = JSON.parse(reportText);
const checks = {};

function validate(name, condition) {
  checks[name] = condition === true;
  invariant(checks[name], `Report validation failed: ${name}`);
}

const complete = Array.isArray(report.failedChecks) && report.failedChecks.length === 0;
validate('schema', report.schema === 'no-login-visual-preview-browser-validation-v1');
validate('baseline', report.baselineId === 'BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1'
  && report.baselineReceiptSha256 === 'a52de8bf307b02a662ab5de29e12ad46b2c71b0efca46b604e307653c6e75ae6');
validate('sourceRevision', report.sourceRevision?.commit === '04e709253dd0e4ce36bdac9d862e04a9508edfb2'
  && report.sourceRevision?.tree === '549ecfa597dc4fcc9c32f08c1874586d19a44ac3');
validate('statusConsistency', report.status === (complete ? 'validated' : 'partial')
  && report.outcome === (complete ? 'GREEN' : 'RED'));
validate('requirementScope', report.requirementStatus?.['REQ-WEB-003'] === 'partial'
  && report.requirementStatus?.['REQ-WEB-020'] === 'partial'
  && report.requirementStatus?.securityBehavior === 'out-of-scope');
validate('entry', report.entry === 'http://192.168.5.161:8083/app/index.html#/groups');
validate('checkCounts', report.checkInventory?.total === Object.keys(report.checks ?? {}).length
  && report.checkInventory?.passed === report.passedChecks
  && report.checkInventory?.failed === report.failedChecks.length
  && report.counts?.assertions === report.checkInventory.total
  && report.counts?.passedAssertions === report.checkInventory.passed
  && report.counts?.failedAssertions === report.checkInventory.failed);
validate('failedCheckNames', report.failedChecks.every((name) => report.checks?.[name] === false)
  && Object.entries(report.checks ?? {}).filter(([, passed]) => !passed).map(([name]) => name)
    .every((name) => report.failedChecks.includes(name)));
validate('noLoginCategory', report.checkInventory?.byCategory?.['no-login-boundary']?.total === 11
  && report.checkInventory.byCategory['no-login-boundary'].failed
    === report.failedNoLoginChecks.length);
validate('browserCredentialAuditShape', report.noLoginBoundaryEvidence?.browserRequestAndResponseAudit?.httpRequestCount > 0
  && typeof report.noLoginBoundaryEvidence.browserRequestAndResponseAudit.passed === 'boolean');
validate('browserCredentialSnapshots', report.noLoginBoundaryEvidence?.browserDomAndStorageSnapshots?.length === 4
  && report.noLoginBoundaryEvidence.browserDomAndStorageSnapshots
    .every((snapshot) => typeof snapshot.passed === 'boolean'));
validate('readOnlyEvidence', Array.isArray(report.noLoginBoundaryEvidence?.mutationApiRequests)
  && Array.isArray(report.noLoginBoundaryEvidence?.authenticationEndpointRequests));
validate('networkEvidence', report.noLoginBoundaryEvidence?.requiredNetwork?.requestCount > 0
  && Array.isArray(report.noLoginBoundaryEvidence.requiredNetwork.failedRequests)
  && Array.isArray(report.noLoginBoundaryEvidence.requiredNetwork.incompleteRequestsSupersededBySuccessfulEquivalent)
  && Array.isArray(report.noLoginBoundaryEvidence.requiredNetwork.incompleteWithoutSuccessfulEquivalent));
validate('consoleEvidence', Array.isArray(report.noLoginBoundaryEvidence?.consoleAndPageErrors?.unexpected)
  && Array.isArray(report.noLoginBoundaryEvidence.consoleAndPageErrors.expectedStaleProbe));
validate('plannedWidgetEvidence', report.noLoginBoundaryEvidence?.plannedWidgetsAcrossJourneys?.length === 18
  && report.noLoginBoundaryEvidence.plannedWidgetsAcrossJourneys
    .every((observation) => typeof observation.passed === 'boolean'));
validate('realDataProvenance', report.realDataProvenance?.rootHal?.status === 200
  && /^[0-9a-f]{64}$/u.test(report.realDataProvenance.rootHal.bodySha256 ?? '')
  && /^[0-9a-f]{40}$/u.test(report.realDataProvenance?.jgitBacked?.capturedCommitId ?? '')
  && report.realDataProvenance?.sqliteBackedPullRequest?.detail?.pullRequestId === '42');
validate('scenarioAndActionCounts', report.counts?.validationScenarios === 1
  && report.counts?.viewports === 2
  && report.counts?.pointerActions > 0
  && report.counts?.keyboardActions > 0
  && report.counts?.canonicalDestinationsRestored === 7);
validate('accessibilityShape', Object.values(report.accessibilityAndResponsiveResults ?? {})
  .every((value) => typeof value === 'boolean'));
validate('harnessHash', report.harnessSource?.sha256 === sha256(harnessBytes));
validate('datasetBoundary', report.datasetRecordingRequested === false
  && report.datasetWriterStatus === 'NOT_APPLICABLE_FRONTEND');
validate('sanitizationDeclaration', report.noLoginBoundaryEvidence?.sanitization?.rawHeadersPersisted === false
  && report.noLoginBoundaryEvidence.sanitization.credentialValuesPersisted === false
  && report.noLoginBoundaryEvidence.sanitization.sensitiveQueryValuesPersisted === false
  && report.noLoginBoundaryEvidence.sanitization.rawEnvironmentPersisted === false);
validate('noRawHeaderObjects', collectForbiddenKeys(report).length === 0);
validate('noPersistedJwtOrSecretValue', !/\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/u.test(reportText)
  && !/Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/iu.test(reportText)
  && !/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/u.test(reportText)
  && !/(?:client[_-]?secret|api[_-]?key)\s*[:=]\s*["'][^"']+["']/iu.test(reportText));

const artifacts = report.artifacts ?? [];
validate('screenshotInventory', artifacts.length === 14
  && new Set(artifacts.map((artifact) => artifact.file)).size === 14
  && artifacts.filter((artifact) => artifact.viewport?.width === 1440
    && artifact.viewport?.height === 900).length === 7
  && artifacts.filter((artifact) => artifact.viewport?.width === 390
    && artifact.viewport?.height === 844).length === 7);
for (const artifact of artifacts) {
  invariant(/^no-login(?:-red)?-(?:desktop|mobile)-.+\.png$/u.test(artifact.file), `Unexpected artifact name: ${artifact.file}`);
  const bytes = await readFile(resolve(outputDir, artifact.file));
  const dimensions = pngDimensions(bytes);
  invariant(sha256(bytes) === artifact.sha256, `Artifact hash mismatch: ${artifact.file}`);
  invariant(bytes.length === artifact.bytes, `Artifact byte count mismatch: ${artifact.file}`);
  invariant(dimensions.width === artifact.image.width && dimensions.height === artifact.image.height,
    `Artifact dimension mismatch: ${artifact.file}`);
}

if (complete) {
  validate('allSemanticChecksPass', Object.values(report.checks).every(Boolean));
  validate('validatedNoLoginBoundary', report.failedNoLoginChecks.length === 0
    && report.noLoginBoundaryEvidence.browserRequestAndResponseAudit.passed
    && report.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.every((snapshot) => snapshot.passed)
    && report.noLoginBoundaryEvidence.mutationApiRequests.length === 0
    && report.noLoginBoundaryEvidence.authenticationEndpointRequests.length === 0
    && report.noLoginBoundaryEvidence.requiredNetwork.failedRequests.length === 0
    && report.noLoginBoundaryEvidence.requiredNetwork.incompleteWithoutSuccessfulEquivalent.length === 0
    && report.noLoginBoundaryEvidence.consoleAndPageErrors.unexpected.length === 0
    && report.noLoginBoundaryEvidence.plannedWidgetsAcrossJourneys.every((observation) => observation.passed));
}

const validation = {
  schema: 'no-login-visual-preview-report-validation-v1',
  status: 'valid',
  semanticStatus: report.status,
  reportSha256: sha256(reportBytes),
  harnessSha256: sha256(harnessBytes),
  validatedAt: new Date().toISOString(),
  checks,
  checkCount: Object.keys(checks).length,
  screenshotCount: artifacts.length,
};
await writeFile(validationPath, `${JSON.stringify(validation, null, 2)}\n`);

const audit = report.noLoginBoundaryEvidence.browserRequestAndResponseAudit;
const data = report.realDataProvenance;
const summary = `# No-login visual-preview validation\n\n`
  + `- **Status:** ${report.status}\n`
  + `- **Baseline:** ${report.baselineId} (${report.baselineReceiptSha256})\n`
  + `- **Source:** commit ${report.sourceRevision.commit}, tree ${report.sourceRevision.tree}\n`
  + `- **Entry:** ${report.entry}\n`
  + `- **Browser:** ${report.browser}\n`
  + `- **Scope:** accelerated test-only preview; REQ-WEB-003 and REQ-WEB-020 remain partial; product security behavior is out of scope.\n\n`
  + `## Counts\n\n`
  + `- 1 scenario, 2 viewports, ${report.counts.assertions} assertions (${report.counts.passedAssertions} passed, ${report.counts.failedAssertions} failed).\n`
  + `- ${report.counts.pointerActions} pointer actions and ${report.counts.keyboardActions} keyboard actions.\n`
  + `- ${report.counts.canonicalDestinationsRestored} canonical destinations direct-opened and reloaded.\n`
  + `- ${report.counts.requiredApiRequests} required API requests; ${report.counts.screenshots} screenshots.\n\n`
  + `## No-login boundary\n\n`
  + `- Browser HTTP requests audited: ${audit.httpRequestCount}.\n`
  + `- Authorization headers: ${audit.authorizationHeaderRequestCount}; Cookie headers: ${audit.cookieHeaderRequestCount}; credential queries: ${audit.sensitiveQueryRequestCount}.\n`
  + `- Set-Cookie responses: ${audit.setCookieResponseCount}; credential response material: ${audit.credentialMaterialResponseHeaderCount + audit.credentialMaterialResponseBodyCount}.\n`
  + `- Browser credential snapshots: ${report.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.length}/${report.noLoginBoundaryEvidence.browserDomAndStorageSnapshots.length} captured.\n`
  + `- Mutation requests: ${report.noLoginBoundaryEvidence.mutationApiRequests.length}; authentication endpoint requests: ${report.noLoginBoundaryEvidence.authenticationEndpointRequests.length}.\n`
  + `- Failed required requests: ${report.noLoginBoundaryEvidence.requiredNetwork.failedRequests.length}; incomplete requests without a successful equivalent: ${report.noLoginBoundaryEvidence.requiredNetwork.incompleteWithoutSuccessfulEquivalent.length}; unexpected console/page errors: ${report.noLoginBoundaryEvidence.consoleAndPageErrors.unexpected.length}.\n`
  + `- Planned-widget observations: ${report.noLoginBoundaryEvidence.plannedWidgetsAcrossJourneys.length}; failed inert/number-free/reason checks: ${report.noLoginBoundaryEvidence.plannedWidgetsAcrossJourneys.filter((observation) => !observation.passed).length}.\n\n`
  + `## Real-data provenance\n\n`
  + `- Root HAL body SHA-256: ${data.rootHal.bodySha256}.\n`
  + `- Repository: ${data.jgitBacked.canonicalPath} (${data.jgitBacked.repositoryId}), ref ${data.jgitBacked.ref}, commit ${data.jgitBacked.capturedCommitId}.\n`
  + `- Bounded commits: ${data.jgitBacked.commitObjectIds.length}; root entries: ${data.jgitBacked.rootEntries.map((entry) => entry.path).join(', ')}.\n`
  + `- Pull request #42 response SHA-256: ${data.sqliteBackedPullRequest.detail.bodySha256}; rendered status: ${data.sqliteBackedPullRequest.renderedStatus}.\n\n`
  + `## Accessibility and responsive results\n\n`
  + Object.entries(report.accessibilityAndResponsiveResults)
    .map(([name, passed]) => `- ${name}: ${passed ? 'PASS' : 'FAIL'}`).join('\n')
  + `\n\nReport validation: PASS (${Object.keys(checks).length} structural/integrity checks).\n`;
await writeFile(summaryPath, summary);

console.log(`REPORT_VALIDATION_PASS checks=${Object.keys(checks).length} semanticStatus=${report.status} screenshots=${artifacts.length}`);
