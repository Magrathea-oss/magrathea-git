import { createHash } from 'node:crypto';
import { readFile, readdir } from 'node:fs/promises';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { verifyEmittedPathPolicy } from './emitted-output-path-policy.mjs';

const FRONTEND_ROOT = fileURLToPath(new URL('../', import.meta.url));
const V3_SOURCE_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v3',
);
const V8_SOURCE_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v8',
);
const PUBLIC_ROOT = join(FRONTEND_ROOT, 'public/assets/forge-icons-v3');
const DIST_ROOT = join(FRONTEND_ROOT, 'dist/assets/forge-icons-v3');
const MANIFEST_NAME = 'icon-provenance.json';
const EXPECTED_ASSET_COUNT = 14;
const EXPECTED_GENERIC_COUNT = 3;
const EXPECTED_CUSTOM_COUNT = 11;
const V8_RECEIPT_SHA256 =
  'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9';
const V8_SPRITE_SHA256 =
  '1877a4e9ea6a0c0f0df345d8a6ca70dc4dd2ece96aa1eb4088b25836d3cf7778';

function invariant(condition, message) {
  if (!condition) throw new Error(message);
}

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

async function loadManifest(root) {
  const bytes = await readFile(join(root, MANIFEST_NAME));
  return { bytes, value: JSON.parse(bytes.toString('utf8')) };
}

async function listFiles(root, current = root) {
  const entries = await readdir(current, { withFileTypes: true });
  const nested = await Promise.all(entries.map(async (entry) => {
    const path = join(current, entry.name);
    if (entry.isDirectory()) return listFiles(root, path);
    return entry.isFile()
      ? [path.slice(root.length + 1).replaceAll('\\', '/')]
      : [];
  }));
  return nested.flat().sort();
}

const [v3, production, emitted, v8Sprite] = await Promise.all([
  loadManifest(V3_SOURCE_ROOT),
  loadManifest(PUBLIC_ROOT),
  loadManifest(DIST_ROOT),
  readFile(join(V8_SOURCE_ROOT, 'icons.svg')),
]);

invariant(
  emitted.bytes.equals(production.bytes),
  'Vite changed or failed to copy the production icon manifest byte-for-byte.',
);
invariant(
  production.value.assets.length === EXPECTED_ASSET_COUNT,
  `Expected ${EXPECTED_ASSET_COUNT} production icons, found ${production.value.assets.length}.`,
);
invariant(
  production.value.assets.filter(({ assetStatus }) => assetStatus === 'copied').length
    === EXPECTED_GENERIC_COUNT,
  `The production manifest must contain ${EXPECTED_GENERIC_COUNT} copied Semantic Icons.`,
);
invariant(
  production.value.assets.filter(({ assetStatus }) => assetStatus === 'custom').length
    === EXPECTED_CUSTOM_COUNT,
  `The production manifest must contain ${EXPECTED_CUSTOM_COUNT} custom Magrathea icons.`,
);
invariant(
  production.value.productionImplementation?.receiptSha256 === V8_RECEIPT_SHA256,
  'The icon manifest is not bound to the approved V8 production receipt.',
);
invariant(
  sha256(v8Sprite) === V8_SPRITE_SHA256,
  'The approved V8 sprite source changed.',
);

const removedAssets = production.value.assets.filter((asset) => (
  Object.values(asset).some((value) => String(value).toLowerCase().includes('refresh'))
));
invariant(removedAssets.length === 0, 'The removed repository reread icon remains registered.');

const expectedPaths = production.value.assets.map(({ localPath }) => localPath).sort();
const emittedFiles = await listFiles(DIST_ROOT);
invariant(
  JSON.stringify(emittedFiles) === JSON.stringify([
    MANIFEST_NAME,
    ...expectedPaths,
  ].sort()),
  `The emitted icon subtree does not exactly match the ${EXPECTED_ASSET_COUNT} manifest assets plus provenance.`,
);

const v3ById = new Map(v3.value.assets.map((asset) => [asset.semanticId, asset]));
const inventoryLines = [];
for (const asset of production.value.assets) {
  const [publicBytes, emittedBytes] = await Promise.all([
    readFile(join(PUBLIC_ROOT, asset.localPath)),
    readFile(join(DIST_ROOT, asset.localPath)),
  ]);
  invariant(
    emittedBytes.equals(publicBytes),
    `Emitted asset bytes differ from production for ${asset.semanticId}.`,
  );
  invariant(
    sha256(publicBytes) === asset.localSha256,
    `Production local hash mismatch for ${asset.semanticId}.`,
  );

  if (asset.semanticId === 'forge-chevron') {
    invariant(
      asset.sourceSha256 === V8_SPRITE_SHA256
        && publicBytes.toString('utf8').includes('d="m7 9 5 5 5-5"'),
      'The production chevron is not truthfully bound to approved V8 geometry.',
    );
  } else {
    const approved = v3ById.get(asset.semanticId);
    invariant(approved != null, `Unknown retained production icon: ${asset.semanticId}.`);
    invariant(
      asset.localPath === approved.localPath,
      `Retained production path drift for ${asset.semanticId}.`,
    );
    const approvedBytes = await readFile(join(V3_SOURCE_ROOT, approved.localPath));
    invariant(
      publicBytes.equals(approvedBytes),
      `Retained production bytes differ from approved V3 for ${asset.semanticId}.`,
    );
    invariant(
      sha256(approvedBytes) === asset.sourceSha256,
      `Retained source hash mismatch for ${asset.semanticId}.`,
    );
  }
  inventoryLines.push(`${sha256(publicBytes)}  ${asset.localPath}`);
}

const pathPolicyReceipt = await verifyEmittedPathPolicy({
  outputRoot: join(FRONTEND_ROOT, 'dist'),
  checkoutRoot: join(FRONTEND_ROOT, '..'),
  outputLabel: 'production dist',
});
const manifestHash = sha256(emitted.bytes);
const inventoryHash = sha256(Buffer.from(
  `${inventoryLines.sort().join('\n')}\n`,
  'utf8',
));

console.log(
  `PASS emitted icon inventory: ${EXPECTED_ASSET_COUNT} assets `
    + `(${EXPECTED_GENERIC_COUNT} authorized Semantic Icons, `
    + `${EXPECTED_CUSTOM_COUNT} original Magrathea icons) plus manifest`,
);
console.log(`PASS emitted manifest SHA-256 ${manifestHash}`);
console.log(`PASS emitted icon inventory SHA-256 ${inventoryHash}`);
console.log(
  `PASS emitted path policy scanned ${pathPolicyReceipt.scannedFileCount} `
    + `${pathPolicyReceipt.extensions.map((value) => value.toUpperCase()).join('/')} files`,
);
console.log('PASS retained bytes and approved V8 chevron provenance match production output');
console.log('PASS removed repository reread artwork is absent from production output');
