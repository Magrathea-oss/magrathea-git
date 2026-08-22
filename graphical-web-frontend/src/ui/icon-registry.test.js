import { createHash } from 'node:crypto';
import { readFile, readdir } from 'node:fs/promises';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';
import {
  ICON_IDS,
  ICON_MANIFEST_URL,
  createIconImage,
  resolveIconUrl,
} from './icon-registry.js';

const FRONTEND_ROOT = fileURLToPath(new URL('../../', import.meta.url));
const PROPOSAL_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v3',
);
const PRODUCTION_ROOT = join(
  FRONTEND_ROOT,
  'public/assets/forge-icons-v3',
);
const APPROVAL_RECEIPT = join(
  FRONTEND_ROOT,
  '../docs/baseline-reqweb-forge-ux-v3-approval-receipt.md',
);

const APPROVAL_ID = 'BL-REQWEB-FORGE-UX-V3-APPROVAL-v1';
const APPROVAL_SHA256 = 'ed4c898c59f52e2f86115b5cc700985fd70c80addfdd6269acfe93ba68ec1127';
const PRODUCTION_LICENSE_STATUS = [
  `authorized for Magrathea production use under ${APPROVAL_ID}`,
  'exact public-package SPDX identifier remains needs-review',
].join('; ');

const EXPECTED_ICONS = Object.freeze({
  'semantic-repository': 'icons/semantic/repository/glossy.svg',
  'semantic-codebase': 'icons/semantic/codebase/glossy.svg',
  'semantic-cli': 'icons/semantic/cli/glossy.svg',
  'semantic-users': 'icons/semantic/users/glossy.svg',
  'semantic-settings': 'icons/semantic/settings/glossy.svg',
  'forge-orbit': 'icons/custom/forge-orbit.svg',
  'forge-code': 'icons/custom/code.svg',
  'forge-branch-ref': 'icons/custom/branch-ref.svg',
  'forge-commit': 'icons/custom/commit.svg',
  'forge-pull-request': 'icons/custom/pull-request.svg',
  'forge-file': 'icons/custom/file.svg',
  'forge-directory': 'icons/custom/directory.svg',
  'forge-release': 'icons/custom/release.svg',
  'forge-package-artifact': 'icons/custom/package-artifact.svg',
  'forge-check-status': 'icons/custom/check-status.svg',
  'forge-collection': 'icons/custom/collection.svg',
  'forge-refresh': 'icons/custom/refresh.svg',
});

async function loadJson(path) {
  return JSON.parse(await readFile(path, 'utf8'));
}

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

async function listSvgFiles(root, current = root) {
  const entries = await readdir(current, { withFileTypes: true });
  const paths = await Promise.all(entries.map(async (entry) => {
    const path = join(current, entry.name);
    if (entry.isDirectory()) {
      return listSvgFiles(root, path);
    }
    return entry.isFile() && entry.name.endsWith('.svg')
      ? [path.slice(root.length + 1).replaceAll('\\', '/')]
      : [];
  }));
  return paths.flat().sort();
}

class TestImage {
  constructor(tagName) {
    this.tagName = String(tagName).toUpperCase();
    this.attributes = new Map();
  }

  setAttribute(name, value) {
    this.attributes.set(String(name), String(value));
  }

  getAttribute(name) {
    return this.attributes.get(String(name)) ?? null;
  }

  hasAttribute(name) {
    return this.attributes.has(String(name));
  }
}

function testDocument() {
  const created = [];
  return {
    created,
    createElement(tagName) {
      const element = new TestImage(tagName);
      created.push(element);
      return element;
    },
  };
}

describe('approved V3 production icon registry', () => {
  it('exposes exactly the approved five generic and twelve forge semantic IDs', () => {
    expect(ICON_IDS).toEqual(Object.keys(EXPECTED_ICONS));
    expect(ICON_IDS).toHaveLength(17);
    expect(new Set(ICON_IDS)).toHaveProperty('size', 17);
  });

  it('resolves every icon and the manifest through the configured Vite /app/ base', () => {
    expect(ICON_MANIFEST_URL)
      .toBe('/app/assets/forge-icons-v3/icon-provenance.json');

    for (const [semanticId, localPath] of Object.entries(EXPECTED_ICONS)) {
      const url = resolveIconUrl(semanticId);
      expect(url).toBe(`/app/assets/forge-icons-v3/${localPath}`);
      expect(url).not.toMatch(/^(?:https?:)?\/\//i);
      expect(url).not.toMatch(/^data:/i);
    }
  });

  it('rejects every value outside the exact semantic inventory', () => {
    for (const unknown of [
      undefined,
      null,
      '',
      'forge-missing',
      '__proto__',
      'https://icons.example/refresh.svg',
      'data:image/svg+xml;base64,PHN2Zy8+',
    ]) {
      expect(() => resolveIconUrl(unknown)).toThrowError(RangeError);
    }
  });

  it('creates decorative images for labelled UI, including labelled actions', () => {
    const document = testDocument();
    const image = createIconImage('forge-code', {
      document,
      visibleLabel: 'Code',
      actionable: true,
      width: 20,
      height: 20,
    });

    expect(document.created).toEqual([image]);
    expect(image.tagName).toBe('IMG');
    expect(image.getAttribute('src'))
      .toBe('/app/assets/forge-icons-v3/icons/custom/code.svg');
    expect(image.getAttribute('data-icon-id')).toBe('forge-code');
    expect(image.getAttribute('alt')).toBe('');
    expect(image.getAttribute('aria-hidden')).toBe('true');
    expect(image.getAttribute('width')).toBe('20');
    expect(image.getAttribute('height')).toBe('20');
    expect(image.hasAttribute('aria-label')).toBe(false);
  });

  it('allows explicit naming only for standalone non-action images', () => {
    const document = testDocument();
    const image = createIconImage('semantic-repository', {
      document,
      standaloneAccessibleName: 'Repository illustration',
      width: 52,
      height: 52,
    });

    expect(image.tagName).toBe('IMG');
    expect(image.getAttribute('alt')).toBe('Repository illustration');
    expect(image.hasAttribute('aria-hidden')).toBe(false);
    expect(image.hasAttribute('aria-label')).toBe(false);

    expect(() => createIconImage('forge-refresh', {
      document,
      standaloneAccessibleName: 'Refresh',
      actionable: true,
      width: 18,
      height: 18,
    })).toThrow(/icon-only actionable controls are not supported/i);

    for (const invalidSemantics of [
      {},
      { visibleLabel: '   ' },
      { standaloneAccessibleName: '   ' },
      {
        visibleLabel: 'Repository',
        standaloneAccessibleName: 'Repository illustration',
      },
    ]) {
      expect(() => createIconImage('forge-orbit', {
        document,
        width: 32,
        height: 32,
        ...invalidSemantics,
      })).toThrow(TypeError);
    }

    expect(document.created.every(({ tagName }) => tagName === 'IMG')).toBe(true);
  });

  it('keeps production bytes and hashes identical to the approved V3 assets', async () => {
    const proposal = await loadJson(join(PROPOSAL_ROOT, 'icon-provenance.json'));
    const production = await loadJson(join(PRODUCTION_ROOT, 'icon-provenance.json'));
    const receiptBytes = await readFile(APPROVAL_RECEIPT);

    expect(sha256(receiptBytes)).toBe(APPROVAL_SHA256);
    expect(production.schemaVersion).toBe(proposal.schemaVersion);
    expect(production.proposal).toEqual(proposal.proposal);
    expect(production.productionAuthorization).toEqual({
      receiptId: APPROVAL_ID,
      receiptSha256: APPROVAL_SHA256,
      status: 'authorized',
      scope: 'Magrathea production use',
      exactPublicPackageSpdxIdentifier: 'needs-review',
      thirdPartyTrademarkAssetsAdmitted: false,
    });
    expect(production.assets.map(({ semanticId }) => semanticId))
      .toEqual(Object.keys(EXPECTED_ICONS));

    const proposalById = new Map(
      proposal.assets.map((asset) => [asset.semanticId, asset]),
    );

    for (const productionAsset of production.assets) {
      const proposalAsset = proposalById.get(productionAsset.semanticId);
      const {
        licenseStatus: proposalLicenseStatus,
        ...proposalEvidence
      } = proposalAsset;
      const {
        licenseStatus: productionLicenseStatus,
        ...productionEvidence
      } = productionAsset;

      expect(productionEvidence).toEqual(proposalEvidence);
      expect(productionLicenseStatus).toBe(PRODUCTION_LICENSE_STATUS);
      expect(productionLicenseStatus).not.toBe(proposalLicenseStatus);
      expect(productionAsset.trademarkReviewRequired).toBe(false);

      const [proposalBytes, productionBytes] = await Promise.all([
        readFile(join(PROPOSAL_ROOT, productionAsset.localPath)),
        readFile(join(PRODUCTION_ROOT, productionAsset.localPath)),
      ]);
      expect(productionBytes.equals(proposalBytes)).toBe(true);
      expect(sha256(productionBytes)).toBe(productionAsset.localSha256);
      expect(sha256(productionBytes)).toBe(productionAsset.sourceSha256);
    }

    expect(await listSvgFiles(PRODUCTION_ROOT))
      .toEqual(Object.values(EXPECTED_ICONS).sort());
  });

  it('contains no externally fetched, embedded, or third-party vendor icon reference', async () => {
    const [helperSource, production] = await Promise.all([
      readFile(new URL('./icon-registry.js', import.meta.url), 'utf8'),
      loadJson(join(PRODUCTION_ROOT, 'icon-provenance.json')),
    ]);

    expect(helperSource).not.toMatch(/https?:|data:|\/home\/|ux-proposals/i);
    expect(helperSource).not.toMatch(
      /\b(?:github|gitlab|octocat|invertocat|tanuki|jenkins|nexus)\b/i,
    );
    expect(production.productionAuthorization.thirdPartyTrademarkAssetsAdmitted)
      .toBe(false);

    for (const asset of production.assets) {
      const source = await readFile(
        join(PRODUCTION_ROOT, asset.localPath),
        'utf8',
      );
      expect(source).not.toMatch(/<(?:script|image|foreignObject)\b/i);
      expect(source).not.toMatch(/\b(?:href|src)\s*=\s*["'](?:https?:|\/\/|data:)/i);
      expect(source).not.toMatch(
        /\b(?:github|gitlab|octocat|invertocat|tanuki|jenkins|nexus)\b/i,
      );
    }
  });
});
