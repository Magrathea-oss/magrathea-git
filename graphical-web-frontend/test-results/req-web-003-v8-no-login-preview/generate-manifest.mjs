#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { lstat, readFile, readdir, writeFile } from 'node:fs/promises';
import { extname, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const manifestPath = resolve(root, 'manifest.json');
const excluded = new Set([
  'manifest.json',
  'commands/manifest-generation-command.txt',
  'commands/manifest-generation-output.txt',
]);
const verify = process.argv.includes('--verify');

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

async function collect(current = root) {
  const entries = await readdir(current, { withFileTypes: true });
  const files = [];
  for (const entry of entries.sort((left, right) => left.name.localeCompare(right.name))) {
    const path = resolve(current, entry.name);
    const relativePath = relative(root, path).split(sep).join('/');
    if (excluded.has(relativePath)) continue;
    const metadata = await lstat(path);
    if (metadata.isSymbolicLink()) throw new Error(`Manifest refuses symlink: ${relativePath}`);
    if (metadata.isDirectory()) files.push(...await collect(path));
    else if (metadata.isFile()) {
      const bytes = await readFile(path);
      files.push({
        file: relativePath,
        bytes: bytes.length,
        sha256: sha256(bytes),
        ...(extname(path) === '.png' && bytes.length >= 24 ? {
          image: { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) },
        } : {}),
      });
    } else throw new Error(`Manifest refuses special file: ${relativePath}`);
  }
  return files.sort((left, right) => left.file.localeCompare(right.file));
}

const files = await collect();
if (verify) {
  const manifest = JSON.parse(await readFile(manifestPath, 'utf8'));
  const expected = manifest.files ?? [];
  if (JSON.stringify(expected) !== JSON.stringify(files)) {
    const expectedByName = new Map(expected.map((file) => [file.file, file]));
    const actualByName = new Map(files.map((file) => [file.file, file]));
    const changed = [...new Set([...expectedByName.keys(), ...actualByName.keys()])]
      .filter((name) => JSON.stringify(expectedByName.get(name)) !== JSON.stringify(actualByName.get(name)));
    throw new Error(`MANIFEST_VERIFY_FAILED changed=${changed.join(',')}`);
  }
  if (manifest.fileCount !== files.length
    || manifest.totalBytes !== files.reduce((sum, file) => sum + file.bytes, 0)) {
    throw new Error('MANIFEST_VERIFY_FAILED aggregate mismatch');
  }
  console.log(`MANIFEST_VERIFY_PASS files=${files.length}`);
  process.exit(0);
}

const byExtension = {};
for (const file of files) {
  const extension = extname(file.file) || '<none>';
  byExtension[extension] = (byExtension[extension] ?? 0) + 1;
}
const report = JSON.parse(await readFile(resolve(root, 'green/report.json'), 'utf8'));
const redReport = JSON.parse(await readFile(resolve(root, 'red/report.json'), 'utf8'));
const manifest = {
  schema: 'req-web-003-v8-no-login-preview-evidence-manifest-v1',
  baselineId: 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1',
  baselineReceiptSha256: 'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9',
  sourceRevision: {
    commit: '5dc85c6fa5aa530e783a121267d291459a22b000',
    tree: '90e5764d56039ce9a8db1ccd266676c4117f8a71',
    gherkinWidthRefinementCommit: 'acbcdde113d6a2db10769b26d950e3a0ef177fb9',
    productionCommit: '2b166dc1d8ba6c25861b84510bb1e9f40909746f',
  },
  generatedAt: immutableEvidenceTimestamp(report),
  status: 'validated',
  redGreen: {
    redOutcome: redReport.outcome,
    redPassedAssertions: redReport.passedChecks,
    redAssertionCount: redReport.counts.assertions,
    redReportSha256: sha256(await readFile(resolve(root, 'red/report.json'))),
    greenOutcome: report.outcome,
    greenPassedAssertions: report.passedChecks,
    greenAssertionCount: report.counts.assertions,
    greenReportSha256: sha256(await readFile(resolve(root, 'green/report.json'))),
  },
  captureCounts: {
    red: redReport.artifacts.length,
    green: report.artifacts.length,
    exactCode: 3,
  },
  datasetRecordingRequested: false,
  datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
  exclusions: [...excluded].sort(),
  fileCount: files.length,
  totalBytes: files.reduce((sum, file) => sum + file.bytes, 0),
  byExtension,
  files,
};
await writeFile(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`MANIFEST_WRITTEN files=${manifest.fileCount} bytes=${manifest.totalBytes}`);
