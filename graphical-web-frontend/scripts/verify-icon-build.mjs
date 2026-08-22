import { createHash } from 'node:crypto';
import { readFile, readdir } from 'node:fs/promises';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const FRONTEND_ROOT = fileURLToPath(new URL('../', import.meta.url));
const PROPOSAL_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v3',
);
const PUBLIC_ROOT = join(
  FRONTEND_ROOT,
  'public/assets/forge-icons-v3',
);
const DIST_ROOT = join(
  FRONTEND_ROOT,
  'dist/assets/forge-icons-v3',
);
const MANIFEST_NAME = 'icon-provenance.json';

function invariant(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

async function loadManifest(root) {
  const bytes = await readFile(join(root, MANIFEST_NAME));
  return {
    bytes,
    value: JSON.parse(bytes.toString('utf8')),
  };
}

async function listFiles(root, current = root) {
  const entries = await readdir(current, { withFileTypes: true });
  const nested = await Promise.all(entries.map(async (entry) => {
    const path = join(current, entry.name);
    if (entry.isDirectory()) {
      return listFiles(root, path);
    }
    return entry.isFile()
      ? [path.slice(root.length + 1).replaceAll('\\', '/')]
      : [];
  }));
  return nested.flat().sort();
}

const [proposal, production, emitted] = await Promise.all([
  loadManifest(PROPOSAL_ROOT),
  loadManifest(PUBLIC_ROOT),
  loadManifest(DIST_ROOT),
]);

invariant(
  emitted.bytes.equals(production.bytes),
  'Vite changed or failed to copy the production icon manifest byte-for-byte.',
);
invariant(
  production.value.assets.length === 17,
  `Expected 17 production icons, found ${production.value.assets.length}.`,
);
invariant(
  production.value.assets.filter(({ assetStatus }) => assetStatus === 'copied').length === 5,
  'The production manifest must contain exactly five copied generic Semantic Icons.',
);
invariant(
  production.value.assets.filter(({ assetStatus }) => assetStatus === 'custom').length === 12,
  'The production manifest must contain exactly twelve custom forge icons.',
);

const proposalById = new Map(
  proposal.value.assets.map((asset) => [asset.semanticId, asset]),
);
const expectedPaths = production.value.assets
  .map(({ localPath }) => localPath)
  .sort();
const emittedFiles = await listFiles(DIST_ROOT);
invariant(
  JSON.stringify(emittedFiles) === JSON.stringify([
    MANIFEST_NAME,
    ...expectedPaths,
  ].sort()),
  'The emitted icon subtree does not exactly match the 17 manifest assets plus provenance.',
);

const inventoryLines = [];
for (const asset of production.value.assets) {
  const proposalAsset = proposalById.get(asset.semanticId);
  invariant(proposalAsset != null, `Unknown production icon: ${asset.semanticId}.`);
  invariant(
    asset.localPath === proposalAsset.localPath,
    `Production path drift for ${asset.semanticId}.`,
  );

  const [approvedBytes, publicBytes, emittedBytes] = await Promise.all([
    readFile(join(PROPOSAL_ROOT, asset.localPath)),
    readFile(join(PUBLIC_ROOT, asset.localPath)),
    readFile(join(DIST_ROOT, asset.localPath)),
  ]);
  const approvedHash = sha256(approvedBytes);
  invariant(
    publicBytes.equals(approvedBytes),
    `Public asset bytes differ from V3 for ${asset.semanticId}.`,
  );
  invariant(
    emittedBytes.equals(approvedBytes),
    `Emitted asset bytes differ from V3 for ${asset.semanticId}.`,
  );
  invariant(
    approvedHash === asset.sourceSha256 && approvedHash === asset.localSha256,
    `Manifest hash mismatch for ${asset.semanticId}.`,
  );
  inventoryLines.push(`${approvedHash}  ${asset.localPath}`);
}

const manifestHash = sha256(emitted.bytes);
const inventoryHash = sha256(Buffer.from(
  `${inventoryLines.sort().join('\n')}\n`,
  'utf8',
));

console.log('PASS emitted icon inventory: 17 assets (5 generic, 12 custom) plus manifest');
console.log(`PASS emitted manifest SHA-256 ${manifestHash}`);
console.log(`PASS emitted icon inventory SHA-256 ${inventoryHash}`);
console.log('PASS emitted bytes match the approved V3 proposal and production provenance');
