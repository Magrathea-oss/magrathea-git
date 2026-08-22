#!/usr/bin/env node
/**
 * REQ-WEB-001 + REQ-WEB-003 browser/e2e validation harness (local harness mode).
 *
 * The new repository-browsing REST endpoints (GET /api/repositories/{id}/tree|file|commits)
 * exist in code but are NOT deployed on the test machine yet. So this harness serves the
 * freshly built SPA (graphical-web-frontend/dist) locally and STUBS the repository-browsing
 * REST endpoints (plus the namespace-catalog REST surface needed to navigate) with
 * representative data through the Chrome DevTools Protocol Fetch interception. It drives
 * headless Chrome (CDP) like the existing req-web-020-deployed-browser-e2e harness.
 *
 * It verifies, per task:
 *   - Clicking a repository summary opens a repository page identifying the full path
 *     (engineering/platform/road-runner).
 *   - GitHub-familiar Code / Commits / Pull-requests sections; Code renders a one-level
 *     file-browser tree, blob content decodes, Commits renders the commit list.
 *   - Pull requests renders truthful planned/inert state (REQ-WEB-002 @not-implemented).
 *   - Breadcrumbs/header IA render (REQ-WEB-003 familiar IA) with original Magrathea
 *     branding, no GitHub/GitLab/Octocat/Tanuki marks in the served surface.
 *   - REQ-WEB-020 create forms + live reload still render (regression).
 *
 * Dependency-free Chrome DevTools Protocol client (Node 22 global WebSocket).
 */

import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { spawn } from 'node:child_process';
import { tmpdir } from 'node:os';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import process from 'node:process';
import { createHash } from 'node:crypto';

const TOKEN_MARKER = 'var e=null;function t(){return e}';
const TEST_BEARER = 'test-bearer-reqweb001';

function parseArgs(argv) {
  const result = {};
  for (let index = 0; index < argv.length; index += 2) {
    const key = argv[index]?.replace(/^--/, '');
    result[key] = argv[index + 1];
  }
  return result;
}

function sleep(ms) {
  return new Promise((resolvePromise) => setTimeout(resolvePromise, ms));
}

function sha256(buf) {
  return createHash('sha256').update(buf).digest('hex');
}

function assertLiveHarnessActivationPolicy(source) {
  const forbidden = {
    domActivationCalls: [...source.matchAll(/\.\s*click\s*\(|HTMLElement\.prototype\.click|\[['"]click['"]\]\s*\(/g)].length,
    syntheticPointerDispatches: [...source.matchAll(/dispatchEvent\s*\(\s*new\s+(?:MouseEvent|PointerEvent|Event)\s*\(\s*['"]click['"]/g)].length,
    directLocationAssignments: [...source.matchAll(/\b(?:window\.)?location(?:\.href)?\s*=(?!=)/g)].length,
    directLocationMethods: [...source.matchAll(/\b(?:window\.)?location\.(?:assign|replace)\s*\(/g)].length,
    syntheticNavigationSubmits: [...source.matchAll(/\.(?:requestSubmit|submit)\s*\(/g)].length,
  };
  const required = {
    cdpPointerInput: source.includes('Input.dispatchMouseEvent'),
    physicalPressRelease: source.includes('mousePressed') && source.includes('mouseReleased'),
    visibleBoundingBox: source.includes('getBoundingClientRect'),
    browserHitTest: source.includes('elementFromPoint'),
    actionableAncestor: source.includes('actionableAncestor'),
    trustedEvent: source.includes('isTrusted'),
    perActionNetworkGate: source.includes('Network.responseReceived')
      && source.includes('Network.loadingFailed'),
    perActionConsoleGate: source.includes('Runtime.exceptionThrown')
      && source.includes('Log.entryAdded'),
  };
  if (Object.values(forbidden).some((count) => count !== 0)
      || Object.values(required).some((present) => present !== true)) {
    throw new Error(`live browser harness activation policy failed: ${JSON.stringify({ forbidden, required })}`);
  }
}

class CdpConnection {
  constructor(url) {
    this.url = url;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
  }

  async open() {
    this.socket = new WebSocket(this.url);
    await new Promise((resolvePromise, reject) => {
      const timer = setTimeout(() => reject(new Error(`WebSocket timeout: ${this.url}`)), 10_000);
      this.socket.addEventListener('open', () => {
        clearTimeout(timer);
        resolvePromise();
      }, { once: true });
      this.socket.addEventListener('error', () => {
        clearTimeout(timer);
        reject(new Error(`WebSocket error: ${this.url}`));
      }, { once: true });
    });
    this.socket.addEventListener('message', (event) => this.onMessage(event.data));
    this.socket.addEventListener('close', () => {
      for (const { reject } of this.pending.values()) reject(new Error('CDP connection closed'));
      this.pending.clear();
    });
  }

  onMessage(raw) {
    const message = JSON.parse(String(raw));
    if (message.id != null) {
      const pending = this.pending.get(message.id);
      if (!pending) return;
      this.pending.delete(message.id);
      if (message.error) pending.reject(new Error(`${message.error.code}: ${message.error.message}`));
      else pending.resolve(message.result ?? {});
      return;
    }
    const callbacks = this.listeners.get(message.method) ?? [];
    for (const callback of [...callbacks]) callback(message.params ?? {});
  }

  send(method, params = {}) {
    const id = this.nextId++;
    return new Promise((resolvePromise, reject) => {
      this.pending.set(id, {
        resolve: resolvePromise,
        reject: (error) => reject(new Error(`${method} failed: ${error.message}`)),
      });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }

  on(method, callback) {
    const callbacks = this.listeners.get(method) ?? [];
    callbacks.push(callback);
    this.listeners.set(method, callbacks);
    return () => this.listeners.set(method, callbacks.filter((c) => c !== callback));
  }

  waitFor(method, timeout = 15_000) {
    return new Promise((resolvePromise, reject) => {
      const timer = setTimeout(() => {
        unsubscribe();
        reject(new Error(`Timed out waiting for ${method}`));
      }, timeout);
      const unsubscribe = this.on(method, (params) => {
        clearTimeout(timer);
        unsubscribe();
        resolvePromise(params);
      });
    });
  }

  close() {
    this.socket?.close();
  }
}

async function waitForFile(path, timeout = 15_000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    try {
      return await readFile(path, 'utf8');
    } catch {
      await sleep(50);
    }
  }
  throw new Error(`Timed out waiting for ${path}`);
}

async function cdpHttp(port, path, options = {}) {
  const response = await fetch(`http://127.0.0.1:${port}${path}`, options);
  if (!response.ok) throw new Error(`CDP HTTP ${response.status}: ${path}`);
  return response.json();
}

async function launchChrome(chromePath) {
  const profile = await mkdtemp(`${tmpdir()}/reqweb001003-chrome-`);
  const stderrChunks = [];
  const child = spawn(chromePath, [
    '--headless=new',
    '--no-sandbox',
    '--disable-dev-shm-usage',
    '--disable-background-networking',
    '--disable-component-update',
    '--disable-default-apps',
    '--disable-domain-reliability',
    '--disable-features=Translate,OptimizationHints,MediaRouter',
    '--disable-sync',
    '--metrics-recording-only',
    '--no-first-run',
    '--no-default-browser-check',
    '--force-color-profile=srgb',
    '--remote-debugging-port=0',
    `--user-data-dir=${profile}`,
    'about:blank',
  ], { stdio: ['ignore', 'ignore', 'pipe'] });
  child.stderr.on('data', (chunk) => stderrChunks.push(String(chunk)));
  const activePort = await waitForFile(`${profile}/DevToolsActivePort`);
  const port = Number(activePort.trim().split(/\r?\n/)[0]);
  const version = await cdpHttp(port, '/json/version');
  return {
    child,
    port,
    profile,
    version,
    stderrChunks,
    async stop() {
      child.kill('SIGTERM');
      await sleep(500);
      child.kill('SIGKILL').catch?.(() => {});
      for (let attempt = 0; attempt < 5; attempt += 1) {
        try {
          await rm(profile, { recursive: true, force: true });
          break;
        } catch {
          if (attempt === 4) throw new Error('profile cleanup');
          await sleep(200);
        }
      }
    },
  };
}

async function createPage(chrome, viewport) {
  const target = await cdpHttp(
    chrome.port,
    `/json/new?${encodeURIComponent('about:blank')}`,
    { method: 'PUT' },
  );
  const cdp = new CdpConnection(target.webSocketDebuggerUrl);
  await cdp.open();
  await Promise.all([
    cdp.send('Page.enable'),
    cdp.send('Runtime.enable'),
    cdp.send('Network.enable', { maxTotalBufferSize: 10_000_000 }),
    cdp.send('Log.enable'),
    cdp.send('Accessibility.enable'),
    cdp.send('Fetch.enable', {
      patterns: [{ urlPattern: '*', requestStage: 'Response' }],
      handleAuthRequests: false,
    }),
  ]);
  await cdp.send('Emulation.setDeviceMetricsOverride', {
    width: viewport.width,
    height: viewport.height,
    deviceScaleFactor: 1,
    mobile: viewport.mobile,
    screenWidth: viewport.width,
    screenHeight: viewport.height,
    positionX: 0,
    positionY: 0,
    dontSetVisibleSize: false,
  });
  return { cdp, target };
}

async function evaluate(cdp, expression) {
  const result = await cdp.send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
    userGesture: true,
  });
  if (result.exceptionDetails) {
    throw new Error(`Runtime.evaluate failed: ${result.exceptionDetails.text}`);
  }
  return result.result?.value;
}

async function waitForExpression(cdp, expression, timeout = 20_000) {
  const deadline = Date.now() + timeout;
  let last;
  while (Date.now() < deadline) {
    try {
      last = await evaluate(cdp, expression);
      if (last) return last;
    } catch {
      // context may be replaced while navigation settles
    }
    await sleep(75);
  }
  throw new Error(`Timed out waiting for expression: ${expression}; last=${JSON.stringify(last)}`);
}

async function navigate(cdp, url, readyExpression, timeout = 20_000) {
  const loaded = cdp.waitFor('Page.loadEventFired', timeout);
  await cdp.send('Page.navigate', { url });
  await loaded;
  if (readyExpression) await waitForExpression(cdp, readyExpression, timeout);
}

async function screenshot(cdp, outputPath) {
  const result = await cdp.send('Page.captureScreenshot', {
    format: 'png',
    fromSurface: true,
    captureBeyondViewport: false,
  });
  await writeFile(outputPath, Buffer.from(result.data, 'base64'));
}

async function fetchRetry(url, options = {}, attempts = 6) {
  let lastError;
  for (let attempt = 1; attempt <= attempts; attempt += 1) {
    try {
      return await fetch(url, options);
    } catch (error) {
      lastError = error;
      await sleep(1000 * attempt);
    }
  }
  throw lastError;
}

// ---- Representative stub REST data (local harness, NOT the deployed container) ----
// The repository-browsing endpoints (tree/file/commits) are the new REQ-WEB-001 surface
// and are stubbed with representative data. The namespace-catalog surface is stubbed too
// so the SPA can navigate root -> engineering -> platform -> road-runner over one origin.

const REPO_ID = '11111111-2222-3333-4444-555555555555';
const ROOT_CREATE_REL = 'urn:magrathea-git:rel:create-root-group';
const SUBGROUP_CREATE_REL = 'urn:magrathea-git:rel:create-subgroup';
const REPO_CREATE_REL = 'urn:magrathea-git:rel:create-repository';
const REPOS_NAV_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CHILD_NAV_REL = 'urn:magrathea-git:rel:child-groups-navigation';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

let stubRootGroups = [];
let stubEngineeringChildren = [];
let stubPlatformRepositories = [];

function resetStub() {
  stubRootGroups = [
    {
      slug: 'engineering',
      groupId: 'g-engineering',
      _links: { self: { href: '/api/groups/g-engineering' } },
    },
  ];
  stubEngineeringChildren = [
    {
      slug: 'platform',
      groupId: 'g-platform',
      canonicalRoute: 'engineering/platform',
      _links: { self: { href: '/api/groups/g-platform' } },
    },
  ];
  stubPlatformRepositories = [
    {
      repositoryId: REPO_ID,
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      kind: 'git',
      _links: { self: { href: `/api/repositories/${REPO_ID}` } },
    },
  ];
}

function jsonHeaders(extra = {}) {
  return { 'Content-Type': 'application/json', 'Cache-Control': 'no-store', ...extra };
}

function jsonResponse(body, status = 200) {
  return { status, body: Buffer.from(JSON.stringify(body), 'utf8'), headers: jsonHeaders() };
}

function notFound() {
  return jsonResponse({ title: 'Not found', status: 404, detail: 'no stub for this route' }, 404);
}

// ---- Route matchers for the stubbed API surface ----
function routeApi(method, pathname, search) {
  if (method === 'GET' && pathname === '/api/groups') {
    return jsonResponse({
      groups: stubRootGroups,
      _links: {
        self: { href: '/api/groups' },
        [ROOT_CREATE_REL]: { href: '/api/groups' },
      },
    });
  }
  if (method === 'GET' && pathname === '/api/groups/g-engineering') {
    return jsonResponse({
      slug: 'engineering',
      groupId: 'g-engineering',
      children: stubEngineeringChildren,
      _links: {
        self: { href: '/api/groups/g-engineering' },
        [CHILD_NAV_REL]: { href: '/api/groups/g-engineering' },
        [SUBGROUP_CREATE_REL]: { href: '/api/groups/g-engineering/children' },
      },
    });
  }
  if (method === 'GET' && pathname === '/api/groups/g-engineering/repositories') {
    return jsonResponse({
      repositories: [],
      _links: {
        self: { href: '/api/groups/g-engineering/repositories' },
        [REPOS_NAV_REL]: { href: '/api/groups/g-engineering/repositories' },
        [REPO_CREATE_REL]: { href: '/api/groups/g-engineering/repositories' },
      },
    });
  }
  if (method === 'GET' && pathname === '/api/groups/g-platform') {
    return jsonResponse({
      slug: 'platform',
      groupId: 'g-platform',
      canonicalRoute: 'engineering/platform',
      children: [],
      _links: {
        self: { href: '/api/groups/g-platform' },
        [CHILD_NAV_REL]: { href: '/api/groups/g-platform' },
        [SUBGROUP_CREATE_REL]: { href: '/api/groups/g-platform/children' },
      },
    });
  }
  if (method === 'GET' && pathname === '/api/groups/g-platform/repositories') {
    return jsonResponse({
      repositories: stubPlatformRepositories,
      _links: {
        self: { href: '/api/groups/g-platform/repositories' },
        [REPOS_NAV_REL]: { href: '/api/groups/g-platform/repositories' },
        [REPO_CREATE_REL]: { href: '/api/groups/g-platform/repositories' },
      },
    });
  }
  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}`) {
    return jsonResponse({
      repositoryId: REPO_ID,
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      kind: 'git',
      _links: {
        self: { href: `/api/repositories/${REPO_ID}` },
        [CODE_TREE_REL]: { href: `/api/repositories/${REPO_ID}/tree` },
        [COMMITS_REL]: { href: `/api/repositories/${REPO_ID}/commits` },
        [PULL_REQUESTS_REL]: { href: `/api/repositories/${REPO_ID}/pull-requests` },
        [REPOS_NAV_REL]: { href: '/api/groups/g-platform/repositories' },
        [REPO_CREATE_REL]: { href: '/api/groups/g-platform/repositories' },
      },
    });
  }

  // Repository-browsing endpoints (REQ-WEB-001) — the stubbed new surface.
  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}/tree`) {
    const params = new URLSearchParams(search);
    const path = params.get('path') ?? '';
    if (path === '') {
      return jsonResponse({
        treePath: '',
        commitId: 'deadbeefcafebabe',
        entries: [
          { path: 'src', kind: 'DIRECTORY', mode: '040755', objectId: 'abc111' },
          { path: 'pom.xml', kind: 'FILE', mode: '100644', objectId: 'abc222' },
        ],
        _links: { self: { href: `/api/repositories/${REPO_ID}/tree` } },
      });
    }
    if (path === 'src') {
      return jsonResponse({
        treePath: 'src',
        commitId: 'deadbeefcafebabe',
        entries: [
          { path: 'main', kind: 'DIRECTORY', mode: '040755', objectId: 'abc333' },
          { path: 'App.java', kind: 'FILE', mode: '100644', objectId: 'abc444' },
        ],
        _links: { self: { href: `/api/repositories/${REPO_ID}/tree` } },
      });
    }
    return notFound();
  }

  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}/file`) {
    const params = new URLSearchParams(search);
    const path = params.get('path') ?? '';
    const commitId = params.get('commitId') ?? '';
    if (path === 'pom.xml' && commitId === 'deadbeefcafebabe') {
      // base64 of "Magrathea Road-Runner <pom>" — must decode to readable text.
      return jsonResponse({
        path: 'pom.xml',
        commitId,
        content: Buffer.from('<project>Road-Runner pom</project>', 'utf8').toString('base64'),
        _links: { self: { href: `/api/repositories/${REPO_ID}/file` } },
      });
    }
    return notFound();
  }

  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}/commits`) {
    return jsonResponse({
      commits: [
        { objectId: 'deadbeefcafebabe' + '1111'.repeat(5), parents: ['c0ffee'] },
        { objectId: '11111111111122223333444455556666', parents: [] },
      ],
      page: { truncated: false },
      _links: { self: { href: `/api/repositories/${REPO_ID}/commits` } },
    });
  }

  // ---- PR listing/detail (REQ-WEB-002) — the stubbed new surface ----
  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}/pull-requests`) {
    return jsonResponse({
      repositoryId: REPO_ID,
      pullRequests: ['42', '41'],
      page: { truncated: false },
      _links: { self: { href: `/api/repositories/${REPO_ID}/pull-requests` } },
    });
  }
  if (method === 'GET' && pathname === `/api/repositories/${REPO_ID}/pull-requests/42`) {
    return jsonResponse({
      pullRequestId: '42',
      number: 42,
      title: 'Introduce Road-Runner adapter',
      status: 'OPEN',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        self: { href: `/api/repositories/${REPO_ID}/pull-requests/42` },
        [CODE_TREE_REL]: { href: `/api/repositories/${REPO_ID}/tree` },
        [PULL_REQUESTS_REL]: { href: `/api/repositories/${REPO_ID}/pull-requests` },
      },
    });
  }

  // ---- Mutation affordances (REQ-WEB-020 regression: live reload after create) ----
  if (method === 'POST' && pathname === '/api/groups') {
    const slug = 'regression-root';
    const item = { slug, groupId: `g-${slug}`, _links: { self: { href: `/api/groups/g-${slug}` } } };
    stubRootGroups.push(item);
    return jsonResponse({ slug, groupId: item.groupId, _links: item._links }, 201);
  }
  if (method === 'POST' && pathname === '/api/groups/g-engineering/children') {
    const slug = 'regression-sub';
    const item = {
      slug,
      groupId: `g-${slug}`,
      canonicalRoute: 'engineering/regression-sub',
      _links: { self: { href: `/api/groups/g-${slug}` } },
    };
    stubEngineeringChildren.push(item);
    return jsonResponse({ slug, groupId: item.groupId, _links: item._links }, 201);
  }
  if (method === 'POST' && pathname === '/api/groups/g-platform/repositories') {
    const name = 'regression-repo';
    const item = {
      repositoryId: '99999999-8888-7777-6666-555555555555',
      name,
      canonicalPath: 'engineering/platform/regression-repo',
      kind: 'git',
      _links: { self: { href: '/api/repositories/99999999-8888-7777-6666-555555555555' } },
    };
    stubPlatformRepositories.push(item);
    return jsonResponse({ name, repositoryId: item.repositoryId, _links: item._links }, 201);
  }

  return notFound();
}

async function startStaticServer(distDir) {
  const server = createServer(async (req, res) => {
    try {
      const url = new URL(req.url ?? '/', 'http://127.0.0.1');
      let pathname = decodeURIComponent(url.pathname);
      if (pathname === '/') pathname = '/index.html';
      if (pathname.startsWith('/app/')) pathname = pathname.slice('/app'.length);
      const filePath = resolve(distDir, pathname.replace(/^\/+/, ''));
      const content = await readFile(filePath);
      const type = pathname.endsWith('.js') ? 'application/javascript'
        : pathname.endsWith('.css') ? 'text/css'
        : pathname.endsWith('.svg') ? 'image/svg+xml'
        : pathname.endsWith('.json') ? 'application/json'
        : 'text/html';
      res.writeHead(200, { 'Content-Type': type, 'Cache-Control': 'no-store' });
      res.end(content);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain' });
      res.end('not found');
    }
  });
  await new Promise((resolvePromise) => server.listen(0, '127.0.0.1', resolvePromise));
  const port = server.address().port;
  return { server, port, async stop() { await new Promise((r) => server.close(r)); } };
}

const SNAPSHOT_EXPRESSION = String.raw`(() => ({
  url: location.href,
  bodyText: document.body.innerText.replace(/\s+/g, ' ').trim(),
  h1: document.querySelector('h1')?.innerText ?? '',
  breadcrumbsText: document.querySelector('.breadcrumbs')?.innerText.replace(/\s+/g, ' ').trim() ?? '',
  navLabels: [...document.querySelectorAll('nav')].map((n) => n.getAttribute('aria-label')),
  repositoryTabs: [...document.querySelectorAll('.repository-tab')].map((n) => n.textContent.replace(/\s+/g, ' ').trim()),
  fileBrowserEntries: [...document.querySelectorAll('.file-browser-entry')].map((n) => n.textContent.trim()),
  fileKinds: [...document.querySelectorAll('.file-kind')].map((n) => n.textContent.trim()),
  blob: document.querySelector('.file-blob')?.textContent ?? '',
  blobHeading: document.querySelector('.file-blob-heading')?.textContent ?? '',
  commitItems: [...document.querySelectorAll('.commit-item')].map((n) => n.textContent.replace(/\s+/g, ' ').trim()),
  commitObjectIds: [...document.querySelectorAll('.commit-object-id')].map((n) => n.textContent.trim()),
  createForms: [...document.querySelectorAll('form.create-form')].map((f) => f.getAttribute('aria-label')),
  plannedPullRequests: document.querySelector('.repository-section--pull-requests .status-panel')?.textContent.replace(/\s+/g, ' ').trim() ?? '',
  activeTab: document.querySelector('.repository-tab--active')?.textContent.replace(/\s+/g, ' ').trim() ?? '',
  brandText: document.querySelector('.brand')?.textContent.replace(/\s+/g, ' ').trim() ?? '',
  catalogPlanned: [...document.querySelectorAll('.global-navigation-link--planned')].map((n) => n.getAttribute('aria-label') ?? n.textContent.replace(/\s+/g, ' ').trim()),
  repositoryLinkCards: document.querySelectorAll('.entity-card--repository[href]').length,
  groupLinkCards: document.querySelectorAll('.entity-card--group[href]').length,
  canonicalPathFacts: [...document.querySelectorAll('.repository-fact')].map((n) => n.textContent.replace(/\s+/g, ' ').trim()),
  repositoryPagePresent: Boolean(document.querySelector('.repository-page')),
  repositorySections: [...document.querySelectorAll('.repository-section')].map((n) => n.querySelector('h2')?.textContent.trim() ?? ''),
}))()`;

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.output) throw new Error('Usage: --output <dir> [--chrome <path>]');
  const outputDir = resolve(args.output);
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
  await mkdir(outputDir, { recursive: true });

  const here = dirname(fileURLToPath(import.meta.url));
  const liveHarnessSource = await readFile(resolve(here, 'browser-e2e-live.mjs'), 'utf8');
  assertLiveHarnessActivationPolicy(liveHarnessSource);
  const distDir = resolve(here, '../../dist');
  const served = await startStaticServer(distDir);

  const checks = {};
  const requests = [];
  const apiRequests = [];
  const servedTexts = [];
  let injectedResponseCount = 0;
  let injectionCount = 0;
  let lastOriginalBundleSha = '';
  let bundlePath = '';
  let bundleBytes = '';

  resetStub();
  const baseUrl = `http://127.0.0.1:${served.port}`;

  try {
    // Discover the served bundle path from the packaged index.
    const indexHtml = await fetchRetry(baseUrl + '/').then((r) => r.text());
    let scriptMatch = indexHtml.match(/src="(\/app\/assets\/[^"]+\.js)"[^>]*>/);
    if (!scriptMatch) {
      const loose = indexHtml.match(/\/app\/assets\/[^"]+\.js/);
      if (loose) scriptMatch = loose;
    }
    if (!scriptMatch) throw new Error('packaged index has no hashed bundle');
    bundlePath = scriptMatch[1];
    bundleBytes = Buffer.from(await fetchRetry(baseUrl + bundlePath).then((r) => r.arrayBuffer()));
    lastOriginalBundleSha = sha256(bundleBytes);
    const markerCount = bundleBytes.toString('utf8').split(TOKEN_MARKER).length - 1;
    if (markerCount !== 1) throw new Error(`bundle has ${markerCount} bearer markers, expected exactly 1`);
    servedTexts.push(indexHtml, bundleBytes.toString('utf8'));

    const chrome = await launchChrome(chromePath);
    try {
      const viewport = { width: 1440, height: 900, mobile: false };
      const { cdp, target } = await createPage(chrome, viewport);

      cdp.on('Fetch.requestPaused', async (params) => {
        const requestId = String(params.requestId);
        const url = String(params.request?.url ?? '');
        const method = String(params.request?.method ?? 'GET');
        try {
          if (url.endsWith(bundlePath)) {
            // Inject a labelled memory-only bearer into Chrome's served copy of the
            // bundle (in JS process memory); production bundle bytes are unchanged.
            const bodyResult = await cdp.send('Fetch.getResponseBody', { requestId });
            const base64 = Boolean(bodyResult.base64Encoded);
            const original = Buffer.from(
              base64 ? bodyResult.body : String(bodyResult.body),
              base64 ? 'base64' : 'utf8',
            );
            if (sha256(original) !== lastOriginalBundleSha) {
              throw new Error('intercepted bundle does not match packaged resource');
            }
            const servedBundle = Buffer.from(
              original.toString('utf8').replace(TOKEN_MARKER, `var e="${TEST_BEARER}";function t(){return e}`),
              'utf8',
            );
            injectedResponseCount++;
            injectionCount++;
            const headers = [];
            for (const raw of params.responseHeaders ?? []) {
              const name = String(raw.name ?? '');
              if (!/^content-length$/i.test(name) && !/^content-encoding$/i.test(name)
                  && !/^transfer-encoding$/i.test(name)) {
                headers.push({ name, value: String(raw.value ?? '') });
              }
            }
            headers.push({ name: 'Content-Length', value: String(servedBundle.length) });
            await cdp.send('Fetch.fulfillRequest', {
              requestId,
              responseCode: Number(params.responseStatusCode ?? 200),
              responseHeaders: headers,
              body: servedBundle.toString('base64'),
            });
            return;
          }

          let path = '';
          let search = '';
          try {
            const parsed = new URL(url);
            path = parsed.pathname;
            search = parsed.search.slice(1);
          } catch {}

          if (path.startsWith('/api/')) {
            const stub = routeApi(method, path, search);
            apiRequests.push({ method, path, search, status: stub.status, stub: true });
            const headers = Object.entries(stub.headers).map(([name, value]) => ({ name, value }));
            await cdp.send('Fetch.fulfillRequest', {
              requestId,
              responseCode: stub.status,
              responseHeaders: headers,
              body: stub.body.toString('base64'),
            });
            return;
          }

          requests.push({ method, path });
          await cdp.send('Fetch.continueRequest', { requestId });
        } catch (error) {
          try {
            await cdp.send('Fetch.failRequest', { requestId, errorReason: 'Failed' });
          } catch {}
          throw error;
        }
      });

      cdp.on('Network.requestWillBeSent', (params) => {
        const req = params.request ?? {};
        const url = String(req.url ?? '');
        let p = '';
        try { p = new URL(url).pathname; } catch {}
        if (/^https?:/.test(url)) servedTexts.push(url);
      });

      async function waitForText(text, timeout = 20_000) {
        const quoted = JSON.stringify(text);
        await waitForExpression(
          cdp,
          `document.body?.innerText.includes(${quoted})`,
          timeout,
        );
      }

      async function hasText(text) {
        const quoted = JSON.stringify(text);
        return Boolean(await evaluate(cdp, `document.body?.innerText.includes(${quoted})`));
      }

      async function physicalActivate(targetLocator, description) {
        const actionableSelector = [
          'a[href]', 'button:not([disabled])', 'summary',
          '[role="link"]', '[role="button"]',
        ].join(',');
        const serialized = JSON.stringify(targetLocator);
        await evaluate(cdp, `(() => {
          const locator = ${serialized};
          const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
          const target = [...document.querySelectorAll(locator.selector)]
            .find((node) => normalize(node.textContent) === locator.text);
          target?.scrollIntoView({ block: 'center', inline: 'center', behavior: 'auto' });
          return Boolean(target);
        })()`);
        await sleep(50);
        const admission = await evaluate(cdp, `(() => {
          const locator = ${serialized};
          const actionableSelector = ${JSON.stringify(actionableSelector)};
          const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
          const matches = [...document.querySelectorAll(locator.selector)]
            .filter((node) => normalize(node.textContent) === locator.text);
          const target = matches[0] ?? null;
          const actionableAncestor = target?.closest(actionableSelector) ?? null;
          const box = target?.getBoundingClientRect() ?? null;
          const style = target ? getComputedStyle(target) : null;
          const center = box ? { x: box.left + box.width / 2, y: box.top + box.height / 2 } : null;
          const hit = center ? document.elementFromPoint(center.x, center.y) : null;
          const hitActionable = hit?.closest?.(actionableSelector) ?? null;
          const admitted = Boolean(matches.length === 1 && target && actionableAncestor && box
            && box.width > 0 && box.height > 0
            && box.left >= 0 && box.top >= 0 && box.right <= innerWidth && box.bottom <= innerHeight
            && style.display !== 'none' && style.visibility !== 'hidden'
            && style.pointerEvents !== 'none'
            && (hit === actionableAncestor || actionableAncestor.contains(hit))
            && hitActionable === actionableAncestor);
          return {
            admitted,
            matchCount: matches.length,
            visibleBoundingBox: box ? {
              left: box.left, top: box.top, right: box.right, bottom: box.bottom,
              width: box.width, height: box.height,
            } : null,
            center,
            elementFromPoint: hit ? {
              tag: hit.tagName,
              text: normalize(hit.textContent).slice(0, 160),
            } : null,
            actionableAncestor: actionableAncestor ? {
              tag: actionableAncestor.tagName,
              href: actionableAncestor.getAttribute('href'),
              text: normalize(actionableAncestor.textContent).slice(0, 160),
            } : null,
          };
        })()`);
        if (!admission.admitted) {
          throw new Error(`Chrome could not admit physical activation for ${description}: ${JSON.stringify(admission)}`);
        }
        await evaluate(cdp, `(() => {
          globalThis.__reqWebLocalTrustedActivation = null;
          document.addEventListener('click', (event) => {
            globalThis.__reqWebLocalTrustedActivation = {
              type: event.type,
              isTrusted: event.isTrusted === true,
              button: event.button,
            };
          }, { capture: true, once: true });
          return true;
        })()`);
        const { x, y } = admission.center;
        await cdp.send('Input.dispatchMouseEvent', {
          type: 'mouseMoved', x, y, button: 'none', buttons: 0, pointerType: 'mouse',
        });
        await cdp.send('Input.dispatchMouseEvent', {
          type: 'mousePressed', x, y, button: 'left', buttons: 1,
          clickCount: 1, pointerType: 'mouse',
        });
        await cdp.send('Input.dispatchMouseEvent', {
          type: 'mouseReleased', x, y, button: 'left', buttons: 0,
          clickCount: 1, pointerType: 'mouse',
        });
        const trusted = await waitForExpression(
          cdp,
          `globalThis.__reqWebLocalTrustedActivation?.isTrusted === true`,
          3_000,
        );
        if (!trusted) throw new Error(`Chrome did not observe a trusted event for ${description}`);
      }

      async function clickEntity(label) {
        await physicalActivate({ selector: '.entity-title--link', text: label }, `entity ${label}`);
      }

      async function clickTab(label) {
        await physicalActivate({ selector: '.repository-tab', text: label }, `tab ${label}`);
      }

      async function clickFileEntry(label) {
        await physicalActivate({ selector: '.file-browser-entry', text: label }, `file entry ${label}`);
      }

      async function clickPullRequest(prId) {
        await physicalActivate({ selector: '.pull-request-entry', text: `PR ${prId}` }, `pull request ${prId}`);
      }

      async function snapshot() {
        return evaluate(cdp, SNAPSHOT_EXPRESSION);
      }

      async function fillAndSubmitForm(formLabel, value) {
        const labelQuoted = JSON.stringify(formLabel);
        const valueQuoted = JSON.stringify(value);
        const submitted = await evaluate(cdp, `
          (() => {
            const form = [...document.querySelectorAll('form.create-form')]
              .find((element) => element.getAttribute('aria-label') === ${labelQuoted});
            if (!form) return false;
            const input = form.querySelector('input.create-input');
            if (!input) return false;
            input.value = ${valueQuoted};
            input.dispatchEvent(new Event('input', { bubbles: true }));
            form.requestSubmit();
            return true;
          })()`);
        if (!submitted) throw new Error('Chrome could not submit the create form ' + formLabel);
      }

      // ---- When: open the local harness on the stubbed catalog ----
      await navigate(cdp, baseUrl + '/', `document.body?.innerText.includes('engineering')`);

      const home = await snapshot();
      if (!home.bodyText.includes('engineering')) throw new Error('root listing lacks engineering');
      if (!home.createForms.some((f) => f === 'Create root group')) throw new Error('root page lost create-root-group form');
      checks.rootListing = true;
      checks.createFormsOnRoot = home.createForms.some((f) => f === 'Create root group');
      await screenshot(cdp, resolve(outputDir, 'desktop-root-1440x900.png'));

      // ---- Click engineering -> group page ----
      await clickEntity('engineering');
      await waitForText('engineering/platform');
      const engineering = await snapshot();
      if (!engineering.bodyText.includes('engineering/platform')) throw new Error('engineering page lacks child platform');
      if (!engineering.createForms.some((f) => f === 'Create subgroup') || !engineering.createForms.some((f) => f === 'Create repository')) {
        throw new Error('engineering page lost subgroup/repository create forms');
      }
      checks.groupPage = true;
      checks.createFormsOnGroup = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-engineering-1440x900.png'));

      // ---- Click engineering/platform -> platform group page ----
      await clickEntity('engineering/platform');
      await waitForText('road-runner');
      const platform = await snapshot();
      if (!platform.bodyText.includes('road-runner')) throw new Error('platform page lacks road-runner summary');
      if (platform.repositoryLinkCards < 1) throw new Error('road-runner summary not a live repository card');
      checks.repositorySummary = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-platform-1440x900.png'));

      // ---- Click the road-runner repository summary -> repository page ----
      await clickEntity('engineering/platform/road-runner');
      await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page'))`, 20_000);
      await waitForText('Repository collaboration');
      const repo = await snapshot();
      if (!repo.bodyText.includes('engineering/platform/road-runner')) {
        throw new Error('repository page does not identify full path; body=' + repo.bodyText);
      }
      if (repo.repositoryPagePresent !== true) throw new Error('repository page not rendered');
      if (!repo.repositoryTabs.some((t) => t.includes('Code'))
          || !repo.repositoryTabs.some((t) => t.includes('Commits'))
          || !repo.repositoryTabs.some((t) => t.includes('Pull requests'))) {
        throw new Error('repository page lacks Code/Commits/Pull-requests tabs');
      }
      checks.repositoryPagePath = true;
      checks.repositoryTabs = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-repository-code-1440x900.png'));

      // ---- Code section: one-level file browser tree ----
      await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].length >= 2`, 20_000);
      const tree = await snapshot();
      if (!tree.fileBrowserEntries.includes('src') || !tree.fileBrowserEntries.includes('pom.xml')) {
        throw new Error('code tree lacks one-level src/pom.xml entries; got ' + JSON.stringify(tree.fileBrowserEntries));
      }
      if (tree.fileKinds.length < 2) throw new Error('file kind markers missing');
      if (!tree.bodyText.includes('Browsing Repository root') && !tree.bodyText.includes('Repository root')) {
        throw new Error('code section lacks root path label');
      }
      checks.oneLevelTree = true;

      // ---- Open the pom.xml blob at root; verify content decodes ----
      await clickFileEntry('pom.xml');
      await waitForExpression(cdp, `Boolean(document.querySelector('.file-blob')) && document.querySelector('.file-blob').textContent.includes('Road-Runner pom')`, 20_000);
      const blobOk = await snapshot();
      if (!blobOk.blobHeading.includes('pom.xml')) throw new Error('blob heading missing pom.xml');
      if (!blobOk.blob.includes('Road-Runner pom')) throw new Error('blob content did not decode; got ' + JSON.stringify(blobOk.blob));
      checks.blobDecodes = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-repository-blob-1440x900.png'));

      // ---- Code tab returns to root tree (preserved context); open src one level deeper ----
      await clickTab('Code');
      await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].some(e => e.textContent.trim() === 'src')`, 20_000);
      await clickFileEntry('src');
      await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].some(e => e.textContent.trim() === 'App.java')`, 20_000);
      const dirTree = await snapshot();
      if (!dirTree.fileBrowserEntries.includes('main') || !dirTree.fileBrowserEntries.includes('App.java')) {
        throw new Error('src directory tree lacks main/App.java');
      }
      checks.directoryBrowse = true;

      // ---- Open a blob and verify truthful unavailable path ----
      await clickFileEntry('App.java');
      await waitForExpression(cdp, `document.body?.innerText.includes('File unavailable')`, 20_000);
      const blob = await snapshot();
      // App.java blob is not stubbed; this exercises the truthful unavailable path.
      checks.blobUnavailableTruthful = blob.bodyText.includes('File unavailable') || !blob.bodyText.includes('App.java');

      // ---- Commits section: commit list renders ----
      await clickTab('Commits');
      await waitForExpression(cdp, `[...document.querySelectorAll('.commit-item')].length >= 1`, 20_000);
      const commits = await snapshot();
      if (commits.commitItems.length < 1) throw new Error('commit list did not render');
      if (!commits.commitObjectIds.some((id) => id && id !== '—')) throw new Error('commit object ids not rendered');
      checks.commitsSection = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-repository-commits-1440x900.png'));

      // ---- Pull requests section: live open-PR listing (REQ-WEB-002) ----
      await clickTab('Pull requests');
      await waitForExpression(cdp, `document.body?.innerText.includes('PR 42')`, 20_000);
      const pr = await snapshot();
      if (!pr.bodyText.includes('PR 42')) {
        throw new Error('pull-requests listing did not render PR 42; got ' + JSON.stringify(pr.bodyText.slice(0, 160)));
      }
      checks.pullRequestsList = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-repository-pull-requests-1440x900.png'));

      // ---- Open pull request 42 (REQ-WEB-002: PR detail preserves repository context) ----
      await clickPullRequest('42');
      await waitForExpression(cdp, `document.body?.innerText.includes('engineering/platform/road-runner') && document.body?.innerText.includes('PR 42')`, 20_000);
      const prDetail = await snapshot();
      if (!prDetail.bodyText.includes('engineering/platform/road-runner')) throw new Error('PR detail lost repository context');
      if (!prDetail.bodyText.includes('PR 42')) throw new Error('PR detail missing PR number');
      checks.prDetailContext = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-repository-pr-42-1440x900.png'));

      // ---- Return to Code preserving repository context (REQ-WEB-002) ----
      await clickTab('Code');
      await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page')) && [...document.querySelectorAll('.file-browser-entry')].length >= 1`, 20_000);
      const backToCode = await snapshot();
      if (!backToCode.bodyText.includes('engineering/platform/road-runner')) throw new Error('returning to code lost repository context');
      if (backToCode.activeTab !== 'Code') throw new Error('Code tab not active after return');
      checks.returnToCode = true;

      // ---- Breadcrumbs / header IA (REQ-WEB-003) + original branding ----
      const ia = await snapshot();
      if (!ia.breadcrumbsText.includes('Groups')
          || !ia.breadcrumbsText.includes('engineering')
          || !ia.breadcrumbsText.includes('road-runner')) {
        throw new Error('breadcrumb trail incomplete; got ' + JSON.stringify(ia.breadcrumbsText));
      }
      if (!ia.navLabels.includes('Repository sections')) throw new Error('repository tab nav landmark missing');
      if (!ia.navLabels.includes('Context breadcrumbs')) throw new Error('breadcrumbs nav landmark missing');
      if (!ia.brandText.includes('Magrathea')) throw new Error('original Magrathea brand absent');
      if (!ia.catalogPlanned.some((s) => /explore/i.test(s))) throw new Error('planned Explore primary item missing');
      checks.breadcrumbIa = true;
      checks.headerIa = true;

      // ---- No GitHub/GitLab/Octocat/Tanuki marks in the served surface ----
      const surfaceText = servedTexts.join('\n').toLowerCase();
      for (const vendor of ['github', 'gitlab', 'octocat', 'tanuki', 'invertocat']) {
        if (surfaceText.includes(vendor)) {
          throw new Error('vendor branding present in served surface: ' + vendor);
        }
      }
      // The rendered DOM must also carry no vendor mark (REQ-WEB-003 branding).
      const domLower = ia.bodyText.toLowerCase();
      for (const vendor of ['github', 'gitlab', 'octocat', 'tanuki']) {
        if (domLower.includes(vendor)) {
          throw new Error('vendor branding present in rendered DOM: ' + vendor);
        }
      }
      checks.originalBranding = true;
      checks.noVendorMarks = true;

      // ---- REQ-WEB-020 regression: create forms + live reload ----
      // Create a repository through the advertised create-repository form on the
      // repository page (or platform page), then verify the live listing re-fetches
      // and shows the created item (live reload from current HAL).
      const repoSnapshot = await snapshot();
      const canCreateRepo = repoSnapshot.createForms.some((f) => f === 'Create repository');
      if (!canCreateRepo) throw new Error('repository page lost create-repository form (REQ-WEB-020 regression)');
      checks.createFormOnRepository = true;

      // Submit a create on the platform page via the repository page form affordance.
      // The repository page's create form posts to the advertised create-repository
      // href (/api/groups/g-platform/repositories) and then reloads the parent group.
      await fillAndSubmitForm('Create repository', 'regression-repo');
      await waitForExpression(cdp, `document.body?.innerText.includes('regression-repo')`, 20_000);
      const afterCreate = await snapshot();
      if (!afterCreate.bodyText.includes('regression-repo')) throw new Error('live reload did not surface the created repository');
      if (!afterCreate.bodyText.includes('road-runner')) throw new Error('live reload lost road-runner');
      checks.liveReload = true;
      await screenshot(cdp, resolve(outputDir, 'desktop-live-reload-regression-1440x900.png'));

      // ---- Write evidence ----
      const report = {
        schema: 'req-web-001-003-browser-validation-v1',
        requirements: ['REQ-WEB-001', 'REQ-WEB-002', 'REQ-WEB-003'],
        baselineId: 'BL-REQWEB-GHFAM-IA-v1',
        mode: 'local-harness',
        note: 'Repository-browsing REST endpoints (tree/file/commits) exist in code but are not deployed; validated against the freshly served build with those endpoints stubbed with representative data (local harness), NOT the stale deployed container.',
        generatedAt: new Date().toISOString(),
        status: 'implemented-not-e2e-validated',
        browser: chrome.version.Browser,
        protocolVersion: chrome.version['Protocol-Version'],
        servedOrigin: baseUrl,
        packagedIndexSha256: sha256(Buffer.from(indexHtml, 'utf8')),
        packagedBundleSha256: lastOriginalBundleSha,
        bearerInjection: { marker: TOKEN_MARKER, injectedResponseCount, injectionCount },
        apiRequestCount: apiRequests.length,
        apiRequests: apiRequests,
        checks: { ...checks },
        limitations: [
          'REST browsing endpoints stubbed with representative data; real JGit tree/blob/commits behavior is not exercised on the test machine.',
          'Live reload verified against the stateful local stub (create -> re-fetch shows the created item), not the deployed container.',
          'REQ-WEB-020 deployed-container E2E evidence (browser-validation-report.json, 22/22) remains authoritative for real-backend management flows.',
        ],
      };
      await writeFile(resolve(outputDir, 'browser-validation-report.json'), JSON.stringify(report, null, 2) + '\n');
      console.log('BROWSER_E2E_PASS');
      console.log('checks: ' + Object.keys(checks).join(', '));
      console.log('apiRequestCount=' + report.apiRequestCount);
    } finally {
      await chrome.stop();
    }
  } finally {
    await served.stop();
  }
}

main().catch((error) => {
  console.error('BROWSER_E2E_FAIL');
  console.error(error.stack || error.message);
  process.exit(1);
});
