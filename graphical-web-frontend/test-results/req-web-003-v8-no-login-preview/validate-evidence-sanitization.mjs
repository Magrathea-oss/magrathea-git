#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { mkdtemp, readFile, readdir, rm, stat, writeFile } from 'node:fs/promises';
import { extname, relative, resolve, sep } from 'node:path';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const repositoryRoot = resolve(root, '..', '..', '..');
const outputPath = resolve(root, 'evidence-sanitization-validation.json');
const selfTestOutputPath = resolve(root, 'evidence-sanitization-self-test.json');
const deploymentPathsPath = resolve(root, 'deployment-paths.json');
const greenReportPath = resolve(root, 'green', 'report.json');
const verify = process.argv.includes('--verify');
const generatedRelativePaths = new Set([
  'evidence-sanitization-validation.json',
  'manifest.json',
]);
const textExtensions = new Set([
  '', '.adoc', '.csv', '.html', '.json', '.jsonl', '.log', '.md', '.mjs', '.sh', '.txt',
  '.xml', '.yaml', '.yml',
]);

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

async function immutableEvidenceTimestamp() {
  const report = JSON.parse(await readFile(greenReportPath, 'utf8'));
  const timestamp = report?.generatedAt;
  if (report?.status !== 'validated'
    || report?.outcome !== 'GREEN'
    || typeof timestamp !== 'string'
    || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/u.test(timestamp)
    || !Number.isFinite(Date.parse(timestamp))) {
    throw new Error('Green report does not bind a canonical immutable evidence timestamp');
  }
  return timestamp;
}

function normalizedPath(value) {
  return value.replaceAll('\\', '/').replace(/\/+$/u, '');
}

function pathScanText(text) {
  return text
    .replaceAll('\\\\', '\\')
    .replaceAll('\\/', '/');
}

function occurrenceRanges(text, pattern, category, approvedRemoteRoots = []) {
  const findings = [];
  for (const match of text.matchAll(pattern)) {
    const value = normalizedPath(match[0]);
    const approvedRemote = approvedRemoteRoots.some((approved) => (
      value === approved || value.startsWith(`${approved}/`)
    ));
    findings.push({
      start: match.index,
      end: match.index + match[0].length,
      category,
      approvedRemote,
    });
  }
  return findings;
}

function privateLocalPathFindings(text, { approvedRemoteRoots, privateRoots }) {
  const scanned = pathScanText(text);
  const candidates = [
    ...occurrenceRanges(
      scanned,
      /\/home\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu,
      'linuxHomePath',
      approvedRemoteRoots,
    ),
    ...occurrenceRanges(
      scanned,
      /\/Users\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu,
      'macOsUserPath',
      approvedRemoteRoots,
    ),
    ...occurrenceRanges(
      scanned,
      /[A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/][^\\/\s"'`]+(?:[\\/][^\\/\s"'`,;)\]}]+)+/giu,
      'windowsUserProfilePath',
      approvedRemoteRoots,
    ),
  ];

  for (const privateRoot of privateRoots) {
    if (!privateRoot) continue;
    const normalizedRoot = normalizedPath(privateRoot);
    let start = scanned.indexOf(normalizedRoot);
    while (start !== -1) {
      const end = start + normalizedRoot.length;
      if (!candidates.some((candidate) => start < candidate.end && end > candidate.start)) {
        candidates.push({ start, end, category: 'exactPrivateWorkspaceRoot', approvedRemote: false });
      }
      start = scanned.indexOf(normalizedRoot, end);
    }
  }

  const findings = [];
  for (const candidate of candidates
    .filter((value) => !value.approvedRemote)
    .sort((left, right) => left.start - right.start || right.end - left.end)) {
    if (!findings.some((finding) => candidate.start < finding.end && candidate.end > finding.start)) {
      findings.push(candidate);
    }
  }
  return findings;
}

function approvedRemotePathOccurrenceCount(text, approvedRemoteRoots) {
  const scanned = pathScanText(text);
  const patterns = [
    /\/home\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu,
    /\/Users\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu,
    /[A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/][^\\/\s"'`]+(?:[\\/][^\\/\s"'`,;)\]}]+)+/giu,
  ];
  return patterns.flatMap((pattern) => occurrenceRanges(
    scanned,
    pattern,
    'candidate',
    approvedRemoteRoots,
  )).filter((candidate) => candidate.approvedRemote).length;
}

function neutralPlaceholderOccurrenceCount(text) {
  return [...text.matchAll(/<(?:evidence-root|frontend-root|local-workspace|repo-root)>/gu)].length;
}

function sensitiveFindings(text) {
  const patterns = {
    jwtValue: /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/gu,
    opaqueBearerValue: /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/giu,
    privateKeyBlock: /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/gu,
    assignedClientSecret: /client[_-]?secret\s*[:=]\s*["'][^"']+["']/giu,
    assignedApiKey: /api[_-]?key\s*[:=]\s*["'][^"']+["']/giu,
  };
  return Object.fromEntries(Object.entries(patterns).map(([name, pattern]) => (
    [name, [...text.matchAll(pattern)].length]
  )));
}

function forbiddenJsonKeys(value, path = '$', findings = []) {
  if (Array.isArray(value)) {
    value.forEach((child, index) => forbiddenJsonKeys(child, `${path}[${index}]`, findings));
    return findings;
  }
  if (value == null || typeof value !== 'object') return findings;
  for (const [key, child] of Object.entries(value)) {
    if (/^(?:headers|requestHeaders|responseHeaders|postData|environment|rawEnvironment|rawDom|rawDOM|domSourceTransient|credentialValue|proxyCredential)$/u.test(key)) {
      findings.push(`${path}.${key}`);
    }
    forbiddenJsonKeys(child, `${path}.${key}`, findings);
  }
  return findings;
}

function privateRoots() {
  return [...new Set([
    root,
    repositoryRoot,
    resolve(root, '..', '..'),
    process.cwd(),
    process.env.PWD,
    process.env.INIT_CWD,
    process.env.HOME,
    process.env.USERPROFILE,
  ].filter(Boolean).map(normalizedPath))];
}

async function approvedRemoteRoots() {
  const contract = JSON.parse(await readFile(deploymentPathsPath, 'utf8'));
  const remoteUser = String(contract.target ?? '').split('@', 1)[0];
  const assetRoot = normalizedPath(String(contract.assetRoot ?? ''));
  const localHomeName = normalizedPath(process.env.HOME ?? '').split('/').filter(Boolean).at(-1);
  const expectedAssetRoot = ['', 'home', remoteUser, 'magrathea-spa-visual'].join('/');
  if (!remoteUser || remoteUser === localHomeName || assetRoot !== expectedAssetRoot) {
    throw new Error('Deployment path contract does not identify the approved remote operational root');
  }
  const bounded = [
    contract.assetRoot,
    contract.servedDirectory,
    contract.stagingDirectory,
    contract.rollbackDirectory,
  ].map((value) => normalizedPath(String(value ?? '')));
  if (bounded.some((value) => value !== assetRoot && !value.startsWith(`${assetRoot}/`))) {
    throw new Error('Deployment path contract contains an operation outside the approved remote root');
  }
  return [...new Set(bounded)].sort((left, right) => right.length - left.length);
}

async function files(current = root, includeGenerated = verify) {
  const entries = await readdir(current, { withFileTypes: true });
  const result = [];
  for (const entry of entries.sort((left, right) => left.name.localeCompare(right.name))) {
    const path = resolve(current, entry.name);
    const relativePath = relative(root, path).split(sep).join('/');
    if (!includeGenerated && generatedRelativePaths.has(relativePath)) continue;
    if (entry.isDirectory()) result.push(...await files(path, includeGenerated));
    else if (entry.isFile()) result.push(path);
  }
  return result;
}

function isTextEvidence(path, bytes) {
  return textExtensions.has(extname(path).toLowerCase()) && !bytes.includes(0);
}

async function runSelfTests(context, generatedAt) {
  const joinPosix = (...parts) => `/${parts.join('/')}`;
  const testerVector = joinPosix('home', '<private-user>', 'workspace', 'private-project');
  const linuxVector = joinPosix('home', 'alice', 'work', 'private-repository');
  const macVector = joinPosix('Users', 'alice', 'work', 'private-repository');
  const windowsBackslashVector = ['C:', 'Users', 'Alice', 'work', 'private-repository'].join('\\');
  const windowsSlashVector = ['D:', 'Users', 'Alice', 'work', 'private-repository'].join('/');
  const windowsLegacyVector = ['C:', 'Documents and Settings', 'Alice', 'private-repository'].join('\\');
  const exactRoot = joinPosix('opt', 'company', 'private-workspace');
  const cases = [];

  const rejected = (name, value, options = context) => {
    const findings = privateLocalPathFindings(value, options);
    if (findings.length === 0) throw new Error(`Sanitization negative self-test admitted: ${name}`);
    cases.push({ name, expectation: 'REJECT', result: 'REJECTED_AS_EXPECTED', findingCount: findings.length });
  };
  const accepted = (name, value, options = context) => {
    const findings = privateLocalPathFindings(value, options);
    if (findings.length !== 0) throw new Error(`Sanitization positive self-test rejected: ${name}`);
    cases.push({ name, expectation: 'ACCEPT', result: 'ACCEPTED_AS_EXPECTED', findingCount: 0 });
  };

  rejected('tester-linux-private-user-vector', testerVector);
  rejected('linux-home-profile', linuxVector);
  rejected('macos-users-profile', macVector);
  rejected('windows-users-backslash-profile', windowsBackslashVector);
  rejected('windows-users-forward-slash-profile', windowsSlashVector);
  rejected('windows-legacy-user-profile', windowsLegacyVector);
  rejected('json-escaped-windows-user-profile', JSON.stringify({ path: windowsBackslashVector }));
  rejected('exact-configured-private-workspace-root', `${exactRoot}/artifact.txt`, {
    ...context,
    privateRoots: [exactRoot],
  });
  rejected('exact-current-evidence-root', `${root}/artifact.txt`);
  accepted('approved-remote-staging-path', context.approvedRemoteRoots.find((path) => path.includes('/.staging-')));
  accepted('approved-remote-rollback-path', context.approvedRemoteRoots.find((path) => path.includes('/.rollback-')));
  accepted('neutral-placeholders', '<repo-root>/graphical-web-frontend\nfile://<evidence-root>/validate-report.mjs\n<local-workspace>/project');

  const lifecycleDirectory = await mkdtemp(resolve(tmpdir(), 'req-web-003-sanitization-'));
  const lifecyclePath = resolve(lifecycleDirectory, 'bounded-evidence.json');
  try {
    await writeFile(lifecyclePath, `${JSON.stringify({ artifact: testerVector })}\n`);
    const injected = await readFile(lifecyclePath, 'utf8');
    const injectedFindings = privateLocalPathFindings(injected, context);
    if (injectedFindings.length === 0) throw new Error('Sanitization lifecycle self-test admitted injected evidence');

    await writeFile(lifecyclePath, `${JSON.stringify({
      artifact: '<local-workspace>/private-project',
      rollback: context.approvedRemoteRoots.find((path) => path.includes('/.rollback-')),
    })}\n`);
    const sanitized = await readFile(lifecyclePath, 'utf8');
    const sanitizedFindings = privateLocalPathFindings(sanitized, context);
    if (sanitizedFindings.length !== 0) throw new Error('Sanitization lifecycle self-test rejected cleaned evidence');
    cases.push({
      name: 'private-path-injected-then-sanitized',
      expectation: 'REJECT_THEN_ACCEPT',
      result: 'REJECTED_THEN_CLEAN_PASS',
      injectedFindingCount: injectedFindings.length,
      sanitizedFindingCount: 0,
    });
  } finally {
    await rm(lifecycleDirectory, { recursive: true, force: true });
  }

  return {
    schema: 'req-web-003-v8-evidence-sanitization-self-test-v1',
    status: 'PASS',
    generatedAt,
    caseCount: cases.length,
    negativeCaseCount: cases.filter((testCase) => testCase.expectation === 'REJECT').length,
    positiveCaseCount: cases.filter((testCase) => testCase.expectation === 'ACCEPT').length,
    lifecycleCaseCount: cases.filter((testCase) => testCase.expectation === 'REJECT_THEN_ACCEPT').length,
    cases,
  };
}

async function scanEvidence(context) {
  const inventory = [];
  let totalSensitiveFindings = 0;
  let totalForbiddenJsonKeys = 0;
  let totalPrivateLocalPathFindings = 0;
  let totalApprovedRemotePathOccurrences = 0;
  let totalNeutralPlaceholderOccurrences = 0;

  for (const path of await files()) {
    const metadata = await stat(path);
    const bytes = await readFile(path);
    const extension = extname(path).toLowerCase();
    const textScanned = isTextEvidence(path, bytes);
    let findings = {};
    let jsonKeyFindings = [];
    let localPathFindings = [];
    let approvedRemoteOccurrences = 0;
    let neutralPlaceholderOccurrences = 0;
    if (textScanned) {
      const text = bytes.toString('utf8');
      findings = sensitiveFindings(text);
      totalSensitiveFindings += Object.values(findings).reduce((sum, count) => sum + count, 0);
      localPathFindings = privateLocalPathFindings(text, context);
      totalPrivateLocalPathFindings += localPathFindings.length;
      approvedRemoteOccurrences = approvedRemotePathOccurrenceCount(text, context.approvedRemoteRoots);
      totalApprovedRemotePathOccurrences += approvedRemoteOccurrences;
      neutralPlaceholderOccurrences = neutralPlaceholderOccurrenceCount(text);
      totalNeutralPlaceholderOccurrences += neutralPlaceholderOccurrences;
      if (extension === '.json' || extension === '.jsonl') {
        try {
          const values = extension === '.jsonl'
            ? text.split(/\r?\n/gu).filter(Boolean).map((line) => JSON.parse(line))
            : [JSON.parse(text)];
          values.forEach((value, index) => forbiddenJsonKeys(
            value,
            extension === '.jsonl' ? `$[line:${index + 1}]` : '$',
            jsonKeyFindings,
          ));
        } catch {
          // A malformed JSON/JSONL artifact is handled by its owning evidence validator.
        }
        totalForbiddenJsonKeys += jsonKeyFindings.length;
      }
    }
    inventory.push({
      path: relative(root, path).split(sep).join('/'),
      bytes: metadata.size,
      sha256: sha256(bytes),
      textScanned,
      sensitiveFindings: findings,
      privateLocalPathFindings: Object.fromEntries([
        'linuxHomePath',
        'macOsUserPath',
        'windowsUserProfilePath',
        'exactPrivateWorkspaceRoot',
      ].map((category) => [category, localPathFindings.filter((finding) => finding.category === category).length])),
      approvedRemotePathOccurrences: approvedRemoteOccurrences,
      neutralPlaceholderOccurrences,
      forbiddenJsonKeys: jsonKeyFindings,
    });
  }

  return {
    inventory,
    totals: {
      sensitive: totalSensitiveFindings,
      forbiddenJsonKeys: totalForbiddenJsonKeys,
      privateLocalPaths: totalPrivateLocalPathFindings,
      approvedRemotePaths: totalApprovedRemotePathOccurrences,
      neutralPlaceholders: totalNeutralPlaceholderOccurrences,
    },
  };
}

function failIfFindings(scan) {
  const { totals, inventory } = scan;
  if (totals.sensitive === 0 && totals.forbiddenJsonKeys === 0 && totals.privateLocalPaths === 0) return;
  const privatePathFiles = inventory
    .filter((file) => Object.values(file.privateLocalPathFindings).some((count) => count !== 0))
    .map((file) => file.path)
    .join(',');
  console.error(`EVIDENCE_SANITIZATION_FAILED sensitive=${totals.sensitive} rawKeys=${totals.forbiddenJsonKeys} privateLocalPaths=${totals.privateLocalPaths} privatePathFiles=${privatePathFiles || '<none>'}`);
  process.exit(1);
}

async function main() {
  const context = {
    approvedRemoteRoots: await approvedRemoteRoots(),
    privateRoots: privateRoots(),
  };
  const generatedAt = await immutableEvidenceTimestamp();
  const selfTest = await runSelfTests(context, generatedAt);
  if (!verify) await writeFile(selfTestOutputPath, `${JSON.stringify(selfTest, null, 2)}\n`);
  const scan = await scanEvidence(context);
  failIfFindings(scan);

  if (verify) {
    const recorded = JSON.parse(await readFile(outputPath, 'utf8'));
    const currentByPath = new Map(scan.inventory.map((file) => [file.path, file]));
    const staleInventoryPaths = (recorded.inventory ?? [])
      .filter((file) => {
        const current = currentByPath.get(file.path);
        return current == null || current.bytes !== file.bytes || current.sha256 !== file.sha256;
      })
      .map((file) => file.path);
    if (recorded.status !== 'PASS'
      || recorded.privateLocalPathFindingCount !== 0
      || recorded.scannedFileCount !== recorded.inventory?.length
      || staleInventoryPaths.length !== 0) {
      console.error(`EVIDENCE_SANITIZATION_VERIFY_FAILED recorded validation is stale or not a clean PASS staleInventoryPaths=${staleInventoryPaths.join(',') || '<none>'}`);
      process.exit(1);
    }
    console.log(`EVIDENCE_SANITIZATION_VERIFY_PASS files=${scan.inventory.length} text=${scan.inventory.filter((file) => file.textScanned).length}`);
    console.log(`SANITIZATION_SELF_TESTS_PASS negative=${selfTest.negativeCaseCount} positive=${selfTest.positiveCaseCount} lifecycle=${selfTest.lifecycleCaseCount}`);
    console.log('ZERO_PRIVATE_LOCAL_PATHS ZERO_SENSITIVE_VALUES ZERO_FORBIDDEN_RAW_JSON_KEYS');
    return;
  }

  const validation = {
    schema: 'req-web-003-v8-evidence-sanitization-validation-v2',
    status: 'PASS',
    generatedAt,
    scannedFileCount: scan.inventory.length,
    textScannedFileCount: scan.inventory.filter((file) => file.textScanned).length,
    sensitiveValueFindingCount: scan.totals.sensitive,
    forbiddenRawJsonKeyCount: scan.totals.forbiddenJsonKeys,
    privateLocalPathFindingCount: scan.totals.privateLocalPaths,
    approvedRemoteOperationalPathOccurrenceCount: scan.totals.approvedRemotePaths,
    neutralPlaceholderOccurrenceCount: scan.totals.neutralPlaceholders,
    privateWorkspaceRootCount: context.privateRoots.length,
    approvedRemoteOperationalRootCount: context.approvedRemoteRoots.length,
    selfTest: {
      status: selfTest.status,
      caseCount: selfTest.caseCount,
      negativeCaseCount: selfTest.negativeCaseCount,
      positiveCaseCount: selfTest.positiveCaseCount,
      lifecycleCaseCount: selfTest.lifecycleCaseCount,
      output: 'evidence-sanitization-self-test.json',
      sha256: sha256(await readFile(selfTestOutputPath)),
    },
    generationBoundary: {
      defaultScanExclusions: [...generatedRelativePaths].sort(),
      finalVerificationCommand: 'node validate-evidence-sanitization.mjs --verify',
      finalVerificationScansGeneratedFiles: true,
    },
    declarations: {
      proxyCredentialInspected: false,
      proxyCredentialPrinted: false,
      proxyCredentialPersisted: false,
      rawBrowserHeadersPersisted: false,
      rawEnvironmentPersisted: false,
      sensitiveQueryValuesPersisted: false,
      privateLocalPathsPersisted: false,
      backendPreDeployFullIdClaimed: false,
    },
    inventory: scan.inventory,
  };
  await writeFile(outputPath, `${JSON.stringify(validation, null, 2)}\n`);
  console.log(`EVIDENCE_SANITIZATION_PASS files=${validation.scannedFileCount} text=${validation.textScannedFileCount}`);
  console.log(`SANITIZATION_SELF_TESTS_PASS negative=${selfTest.negativeCaseCount} positive=${selfTest.positiveCaseCount} lifecycle=${selfTest.lifecycleCaseCount}`);
  console.log(`APPROVED_REMOTE_PATH_OCCURRENCES=${scan.totals.approvedRemotePaths} NEUTRAL_PLACEHOLDERS=${scan.totals.neutralPlaceholders}`);
  console.log('PRIVATE_LOCAL_PATHS=0 SENSITIVE_VALUES=0 FORBIDDEN_RAW_JSON_KEYS=0 PROXY_CREDENTIAL_TOUCHED=0');
}

main().catch((error) => {
  const safeMessage = String(error?.message ?? error)
    .split(root).join('<evidence-root>')
    .split(repositoryRoot).join('<repo-root>')
    .replace(/\/home\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu, '<private-local-path>')
    .replace(/\/Users\/[^\s/"'`]+(?:\/[^\s"'`,;)\]}]+)+/gu, '<private-local-path>')
    .replace(/[A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/][^\\/\s"'`]+(?:[\\/][^\\/\s"'`,;)\]}]+)+/giu, '<private-local-path>');
  console.error(`EVIDENCE_SANITIZATION_INTERNAL_ERROR ${safeMessage}`);
  process.exit(1);
});
