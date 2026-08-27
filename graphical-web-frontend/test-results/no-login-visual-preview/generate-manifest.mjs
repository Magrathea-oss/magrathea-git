#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { readFile, readdir, stat, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const outputDir = resolve(fileURLToPath(new URL('.', import.meta.url)));
const excluded = new Set(['manifest.json']);
const names = (await readdir(outputDir)).filter((name) => !excluded.has(name)).sort();
const files = [];
for (const name of names) {
  const path = resolve(outputDir, name);
  if (!(await stat(path)).isFile()) continue;
  const bytes = await readFile(path);
  files.push({
    file: name,
    bytes: bytes.length,
    sha256: createHash('sha256').update(bytes).digest('hex'),
    ...(name.endsWith('.png') && bytes.length >= 24 ? {
      image: { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) },
    } : {}),
  });
}
const manifest = {
  schema: 'no-login-visual-preview-artifact-manifest-v1',
  baselineId: 'BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1',
  baselineReceiptSha256: 'a52de8bf307b02a662ab5de29e12ad46b2c71b0efca46b604e307653c6e75ae6',
  sourceRevision: {
    commit: '04e709253dd0e4ce36bdac9d862e04a9508edfb2',
    tree: '549ecfa597dc4fcc9c32f08c1874586d19a44ac3',
  },
  generatedAt: new Date().toISOString(),
  sanitization: 'No headers, credential values, raw environment, or sensitive logs are persisted.',
  fileCount: files.length,
  files,
};
await writeFile(resolve(outputDir, 'manifest.json'), `${JSON.stringify(manifest, null, 2)}\n`);
console.log(`MANIFEST_WRITTEN files=${files.length}`);
