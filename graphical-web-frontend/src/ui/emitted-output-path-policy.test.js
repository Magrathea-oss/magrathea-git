import { mkdtemp, mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { afterEach, describe, expect, it } from 'vitest';
import { verifyEmittedPathPolicy } from '../../scripts/emitted-output-path-policy.mjs';

const EXACT_HASH = '0'.repeat(64);
const CHECKOUT_ROOT = join('/', 'workspace', 'checkout-under-test');
const SCRIPT_ROOT = fileURLToPath(new URL('../../scripts/', import.meta.url));
const temporaryRoots = [];

async function outputFixture(files) {
  const root = await mkdtemp(join(tmpdir(), 'magrathea-output-policy-'));
  temporaryRoots.push(root);
  await Promise.all(Object.entries(files).map(async ([relativePath, contents]) => {
    const outputPath = join(root, relativePath);
    await mkdir(dirname(outputPath), { recursive: true });
    await writeFile(outputPath, contents, 'utf8');
  }));
  return root;
}

function provenance(exactSourcePath) {
  return JSON.stringify({
    semanticId: 'semantic-repository',
    exactSourcePath,
    sourceSha256: EXACT_HASH,
    localSha256: EXACT_HASH,
  });
}

afterEach(async () => {
  await Promise.all(temporaryRoots.splice(0).map(
    (root) => rm(root, { recursive: true, force: true }),
  ));
});

describe('emitted HTML, JavaScript, CSS, JSON, and SVG path policy', () => {
  it('is part of both production and visual-preview build verifiers', async () => {
    const [productionVerifier, previewVerifier] = await Promise.all([
      readFile(join(SCRIPT_ROOT, 'verify-icon-build.mjs'), 'utf8'),
      readFile(join(SCRIPT_ROOT, 'verify-visual-preview-build.mjs'), 'utf8'),
    ]);

    for (const verifier of [productionVerifier, previewVerifier]) {
      expect(verifier).toContain("from './emitted-output-path-policy.mjs'");
      expect(verifier).toMatch(/await verifyEmittedPathPolicy\(\{/u);
    }
  });

  it('accepts stable project-qualified provenance and inspects every textual output type read-only', async () => {
    const files = {
      'index.html': '<!doctype html><link href="/app/assets/index.css">',
      'assets/index.js': 'const source = "semantic-icons/icons/repository/glossy.svg";',
      'assets/index.css': '.icon { background: url("/app/assets/icon.svg"); }',
      'assets/provenance.json': JSON.stringify({
        assets: [
          'repository',
          'codebase',
          'users',
        ].map((id) => ({
          semanticId: `semantic-${id}`,
          exactSourcePath: `semantic-icons/icons/${id}/glossy.svg`,
          sourceSha256: EXACT_HASH,
          localSha256: EXACT_HASH,
        })),
        localAsset: {
          semanticId: 'forge-code',
          exactSourcePath: 'graphical-web-frontend/public/assets/code.svg',
          sourceSha256: EXACT_HASH,
          localSha256: EXACT_HASH,
        },
      }),
      'assets/icon.svg': '<svg><title>Magrathea icon</title></svg>',
    };
    const root = await outputFixture(files);

    const receipt = await verifyEmittedPathPolicy({
      outputRoot: root,
      checkoutRoot: CHECKOUT_ROOT,
      outputLabel: 'test-output',
    });

    expect(receipt).toEqual({
      outputLabel: 'test-output',
      scannedFileCount: 5,
      extensions: ['css', 'html', 'js', 'json', 'svg'],
    });
    await expect(Promise.all(Object.entries(files).map(async ([path, contents]) => (
      [path, await readFile(join(root, path), 'utf8'), contents]
    )))).resolves.toEqual(Object.entries(files).map(([path, contents]) => (
      [path, contents, contents]
    )));
  });

  it.each([
    {
      label: 'leading home root',
      relativePath: 'index.html',
      unsafeValue: join('/', 'home', 'account', 'checkout', 'index.html'),
      expectedReason: 'Unix user-root path',
      render: (value) => `<p>${value}</p>`,
    },
    {
      label: 'leading Users root',
      relativePath: 'assets/index.js',
      unsafeValue: join('/', 'Users', 'account', 'checkout', 'index.js'),
      expectedReason: 'Unix user-root path',
      render: (value) => JSON.stringify(value),
    },
    {
      label: 'leading root home',
      relativePath: 'assets/index.css',
      unsafeValue: join('/', 'root', 'checkout', 'index.css'),
      expectedReason: 'Unix user-root path',
      render: (value) => `.source { content: ${JSON.stringify(value)}; }`,
    },
    {
      label: 'temporary root',
      relativePath: 'assets/icon.svg',
      unsafeValue: join('/', 'private', 'tmp', 'checkout', 'icon.svg'),
      expectedReason: 'temporary-machine path',
      render: (value) => `<svg><desc>${value}</desc></svg>`,
    },
    {
      label: 'file URI',
      relativePath: 'assets/metadata.json',
      unsafeValue: ['file:', '', '', 'srv', 'checkout', 'metadata.json'].join('/'),
      expectedReason: 'file URI',
      render: (value) => JSON.stringify({ source: value }),
    },
    {
      label: 'Windows drive root',
      relativePath: 'assets/index.js',
      unsafeValue: ['D:', 'build', 'checkout', 'index.js'].join('\\'),
      expectedReason: 'Windows drive-root path',
      render: (value) => JSON.stringify(value),
    },
    {
      label: 'Windows user root',
      relativePath: 'assets/index.css',
      unsafeValue: ['C:', 'Users', 'account', 'checkout', 'index.css'].join('\\'),
      expectedReason: 'Windows user-root path',
      render: (value) => `.source { content: ${JSON.stringify(value)}; }`,
    },
    {
      label: 'backslash user root',
      relativePath: 'assets/icon.svg',
      unsafeValue: ['', 'home', 'account', 'checkout', 'icon.svg'].join('\\'),
      expectedReason: 'backslash-root path',
      render: (value) => `<svg><desc>${value}</desc></svg>`,
    },
    {
      label: 'current checkout prefix',
      relativePath: 'index.html',
      unsafeValue: join(CHECKOUT_ROOT, 'graphical-web-frontend', 'index.html'),
      expectedReason: 'current checkout prefix',
      render: (value) => `<p>${value}</p>`,
    },
    {
      label: 'parent traversal',
      relativePath: 'assets/metadata.json',
      unsafeValue: ['semantic-icons', 'icons', '..', 'repository', 'glossy.svg'].join('/'),
      expectedReason: 'parent traversal',
      render: provenance,
    },
    {
      label: 'absolute provenance path',
      relativePath: 'assets/metadata.json',
      unsafeValue: join('/', 'semantic-icons', 'icons', 'repository', 'glossy.svg'),
      expectedReason: 'absolute provenance path',
      render: provenance,
    },
    {
      label: 'unqualified provenance path',
      relativePath: 'assets/metadata.json',
      unsafeValue: ['icons', 'repository', 'glossy.svg'].join('/'),
      expectedReason: 'unqualified provenance path',
      render: provenance,
    },
  ])('rejects $label without echoing private text', async ({
    relativePath,
    unsafeValue,
    expectedReason,
    render,
  }) => {
    const root = await outputFixture({ [relativePath]: render(unsafeValue) });

    let error;
    try {
      await verifyEmittedPathPolicy({
        outputRoot: root,
        checkoutRoot: CHECKOUT_ROOT,
        outputLabel: 'test-output',
      });
    } catch (failure) {
      error = failure;
    }

    expect(error).toBeInstanceOf(Error);
    expect(error.name).toBe('EmittedPathPolicyError');
    expect(error.message).toContain(expectedReason);
    expect(error.message).not.toContain(unsafeValue);
    expect(error.message).not.toContain(CHECKOUT_ROOT);
  });

  it('fails closed when an emitted JSON file cannot be inspected structurally', async () => {
    const root = await outputFixture({ 'assets/metadata.json': '{' });

    await expect(verifyEmittedPathPolicy({
      outputRoot: root,
      checkoutRoot: CHECKOUT_ROOT,
      outputLabel: 'test-output',
    })).rejects.toThrow(/invalid JSON/u);
  });
});
