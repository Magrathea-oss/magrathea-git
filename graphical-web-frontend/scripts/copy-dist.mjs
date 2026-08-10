// Manual packaging step: copy the already-built SPA from dist/ into the
// adapter's generated Maven classes directory. This script intentionally does
// not build the frontend and never writes generated files into src/main.
import { cp, rm, mkdir } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const here = path.dirname(fileURLToPath(import.meta.url));
const dist = path.resolve(here, '../dist');
const target = path.resolve(here, '../../web-experience-adapter/target/classes/graphical-web');

await rm(target, { recursive: true, force: true });
await mkdir(target, { recursive: true });
await cp(dist, target, { recursive: true });
console.log(`copied ${dist} -> ${target}`);
