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
const V3_SOURCE_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v3',
);
const V8_SOURCE_ROOT = join(
  FRONTEND_ROOT,
  'ux-proposals/repository-workspace-v8',
);
const PRODUCTION_ROOT = join(
  FRONTEND_ROOT,
  'public/assets/forge-icons-v3',
);
const APPROVAL_RECEIPT = join(
  FRONTEND_ROOT,
  '../docs/baseline-reqweb-forge-ux-v3-approval-receipt.md',
);
const V8_PRODUCTION_RECEIPT = join(
  FRONTEND_ROOT,
  '../docs/baseline-reqweb-v8-production-completion-receipt.md',
);

const APPROVAL_ID = 'BL-REQWEB-FORGE-UX-V3-APPROVAL-v1';
const APPROVAL_SHA256 = 'ed4c898c59f52e2f86115b5cc700985fd70c80addfdd6269acfe93ba68ec1127';
const V8_PRODUCTION_ID = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';
const V8_PRODUCTION_SHA256 = 'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9';
const V8_SPRITE_SHA256 = '1877a4e9ea6a0c0f0df345d8a6ca70dc4dd2ece96aa1eb4088b25836d3cf7778';
const PRODUCTION_LICENSE_STATUS = [
  `authorized for Magrathea production use under ${APPROVAL_ID}`,
  'exact public-package SPDX identifier remains needs-review',
].join('; ');

const EXPECTED_SEMANTIC_SOURCE_PATHS = Object.freeze({
  'semantic-repository': 'semantic-icons/icons/repository/glossy.svg',
  'semantic-codebase': 'semantic-icons/icons/codebase/glossy.svg',
  'semantic-users': 'semantic-icons/icons/users/glossy.svg',
});

const EXPECTED_ICONS = Object.freeze({
  'semantic-repository': 'icons/semantic/repository/glossy.svg',
  'semantic-codebase': 'icons/semantic/codebase/glossy.svg',
  'semantic-users': 'icons/semantic/users/glossy.svg',
  'forge-orbit': 'icons/custom/forge-orbit.svg',
  'forge-code': 'icons/custom/code.svg',
  'forge-branch-ref': 'icons/custom/branch-ref.svg',
  'forge-commit': 'icons/custom/commit.svg',
  'forge-pull-request': 'icons/custom/pull-request.svg',
  'forge-file': 'icons/custom/file.svg',
  'forge-directory': 'icons/custom/directory.svg',
  'forge-release': 'icons/custom/release.svg',
  'forge-package-artifact': 'icons/custom/package-artifact.svg',
  'forge-collection': 'icons/custom/collection.svg',
  'forge-chevron': 'icons/custom/chevron.svg',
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

describe('approved V8 production icon registry', () => {
  it('exposes exactly three retained Semantic Icons and eleven Magrathea icons', () => {
    expect(ICON_IDS).toEqual(Object.keys(EXPECTED_ICONS));
    expect(ICON_IDS).toHaveLength(14);
    expect(new Set(ICON_IDS)).toHaveProperty('size', 14);
    expect(ICON_IDS.filter((id) => id.startsWith('semantic-'))).toHaveLength(3);
    expect(ICON_IDS.filter((id) => id.startsWith('forge-'))).toHaveLength(11);
    expect(ICON_IDS.some((id) => /refresh/i.test(id))).toBe(false);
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

    expect(() => createIconImage('forge-chevron', {
      document,
      standaloneAccessibleName: 'Dropdown',
      actionable: true,
      width: 16,
      height: 16,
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

  it('binds retained bytes and the V8 chevron to truthful production provenance', async () => {
    const v3 = await loadJson(join(V3_SOURCE_ROOT, 'icon-provenance.json'));
    const production = await loadJson(join(PRODUCTION_ROOT, 'icon-provenance.json'));
    const [approvalBytes, v8ReceiptBytes, v8SpriteBytes] = await Promise.all([
      readFile(APPROVAL_RECEIPT),
      readFile(V8_PRODUCTION_RECEIPT),
      readFile(join(V8_SOURCE_ROOT, 'icons.svg')),
    ]);

    expect(sha256(approvalBytes)).toBe(APPROVAL_SHA256);
    expect(sha256(v8ReceiptBytes)).toBe(V8_PRODUCTION_SHA256);
    expect(sha256(v8SpriteBytes)).toBe(V8_SPRITE_SHA256);
    expect(production.schemaVersion).toBe(v3.schemaVersion);
    expect(production.productionAuthorization).toEqual({
      receiptId: APPROVAL_ID,
      receiptSha256: APPROVAL_SHA256,
      status: 'authorized',
      scope: 'Magrathea production use',
      exactPublicPackageSpdxIdentifier: 'needs-review',
      thirdPartyTrademarkAssetsAdmitted: false,
    });
    expect(production.productionImplementation).toEqual({
      receiptId: V8_PRODUCTION_ID,
      receiptSha256: V8_PRODUCTION_SHA256,
      status: 'approved',
      scope: 'V8 repository Code workspace production presentation',
    });
    expect(production.assets.map(({ semanticId }) => semanticId))
      .toEqual(Object.keys(EXPECTED_ICONS));
    expect(Object.fromEntries(
      production.assets
        .filter(({ semanticId }) => semanticId.startsWith('semantic-'))
        .map(({ semanticId, exactSourcePath }) => [semanticId, exactSourcePath]),
    )).toEqual(EXPECTED_SEMANTIC_SOURCE_PATHS);

    const v3ById = new Map(v3.assets.map((asset) => [asset.semanticId, asset]));
    for (const productionAsset of production.assets) {
      const productionBytes = await readFile(
        join(PRODUCTION_ROOT, productionAsset.localPath),
      );
      expect(sha256(productionBytes)).toBe(productionAsset.localSha256);
      expect(productionAsset.trademarkReviewRequired).toBe(false);
      expect(productionAsset.intendedUiRoles).not.toHaveLength(0);
      expect(productionAsset.intendedUiRoles.every((role) => /\b\d+px\b/.test(role)))
        .toBe(true);

      if (productionAsset.semanticId === 'forge-chevron') {
        expect(productionAsset.sourceSha256).toBe(V8_SPRITE_SHA256);
        expect(productionAsset.exactSourcePath)
          .toBe('graphical-web-frontend/ux-proposals/repository-workspace-v8/icons.svg');
        expect(productionAsset.modifications).toMatch(/extracted.*geometry.*unchanged/i);
        expect(productionBytes.toString('utf8')).toContain('d="m7 9 5 5 5-5"');
        expect(productionAsset.licenseStatus)
          .toContain(`authorized for Magrathea production use under ${V8_PRODUCTION_ID}`);
        continue;
      }

      const approved = v3ById.get(productionAsset.semanticId);
      expect(approved).toBeTruthy();
      expect(productionAsset.localPath).toBe(approved.localPath);
      expect(productionAsset.sourceSha256).toBe(approved.sourceSha256);
      const approvedBytes = await readFile(join(V3_SOURCE_ROOT, approved.localPath));
      expect(productionBytes.equals(approvedBytes)).toBe(true);
      expect(productionAsset.licenseStatus).toBe(PRODUCTION_LICENSE_STATUS);
    }

    expect(await listSvgFiles(PRODUCTION_ROOT))
      .toEqual(Object.values(EXPECTED_ICONS).sort());
    expect(JSON.stringify(production)).not.toMatch(/refresh/i);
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
