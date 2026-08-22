#!/usr/bin/env node
/**
 * REQ-WEB-001 + REQ-WEB-002 + REQ-WEB-003 live browser/e2e validation harness.
 *
 * Drives the REAL deployed graphical-web-frontend served by the auto-auth proxy on
 * machine .161 (http://192.168.5.161:8083). No Fetch interception, no stubs: every
 * HAL link, code-tree, commit-history, and pull-request is fetched from the real
 * backend through the proxy's href-rewrite + auto-auth. Validates:
 *   - REQ-WEB-001 navigate to repository code (Code tab, one-level file browser,
 *     decoded blobs, commit history).
 *   - REQ-WEB-002 code <-> pull-request context (live open-PR listing, PR detail
 *     preserving repository/breadcrumb/tab context, return to Code).
 *   - REQ-WEB-003 GitHub/GitLab-familiar information architecture + original
 *     Magrathea identity (no vendor marks in served surface or rendered DOM).
 *   - REQ-WEB-020 regression: create forms + live reload still render.
 */
import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { mkdtemp, rm, writeFile, mkdir } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = resolve(fileURLToPath(import.meta.url), '..');
const LIVE_ORIGIN = process.env.LIVE_ORIGIN || 'http://192.168.5.161:8083';
const TOKEN_MARKER = 'var e=null;function t(){return e}';

function parseArgs(argv) {
  const result = {};
  for (let index = 0; index < argv.length; index += 1) {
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
        reject(new Error('WebSocket error'));
      });
    });
    this.socket.addEventListener('message', (event) => {
      const message = JSON.parse(event.data);
      if (message.id !== undefined) {
        const pending = this.pending.get(message.id);
        if (pending) {
          this.pending.delete(message.id);
          pending(message);
        }
      } else if (message.method) {
        const listener = this.listeners.get(message.method);
        if (listener) listener(message.params);
      }
    });
  }

  async send(method, params = {}) {
    const id = this.nextId;
    this.nextId += 1;
    this.socket.send(JSON.stringify({ id, method, params }));
    const promise = new Promise((resolvePromise) => {
      this.pending.set(id, resolvePromise);
    });
    const timer = setTimeout(() => {
      this.pending.delete(id);
      resolvePromise({ error: { message: `timeout ${method}` } });
    }, 30_000);
    const message = await promise;
    clearTimeout(timer);
    if (message.error) throw new Error(`${method} failed: ${message.error.message}`);
    return message.result;
  }

  waitFor(method, timeout = 20_000) {
    return new Promise((resolvePromise) => {
      this.listeners.set(method, (params) => resolvePromise(params));
      setTimeout(() => resolvePromise(null), timeout);
    });
  }
}

async function waitForFile(path, timeout = 15_000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    try {
      const buffer = await readFile(path, 'utf8');
      return buffer.trim();
    } catch {
      await sleep(50);
    }
  }
  throw new Error(`Timed out waiting for file: ${path}`);
}
import { readFile } from 'node:fs/promises';

async function cdpHttp(port, path, options = {}) {
  const response = await fetch(`http://127.0.0.1:${port}${path}`, options);
  if (!response.ok) throw new Error(`CDP HTTP ${response.status} ${path}`);
  return response.json();
}

async function launchChrome(chromePath) {
  const profile = await mkdtemp(`${tmpdir()}/reqweb001003-live-chrome-`);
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
  const activePort = await waitForFile(`${profile}/DevToolsActivePort`);
  const port = Number(activePort.trim().split(/\r?\n/)[0]);
  const version = await cdpHttp(port, '/json/version');
  return {
    child,
    port,
    profile,
    version,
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

async function waitForExpression(cdp, expression, timeout = 25_000) {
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

async function navigate(cdp, url, readyExpression, timeout = 25_000) {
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
  activeTab: document.querySelector('.repository-tab--active')?.textContent.replace(/\s+/g, ' ').trim() ?? '',
  brandText: document.querySelector('.brand')?.textContent.replace(/\s+/g, ' ').trim() ?? '',
  catalogPlanned: [...document.querySelectorAll('.global-navigation-link--planned')].map((n) => n.getAttribute('aria-label') ?? n.textContent.replace(/\s+/g, ' ').trim()),
  repositoryLinkCards: document.querySelectorAll('.entity-card--repository[href]').length,
  groupLinkCards: document.querySelectorAll('.entity-card--group[href]').length,
  canonicalPathFacts: [...document.querySelectorAll('.repository-fact')].map((n) => n.textContent.replace(/\s+/g, ' ').trim()),
  repositoryPagePresent: Boolean(document.querySelector('.repository-page')),
  repositorySections: [...document.querySelectorAll('.repository-section')].map((n) => n.querySelector('h2')?.textContent.trim() ?? ''),
  pullRequestEntries: [...document.querySelectorAll('.pull-request-entry')].map((n) => n.getAttribute('data-pull-request-id') ?? n.textContent.replace(/\s+/g, ' ').trim()),
}))()`;

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.output) throw new Error('Usage: --output <dir> [--chrome <path>]');
  const outputDir = resolve(__dirname, args.output);
  await mkdir(outputDir, { recursive: true });
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';

  const viewport = { width: 1440, height: 900, mobile: false };
  const checks = {};
  const servedTexts = [];

  const chrome = await launchChrome(chromePath);
  const { cdp } = await createPage(chrome, viewport);

  try {
    async function waitForText(text, timeout = 25_000) {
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
    async function clickEntity(label) {
      const quoted = JSON.stringify(label);
      const clicked = await evaluate(cdp, `
        (() => {
          const label = ${quoted};
          const target = [...document.querySelectorAll('.entity-title--link')]
            .find((element) => element.textContent.trim() === label);
          if (!target) return false;
          target.closest('.entity-card')?.click();
          return true;
        })()`);
      if (!clicked) throw new Error('Chrome could not activate entity ' + label);
    }
    async function clickTab(label) {
      const quoted = JSON.stringify(label);
      const clicked = await evaluate(cdp, `
        (() => {
          const label = ${quoted};
          const target = [...document.querySelectorAll('.repository-tab')]
            .find((element) => element.textContent.trim() === label);
          if (!target) return false;
          target.click();
          return true;
        })()`);
      if (!clicked) throw new Error('Chrome could not activate tab ' + label);
    }
    async function clickFileEntry(label) {
      const quoted = JSON.stringify(label);
      const clicked = await evaluate(cdp, `
        (() => {
          const label = ${quoted};
          const target = [...document.querySelectorAll('.file-browser-entry')]
            .find((element) => element.textContent.trim() === label);
          if (!target) return false;
          target.click();
          return true;
        })()`);
      if (!clicked) throw new Error('Chrome could not open file entry ' + label);
    }
    async function clickPullRequest(prId) {
      const idQuoted = JSON.stringify(prId);
      const clicked = await evaluate(cdp, `
        (() => {
          const id = ${idQuoted};
          const target = document.querySelector('.pull-request-entry[data-pull-request-id="' + id + '"]');
          if (!target) return false;
          target.click();
          return true;
        })()`);
      if (!clicked) throw new Error('Chrome could not open pull request ' + prId);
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
          const input = form.querySelector('input[type="text"], input:not([type])');
          if (!input) return false;
          input.value = ${valueQuoted};
          input.dispatchEvent(new Event('input', { bubbles: true }));
          form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
          return true;
        })()`);
      if (!submitted) throw new Error('Chrome could not submit form ' + formLabel);
    }

    // ---- Open the live SPA on machine .161 (vite base /app/) ----
    await navigate(cdp, LIVE_ORIGIN + '/app/index.html', `document.body?.innerText.includes('engineering')`);

    const home = await snapshot();
    if (!home.bodyText.includes('engineering')) throw new Error('live root listing lacks engineering');
    if (!home.bodyText.includes('test2') || !home.bodyText.includes('visual-test')) {
      throw new Error('live root listing lacks test2/visual-test; got ' + JSON.stringify(home.bodyText.slice(0, 160)));
    }
    if (!home.createForms.some((f) => f === 'Create root group')) {
      throw new Error('root page lost create-root-group form');
    }
    checks.rootListing = true;
    checks.createFormsOnRoot = true;
    servedTexts.push(home.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-root-1440x900.png'));

    // ---- Click engineering -> group page ----
    await clickEntity('engineering');
    await waitForText('engineering/platform');
    const engineering = await snapshot();
    if (!engineering.bodyText.includes('engineering/platform')) {
      throw new Error('engineering page lacks child platform; got ' + JSON.stringify(engineering.bodyText.slice(0, 120)));
    }
    checks.groupPage = true;
    servedTexts.push(engineering.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-engineering-1440x900.png'));

    // ---- Click engineering/platform -> platform group page ----
    await clickEntity('engineering/platform');
    await waitForText('repo-001');
    const platform = await snapshot();
    if (!platform.bodyText.includes('repo-001')) throw new Error('platform page lacks repo-001 summary');
    if (platform.repositoryLinkCards < 1) throw new Error('repo-001 summary not a live repository card');
    checks.repositorySummary = true;
    servedTexts.push(platform.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-platform-1440x900.png'));

    // ---- Click the repo-001 repository summary -> repository page ----
    await clickEntity('engineering/platform/repo-001');
    await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page'))`, 25_000);
    const repo = await snapshot();
    if (!repo.bodyText.includes('engineering/platform/repo-001')) {
      throw new Error('repository page does not identify full path; body=' + repo.bodyText.slice(0, 160));
    }
    if (repo.repositoryPagePresent !== true) throw new Error('repository page not rendered');
    if (!repo.repositoryTabs.some((t) => t.includes('Code'))
        || !repo.repositoryTabs.some((t) => t.includes('Commits'))
        || !repo.repositoryTabs.some((t) => t.includes('Pull requests'))) {
      throw new Error('repository page lacks Code/Commits/Pull-requests tabs; got ' + JSON.stringify(repo.repositoryTabs));
    }
    checks.repositoryPagePath = true;
    checks.repositoryTabs = true;
    servedTexts.push(repo.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-repository-code-1440x900.png'));

    // ---- Code section: one-level file browser tree (real JGit tree) ----
    await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].length >= 2`, 25_000);
    const tree = await snapshot();
    if (!tree.fileBrowserEntries.includes('src') || !tree.fileBrowserEntries.includes('roadrunner.md')) {
      throw new Error('live code tree lacks src/roadrunner.md; got ' + JSON.stringify(tree.fileBrowserEntries));
    }
    if (tree.fileKinds.length < 2) throw new Error('file kind markers missing');
    checks.oneLevelTree = true;
    servedTexts.push(tree.bodyText);

    // ---- Open roadrunner.md blob at root; verify decoded content ----
    await clickFileEntry('roadrunner.md');
    await waitForExpression(cdp, `Boolean(document.querySelector('.file-blob')) && document.querySelector('.file-blob').textContent.includes('Road-Runner')`, 25_000);
    const blobOk = await snapshot();
    if (!blobOk.blobHeading.includes('roadrunner.md')) throw new Error('blob heading missing roadrunner.md');
    if (!blobOk.blob.includes('Road-Runner')) throw new Error('blob content did not decode; got ' + JSON.stringify(blobOk.blob.slice(0, 40)));
    checks.blobDecodes = true;
    await screenshot(cdp, resolve(outputDir, 'live-repository-blob-1440x900.png'));

    // ---- Code tab returns to root tree; open src one level deeper ----
    await clickTab('Code');
    await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].some(e => e.textContent.trim() === 'src')`, 25_000);
    await clickFileEntry('src');
    await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')].some(e => e.textContent.trim().includes('App.java'))`, 25_000);
    const dirTree = await snapshot();
    if (!dirTree.fileBrowserEntries.some((e) => e.includes('App.java'))) {
      throw new Error('src directory tree lacks App.java; got ' + JSON.stringify(dirTree.fileBrowserEntries));
    }
    checks.directoryBrowse = true;

    // ---- Open App.java blob; verify real decoded content (not unavailable) ----
    await clickFileEntry('src/App.java');
    await waitForExpression(cdp, `Boolean(document.querySelector('.file-blob')) && document.querySelector('.file-blob').textContent.includes('package roadrunner')`, 25_000);
    const appBlob = await snapshot();
    if (!appBlob.blob.includes('package roadrunner')) {
      throw new Error('App.java blob did not decode real content; got ' + JSON.stringify(appBlob.blob.slice(0, 40)));
    }
    checks.blobDecodesReal = true;

    // ---- Commits section: real commit list renders ----
    await clickTab('Commits');
    await waitForExpression(cdp, `[...document.querySelectorAll('.commit-item')].length >= 1`, 25_000);
    const commits = await snapshot();
    if (commits.commitItems.length < 1) throw new Error('live commit list did not render');
    if (!commits.commitObjectIds.some((id) => id && id !== '—')) throw new Error('commit object ids not rendered');
    checks.commitsSection = true;
    servedTexts.push(commits.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-repository-commits-1440x900.png'));

    // ---- Pull requests section: live open-PR listing (REQ-WEB-002) ----
    await clickTab('Pull requests');
    await waitForExpression(cdp, `[...document.querySelectorAll('.pull-request-entry')].length >= 1`, 25_000);
    const pr = await snapshot();
    if (!pr.pullRequestEntries.some((id) => id === '42')) {
      throw new Error('pull-requests listing did not render PR 42; got ' + JSON.stringify(pr.pullRequestEntries));
    }
    checks.pullRequestsList = true;
    servedTexts.push(pr.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-repository-pull-requests-1440x900.png'));

    // ---- Open pull request 42 (REQ-WEB-002: PR detail preserves repository context) ----
    await clickPullRequest('42');
    await waitForExpression(cdp, `document.body?.innerText.includes('engineering/platform/repo-001') && document.body?.innerText.includes('PR 42') && document.body?.innerText.includes('OPEN')`, 25_000);
    const prDetail = await snapshot();
    if (!prDetail.bodyText.includes('engineering/platform/repo-001')) throw new Error('PR detail lost repository context');
    if (!prDetail.bodyText.includes('PR 42')) throw new Error('PR detail missing PR number');
    if (!prDetail.bodyText.includes('OPEN')) throw new Error('PR detail missing status; got ' + JSON.stringify(prDetail.bodyText.slice(0, 120)));
    checks.prDetailContext = true;
    servedTexts.push(prDetail.bodyText);
    await screenshot(cdp, resolve(outputDir, 'live-repository-pr-42-1440x900.png'));

    // ---- Return to Code preserving repository context (REQ-WEB-002) ----
    await clickTab('Code');
    await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page')) && [...document.querySelectorAll('.file-browser-entry')].length >= 1`, 25_000);
    const backToCode = await snapshot();
    if (!backToCode.bodyText.includes('engineering/platform/repo-001')) throw new Error('returning to code lost repository context');
    if (backToCode.activeTab !== 'Code') throw new Error('Code tab not active after return');
    checks.returnToCode = true;

    // ---- Breadcrumbs / header IA (REQ-WEB-003) + original branding ----
    const ia = await snapshot();
    if (!ia.breadcrumbsText.includes('Groups')
        || !ia.breadcrumbsText.includes('engineering')
        || !ia.breadcrumbsText.includes('repo-001')) {
      throw new Error('breadcrumb trail incomplete; got ' + JSON.stringify(ia.breadcrumbsText));
    }
    if (!ia.navLabels.includes('Repository sections')) throw new Error('repository tab nav landmark missing');
    if (!ia.navLabels.includes('Context breadcrumbs')) throw new Error('breadcrumbs nav landmark missing');
    if (!ia.brandText.includes('Magrathea')) throw new Error('original Magrathea brand absent');
    if (!ia.catalogPlanned.some((s) => /explore/i.test(s))) throw new Error('planned Explore primary item missing');
    checks.breadcrumbIa = true;
    checks.headerIa = true;
    servedTexts.push(ia.bodyText);

    // ---- No GitHub/GitLab/Octocat/Tanuki marks in served surface or DOM ----
    const domLower = ia.bodyText.toLowerCase();
    for (const vendor of ['github', 'gitlab', 'octocat', 'tanuki']) {
      if (domLower.includes(vendor)) {
        throw new Error('vendor branding present in rendered DOM: ' + vendor);
      }
    }
    checks.originalBranding = true;
    checks.noVendorMarks = true;

    // ---- REQ-WEB-020 regression: create forms + live reload still render ----
    await clickTab('Code');
    await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page')) && [...document.querySelectorAll('.file-browser-entry')].length >= 1`, 25_000);
    const regression = await snapshot();
    if (!regression.createForms.some((f) => f === 'Create repository')) {
      throw new Error('repository page lost create-repository form');
    }
    checks.createFormsOnRepository = true;

    // ---- AC-LINK-1: planned nav items are non-interactive, not link-styled dead clicks ----
    const planned = await evaluate(cdp, `(() => {
      const plannedNodes = [...document.querySelectorAll('.global-navigation-link--planned, [aria-disabled="true"], .repository-tab--inert, .file-browser-entry--inert')];
      return plannedNodes.map((n) => ({ tag: n.tagName, href: n.getAttribute('href'), inert: n.classList.contains('--inert') || n.getAttribute('aria-disabled') === 'true' }));
    })()`);
    for (const node of planned) {
      if (node.tag === 'A' && node.href) {
        throw new Error('AC-LINK-1 planned item rendered as link-styled dead click: ' + JSON.stringify(node));
      }
    }
    checks.plannedNonInteractive = true;

    // ---- AC-LINK-2: breadcrumb crumb click navigates to the group page, not raw JSON ----
    const crumbResult = await evaluate(cdp, `(() => {
      const crumb = [...document.querySelectorAll('.crumb')].find((c) => c.tagName === 'A' && c.textContent.trim() === 'engineering');
      if (!crumb) return false;
      crumb.click();
      return true;
    })()`);
    if (crumbResult) {
      await waitForExpression(cdp, `document.body?.innerText.includes('engineering/platform') && !document.body?.innerText.includes('"_links"')`, 20_000);
    }
    const afterCrumb = await snapshot();
    if (!afterCrumb.bodyText.includes('engineering/platform')) {
      throw new Error('AC-LINK-2 breadcrumb did not navigate to group page; got ' + JSON.stringify(afterCrumb.bodyText.slice(0, 80)));
    }
    if (/"_links"|"groups"|HAL/.test(afterCrumb.bodyText.slice(0, 120))) {
      throw new Error('AC-LINK-2 breadcrumb navigated to raw JSON; got ' + JSON.stringify(afterCrumb.bodyText.slice(0, 80)));
    }
    checks.breadcrumbLinkWorks = true;

    await screenshot(cdp, resolve(outputDir, 'live-final-repository-1440x900.png'));

    // ---- AC-LINK-2 exhaustive: brand + Catalog primary anchors navigate to the
    // working SPA home (not a 404 / raw JSON), and every clickable a[href] on the
    // served root + repository pages resolves to a working route or truthful inert
    // state (no dead link-styled anchor). Reviewer findings RQR-WEB003-LINK-001 +
    // RQR-WEB003-E2E-001: the previous live E2E never activated the brand or
    // Catalog, so href="/" -> HTTP 404 went undetected.

    async function clickBrand() {
      const clicked = await evaluate(cdp, `(() => {
        const brand = document.querySelector('.brand');
        if (!brand) return false;
        brand.click();
        return true;
      })()`);
      if (!clicked) throw new Error('Chrome could not activate the brand anchor');
    }
    async function waitForRenderedRoot(timeout = 25_000) {
      await waitForExpression(cdp, `document.body?.innerText
        && document.body.innerText.includes('engineering')
        && !document.body.innerText.includes('404')
        && !document.body.innerText.includes('"_links"')`, timeout);
    }
    // Return to the deployed root (namespace catalog) via the brand anchor's full
    // document navigation; the brand is present on every served page.
    async function restoreRootPage() {
      await clickBrand();
      await waitForRenderedRoot();
    }
    // Return to the repository page deterministically from the deployed root:
    // engineering -> engineering/platform -> repo-001 (full reload via brand).
    async function restoreRepositoryPage() {
      if (await evaluate(cdp, `Boolean(document.querySelector('.repository-page'))`)) return;
      await restoreRootPage();
      await clickEntity('engineering');
      await waitForText('engineering/platform');
      await clickEntity('engineering/platform');
      await waitForText('repo-001');
      await clickEntity('engineering/platform/repo-001');
      await waitForExpression(cdp, `Boolean(document.querySelector('.repository-page'))`, 25_000);
    }

    // Enumerate every clickable a[href] on the current served page and assert each
    // resolves to a working route or a truthful inert state. Truthful inert states
    // are spans, never a[href]; no anchor may LOOK like a link yet dead-click.
    //   - inert-styled a[href]            -> dead link-styled anchor (FAIL)
    //   - in-page #fragment               -> truthful only if the target exists
    //   - router-managed /api or urn: href -> wired click (preventDefault + router
    //     re-render, never a document navigation to raw HAL JSON)
    //   - document/resource href         -> must resolve over the wire (200, non-404)
    async function assertAnchorInventory(pageLabel, pageMarkerExpr, restore) {
      const anchors = await evaluate(cdp, `(() => {
        const list = [...document.querySelectorAll('a[href]')];
        return list.map((a) => {
          const cls = a.getAttribute('class') ?? '';
          const href = a.getAttribute('href') ?? '';
          const inert = a.getAttribute('aria-disabled') === 'true'
            || /--inert|--planned/.test(cls)
            || a.classList.contains('global-navigation-link--planned');
          return {
            href,
            className: cls,
            inert,
            fragment: href.startsWith('#'),
            api: href.startsWith('/api/') || href.startsWith('urn:'),
          };
        });
      })()`);
      if (!Array.isArray(anchors) || anchors.length === 0) {
        throw new Error('anchor inventory: no a[href] anchors found on ' + pageLabel);
      }
      const dead = [];
      for (const node of anchors) {
        if (node.inert) {
          dead.push({ href: node.href, reason: 'inert item rendered as link-styled a[href]' });
          continue;
        }
        if (node.fragment) {
          const id = node.href.slice(1);
          const exists = await evaluate(cdp, `Boolean(document.getElementById(${JSON.stringify(id)}))`);
          if (!exists) dead.push({ href: node.href, reason: 'in-page fragment target missing' });
          continue;
        }
        if (node.api) {
          const wired = await evaluate(cdp, `(async () => {
            const beforeUrl = location.href;
            const anchor = [...document.querySelectorAll('a[href]')]
              .find((a) => a.getAttribute('href') === ${JSON.stringify(node.href)});
            if (!anchor) return { missing: true };
            anchor.click();
            await new Promise((r) => setTimeout(r, 200));
            const urlChanged = location.href !== beforeUrl;
            const rawJson = document.body.innerText.includes('"_links"')
              || document.body.innerText.includes('"groups"')
              || document.body.innerText.includes('"HAL"');
            return { missing: false, wired: !urlChanged && !rawJson };
          })()`);
          if (wired.missing) {
            await restore();
            continue;
          }
          if (!wired.wired) {
            dead.push({ href: node.href, reason: 'router anchor dead-clicked to raw HAL endpoint' });
          }
          // An away-probe re-renders the SPA on another page; return to the surface
          // being inventoried so the next anchor is found on the same page.
          if (!(await evaluate(cdp, pageMarkerExpr))) {
            await restore();
          }
          continue;
        }
        // Document/resource href must resolve over the wire (200, non-404).
        const resolved = new URL(node.href, LIVE_ORIGIN + '/app/index.html').href;
        try {
          const response = await fetch(resolved);
          const text = await response.text();
          if (response.status === 404 || text.trim().length === 0) {
            dead.push({ href: node.href, reason: 'document href 404/empty' });
          }
        } catch {
          dead.push({ href: node.href, reason: 'document href not resolvable' });
        }
      }
      if (dead.length > 0) {
        throw new Error('anchor inventory: dead link-styled anchors on ' + pageLabel + ': ' + JSON.stringify(dead));
      }
    }

    // (a) Activate the brand anchor: it must land on the rendered root (namespace
    // catalog), not a 404 page or raw JSON.
    await clickBrand();
    await waitForRenderedRoot();
    const brandHome = await snapshot();
    if (!brandHome.bodyText.includes('engineering')) {
      throw new Error('brand anchor did not reach rendered root listing');
    }
    if (/"_links"|"groups"|HAL|404/.test(brandHome.bodyText.slice(0, 120))) {
      throw new Error('brand anchor landed on 404/raw JSON; got ' + JSON.stringify(brandHome.bodyText.slice(0, 80)));
    }
    checks.brandLinkWorks = true;

    // (a) Activate the Catalog primary anchor (the non-planned global nav link with
    // an href): it must land on the rendered root, not a 404 page or raw JSON.
    const catalogClicked = await evaluate(cdp, `(() => {
      const catalog = [...document.querySelectorAll('.global-navigation-link')]
        .find((n) => n.tagName === 'A' && n.getAttribute('href'));
      if (!catalog) return false;
      catalog.click();
      return true;
    })()`);
    if (!catalogClicked) throw new Error('Chrome could not activate the Catalog anchor');
    await waitForRenderedRoot();
    const catalogHome = await snapshot();
    if (!catalogHome.bodyText.includes('engineering')) {
      throw new Error('Catalog anchor did not reach rendered root listing');
    }
    if (/"_links"|"groups"|HAL|404/.test(catalogHome.bodyText.slice(0, 120))) {
      throw new Error('Catalog anchor landed on 404/raw JSON; got ' + JSON.stringify(catalogHome.bodyText.slice(0, 80)));
    }
    checks.catalogLinkWorks = true;

    // (b) Anchor inventory on the served root page.
    await assertAnchorInventory(
      'served root page',
      `document.body?.innerText.includes('engineering') && !document.body?.innerText.includes('engineering/platform')`,
      restoreRootPage,
    );

    // (b) Anchor inventory on the served repository page.
    await restoreRepositoryPage();
    await assertAnchorInventory(
      'served repository page',
      `Boolean(document.querySelector('.repository-page'))`,
      restoreRepositoryPage,
    );
    checks.anchorInventoryComplete = true;

    await screenshot(cdp, resolve(outputDir, 'live-link-integrity-1440x900.png'));

    // ---- NEW DATA: manticore/magrathea/git visible + browsable (group -> subgroup -> repo) ----
    await restoreRootPage();
    await clickEntity('manticore');
    await waitForText('manticore/magrathea');
    const manticorePage = await snapshot();
    if (!manticorePage.bodyText.includes('magrathea')) {
      throw new Error('manticore page lacks magrathea subgroup; got ' + JSON.stringify(manticorePage.bodyText.slice(0, 120)));
    }
    await clickEntity('manticore/magrathea');
    await waitForText('manticore/magrathea/git');
    const magratheaPage = await snapshot();
    if (!magratheaPage.bodyText.includes('git') || !magratheaPage.bodyText.includes('manticore/magrathea/git')) {
      throw new Error('magrathea page lacks git repository; got ' + JSON.stringify(magratheaPage.bodyText.slice(0, 120)));
    }
    await clickEntity('manticore/magrathea/git');
    await waitForText('manticore/magrathea/git');
    await waitForExpression(cdp, `document.body?.innerText.includes('pom.xml') && Boolean(document.querySelector('.repository-page'))`, 25_000);
    const gitRepo = await snapshot();
    if (gitRepo.repositoryPagePresent !== true || !gitRepo.bodyText.includes('pom.xml')) {
      throw new Error('git repository page not rendered with real tree; got ' + JSON.stringify(gitRepo.bodyText.slice(0, 120)));
    }
    checks.manticoreGitVisible = true;
    await screenshot(cdp, resolve(outputDir, 'live-manticore-git-1440x900.png'));

    // ---- AC-VIS-1: retain the original Magrathea template tokens and metadata ----
    // Run this after the UX/IA and link-integrity probes so a visual RED still
    // demonstrates that those independent interaction checks remain exercised.
    const visualAcceptance = {
      expected: {
        canvas: '#eef3ef',
        surface: ['#fff', '#ffffff', 'white', 'rgb(255, 255, 255)', 'rgba(255, 255, 255, 1)'],
        accent: '#0c776e',
        night: '#08282d',
        themeColor: '#08282d',
      },
      observed: await evaluate(cdp, `(() => {
        const root = getComputedStyle(document.documentElement);
        return {
          canvas: root.getPropertyValue('--canvas').trim(),
          surface: root.getPropertyValue('--surface').trim(),
          accent: root.getPropertyValue('--accent').trim(),
          night: root.getPropertyValue('--night').trim(),
          themeColor: document.querySelector('meta[name="theme-color"]')?.getAttribute('content')?.trim() ?? '',
        };
      })()`),
    };
    const normalizedVisual = Object.fromEntries(
      Object.entries(visualAcceptance.observed ?? {}).map(([name, value]) => [
        name,
        typeof value === 'string' ? value.toLowerCase() : '',
      ]),
    );
    checks.magratheaTemplateRetained = Boolean(
      normalizedVisual.canvas === visualAcceptance.expected.canvas
      && visualAcceptance.expected.surface.includes(normalizedVisual.surface)
      && normalizedVisual.night === visualAcceptance.expected.night
      && normalizedVisual.themeColor === visualAcceptance.expected.themeColor,
    );
    checks.magratheaTealAccent = normalizedVisual.accent === visualAcceptance.expected.accent;

    // ---- Report ----
    const failedChecks = Object.entries(checks)
      .filter(([, passed]) => passed !== true)
      .map(([name]) => name);
    const report = {
      status: failedChecks.length === 0 ? 'implemented-and-validated' : 'partial',
      outcome: failedChecks.length === 0 ? 'GREEN' : 'RED',
      baselineId: 'BL-REQWEB-GHFAM-VISUAL-v1',
      origin: LIVE_ORIGIN,
      browser: chrome.version.Browser,
      protocolVersion: chrome.version['Protocol-Version'],
      checks,
      passedChecks: Object.values(checks).filter((passed) => passed === true).length,
      failedChecks,
      visualAcceptance: {
        expected: visualAcceptance.expected,
        observed: normalizedVisual,
      },
      servedTextHash: sha256(Buffer.from(servedTexts.join('\n'))),
      timestamp: new Date().toISOString(),
      evidence: 'REAL deployed backend (JGit tree/blob/commits + SQLite PR 42) through the auto-auth proxy on .161; no stubs.',
    };
    await writeFile(resolve(outputDir, 'live-browser-validation-report.json'), JSON.stringify(report, null, 2) + '\n');
    if (failedChecks.length > 0) {
      throw new Error(
        'AC-VIS-1 original Magrathea template not retained; failed checks='
        + failedChecks.join(',')
        + '; expected=' + JSON.stringify(visualAcceptance.expected)
        + '; observed=' + JSON.stringify(normalizedVisual),
      );
    }
    console.log('LIVE_BROWSER_E2E_PASS checks=' + report.passedChecks + ' origin=' + LIVE_ORIGIN);
    console.log(JSON.stringify(report, null, 2));
  } finally {
    await chrome.stop();
  }
}

main().catch((error) => {
  console.error('LIVE_BROWSER_E2E_FAIL', error.message);
  process.exit(1);
});
