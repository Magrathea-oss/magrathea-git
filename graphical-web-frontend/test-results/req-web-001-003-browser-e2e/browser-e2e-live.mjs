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
 *   - REQ-WEB-003 repository-first forge structure at desktop and narrow
 *     viewports, keyboard/focus behavior, original Magrathea identity, and no
 *     vendor marks in the rendered product surface.
 *   - REQ-WEB-020 regression: create forms + live reload still render.
 *
 * The retained 27 checks remain regression evidence. Structural checks for
 * BL-REQWEB-FORGE-UX-STRUCTURE-v1 intentionally collect all failures before
 * reporting RED, so backend/link regressions stay distinguishable from layout
 * and interaction gaps.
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
const STRUCTURE_BASELINE_ID = 'BL-REQWEB-FORGE-UX-STRUCTURE-v1';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const RETAINED_CHECK_NAMES = Object.freeze([
  'rootListing',
  'createFormsOnRoot',
  'groupPage',
  'repositorySummary',
  'repositoryPagePath',
  'repositoryTabs',
  'oneLevelTree',
  'blobDecodes',
  'directoryBrowse',
  'blobDecodesReal',
  'commitsSection',
  'pullRequestsList',
  'prDetailContext',
  'returnToCode',
  'breadcrumbIa',
  'headerIa',
  'originalBranding',
  'noVendorMarks',
  'createFormsOnRepository',
  'plannedNonInteractive',
  'breadcrumbLinkWorks',
  'brandLinkWorks',
  'catalogLinkWorks',
  'anchorInventoryComplete',
  'manticoreGitVisible',
  'magratheaTemplateRetained',
  'magratheaTealAccent',
]);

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
  const structuralAcceptance = {
    baselineId: STRUCTURE_BASELINE_ID,
    expected: {
      compactRepositoryHeader: {
        canonicalPathInHeading: true,
        maxViewportHeightRatio: 0.18,
        maxTitleToBodyFontRatio: 2.5,
      },
      primaryNavigation: {
        labels: ['Code', 'Commits', 'Pull requests'],
        directlyBelowHeaderMaxViewportGapRatio: 0.08,
        abovePrimaryContent: true,
      },
      defaultCodeAboveFold: ['real ref identity', 'latest commit summary', 'real file row'],
      repositoryActions: 'contextual; no separate generic Advertised navigation card',
      projectReadme: 'after the real file list and derived from real file content when available',
      creation: 'listing first; creation secondary and context-bound',
      narrowViewport: { width: 390, height: 844, controlsOverlap: false },
      keyboard: 'repository section navigation is operable with a visible focus indicator',
    },
    observed: {},
    failures: {},
  };
  function recordStructuralCheck(name, passed, failure) {
    checks[name] = passed === true;
    if (passed !== true) structuralAcceptance.failures[name] = failure;
  }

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
    async function pressKey(key, code, windowsVirtualKeyCode) {
      await cdp.send('Input.dispatchKeyEvent', {
        type: 'rawKeyDown',
        key,
        code,
        windowsVirtualKeyCode,
        nativeVirtualKeyCode: windowsVirtualKeyCode,
      });
      await cdp.send('Input.dispatchKeyEvent', {
        type: 'keyUp',
        key,
        code,
        windowsVirtualKeyCode,
        nativeVirtualKeyCode: windowsVirtualKeyCode,
      });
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
    const rootListingPriority = await evaluate(cdp, `(() => {
      const listing = document.querySelector('.view-stack--root > .catalog-section--groups');
      const create = document.querySelector('.view-stack--root > .catalog-section--create');
      const rect = (node) => node == null ? null : (() => {
        const box = node.getBoundingClientRect();
        return { top: box.top, bottom: box.bottom, width: box.width, height: box.height };
      })();
      const listingRect = rect(listing);
      const createRect = rect(create);
      const listingBeforeCreate = Boolean(listing && (!create
        || (listing.compareDocumentPosition(create) & Node.DOCUMENT_POSITION_FOLLOWING)));
      const primaryCreateControls = create == null ? 0
        : create.querySelectorAll('.button--primary, [data-action-priority="primary"]').length;
      const explicitSecondaryAction = Boolean(create?.querySelector(
        '.button--secondary, [data-action-priority="secondary"], [data-contextual-action], details:not([open])',
      ));
      return {
        listingPresent: Boolean(listing),
        createPresent: Boolean(create),
        listingCardCount: listing?.querySelectorAll('.entity-card').length ?? 0,
        listingBeforeCreate,
        listingRect,
        createRect,
        createToListingHeightRatio: listingRect && createRect && listingRect.height > 0
          ? Number((createRect.height / listingRect.height).toFixed(3)) : null,
        primaryCreateControls,
        explicitSecondaryAction,
      };
    })()`);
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
    const platformListingPriority = await evaluate(cdp, `(() => {
      const listing = document.querySelector('.view-stack--group .catalog-section--repositories');
      const create = document.querySelector('.view-stack--group > .catalog-section--create');
      const rect = (node) => node == null ? null : (() => {
        const box = node.getBoundingClientRect();
        return { top: box.top, bottom: box.bottom, width: box.width, height: box.height };
      })();
      const listingRect = rect(listing);
      const createRect = rect(create);
      const listingBeforeCreate = Boolean(listing && (!create
        || (listing.compareDocumentPosition(create) & Node.DOCUMENT_POSITION_FOLLOWING)));
      const primaryCreateControls = create == null ? 0
        : create.querySelectorAll('.button--primary, [data-action-priority="primary"]').length;
      const explicitSecondaryAction = Boolean(create?.querySelector(
        '.button--secondary, [data-action-priority="secondary"], [data-contextual-action], details:not([open])',
      ));
      return {
        listingPresent: Boolean(listing),
        createPresent: Boolean(create),
        listingCardCount: listing?.querySelectorAll('.entity-card--repository').length ?? 0,
        listingBeforeCreate,
        listingRect,
        createRect,
        createToListingHeightRatio: listingRect && createRect && listingRect.height > 0
          ? Number((createRect.height / listingRect.height).toFixed(3)) : null,
        primaryCreateControls,
        explicitSecondaryAction,
      };
    })()`);
    structuralAcceptance.observed.listingPriority = {
      rootGroups: rootListingPriority,
      repositoryGroup: platformListingPriority,
    };
    const listingPages = [rootListingPriority, platformListingPriority];
    recordStructuralCheck(
      'listingPrecedesCreateControls',
      listingPages.every((page) => page.listingPresent && page.listingBeforeCreate),
      'Group/repository listings must precede any create controls.',
    );
    recordStructuralCheck(
      'creationSecondaryToListing',
      listingPages.every((page) => !page.createPresent || (
        page.primaryCreateControls === 0
        && (page.explicitSecondaryAction || page.createToListingHeightRatio <= 1)
      )),
      'Create is a full competing section with primary-styled controls instead of a secondary contextual action.',
    );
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

    // ---- BL-REQWEB-FORGE-UX-STRUCTURE-v1 desktop repository structure ----
    // Semantic selectors establish the intended roles; relative geometry only
    // distinguishes compact repository chrome from the current dashboard hero.
    const repositoryStructure = await evaluate(cdp, `(async () => {
      const canonicalPath = 'engineering/platform/repo-001';
      const codeRel = ${JSON.stringify(CODE_TREE_REL)};
      const commitsRel = ${JSON.stringify(COMMITS_REL)};
      const rect = (node) => node == null ? null : (() => {
        const box = node.getBoundingClientRect();
        return {
          top: box.top, right: box.right, bottom: box.bottom, left: box.left,
          width: box.width, height: box.height,
        };
      })();
      const visible = (node) => {
        if (!node) return false;
        const style = getComputedStyle(node);
        const box = node.getBoundingClientRect();
        return style.display !== 'none' && style.visibility !== 'hidden'
          && Number(style.opacity) !== 0 && box.width > 0 && box.height > 0;
      };
      const aboveFold = (node) => {
        const box = rect(node);
        return visible(node) && box.top >= 0 && box.bottom <= innerHeight;
      };
      const relationJson = async (relation) => {
        const anchor = document.querySelector(
          '.repository-tab[data-hal-relation="' + relation + '"]',
        );
        const href = anchor?.getAttribute('href') ?? '';
        if (!href) return { ok: false, status: null, href, error: 'missing advertised relation' };
        try {
          const response = await fetch(href, {
            headers: { Accept: 'application/hal+json, application/json' },
          });
          const json = await response.json();
          return { ok: response.ok, status: response.status, href, json };
        } catch (error) {
          return { ok: false, status: null, href, error: String(error) };
        }
      };
      const [treeTruth, commitTruth] = await Promise.all([
        relationJson(codeRel),
        relationJson(commitsRel),
      ]);

      const header = document.querySelector('.view-stack--repository > .page-heading');
      const title = header?.querySelector('h1') ?? null;
      const headerRect = rect(header);
      const titleStyle = title ? getComputedStyle(title) : null;
      const bodyStyle = getComputedStyle(document.body);
      const bodyFontSize = Number.parseFloat(bodyStyle.fontSize) || 16;
      const titleFontSize = Number.parseFloat(titleStyle?.fontSize ?? '') || 0;
      const artwork = header?.querySelector('.page-heading-artwork') ?? null;
      const tabNav = document.querySelector('nav[aria-label="Repository sections"]');
      const tabNavRect = rect(tabNav);
      const codeSection = document.querySelector('.repository-section--code');
      const codeRect = rect(codeSection);
      const navGap = headerRect && tabNavRect ? tabNavRect.top - headerRect.bottom : null;
      const interveningMajorRegions = [...document.querySelectorAll(
        '.live-content-grid--repository, .repository-page > .section-heading',
      )].filter((node) => {
        if (!headerRect || !tabNavRect || !visible(node)) return false;
        const box = node.getBoundingClientRect();
        return box.top >= headerRect.bottom - 1 && box.bottom <= tabNavRect.top + 1;
      }).map((node) => node.querySelector('h2')?.textContent.trim()
        || node.className
        || node.tagName);

      const refSelector = [
        '[data-repository-ref]',
        '[data-ref-name]',
        '.repository-ref',
        '.branch-selector',
        '[aria-label*="repository ref" i]',
        '[aria-label*="branch" i]',
      ].join(',');
      const refNode = document.querySelector(refSelector);
      const refText = (refNode?.value ?? refNode?.textContent
        ?? refNode?.getAttribute('aria-label') ?? '').replace(/\\s+/g, ' ').trim();
      const expectedRef = treeTruth.json?.ref ?? '';
      const shortRef = expectedRef.split('/').filter(Boolean).at(-1) ?? '';
      const refMatchesBackend = Boolean(expectedRef && refNode && (
        refText.includes(expectedRef) || (shortRef && refText.includes(shortRef))
      ));

      let latestNode = document.querySelector([
        '[data-latest-commit]',
        '.latest-commit',
        '.latest-commit-summary',
        '[aria-label*="latest commit" i]',
      ].join(','));
      if (!latestNode) {
        const heading = [...document.querySelectorAll('h2, h3, h4')]
          .find((node) => /^latest commit\b/i.test(node.textContent.trim()));
        latestNode = heading?.closest('section, article, aside') ?? heading?.parentElement ?? null;
      }
      const latestText = latestNode?.textContent.replace(/\\s+/g, ' ').trim() ?? '';
      const expectedTip = commitTruth.json?.capturedTip
        ?? commitTruth.json?.commits?.[0]?.objectId
        ?? treeTruth.json?.commitId
        ?? '';
      const tipMatchesBackend = Boolean(expectedTip && latestNode && [
        expectedTip,
        expectedTip.slice(0, 12),
        expectedTip.slice(0, 7),
      ].some((candidate) => candidate && latestText.includes(candidate)));

      const firstFileRow = document.querySelector('.repository-section--code .file-browser-item');
      const firstFileName = firstFileRow?.querySelector('.file-browser-entry')
        ?.textContent.trim() ?? '';
      const backendEntries = Array.isArray(treeTruth.json?.entries)
        ? treeTruth.json.entries.map((entry) => entry?.path).filter(Boolean)
        : [];
      const genericNavigationTitles = [...document.querySelectorAll('h2, h3')]
        .filter((node) => node.textContent.trim() === 'Advertised navigation')
        .filter((node) => visible(node))
        .map((node) => node.textContent.trim());
      const uncontextualRelationControls = [...document.querySelectorAll('[data-hal-relation]')]
        .filter((node) => visible(node))
        .filter((node) => !node.closest(
          '.repository-tab-nav, .repository-section, .breadcrumbs',
        ))
        .map((node) => ({
          relation: node.getAttribute('data-hal-relation'),
          text: node.textContent.replace(/\\s+/g, ' ').trim(),
        }));

      const headerHeightRatio = headerRect ? headerRect.height / innerHeight : null;
      const titleToBodyFontRatio = titleFontSize / bodyFontSize;
      const maxNavGap = innerHeight * 0.08;
      return {
        viewport: { width: innerWidth, height: innerHeight },
        canonicalPath,
        header: {
          title: title?.textContent.trim() ?? '',
          rect: headerRect,
          heightToViewportRatio: headerHeightRatio == null
            ? null : Number(headerHeightRatio.toFixed(3)),
          titleFontSize,
          bodyFontSize,
          titleToBodyFontRatio: Number(titleToBodyFontRatio.toFixed(3)),
          decorativeArtworkVisible: visible(artwork),
          canonicalPathPresent: title?.textContent.trim() === canonicalPath,
          compact: Boolean(headerRect
            && headerHeightRatio <= 0.18
            && titleToBodyFontRatio <= 2.5),
        },
        navigation: {
          rect: tabNavRect,
          labels: [...document.querySelectorAll('.repository-tab')]
            .map((node) => node.textContent.replace(/\\s+/g, ' ').trim()),
          gapAfterHeader: navGap,
          maxAllowedGap: maxNavGap,
          abovePrimaryContent: Boolean(tabNavRect && codeRect && tabNavRect.bottom <= codeRect.top),
          interveningMajorRegions,
          directlyBelowHeader: Boolean(navGap != null && navGap >= 0 && navGap <= maxNavGap
            && tabNavRect && codeRect && tabNavRect.bottom <= codeRect.top
            && interveningMajorRegions.length === 0),
        },
        activeTab: document.querySelector('.repository-tab--active')?.textContent.trim() ?? '',
        backendTruth: {
          tree: {
            ok: treeTruth.ok,
            status: treeTruth.status,
            href: treeTruth.href,
            ref: expectedRef,
            commitId: treeTruth.json?.commitId ?? '',
            entries: backendEntries,
          },
          commits: {
            ok: commitTruth.ok,
            status: commitTruth.status,
            href: commitTruth.href,
            ref: commitTruth.json?.ref ?? '',
            capturedTip: expectedTip,
            firstCommitId: commitTruth.json?.commits?.[0]?.objectId ?? '',
          },
        },
        refIdentity: {
          semanticCandidatePresent: Boolean(refNode),
          text: refText,
          rect: rect(refNode),
          matchesBackend: refMatchesBackend,
          aboveFold: aboveFold(refNode),
        },
        latestCommit: {
          semanticCandidatePresent: Boolean(latestNode),
          text: latestText,
          rect: rect(latestNode),
          matchesBackend: tipMatchesBackend,
          aboveFold: aboveFold(latestNode),
        },
        firstFileRow: {
          present: Boolean(firstFileRow),
          name: firstFileName,
          rect: rect(firstFileRow),
          matchesBackend: backendEntries.includes(firstFileName),
          aboveFold: aboveFold(firstFileRow),
        },
        contextualActions: {
          genericAdvertisedNavigationCardCount: genericNavigationTitles.length,
          uncontextualRelationControls,
          contextual: genericNavigationTitles.length === 0
            && uncontextualRelationControls.length === 0,
        },
      };
    })()`);
    structuralAcceptance.observed.desktopRepository = repositoryStructure;
    recordStructuralCheck(
      'repositoryHeaderCanonicalPath',
      repositoryStructure.header.canonicalPathPresent,
      'The compact repository header must identify the canonical repository path.',
    );
    recordStructuralCheck(
      'repositoryHeaderCompact',
      repositoryStructure.header.compact,
      'The repository header exceeds compact relative height/type bounds and retains dashboard-hero composition.',
    );
    recordStructuralCheck(
      'repositoryPrimaryNavDirectlyBelowHeader',
      repositoryStructure.navigation.directlyBelowHeader,
      'Repository section navigation is separated from the header by dashboard/context cards.',
    );
    recordStructuralCheck(
      'realRefIdentityAboveFold',
      repositoryStructure.activeTab === 'Code'
        && repositoryStructure.refIdentity.matchesBackend
        && repositoryStructure.refIdentity.aboveFold,
      'Default Code does not expose the deployed tree ref identity above the 1440x900 fold.',
    );
    recordStructuralCheck(
      'latestCommitSummaryAboveFold',
      repositoryStructure.activeTab === 'Code'
        && repositoryStructure.latestCommit.matchesBackend
        && repositoryStructure.latestCommit.aboveFold,
      'Default Code does not expose an above-fold latest-commit summary matching the deployed captured tip.',
    );
    recordStructuralCheck(
      'realFileRowAboveFold',
      repositoryStructure.activeTab === 'Code'
        && repositoryStructure.firstFileRow.matchesBackend
        && repositoryStructure.firstFileRow.aboveFold,
      'The first real deployed file row is below the 1440x900 fold.',
    );
    recordStructuralCheck(
      'contextualRepositoryActions',
      repositoryStructure.contextualActions.contextual,
      'A separate generic Advertised navigation card duplicates repository actions outside affected content.',
    );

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
      await waitForExpression(cdp, `Boolean(document.querySelector('.view-stack--root'))
        && [...document.querySelectorAll('.entity-title--link')]
          .some((node) => node.textContent.trim() === 'engineering')
        && !document.body.innerText.includes('404')
        && !document.body.innerText.includes('"_links"')`, timeout);
    }
    // Return to the deployed root (namespace catalog) via the brand anchor's full
    // document navigation; avoid reloading an already-rendered root because an
    // immediate readiness probe could otherwise observe the outgoing document.
    async function restoreRootPage() {
      const alreadyAtRoot = await evaluate(cdp, `Boolean(document.querySelector('.view-stack--root'))
        && [...document.querySelectorAll('.entity-title--link')]
          .some((node) => node.textContent.trim() === 'engineering')`);
      if (alreadyAtRoot) return;
      await clickBrand();
      await waitForRenderedRoot();
      await sleep(100);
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

    // ---- Project description / README-style panel from real repository content ----
    const projectPanel = await evaluate(cdp, `(() => {
      const visible = (node) => {
        if (!node) return false;
        const style = getComputedStyle(node);
        const box = node.getBoundingClientRect();
        return style.display !== 'none' && style.visibility !== 'hidden'
          && Number(style.opacity) !== 0 && box.width > 0 && box.height > 0;
      };
      const rect = (node) => node == null ? null : (() => {
        const box = node.getBoundingClientRect();
        return { top: box.top, right: box.right, bottom: box.bottom, left: box.left,
          width: box.width, height: box.height };
      })();
      const fileList = document.querySelector('.repository-section--code .file-browser-list');
      const semanticSelectors = [
        '[data-readme]',
        '[data-project-description]',
        '.readme-panel',
        '.repository-readme',
        '.project-readme',
        'article[aria-label*="readme" i]',
        'section[aria-label*="project description" i]',
      ];
      let panel = semanticSelectors.map((selector) => document.querySelector(selector))
        .find((node) => visible(node)) ?? null;
      if (!panel) {
        const heading = [...document.querySelectorAll('h2, h3, h4')]
          .find((node) => /^(readme|project description|about (this )?project)\b/i
            .test(node.textContent.trim()));
        panel = heading?.closest('section, article, aside') ?? null;
      }
      const fileListRect = rect(fileList);
      const panelRect = rect(panel);
      return {
        fileListPresent: Boolean(fileList),
        fileListRect,
        panelPresent: Boolean(panel),
        panelText: panel?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
        panelRect,
        panelAfterFileList: Boolean(fileListRect && panelRect
          && panelRect.top >= fileListRect.bottom - 2),
      };
    })()`);
    const projectSourcePath = gitRepo.fileBrowserEntries.find((entry) => /^readme(?:\..+)?$/i.test(entry))
      ?? gitRepo.fileBrowserEntries.find((entry) => /^project\.md$/i.test(entry))
      ?? null;
    const projectSource = {
      available: projectSourcePath != null,
      path: projectSourcePath,
      loadedThroughFileView: false,
      contentSha256: null,
      contentLength: 0,
      tokenOverlapWithPanel: 0,
      requiredTokenOverlap: 0,
      error: null,
    };
    let projectSourceText = '';
    if (projectSourcePath) {
      try {
        await clickFileEntry(projectSourcePath);
        await waitForExpression(
          cdp,
          `document.querySelector('.file-blob-heading')?.textContent.includes(${JSON.stringify(projectSourcePath)})
            && document.querySelector('.file-blob')?.textContent.length > 0`,
          25_000,
        );
        const sourceSnapshot = await snapshot();
        projectSourceText = sourceSnapshot.blob;
        projectSource.loadedThroughFileView = projectSourceText.length > 0;
        projectSource.contentSha256 = sha256(Buffer.from(projectSourceText));
        projectSource.contentLength = projectSourceText.length;
      } catch (error) {
        projectSource.error = String(error?.message ?? error);
      }
    }
    const stopWords = new Set([
      'about', 'after', 'again', 'also', 'from', 'have', 'into', 'only', 'repository',
      'that', 'their', 'there', 'these', 'this', 'through', 'with', 'would',
    ]);
    const contentTokens = (text) => [...new Set(
      (text.toLowerCase().match(/[a-z0-9][a-z0-9-]{3,}/g) ?? [])
        .filter((token) => !stopWords.has(token)),
    )];
    const sourceTokens = contentTokens(projectSourceText);
    const panelTokens = new Set(contentTokens(projectPanel.panelText));
    projectSource.tokenOverlapWithPanel = sourceTokens
      .filter((token) => panelTokens.has(token)).length;
    projectSource.requiredTokenOverlap = Math.min(3, sourceTokens.length);
    structuralAcceptance.observed.projectReadme = {
      canonicalPath: 'manticore/magrathea/git',
      layout: projectPanel,
      source: projectSource,
    };
    recordStructuralCheck(
      'projectReadmeAfterFileList',
      projectPanel.panelPresent && projectPanel.panelAfterFileList,
      'manticore/magrathea/git has no project-description/README-style panel after its real file list.',
    );
    recordStructuralCheck(
      'projectReadmeDerivedFromRealFile',
      projectPanel.panelPresent && (
        !projectSource.available
        || (projectSource.loadedThroughFileView
          && projectSource.tokenOverlapWithPanel >= projectSource.requiredTokenOverlap)
      ),
      'The project panel is absent or cannot be traced to the available real README/project file content.',
    );

    // Return to the real root tree before responsive and keyboard checks.
    await clickTab('Code');
    await waitForExpression(cdp, `[...document.querySelectorAll('.file-browser-entry')]
      .some((entry) => entry.textContent.trim() === 'project.md')`, 25_000);

    // ---- Narrow viewport: preserve repository context without overlap ----
    const narrowViewport = { width: 390, height: 844, mobile: true };
    await cdp.send('Emulation.setDeviceMetricsOverride', {
      width: narrowViewport.width,
      height: narrowViewport.height,
      deviceScaleFactor: 1,
      mobile: narrowViewport.mobile,
      screenWidth: narrowViewport.width,
      screenHeight: narrowViewport.height,
      positionX: 0,
      positionY: 0,
      dontSetVisibleSize: false,
    });
    await evaluate(cdp, 'window.scrollTo(0, 0)');
    await sleep(200);
    const narrowLayout = await evaluate(cdp, `(() => {
      const rect = (node) => node == null ? null : (() => {
        const box = node.getBoundingClientRect();
        return { top: box.top, right: box.right, bottom: box.bottom, left: box.left,
          width: box.width, height: box.height };
      })();
      const visible = (node) => {
        if (!node) return false;
        const style = getComputedStyle(node);
        const box = node.getBoundingClientRect();
        return style.display !== 'none' && style.visibility !== 'hidden'
          && Number(style.opacity) !== 0 && box.width > 0 && box.height > 0;
      };
      const fullyInInitialViewport = (node) => {
        const box = rect(node);
        return visible(node) && box.top >= 0 && box.bottom <= innerHeight
          && box.left >= 0 && box.right <= innerWidth;
      };
      const context = document.querySelector('.context-bar');
      const header = document.querySelector('.view-stack--repository > .page-heading');
      const title = header?.querySelector('h1') ?? null;
      const tabNav = document.querySelector('nav[aria-label="Repository sections"]');
      const activeTab = document.querySelector('.repository-tab--active');
      const currentCrumb = document.querySelector('.crumb--current');
      const controlSelector = [
        '.app-header a[href]',
        '.app-header button:not([disabled])',
        '.context-bar a[href]',
        '.context-bar button:not([disabled])',
        '.repository-tab-nav a[href]',
        '.repository-tab-nav button:not([disabled])',
        '.repository-section--code a[href]',
        '.repository-section--code button:not([disabled])',
        '.repository-section--code input:not([disabled])',
      ].join(',');
      const controls = [...document.querySelectorAll(controlSelector)]
        .filter((node) => visible(node))
        .map((node, index) => ({
          index,
          label: node.getAttribute('aria-label')
            ?? node.textContent.replace(/\\s+/g, ' ').trim(),
          rect: rect(node),
        }));
      const overlaps = [];
      for (let left = 0; left < controls.length; left += 1) {
        for (let right = left + 1; right < controls.length; right += 1) {
          const a = controls[left].rect;
          const b = controls[right].rect;
          const overlapWidth = Math.min(a.right, b.right) - Math.max(a.left, b.left);
          const overlapHeight = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
          if (overlapWidth > 2 && overlapHeight > 2) {
            overlaps.push([controls[left].label, controls[right].label]);
          }
        }
      }
      const clippedControls = controls
        .filter(({ rect: box }) => box.left < -1 || box.right > innerWidth + 1)
        .map(({ label, rect: box }) => ({ label, rect: box }));
      const canonicalPath = 'manticore/magrathea/git';
      return {
        viewport: { width: innerWidth, height: innerHeight },
        canonicalPath,
        canonicalTitle: title?.textContent.trim() ?? '',
        currentCrumb: currentCrumb?.textContent.trim() ?? '',
        activeSection: activeTab?.textContent.trim() ?? '',
        contextRect: rect(context),
        headerRect: rect(header),
        tabNavRect: rect(tabNav),
        activeTabRect: rect(activeTab),
        contextInitiallyVisible: fullyInInitialViewport(context),
        headerInitiallyVisible: fullyInInitialViewport(header),
        tabNavInitiallyVisible: fullyInInitialViewport(tabNav),
        activeTabInitiallyVisible: fullyInInitialViewport(activeTab),
        canonicalPathVisible: title?.textContent.trim() === canonicalPath && visible(title)
          && currentCrumb?.textContent.trim() === canonicalPath && visible(currentCrumb),
        controls: controls.map(({ label, rect: box }) => ({ label, rect: box })),
        overlaps,
        clippedControls,
      };
    })()`);
    structuralAcceptance.observed.narrowLayout = narrowLayout;
    recordStructuralCheck(
      'narrowHeaderNavContextVisible',
      narrowLayout.canonicalPathVisible
        && narrowLayout.activeSection === 'Code'
        && narrowLayout.contextInitiallyVisible
        && narrowLayout.headerInitiallyVisible
        && narrowLayout.tabNavInitiallyVisible
        && narrowLayout.activeTabInitiallyVisible,
      'At 390x844, the repository section navigation is pushed below the initial viewport by dashboard cards.',
    );
    recordStructuralCheck(
      'narrowControlsDoNotOverlap',
      narrowLayout.overlaps.length === 0 && narrowLayout.clippedControls.length === 0,
      'Available narrow-viewport controls overlap or extend outside the viewport.',
    );

    // ---- Keyboard-only repository navigation + browser-observed focus ring ----
    const keyboardObservation = {
      codeFocused: false,
      tabFocus: null,
      focusVisible: false,
      focusOutline: null,
      commitsActivated: false,
      codeRestored: false,
      canonicalPathPreserved: false,
      error: null,
    };
    try {
      keyboardObservation.codeFocused = await evaluate(cdp, `(() => {
        const code = [...document.querySelectorAll('.repository-tab')]
          .find((node) => node.textContent.trim() === 'Code');
        if (!code || typeof code.focus !== 'function') return false;
        code.focus();
        return document.activeElement === code;
      })()`);
      await pressKey('Tab', 'Tab', 9);
      await sleep(100);
      const focusedTab = await evaluate(cdp, `(() => {
        const active = document.activeElement;
        const style = active ? getComputedStyle(active) : null;
        return {
          label: active?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
          isRepositoryTab: Boolean(active?.matches?.('.repository-tab')),
          focusVisible: Boolean(active?.matches?.(':focus-visible')),
          outlineStyle: style?.outlineStyle ?? '',
          outlineWidth: style?.outlineWidth ?? '',
          outlineColor: style?.outlineColor ?? '',
          boxShadow: style?.boxShadow ?? '',
        };
      })()`);
      keyboardObservation.tabFocus = focusedTab;
      keyboardObservation.focusVisible = focusedTab.isRepositoryTab
        && focusedTab.label === 'Commits'
        && focusedTab.focusVisible
        && focusedTab.outlineStyle !== 'none'
        && Number.parseFloat(focusedTab.outlineWidth) >= 2;
      keyboardObservation.focusOutline = {
        style: focusedTab.outlineStyle,
        width: focusedTab.outlineWidth,
        color: focusedTab.outlineColor,
        boxShadow: focusedTab.boxShadow,
      };
      await pressKey('Enter', 'Enter', 13);
      await waitForExpression(cdp, `document.querySelector('.repository-tab--active')
        ?.textContent.trim() === 'Commits'
        && document.querySelectorAll('.commit-item').length >= 1`, 25_000);
      keyboardObservation.commitsActivated = true;
      const focusedCodeForReturn = await evaluate(cdp, `(() => {
        const code = [...document.querySelectorAll('.repository-tab')]
          .find((node) => node.textContent.trim() === 'Code');
        if (!code || typeof code.focus !== 'function') return false;
        code.focus();
        return document.activeElement === code;
      })()`);
      if (!focusedCodeForReturn) throw new Error('Code tab could not receive keyboard focus');
      await pressKey('Enter', 'Enter', 13);
      await waitForExpression(cdp, `document.querySelector('.repository-tab--active')
        ?.textContent.trim() === 'Code'
        && document.querySelectorAll('.file-browser-entry').length >= 1`, 25_000);
      keyboardObservation.codeRestored = true;
      keyboardObservation.canonicalPathPreserved = await evaluate(cdp,
        `document.body.innerText.includes('manticore/magrathea/git')`);
    } catch (error) {
      keyboardObservation.error = String(error?.message ?? error);
      try {
        await clickTab('Code');
        await waitForExpression(cdp, `document.querySelector('.repository-tab--active')
          ?.textContent.trim() === 'Code'`, 10_000);
      } catch {
        // Preserve the primary keyboard failure in the report.
      }
    }
    structuralAcceptance.observed.keyboard = keyboardObservation;
    recordStructuralCheck(
      'keyboardRepositoryNavigation',
      keyboardObservation.codeFocused
        && keyboardObservation.commitsActivated
        && keyboardObservation.codeRestored
        && keyboardObservation.canonicalPathPreserved,
      'Code/Commits could not be traversed and activated with keyboard events while preserving context.',
    );
    recordStructuralCheck(
      'visibleKeyboardFocus',
      keyboardObservation.focusVisible,
      'The keyboard-focused repository tab lacks a browser-observed visible focus indicator.',
    );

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
    await evaluate(cdp, 'window.scrollTo(0, 0)');
    await sleep(100);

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
    const passedCheckNames = Object.entries(checks)
      .filter(([, passed]) => passed === true)
      .map(([name]) => name);
    const retainedCheckResults = Object.fromEntries(
      RETAINED_CHECK_NAMES.map((name) => [name, checks[name] === true]),
    );
    const retainedFailedChecks = Object.entries(retainedCheckResults)
      .filter(([, passed]) => passed !== true)
      .map(([name]) => name);
    const structuralCheckNames = Object.keys(checks)
      .filter((name) => !RETAINED_CHECK_NAMES.includes(name));
    const report = {
      status: failedChecks.length === 0 ? 'implemented-and-validated' : 'partial',
      outcome: failedChecks.length === 0 ? 'GREEN' : 'RED',
      baselineId: STRUCTURE_BASELINE_ID,
      retainedBaselineIds: ['BL-REQWEB-GHFAM-VISUAL-v1'],
      requirements: ['REQ-WEB-001', 'REQ-WEB-002', 'REQ-WEB-003'],
      origin: LIVE_ORIGIN,
      browser: chrome.version.Browser,
      protocolVersion: chrome.version['Protocol-Version'],
      checks,
      passedChecks: passedCheckNames.length,
      passedCheckNames,
      failedChecks,
      checkInventory: {
        total: Object.keys(checks).length,
        retained: RETAINED_CHECK_NAMES.length,
        retainedPassed: RETAINED_CHECK_NAMES.length - retainedFailedChecks.length,
        retainedFailedChecks,
        structural: structuralCheckNames.length,
        structuralCheckNames,
      },
      structuralAcceptance,
      visualAcceptance: {
        expected: visualAcceptance.expected,
        observed: normalizedVisual,
      },
      servedTextHash: sha256(Buffer.from(servedTexts.join('\n'))),
      timestamp: new Date().toISOString(),
      evidence: 'REAL deployed backend (JGit tree/blob/commits + SQLite PR 42) through the auto-auth proxy on .161; no stubs. Relative geometry is bounded, not pixel-perfect vendor trade dress.',
      datasetRecordingRequested: false,
      datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
    };
    await writeFile(resolve(outputDir, 'live-browser-validation-report.json'), JSON.stringify(report, null, 2) + '\n');
    if (failedChecks.length > 0) {
      throw new Error(
        STRUCTURE_BASELINE_ID
        + ' RED; failed checks=' + failedChecks.join(',')
        + '; retained checks GREEN=' + report.checkInventory.retainedPassed
        + '/' + report.checkInventory.retained
        + '; structural failures=' + JSON.stringify(structuralAcceptance.failures),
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
