#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { lstat, readFile, readdir, realpath, writeFile } from 'node:fs/promises';
import { basename, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const evidenceRoot = resolve(fileURLToPath(new URL('.', import.meta.url)));
const frontendRoot = resolve(evidenceRoot, '../..');
const distRoot = resolve(frontendRoot, 'dist-visual-preview');
const outputPath = resolve(evidenceRoot, 'local-deployment-manifest.json');
const greenReportPath = resolve(evidenceRoot, 'green', 'report.json');
const baselineId = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';
const baselineReceiptSha256 = 'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9';

function invariant(condition, message) {
  if (!condition) throw new Error(message);
}

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

function immutableEvidenceTimestamp(report) {
  const timestamp = report?.generatedAt;
  invariant(report?.status === 'validated'
    && report?.outcome === 'GREEN'
    && report?.baselineId === baselineId
    && typeof timestamp === 'string'
    && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/u.test(timestamp)
    && Number.isFinite(Date.parse(timestamp)),
  'Green report does not bind a canonical immutable evidence timestamp');
  return timestamp;
}

function credentialMaterial(source) {
  const text = String(source);
  return {
    testBearerBootstrapMarkers: [...text.matchAll(/__MAGRATHEA_TEST_BEARER__/gu)].length,
    credentialExchangeReferences: [...text.matchAll(/local-credential-exchange/gu)].length,
    jwtValues: [...text.matchAll(/\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/gu)].length,
    opaqueBearerValues: [...text.matchAll(/Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/giu)].length,
    privateKeyBlocks: [...text.matchAll(/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/gu)].length,
    assignedClientSecrets: [...text.matchAll(/client[_-]?secret\s*[:=]\s*["'][^"']+["']/giu)].length,
    assignedApiKeys: [...text.matchAll(/api[_-]?key\s*[:=]\s*["'][^"']+["']/giu)].length,
  };
}

async function collect(current = distRoot) {
  const entries = await readdir(current, { withFileTypes: true });
  const files = [];
  for (const entry of entries.sort((left, right) => left.name.localeCompare(right.name))) {
    const path = resolve(current, entry.name);
    const metadata = await lstat(path);
    invariant(!metadata.isSymbolicLink(), `Symlink is forbidden: ${path}`);
    if (metadata.isDirectory()) {
      files.push(...await collect(path));
      continue;
    }
    invariant(metadata.isFile(), `Only regular files are deployable: ${path}`);
    const canonical = await realpath(path);
    invariant(canonical === path, `Canonical path differs: ${path}`);
    invariant(canonical.startsWith(`${distRoot}${sep}`), `File escapes dist root: ${canonical}`);
    const relativePath = relative(distRoot, canonical).split(sep).join('/');
    invariant(relativePath.length > 0
      && !relativePath.startsWith('/')
      && !relativePath.split('/').includes('..')
      && !relativePath.includes('\\')
      && !relativePath.includes('\0')
      && !relativePath.startsWith('.'), `Unsafe relative path: ${relativePath}`);
    const bytes = await readFile(path);
    const findings = credentialMaterial(bytes.toString('utf8'));
    files.push({
      path: relativePath,
      bytes: bytes.length,
      sha256: sha256(bytes),
      mode: (metadata.mode & 0o777).toString(8).padStart(3, '0'),
      credentialMaterial: findings,
      credentialMaterialTotal: Object.values(findings).reduce((sum, count) => sum + count, 0),
    });
  }
  return files;
}

const canonicalDistRoot = await realpath(distRoot);
invariant(canonicalDistRoot === distRoot, 'dist-visual-preview is not the expected canonical path');
const files = await collect();
invariant(files.length > 0, 'No deployment files found');
invariant(new Set(files.map((file) => file.path)).size === files.length, 'Duplicate deployment path');
invariant(files.every((file) => file.credentialMaterialTotal === 0), 'Credential material found');
const index = files.find((file) => file.path === 'index.html');
invariant(index != null, 'index.html is absent');
const indexSource = await readFile(resolve(distRoot, 'index.html'), 'utf8');
const javascriptPaths = [...indexSource.matchAll(/<script\b[^>]*\bsrc="\/app\/(assets\/[^"]+\.js)"[^>]*>/gu)]
  .map((match) => match[1]);
const stylesheetPaths = [...indexSource.matchAll(/<link\b[^>]*\bhref="\/app\/(assets\/[^"]+\.css)"[^>]*>/gu)]
  .map((match) => match[1]);
invariant(javascriptPaths.length === 1, `Expected one JavaScript reference, found ${javascriptPaths.length}`);
invariant(stylesheetPaths.length === 1, `Expected one stylesheet reference, found ${stylesheetPaths.length}`);
invariant(/^assets\/index-[A-Za-z0-9_-]{8,}\.js$/u.test(javascriptPaths[0]), 'JavaScript is not content-hashed');
invariant(/^assets\/index-[A-Za-z0-9_-]{8,}\.css$/u.test(stylesheetPaths[0]), 'Stylesheet is not content-hashed');
const javascript = files.find((file) => file.path === javascriptPaths[0]);
const stylesheet = files.find((file) => file.path === stylesheetPaths[0]);
invariant(javascript != null && stylesheet != null, 'Referenced code assets are absent');
const emittedCodeAssets = files.filter((file) => /\.(?:js|css)$/u.test(file.path));
invariant(emittedCodeAssets.length === 2, 'Unexpected emitted JavaScript/CSS inventory');
const allText = (await Promise.all(files.map(async (file) => (
  await readFile(resolve(distRoot, file.path), 'utf8')
)))).join('\n');
const forbiddenRefreshMarkers = Object.fromEntries([
  'refresh-repository-action', 'forge-refresh', 'refresh-slot', 'refresh-spacer',
].map((marker) => [marker, allText.split(marker).length - 1]));
const forbiddenVendorIdentifiers = Object.fromEntries([
  'github', 'gitlab', 'octicon', 'octocat', 'invertocat', 'tanuki',
].map((identifier) => [
  identifier,
  allText.toLowerCase().split(identifier).length - 1,
]));
invariant(Object.values(forbiddenRefreshMarkers).every((count) => count === 0), 'Refresh remains in deployable bytes');
invariant(Object.values(forbiddenVendorIdentifiers).every((count) => count === 0), 'Vendor identifier remains in deployable bytes');
const iconManifestFile = files.find((file) => file.path === 'assets/forge-icons-v3/icon-provenance.json');
invariant(iconManifestFile != null, 'Icon provenance manifest is absent');
const iconManifest = JSON.parse(await readFile(resolve(distRoot, iconManifestFile.path), 'utf8'));
invariant(iconManifest.productionImplementation?.receiptId === baselineId
  && iconManifest.productionImplementation?.receiptSha256 === baselineReceiptSha256
  && iconManifest.productionImplementation?.status === 'approved', 'V8 icon receipt mismatch');
invariant((iconManifest.assets ?? []).length === 14, 'Expected 14 authorized icon assets');
invariant(!(iconManifest.assets ?? []).some((asset) => /refresh/iu.test(asset.semanticId)), 'Refresh icon remains registered');

const greenReport = JSON.parse(await readFile(greenReportPath, 'utf8'));
const generatedAt = immutableEvidenceTimestamp(greenReport);
const manifest = {
  schema: 'req-web-003-v8-deployment-input-manifest-v1',
  baselineId,
  baselineReceiptSha256,
  sourceRevision: {
    commit: '5dc85c6fa5aa530e783a121267d291459a22b000',
    tree: '90e5764d56039ce9a8db1ccd266676c4117f8a71',
    gherkinWidthRefinementCommit: 'acbcdde113d6a2db10769b26d950e3a0ef177fb9',
    productionCommit: '2b166dc1d8ba6c25861b84510bb1e9f40909746f',
  },
  generatedAt,
  sourceDirectory: 'graphical-web-frontend/dist-visual-preview',
  deployTarget: '/home/pop/magrathea-spa-visual/app',
  fileCount: files.length,
  totalBytes: files.reduce((sum, file) => sum + file.bytes, 0),
  pathHygiene: {
    canonicalRoot: true,
    regularFilesOnly: true,
    symlinkCount: 0,
    escapeCount: 0,
    unsafePathCount: 0,
  },
  credentialHygiene: {
    scannedFileCount: files.length,
    findingCount: files.reduce((sum, file) => sum + file.credentialMaterialTotal, 0),
    credentialValuesPersisted: false,
  },
  contentHashedEntries: {
    javascript: { path: javascript.path, sha256: javascript.sha256, bytes: javascript.bytes },
    stylesheet: { path: stylesheet.path, sha256: stylesheet.sha256, bytes: stylesheet.bytes },
  },
  index: { path: index.path, sha256: index.sha256, bytes: index.bytes },
  iconManifest: {
    path: iconManifestFile.path,
    sha256: iconManifestFile.sha256,
    bytes: iconManifestFile.bytes,
    assetCount: iconManifest.assets.length,
  },
  forbiddenRefreshMarkers,
  forbiddenVendorIdentifiers,
  files: files.map(({ credentialMaterial, credentialMaterialTotal, ...file }) => file),
};
await writeFile(outputPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`DEPLOYMENT_INPUT_VALID files=${manifest.fileCount} bytes=${manifest.totalBytes}`);
console.log(`INDEX_SHA256 ${manifest.index.sha256}`);
console.log(`JAVASCRIPT ${manifest.contentHashedEntries.javascript.path} ${manifest.contentHashedEntries.javascript.sha256}`);
console.log(`STYLESHEET ${manifest.contentHashedEntries.stylesheet.path} ${manifest.contentHashedEntries.stylesheet.sha256}`);
console.log(`ICON_MANIFEST_SHA256 ${manifest.iconManifest.sha256}`);
console.log('PATH_HYGIENE_PASS SECRET_HYGIENE_PASS REFRESH_ABSENCE_PASS VENDOR_BOUNDARY_PASS');
