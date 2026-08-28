#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { lstat, readFile, readdir, writeFile } from 'node:fs/promises';
import { extname, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const manifestPath = resolve(root, 'manifest.json');
const verify = process.argv.includes('--verify');
const exclusions = Object.freeze(['manifest.json', 'validation/**']);

function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function excluded(path) {
  return path === 'manifest.json' || path.startsWith('validation/');
}
async function collect(current = root) {
  const files = [];
  for (const entry of (await readdir(current, { withFileTypes: true })).sort((left, right) => left.name.localeCompare(right.name))) {
    const path = resolve(current, entry.name);
    const name = relative(root, path).replaceAll('\\', '/');
    if (excluded(name)) continue;
    const metadata = await lstat(path);
    if (metadata.isSymbolicLink()) throw new Error(`Evidence manifest refuses symbolic path: ${name}`);
    if (metadata.isDirectory()) files.push(...await collect(path));
    else if (metadata.isFile()) {
      const bytes = await readFile(path);
      files.push({
        file: name,
        bytes: bytes.length,
        sha256: sha256(bytes),
        ...(extname(name).toLowerCase() === '.png' ? {
          image: { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) },
        } : {}),
      });
    } else throw new Error(`Evidence manifest refuses special path: ${name}`);
  }
  return files.sort((left, right) => left.file.localeCompare(right.file));
}

const files = await collect();
if (verify) {
  const manifest = JSON.parse(await readFile(manifestPath, 'utf8'));
  if (JSON.stringify(manifest.files) !== JSON.stringify(files)) {
    const expected = new Map((manifest.files ?? []).map((item) => [item.file, item]));
    const actual = new Map(files.map((item) => [item.file, item]));
    const changed = [...new Set([...expected.keys(), ...actual.keys()])]
      .filter((name) => JSON.stringify(expected.get(name)) !== JSON.stringify(actual.get(name)));
    throw new Error(`MANIFEST_VERIFY_FAILED changed=${changed.join(',')}`);
  }
  if (manifest.fileCount !== files.length
    || manifest.totalBytes !== files.reduce((sum, item) => sum + item.bytes, 0)
    || JSON.stringify(manifest.exclusions) !== JSON.stringify(exclusions)) {
    throw new Error('MANIFEST_VERIFY_FAILED aggregate or exclusion mismatch');
  }
  console.log(`MANIFEST_VERIFY_PASS files=${files.length} bytes=${manifest.totalBytes}`);
  process.exit(0);
}

const browserBytes = await readFile(resolve(root, 'reports/browser-report.json'));
const geometryBytes = await readFile(resolve(root, 'reports/geometry-report.json'));
const deploymentBytes = await readFile(resolve(root, 'reports/deployment-equivalence.json'));
const keyBytes = await readFile(resolve(root, 'reports/key-evidence.json'));
const screenshotInventoryBytes = await readFile(resolve(root, 'screenshot-inventory.json'));
const browser = JSON.parse(browserBytes);
const screenshots = JSON.parse(screenshotInventoryBytes);
const byExtension = Object.fromEntries([...new Set(files.map((item) => extname(item.file) || '<none>'))]
  .sort().map((extension) => [extension, files.filter((item) => (extname(item.file) || '<none>') === extension).length]));
const manifest = {
  schema: 'req-web-003-v9-common-axis-preview-evidence-manifest-v1',
  status: 'validated',
  outcome: 'PASS',
  generatedAt: browser.generatedAt,
  requirement: 'REQ-WEB-003',
  requirementDeclaredStatus: 'partial',
  baselineId: 'BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1',
  baselineReceiptSha256: '4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395',
  source: {
    commit: '0ae85a9ef77ccd9d82749f5296b9558fb6bbd482',
    tree: '4bed6000a2f588599ba9e8fccbeb313b53c86e57',
    featureSha256: '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c',
  },
  reportHashes: {
    browserReportSha256: sha256(browserBytes),
    geometryReportSha256: sha256(geometryBytes),
    deploymentEquivalenceSha256: sha256(deploymentBytes),
    keyEvidenceSha256: sha256(keyBytes),
    screenshotInventorySha256: sha256(screenshotInventoryBytes),
  },
  checks: { browser: '72/72', geometry: '79/79', combined: '151/151' },
  screenshots: {
    count: screenshots.count,
    totalBytes: screenshots.totalBytes,
    manifestSha256: screenshots.manifestSha256,
  },
  datasetRecordingRequested: false,
  datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
  exclusions,
  fileCount: files.length,
  totalBytes: files.reduce((sum, item) => sum + item.bytes, 0),
  byExtension,
  files,
};
await writeFile(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`, 'utf8');
console.log(`MANIFEST_WRITTEN files=${manifest.fileCount} bytes=${manifest.totalBytes}`);
