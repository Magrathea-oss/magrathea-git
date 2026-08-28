#!/usr/bin/env node
/**
 * Rebuilds the exact source commit in an isolated temporary checkout, inventories
 * production and visual-preview bytes, fetches every deployed preview file, and
 * writes a sanitized equivalence receipt. It never captures credentials or raw
 * response headers and never mutates the endpoint.
 */
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { chmod, lstat, mkdir, mkdtemp, readFile, readdir, rm, writeFile } from 'node:fs/promises';
import { extname, relative, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { TextDecoder } from 'node:util';
import { fileURLToPath } from 'node:url';

const evidenceRoot = resolve(fileURLToPath(new URL('.', import.meta.url)));
const repositoryRoot = resolve(evidenceRoot, '..', '..', '..');
const args = Object.fromEntries(process.argv.slice(2).reduce((entries, value, index, all) => {
  if (value.startsWith('--')) entries.push([value.slice(2), all[index + 1]]);
  return entries;
}, []));
if (!args.output) throw new Error('Usage: generate-deployment-equivalence.mjs --output <report-path>');
const output = resolve(evidenceRoot, args.output);
const origin = process.env.LIVE_ORIGIN ?? 'http://192.168.5.161:8083';

const expected = Object.freeze({
  commit: '0ae85a9ef77ccd9d82749f5296b9558fb6bbd482',
  tree: '4bed6000a2f588599ba9e8fccbeb313b53c86e57',
  baselineId: 'BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1',
  baselineReceiptSha256: '4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395',
  featureSha256: '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c',
  productionManifestSha256: '71b0ee2c3bb61c32649a1e6bc81345feec91f711edd610cf99eed1a421a2d508',
  previewManifestSha256: '4e3935fce996afedd720ab42e360a55136d1f7dcb5bff3b70952b1320220bebd',
  indexSha256: '69ae57093a05c06d46c90f94e037146276937d0fcae881f7fcc5466edca2d004',
  javascriptPath: 'assets/index-CfyDo0_a.js',
  javascriptSha256: '37704e24db506d30f2752df870474d698b863599a55dacce198b914ab71bc3eb',
  stylesheetPath: 'assets/index-RRphaBW6.css',
  stylesheetSha256: 'fe9061260f93adb55810eb5e51b38800432a7443d070140b8de0c930b6573c83',
  iconManifestPath: 'assets/forge-icons-v3/icon-provenance.json',
  iconManifestSha256: 'bbda2ac16f129812db387d88820a31a940e3fdb132f31a07221245e3a3ccf147',
});
const semanticIcons = Object.freeze({
  'semantic-repository': Object.freeze({
    exactSourcePath: 'semantic-icons/icons/repository/glossy.svg',
    localPath: 'icons/semantic/repository/glossy.svg',
    sha256: 'ba80338476a13f27302bc6d7c999e9de8b13096cd19b06ebe9bc640416d40ca2',
  }),
  'semantic-codebase': Object.freeze({
    exactSourcePath: 'semantic-icons/icons/codebase/glossy.svg',
    localPath: 'icons/semantic/codebase/glossy.svg',
    sha256: 'a4087ad78895bd1cf5244a093994774cc71493ff3678d81aba17186991dae8aa',
  }),
  'semantic-users': Object.freeze({
    exactSourcePath: 'semantic-icons/icons/users/glossy.svg',
    localPath: 'icons/semantic/users/glossy.svg',
    sha256: 'd9bda765f43987db167e608bff74af92d0ed716ea2d601f1717cd0cb68cada7f',
  }),
});
const textualExtensions = new Set(['.html', '.js', '.css', '.json', '.svg']);
const utf8 = new TextDecoder('utf-8', { fatal: true });
const privatePathPatterns = Object.freeze({
  unixUserRoot: /(?:^|[^A-Za-z0-9])\/(?:home|Users|root)\//u,
  temporaryRoot: /(?:^|[^A-Za-z0-9])\/(?:(?:private\/)?tmp|var\/tmp|var\/folders)\//iu,
  fileUri: /(?:^|[^A-Za-z0-9])file:/iu,
  windowsDriveRoot: /(?:^|[^A-Za-z0-9])[A-Za-z]:(?:\\+|\/)/u,
  windowsUserRoot: /(?:[A-Za-z]:(?:\\+|\/)|\\+[^\\/]+(?:\\+|\/))Users(?:\\+|\/)/iu,
  backslashPrivateRoot: /(?:^|[^A-Za-z0-9])\\+(?:Users|home|root|tmp|temp)\\+/iu,
  homeShorthand: /(?:^|[^A-Za-z0-9])~(?:\\+|\/)/u,
  parentTraversal: /(?:^|[\\/])\.\.(?:[\\/]|$)/u,
});

function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function command(commandName, commandArgs, options = {}) {
  const result = spawnSync(commandName, commandArgs, {
    cwd: options.cwd ?? repositoryRoot,
    encoding: Object.hasOwn(options, 'encoding') ? options.encoding : 'utf8',
    input: options.input,
    maxBuffer: 128 * 1024 * 1024,
    env: { ...process.env, ...(options.env ?? {}) },
  });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    const outputText = `${String(result.stdout ?? '')}\n${String(result.stderr ?? '')}`;
    throw new Error(`${commandName} ${commandArgs[0] ?? ''} failed (${result.status}): ${outputText.slice(-1000)}`);
  }
  return result.stdout;
}
async function inventory(root) {
  const entries = [];
  async function visit(current) {
    for (const entry of (await readdir(current, { withFileTypes: true })).sort((left, right) => left.name.localeCompare(right.name))) {
      const path = resolve(current, entry.name);
      const name = relative(root, path).replaceAll('\\', '/');
      const metadata = await lstat(path);
      if (metadata.isSymbolicLink()) throw new Error(`Build inventory refuses symbolic output: ${name}`);
      if (metadata.isDirectory()) await visit(path);
      else if (metadata.isFile()) {
        const bytes = await readFile(path);
        entries.push({ path: name, bytes: bytes.length, mode: (metadata.mode & 0o777).toString(8).padStart(3, '0'), sha256: sha256(bytes) });
      } else throw new Error(`Build inventory refuses special output: ${name}`);
    }
  }
  await visit(root);
  return entries.sort((left, right) => left.path.localeCompare(right.path));
}
function manifestSha256(entries) {
  const canonical = entries.map((entry) => `${entry.mode} ${entry.bytes} ${entry.sha256}  ${entry.path}\n`).join('');
  return sha256(canonical);
}
function textPathFindings(text) {
  return Object.entries(privatePathPatterns).filter(([, pattern]) => pattern.test(text)).map(([name]) => name);
}
function scanCredentialMaterial(text) {
  const patterns = {
    jwt: /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/gu,
    bearer: /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/giu,
    privateKey: /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/gu,
    assignedSecret: /(?:client[_-]?secret|api[_-]?key)\s*[:=]\s*["'][^"']+["']/giu,
  };
  const counts = Object.fromEntries(Object.entries(patterns).map(([name, pattern]) => [name, [...text.matchAll(pattern)].length]));
  return { counts, total: Object.values(counts).reduce((sum, value) => sum + value, 0) };
}
function exactSourcePaths(value, output = []) {
  if (Array.isArray(value)) value.forEach((item) => exactSourcePaths(item, output));
  else if (value != null && typeof value === 'object') {
    if (Object.hasOwn(value, 'exactSourcePath')) output.push(value.exactSourcePath);
    Object.values(value).forEach((item) => exactSourcePaths(item, output));
  }
  return output;
}
function safeProvenancePath(value) {
  if (typeof value !== 'string' || value.trim().length === 0 || value.startsWith('/')
    || value.includes('\\') || value.includes('//') || /(?:^|[\\/])\.\.(?:[\\/]|$)/u.test(value)
    || /^(?:file:|~)/iu.test(value)) return false;
  if (/^(?:https?:\/\/|(?:npm|pkg|urn):|@)\S+$/iu.test(value)) return true;
  const segments = value.split('/');
  return segments.length >= 3 && /^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/u.test(segments[0])
    && segments.every((segment) => /^[A-Za-z0-9](?:[A-Za-z0-9._-]*[A-Za-z0-9])?$/u.test(segment));
}

let temporaryRoot;
try {
  const observedHead = command('git', ['rev-parse', 'HEAD']).trim();
  const observedTree = command('git', ['rev-parse', `${expected.commit}^{tree}`]).trim();
  if (observedHead !== expected.commit || observedTree !== expected.tree) {
    throw new Error(`Wrong source revision: commit=${observedHead} tree=${observedTree}`);
  }
  const featureBytes = command('git', ['show', `${expected.commit}:src/test/resources/features/github-familiar-original-web-navigation.feature`], { encoding: null });
  const baselineBytes = command('git', ['show', `${expected.commit}:docs/baseline-reqweb-v9-common-template-axis-receipt.md`], { encoding: null });
  if (sha256(featureBytes) !== expected.featureSha256 || sha256(baselineBytes) !== expected.baselineReceiptSha256) {
    throw new Error('Feature or baseline receipt hash does not match the approved V9 boundary');
  }

  temporaryRoot = await mkdtemp(resolve(tmpdir(), 'req-web-003-v9-equivalence-'));
  const checkout = resolve(temporaryRoot, 'source');
  await mkdir(checkout, { recursive: true });
  const archive = command('git', ['archive', '--format=tar', expected.commit, 'graphical-web-frontend'], { encoding: null });
  command('tar', ['-xf', '-', '-C', checkout], { input: archive, encoding: null });
  const frontend = resolve(checkout, 'graphical-web-frontend');
  const npmCache = resolve(temporaryRoot, 'npm-cache');
  command('npm', ['ci', '--no-audit', '--no-fund'], { cwd: frontend, env: { npm_config_cache: npmCache } });
  command('npm', ['run', 'build'], { cwd: frontend });
  command('npm', ['run', 'build:visual-preview'], { cwd: frontend });

  // Archive extraction can preserve executable source modes, while generated Vite
  // files are expected to be regular 0644 deployment files.
  for (const directory of ['dist', 'dist-visual-preview']) {
    const queue = [resolve(frontend, directory)];
    while (queue.length > 0) {
      const current = queue.pop();
      for (const entry of await readdir(current, { withFileTypes: true })) {
        const path = resolve(current, entry.name);
        if (entry.isDirectory()) queue.push(path);
        else if (entry.isFile()) await chmod(path, 0o644);
      }
    }
  }

  const productionEntries = await inventory(resolve(frontend, 'dist'));
  const previewEntries = await inventory(resolve(frontend, 'dist-visual-preview'));
  const productionManifestSha256 = manifestSha256(productionEntries);
  const previewManifestSha256 = manifestSha256(previewEntries);
  if (productionManifestSha256 !== expected.productionManifestSha256
    || previewManifestSha256 !== expected.previewManifestSha256) {
    throw new Error(`Rebuild manifest mismatch: production=${productionManifestSha256} preview=${previewManifestSha256}`);
  }

  const remoteEntries = [];
  const remoteTextAudit = [];
  const remoteBodies = new Map();
  let setCookieResponseCount = 0;
  let wwwAuthenticateResponseCount = 0;
  for (const localEntry of previewEntries) {
    const url = `${origin}/app/${localEntry.path}`;
    const response = await fetch(url, { redirect: 'error', cache: 'no-store', credentials: 'omit' });
    if (!response.ok) throw new Error(`Deployed file returned ${response.status}: ${localEntry.path}`);
    if (response.headers.has('set-cookie')) setCookieResponseCount += 1;
    if (response.headers.has('www-authenticate')) wwwAuthenticateResponseCount += 1;
    const bytes = Buffer.from(await response.arrayBuffer());
    const remoteEntry = { path: localEntry.path, bytes: bytes.length, mode: localEntry.mode, sha256: sha256(bytes), status: response.status };
    remoteEntries.push(remoteEntry);
    remoteBodies.set(localEntry.path, bytes);
    if (textualExtensions.has(extname(localEntry.path).toLowerCase())) {
      const text = utf8.decode(bytes);
      const pathFindings = textPathFindings(text);
      const credential = scanCredentialMaterial(text);
      let provenancePathCount = 0;
      let unsafeProvenancePathCount = 0;
      if (extname(localEntry.path).toLowerCase() === '.json') {
        const paths = exactSourcePaths(JSON.parse(text));
        provenancePathCount = paths.length;
        unsafeProvenancePathCount = paths.filter((value) => !safeProvenancePath(value)).length;
      }
      remoteTextAudit.push({
        path: localEntry.path,
        bytes: bytes.length,
        validUtf8: true,
        privatePathFindingCount: pathFindings.length,
        privatePathFindingKinds: pathFindings,
        credentialFindingCount: credential.total,
        provenancePathCount,
        unsafeProvenancePathCount,
      });
    }
  }
  const remoteComparable = remoteEntries.map(({ status: _status, ...entry }) => entry);
  const remoteManifestSha256 = manifestSha256(remoteComparable);
  const localRemoteDifferences = previewEntries.filter((entry, index) => JSON.stringify(entry) !== JSON.stringify(remoteComparable[index]));

  const iconManifest = JSON.parse(utf8.decode(remoteBodies.get(expected.iconManifestPath)));
  const semanticEvidence = Object.entries(semanticIcons).map(([semanticId, contract]) => {
    const item = iconManifest.assets?.find((asset) => asset.semanticId === semanticId);
    const deployedAssetPath = `assets/forge-icons-v3/${contract.localPath}`;
    const deployedBytes = remoteBodies.get(deployedAssetPath);
    return {
      semanticId,
      exactSourcePath: item?.exactSourcePath ?? null,
      localPath: item?.localPath ?? null,
      sourceSha256: item?.sourceSha256 ?? null,
      localSha256: item?.localSha256 ?? null,
      deployedSha256: deployedBytes == null ? null : sha256(deployedBytes),
      author: item?.author ?? null,
      assetStatus: item?.assetStatus ?? null,
      modifications: item?.modifications ?? null,
      intendedUiRoleCount: Array.isArray(item?.intendedUiRoles) ? item.intendedUiRoles.length : 0,
      licenseNeedsReview: /needs-review|needs review/iu.test(String(item?.licenseStatus ?? '')),
      passed: item?.exactSourcePath === contract.exactSourcePath
        && item?.localPath === contract.localPath
        && item?.sourceSha256 === contract.sha256
        && item?.localSha256 === contract.sha256
        && deployedBytes != null && sha256(deployedBytes) === contract.sha256
        && item?.author === 'Semantic Icons project'
        && item?.assetStatus === 'copied'
        && item?.modifications === 'none; copied byte-for-byte'
        && Array.isArray(item?.intendedUiRoles) && item.intendedUiRoles.length > 0
        && /needs-review|needs review/iu.test(String(item?.licenseStatus ?? '')),
    };
  });

  const productionIndex = productionEntries.find((item) => item.path === 'index.html');
  const previewIndex = previewEntries.find((item) => item.path === 'index.html');
  const productionJavaScript = productionEntries.find((item) => item.path.endsWith('.js'));
  const previewJavaScript = previewEntries.find((item) => item.path.endsWith('.js'));
  const productionJavaScriptText = utf8.decode(await readFile(resolve(frontend, 'dist', productionJavaScript.path)));
  const previewJavaScriptText = utf8.decode(await readFile(resolve(frontend, 'dist-visual-preview', previewJavaScript.path)));
  const productionPreviewSeparation = {
    distinctIndexBytes: productionIndex.sha256 !== previewIndex.sha256,
    distinctJavaScriptBytes: productionJavaScript.sha256 !== previewJavaScript.sha256,
    productionJavaScriptPath: productionJavaScript.path,
    productionJavaScriptSha256: productionJavaScript.sha256,
    previewJavaScriptPath: previewJavaScript.path,
    previewJavaScriptSha256: previewJavaScript.sha256,
    sharedStylesheetSha256: previewEntries.find((item) => item.path.endsWith('.css'))?.sha256,
    previewRelativePathBoundaryPresent: previewJavaScriptText.includes('relative-preview-path.invalid')
      && previewJavaScriptText.includes('preview requests require a relative /api/** path'),
    productionRelativePathBoundaryAbsent: !productionJavaScriptText.includes('relative-preview-path.invalid'),
    previewDefensiveAuthorizationRemovalPresent: previewJavaScriptText.includes('Authorization'),
    normalProductionAndPreviewAreSeparate: false,
  };
  productionPreviewSeparation.normalProductionAndPreviewAreSeparate = Object.entries(productionPreviewSeparation)
    .filter(([name]) => name !== 'normalProductionAndPreviewAreSeparate'
      && !name.endsWith('Path') && !name.endsWith('Sha256'))
    .every(([, value]) => value === true);

  const report = {
    schema: 'req-web-003-v9-deployment-equivalence-v1',
    outcome: localRemoteDifferences.length === 0
      && remoteManifestSha256 === expected.previewManifestSha256
      && remoteTextAudit.every((item) => item.privatePathFindingCount === 0
        && item.credentialFindingCount === 0 && item.unsafeProvenancePathCount === 0)
      && semanticEvidence.every((item) => item.passed)
      && productionPreviewSeparation.normalProductionAndPreviewAreSeparate
      ? 'PASS' : 'FAIL',
    generatedAt: new Date().toISOString(),
    source: {
      commit: expected.commit,
      tree: observedTree,
      featureSha256: sha256(featureBytes),
      baselineId: expected.baselineId,
      baselineReceiptSha256: sha256(baselineBytes),
      materialization: 'git archive of exact commit',
    },
    target: '192.168.5.161:8083/app/index.html#/groups',
    requestPolicy: 'GET-only, no credential, no cookie, no mutation',
    expected,
    localBuild: {
      production: { fileCount: productionEntries.length, totalBytes: productionEntries.reduce((sum, item) => sum + item.bytes, 0), manifestSha256: productionManifestSha256, entries: productionEntries },
      visualPreview: { fileCount: previewEntries.length, totalBytes: previewEntries.reduce((sum, item) => sum + item.bytes, 0), manifestSha256: previewManifestSha256, entries: previewEntries },
    },
    remote: {
      fileCount: remoteEntries.length,
      totalBytes: remoteEntries.reduce((sum, item) => sum + item.bytes, 0),
      manifestSha256: remoteManifestSha256,
      entries: remoteEntries,
      setCookieResponseCount,
      wwwAuthenticateResponseCount,
    },
    equivalence: {
      localRemoteDifferenceCount: localRemoteDifferences.length,
      differingPaths: localRemoteDifferences.map((item) => item.path),
      allTwentyFilesEquivalent: previewEntries.length === 20 && remoteEntries.length === 20 && localRemoteDifferences.length === 0,
    },
    productionPreviewSeparation,
    deployedTextAudit: {
      scannedFileCount: remoteTextAudit.length,
      extensions: [...new Set(remoteTextAudit.map((item) => extname(item.path).slice(1)))].sort(),
      privatePathFindingCount: remoteTextAudit.reduce((sum, item) => sum + item.privatePathFindingCount, 0),
      credentialFindingCount: remoteTextAudit.reduce((sum, item) => sum + item.credentialFindingCount, 0),
      provenancePathCount: remoteTextAudit.reduce((sum, item) => sum + item.provenancePathCount, 0),
      unsafeProvenancePathCount: remoteTextAudit.reduce((sum, item) => sum + item.unsafeProvenancePathCount, 0),
      files: remoteTextAudit,
    },
    semanticIcons: semanticEvidence,
    credentialsCaptured: false,
    rawHeadersPersisted: false,
    rawBodiesPersisted: false,
    remoteMutationPerformed: false,
  };
  if (report.outcome !== 'PASS') throw new Error('Deployment-equivalence report failed its own closed checks');
  await mkdir(resolve(output, '..'), { recursive: true });
  await writeFile(output, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
  console.log(`DEPLOYMENT_EQUIVALENCE_PASS files=${report.remote.fileCount} bytes=${report.remote.totalBytes} manifest=${report.remote.manifestSha256}`);
} finally {
  if (temporaryRoot) await rm(temporaryRoot, { recursive: true, force: true });
}
