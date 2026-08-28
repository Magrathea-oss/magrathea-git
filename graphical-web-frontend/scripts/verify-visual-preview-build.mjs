import { createHash } from 'node:crypto';
import { readFile, readdir } from 'node:fs/promises';
import { basename, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { verifyEmittedPathPolicy } from './emitted-output-path-policy.mjs';

const FRONTEND_ROOT = fileURLToPath(new URL('../', import.meta.url));
const SOURCE_INDEX = join(FRONTEND_ROOT, 'index.html');
const PREVIEW_ENTRY = join(FRONTEND_ROOT, 'src/app/preview-main.js');
const OUTPUT_ROOT = join(FRONTEND_ROOT, 'dist-visual-preview');
const OUTPUT_INDEX = join(OUTPUT_ROOT, 'index.html');
const PRODUCTION_ENTRY_URL = '/src/app/main.js';
const PREVIEW_ENTRY_URL = '/src/app/preview-main.js';
const APP_BASE = '/app/';

function invariant(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function occurrenceCount(value, expected) {
  return value.split(expected).length - 1;
}

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

async function listFiles(root, current = root) {
  const entries = await readdir(current, { withFileTypes: true });
  const nested = await Promise.all(entries.map(async (entry) => {
    const path = join(current, entry.name);
    if (entry.isDirectory()) {
      return listFiles(root, path);
    }
    return entry.isFile() ? [path] : [];
  }));
  return nested.flat().sort();
}

function outputPath(publicUrl) {
  invariant(publicUrl.startsWith(APP_BASE), `Unexpected output URL outside ${APP_BASE}: ${publicUrl}`);
  const outputRelativePath = publicUrl.slice(APP_BASE.length);
  invariant(
    outputRelativePath.length > 0 && !outputRelativePath.split('/').includes('..'),
    `Unsafe output URL: ${publicUrl}`,
  );
  return join(OUTPUT_ROOT, outputRelativePath);
}

function isContentHashedAsset(publicUrl, extension) {
  return new RegExp(`^${APP_BASE}assets/.+-[A-Za-z0-9_-]{8,}\\.${extension}$`, 'u')
    .test(publicUrl);
}

const [sourceHtml, previewEntrySource, outputHtml, outputFiles] = await Promise.all([
  readFile(SOURCE_INDEX, 'utf8'),
  readFile(PREVIEW_ENTRY, 'utf8'),
  readFile(OUTPUT_INDEX, 'utf8'),
  listFiles(OUTPUT_ROOT),
]);

invariant(
  occurrenceCount(sourceHtml, PRODUCTION_ENTRY_URL) === 1,
  'The authoritative index.html must retain exactly one production main.js entry.',
);
invariant(
  !sourceHtml.includes(PREVIEW_ENTRY_URL),
  'The authoritative index.html must not be rewritten to the preview entry.',
);
invariant(
  !previewEntrySource.includes("from './auth.js'")
    && !previewEntrySource.includes('from "./auth.js"'),
  'preview-main.js must not compose auth.js.',
);
invariant(
  !previewEntrySource.includes("from './test-bearer-bootstrap.js'")
    && !previewEntrySource.includes('from "./test-bearer-bootstrap.js"'),
  'preview-main.js must not compose the test bearer bootstrap.',
);

for (const shellMarker of [
  '<header class="app-header global-bar">',
  'id="app"',
  'id="breadcrumbs"',
  'id="view-region"',
  'Magrathea',
]) {
  invariant(outputHtml.includes(shellMarker), `Visual shell marker is absent: ${shellMarker}`);
}
invariant(
  !outputHtml.includes(PRODUCTION_ENTRY_URL) && !outputHtml.includes(PREVIEW_ENTRY_URL),
  'Built preview index.html must reference only generated entry assets.',
);

const scriptUrls = [...outputHtml.matchAll(/<script\b[^>]*\bsrc="([^"]+\.js)"[^>]*>/gu)]
  .map((match) => match[1]);
const stylesheetUrls = [...outputHtml.matchAll(/<link\b[^>]*\bhref="([^"]+\.css)"[^>]*>/gu)]
  .map((match) => match[1]);

invariant(scriptUrls.length === 1, `Expected one generated JavaScript entry, found ${scriptUrls.length}.`);
invariant(stylesheetUrls.length === 1, `Expected one generated stylesheet, found ${stylesheetUrls.length}.`);
invariant(isContentHashedAsset(scriptUrls[0], 'js'), `JavaScript entry is not content-hashed: ${scriptUrls[0]}`);
invariant(isContentHashedAsset(stylesheetUrls[0], 'css'), `Stylesheet is not content-hashed: ${stylesheetUrls[0]}`);

const referencedAssetPaths = [...scriptUrls, ...stylesheetUrls].map(outputPath);
const referencedAssetBytes = await Promise.all(referencedAssetPaths.map((path) => readFile(path)));
const emittedCodeAssets = outputFiles.filter((path) => /\.(?:js|css)$/u.test(path));
invariant(
  emittedCodeAssets.length === referencedAssetPaths.length,
  'The visual-preview output contains unreferenced JavaScript or CSS assets.',
);
for (const emittedPath of emittedCodeAssets) {
  const emittedUrl = `${APP_BASE}${relative(OUTPUT_ROOT, emittedPath).replaceAll('\\', '/')}`;
  const extension = emittedPath.endsWith('.js') ? 'js' : 'css';
  invariant(isContentHashedAsset(emittedUrl, extension), `Emitted asset is not content-hashed: ${emittedUrl}`);
}

const javascript = referencedAssetBytes[0].toString('utf8');
invariant(
  javascript.includes('relative-preview-path.invalid')
    && javascript.includes('preview requests require a relative /api/** path'),
  'Generated JavaScript does not contain the credential-free preview request boundary.',
);

const forbiddenTextPatterns = [
  ['ephemeral test bearer global', /__MAGRATHEA_TEST_BEARER__/u],
  ['credential exchange endpoint', /local-credential-exchange/u],
  ['JWT value', /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/u],
  ['opaque bearer value', /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/u],
  ['private key material', /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/u],
  ['client secret material', /client[_-]?secret\s*[:=]\s*["'][^"']+["']/iu],
  ['API key material', /api[_-]?key\s*[:=]\s*["'][^"']+["']/iu],
];
const scannableOutput = `${outputHtml}\n${javascript}`;
for (const [label, pattern] of forbiddenTextPatterns) {
  invariant(!pattern.test(scannableOutput), `Generated visual preview contains ${label}.`);
}

invariant(
  javascript.includes('Authorization'),
  'The preview request boundary must retain its defensive Authorization removal.',
);

const pathPolicyReceipt = await verifyEmittedPathPolicy({
  outputRoot: OUTPUT_ROOT,
  checkoutRoot: join(FRONTEND_ROOT, '..'),
  outputLabel: 'visual-preview dist',
});

for (const [publicUrl, bytes] of [...scriptUrls, ...stylesheetUrls].map(
  (url, index) => [url, referencedAssetBytes[index]],
)) {
  console.log(`PASS ${basename(publicUrl)} SHA-256 ${sha256(bytes)}`);
}
console.log('PASS visual-preview index preserves the authoritative shell and uses generated assets');
console.log(
  `PASS emitted path policy scanned ${pathPolicyReceipt.scannedFileCount} `
    + `${pathPolicyReceipt.extensions.map((value) => value.toUpperCase()).join('/')} files`,
);
console.log('PASS visual-preview entry is isolated from production authentication composition');
console.log('PASS visual-preview output contains no bearer/JWT values, credential exchange, or secret material');
