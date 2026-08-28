#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const args = Object.fromEntries(process.argv.slice(2).reduce((entries, value, index, all) => {
  if (value.startsWith('--')) entries.push([value.slice(2), all[index + 1]]);
  return entries;
}, []));
if (!args.output) throw new Error('Usage: capture-runtime-boundary.mjs --output <repository-relative-path>');

const output = resolve(root, args.output);
const sshTarget = process.env.REQ_WEB_003_SSH_TARGET ?? 'pop@192.168.5.161';
const frontendName = 'magrathea-spa-visual';
const backendName = 'magrathea-git-reqweb020-final';
const script = String.raw`set -eu
frontend_name='magrathea-spa-visual'
backend_name='magrathea-git-reqweb020-final'
frontend_entry=$(docker inspect --format='{{index .Config.Entrypoint 1}}' "$frontend_name")
frontend=$(docker inspect --format='{{.Id}}|{{.Image}}|{{.Config.Image}}|{{.State.Status}}|{{.HostConfig.NetworkMode}}|{{json .NetworkSettings.Ports}}|{{range .Mounts}}{{.Type}}:{{.Destination}}:{{.RW}};{{end}}' "$frontend_name")
backend=$(docker inspect --format='{{.Id}}|{{.Image}}|{{.Config.Image}}|{{.State.Status}}|{{.HostConfig.NetworkMode}}|{{json .NetworkSettings.Ports}}|{{range .Mounts}}{{.Type}}:{{.Destination}}:{{.RW}};{{end}}' "$backend_name")
proxy_sha=$(docker exec "$frontend_name" sha256sum "$frontend_entry" | awk '{print $1}')
backend_port=$(docker port "$backend_name" 8080/tcp | awk -F: 'NR==1 {print $NF}')
printf 'FRONTEND\t%s\n' "$frontend"
printf 'BACKEND\t%s\n' "$backend"
printf 'PROXY\t%s\n' "$proxy_sha"
printf 'BACKEND_PORT\t%s\n' "$backend_port"
`;

const result = spawnSync('ssh', [
  '-o', 'BatchMode=yes',
  '-o', 'ConnectTimeout=10',
  sshTarget,
  'sh', '-s',
], { input: script, encoding: 'utf8', maxBuffer: 1024 * 1024 });
if (result.error) throw result.error;
if (result.status !== 0) {
  throw new Error(`Read-only runtime capture failed with exit ${result.status}: ${result.stderr.trim()}`);
}

const rows = new Map(result.stdout.trim().split('\n').map((line) => {
  const [kind, ...fields] = line.split('\t');
  return [kind, fields];
}));
const frontend = rows.get('FRONTEND')?.[0]?.split('|');
const backend = rows.get('BACKEND')?.[0]?.split('|');
const proxy = rows.get('PROXY');
const backendPort = rows.get('BACKEND_PORT');
if (frontend?.length !== 7 || backend?.length !== 7 || proxy?.length !== 1 || backendPort?.length !== 1) {
  throw new Error('Read-only runtime capture returned an unexpected safe-field shape');
}

function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function topology(fields) {
  return sha256(JSON.stringify({
    networkMode: fields[4],
    publishedPorts: fields[5],
    mountDestinations: fields[6],
  }));
}

const report = {
  schema: 'req-web-003-v9-sanitized-runtime-boundary-v1',
  capturedAt: new Date().toISOString(),
  target: '192.168.5.161:8083',
  captureMode: 'read-only-inspect',
  containerName: frontendName,
  containerId: frontend[0],
  imageId: frontend[1],
  imageReference: frontend[2],
  containerStatus: frontend[3],
  proxyScriptSha256: proxy[0],
  backendContainerName: backendName,
  backendContainerId: backend[0],
  backendImageId: backend[1],
  backendStatus: backend[3],
  backendPublishedPort: Number(backendPort[0]),
  frontendTopologySha256: topology(frontend),
  backendTopologySha256: topology(backend),
  credentialInspected: false,
  credentialPrinted: false,
  credentialPersisted: false,
};

await mkdir(dirname(output), { recursive: true });
await writeFile(output, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
console.log(`RUNTIME_BOUNDARY_CAPTURED output=${args.output} frontend=${report.containerId} backend=${report.backendContainerId}`);
