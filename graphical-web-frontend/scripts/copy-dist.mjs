// Scaffold seam: copies the built SPA (dist/) into the adapter classpath so the
// packaged jar can serve it from the same origin as the REST API.
//
// TODO(build-coder): replace with the repo's real frontend packaging step
// (e.g. a frontend-maven-plugin or CI artifact copy) once the build pipeline is
// wired. For now this makes `pnpm build && pnpm package:static` produce the
// resources that GraphicalWebStaticRoutes serves from classpath:/graphical-web/.
import { cp, rm, mkdir } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const here = path.dirname(fileURLToPath(import.meta.url));
const dist = path.resolve(here, '../dist');
const target = path.resolve(here, '../../web-experience-adapter/src/main/resources/graphical-web');

await rm(target, { recursive: true, force: true });
await mkdir(target, { recursive: true });
await cp(dist, target, { recursive: true });
console.log(`copied ${dist} -> ${target}`);
