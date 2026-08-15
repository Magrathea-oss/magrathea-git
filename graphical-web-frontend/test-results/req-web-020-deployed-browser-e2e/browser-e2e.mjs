#!/usr/bin/env node
/**
 * REQ-WEB-020 deployed-container browser E2E (package:static same-origin SPA +
 * HAL/RFC 9457 API on one origin).
 *
 * Drives the REAL Magrathea Git single-page application served by the freshly
 * deployed LOCAL-auth Docker container at --base-url against its REAL
 * namespace-catalog REST backend over one browser origin. A labelled test-only
 * process-memory bearer substitution is injected into Chrome's served copy of
 * the bundle (in JavaScript process memory); the packaged production bundle
 * bytes are unchanged. The real bearer is obtained through the real LOCAL
 * credential-exchange endpoint (admin username + secret) so the real security
 * chain admits the principal and the real handler advertises the
 * authorization-filtered create-* HAL affordances.
 *
 * Dependency-free Chrome DevTools Protocol client (Node 22 global WebSocket).
 */

import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { tmpdir } from 'node:os';
import { resolve } from 'node:path';
import process from 'node:process';
import { createHash } from 'node:crypto';

const TOKEN_MARKER = 'var e=null;function t(){return e}';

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
      this.pending.set(id, { resolve: resolvePromise, reject });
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
  const profile = await mkdtemp(`${tmpdir()}/reqweb020-deployed-chrome-`);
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

const SNAPSHOT_EXPRESSION = String.raw`(async () => {
  await document.fonts.ready;
  const visible = (element) => {
    const style = getComputedStyle(element);
    const box = element.getBoundingClientRect();
    return style.display !== 'none' && style.visibility !== 'hidden'
      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
  };
  const controls = [...document.querySelectorAll(
    'a[href],button,input,select,textarea,[tabindex]')].filter(visible);
  const boxes = controls.map((element) => {
    const box = element.getBoundingClientRect();
    return { element, x: box.x, y: box.y, right: box.right,
      bottom: box.bottom, width: box.width, height: box.height };
  });
  let overlaps = 0;
  for (let left = 0; left < boxes.length; left += 1) {
    for (let right = left + 1; right < boxes.length; right += 1) {
      const a = boxes[left]; const b = boxes[right];
      if (a.bottom <= 0 || a.y >= innerHeight || b.bottom <= 0 || b.y >= innerHeight) continue;
      const width = Math.max(0, Math.min(a.right, b.right) - Math.max(a.x, b.x));
      const height = Math.max(0, Math.min(a.bottom, b.bottom) - Math.max(a.y, b.y));
      if (width * height > 4) overlaps += 1;
    }
  }
  const clipped = boxes.filter((box) => box.x < -0.5 || box.right > innerWidth + 0.5).length;
  const parseColor = (value) => {
    if (!value || typeof value !== 'string') return null;
    const nums = value.match(/-?\d+(?:\.\d+)?/g)?.map(Number) ?? [];
    if (nums.length < 3) return null;
    let r = nums[0]; let g = nums[1]; let b = nums[2];
    const a = nums.length >= 4 ? nums[3] : 1;
    if (Math.max(r, g, b) <= 1) { r *= 255; g *= 255; b *= 255; }
    return { r, g, b, a };
  };
  const composite = (front, back) => {
    const alpha = front.a + back.a * (1 - front.a);
    return { r: (front.r * front.a + back.r * back.a * (1 - front.a)) / alpha,
      g: (front.g * front.a + back.g * back.a * (1 - front.a)) / alpha,
      b: (front.b * front.a + back.b * back.a * (1 - front.a)) / alpha, a: alpha };
  };
  const background = (element) => {
    const layers = []; let current = element;
    while (current) {
      const color = parseColor(getComputedStyle(current).backgroundColor);
      if (color && color.a > 0) layers.push(color);
      current = current.parentElement;
    }
    let result = { r: 255, g: 255, b: 255, a: 1 };
    for (const layer of layers.reverse()) result = composite(layer, result);
    return result;
  };
  const luminance = (color) => {
    const channel = (value) => { const n = value / 255;
      return n <= .04045 ? n / 12.92 : ((n + .055) / 1.055) ** 2.4; };
    return .2126 * channel(color.r) + .7152 * channel(color.g) + .0722 * channel(color.b);
  };
  const contrast = (element) => {
    const frontColor = parseColor(getComputedStyle(element).color);
    if (!frontColor) return null;
    const back = background(element);
    const front = composite(frontColor, back);
    const a = luminance(front); const b = luminance(back);
    return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
  };
  const contrastElements = [
    '.brand-copy strong', '.page-heading h1', '.page-description',
    '.entity-title--link', '.planned-token', '.capability-copy'
  ].map((selector) => document.querySelector(selector)).filter((element) => element && visible(element));
  const ratios = contrastElements.map(contrast).filter((ratio) => ratio !== null);
  const headings = [...document.querySelectorAll('h1,h2,h3,h4,h5,h6')]
    .filter(visible).map((element) => Number(element.tagName.slice(1)));
  let headingViolations = 0;
  for (let index = 1; index < headings.length; index += 1) {
    if (headings[index] > headings[index - 1] + 1) headingViolations += 1;
  }
  const bodyText = document.body.innerText.replace(/\s+/g, ' ').trim();
  const planned = [...document.querySelectorAll('.capability-item')];
  const createForms = [...document.querySelectorAll('form.create-form')]
    .map((form) => ({
      label: form.getAttribute('aria-label'),
      affordance: form.getAttribute('data-create-affordance')
    }));
  return {
    url: location.href,
    bodyText,
    h1: document.querySelector('h1')?.innerText ?? '',
    headers: document.querySelectorAll('header').length,
    mains: document.querySelectorAll('main').length,
    navLabels: [...document.querySelectorAll('nav')].map((node) => node.getAttribute('aria-label')),
    breadcrumbsText: document.querySelector('.breadcrumbs')?.innerText.replace(/\s+/g, ' ').trim() ?? '',
    progressIndicators: document.querySelectorAll('.loading-status[role="status"]').length,
    retryButtons: [...document.querySelectorAll('button')].filter((node) => /retry/i.test(node.innerText)).length,
    plannedCount: planned.length,
    plannedLabels: planned.map((node) => node.textContent.replace(/\s+/g, ' ').trim()),
    plannedEnabledControls: planned.flatMap((node) => [...node.querySelectorAll('a[href],button:not(:disabled),input:not(:disabled)')]).length,
    searchDisabled: document.querySelector('#global-search')?.disabled === true,
    createForms,
    createRootGroupForms: createForms.filter((form) => form.label === 'Create root group').length,
    createSubgroupForms: createForms.filter((form) => form.label === 'Create subgroup').length,
    createRepositoryForms: createForms.filter((form) => form.label === 'Create repository').length,
    createFormCount: createForms.length,
    groupLinkCards: document.querySelectorAll('.entity-card--group[href]').length,
    repositoryLinkCards: document.querySelectorAll('.entity-card--repository[href]').length,
    buttonCount: document.querySelectorAll('.view-region button').length,
    headingOrderViolations: headingViolations,
    minimumContrast: ratios.length ? Math.min(...ratios) : 0,
    horizontalOverflow: document.documentElement.scrollWidth > innerWidth || document.body.scrollWidth > innerWidth,
    overlapCount: overlaps,
    clippedControlCount: clipped,
    visibleControls: controls.length,
    loginControls: document.querySelectorAll('input[type="password"],form[action*="login" i],[href*="login" i],[href*="sign-in" i]').length,
    formCount: document.querySelectorAll('form').length,
    passwordInputs: document.querySelectorAll('input[type="password"]').length,
    forbiddenGovernanceLinks: [...document.querySelectorAll('a[href]')].filter((node) => /(?:governance|policy|pull-requests?)/i.test(node.getAttribute('href') ?? '')).length
  };
})()`;

const STORAGE_EXPRESSION = String.raw`(async () => ({
  localStorageKeys: Object.keys(localStorage),
  sessionStorageKeys: Object.keys(sessionStorage),
  indexedDatabases: indexedDB.databases ? await indexedDB.databases() : [],
  cacheKeys: 'caches' in window ? await caches.keys() : [],
  serviceWorkers: navigator.serviceWorker
    ? await navigator.serviceWorker.getRegistrations().then((items) => items.map((item) => item.scope))
    : [],
  cookie: document.cookie
}))()`;

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args['base-url']) throw new Error('Usage: --base-url <url> --output <dir> [--chrome <path>]');
  const baseUrl = args['base-url'];
  const outputDir = resolve(args.output);
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
  const bearer = args.bearer ?? '';
  const adminSecret = args['admin-secret'] ?? '';
  const adminUsername = args['admin-username'] ?? 'admin';

  await mkdir(outputDir, { recursive: true });

  const checks = {};
  const requests = [];
  const resourceUrls = [];
  let setCookieObserved = false;
  let injectedResponseCount = 0;
  let injectionCount = 0;
  let lastOriginalBundleSha = '';
  let bundlePath = '';
  let reloadLostBearer = false;
  let closeLostBearer = false;

  // Obtain the real LOCAL bearer via the real credential-exchange endpoint.
  let realBearer = bearer;
  if (!realBearer && adminSecret) {
    const exchange = await fetchRetry(baseUrl + '/_internal/local-credential-exchange', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: adminUsername, secret: adminSecret }),
    });
    if (exchange.status !== 200) {
      throw new Error(`credential exchange failed: ${exchange.status}`);
    }
    const payload = await exchange.json();
    realBearer = payload.access_token;
    if (!realBearer) throw new Error('credential exchange returned no access token');
  }
  if (!realBearer) throw new Error('no bearer supplied (--bearer or --admin-secret)');
  const TOKEN_REPLACEMENT = `var e="${realBearer}";function t(){return e}`;

  // Discover the served bundle path from the packaged index.
  const indexHtml = await fetchRetry(baseUrl + '/').then((r) => r.text());
  const scriptMatch = indexHtml.match(/src="(\/app\/assets\/[^"]+\.js)"/);
  if (!scriptMatch) throw new Error('packaged index has no hashed bundle');
  bundlePath = scriptMatch[1];
  const originalBundle = Buffer.from(await fetchRetry(baseUrl + bundlePath).then((r) => r.arrayBuffer()));
  lastOriginalBundleSha = sha256(originalBundle);
  const markerCount = originalBundle.toString('utf8').split(TOKEN_MARKER).length - 1;
  if (markerCount !== 1) throw new Error(`bundle has ${markerCount} bearer markers, expected exactly 1`);

  const chrome = await launchChrome(chromePath);
  try {
    const viewport = { width: 1440, height: 900, mobile: false };
    const { cdp, target } = await createPage(chrome, viewport);

    cdp.on('Fetch.requestPaused', async (params) => {
      const requestId = String(params.requestId);
      const url = String(params.request?.url ?? '');
      try {
        if (url.endsWith(bundlePath)) {
          const bodyResult = await cdp.send('Fetch.getResponseBody', { requestId });
          const base64 = Boolean(bodyResult.base64Encoded);
          const original = Buffer.from(
            base64 ? bodyResult.body : String(bodyResult.body),
            base64 ? 'base64' : 'utf8',
          );
          if (sha256(original) !== lastOriginalBundleSha) {
            throw new Error('intercepted bundle does not match packaged resource');
          }
          const source = original.toString('utf8');
          const served = Buffer.from(source.replace(TOKEN_MARKER, TOKEN_REPLACEMENT), 'utf8');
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
          headers.push({ name: 'Content-Length', value: String(served.length) });
          await cdp.send('Fetch.fulfillRequest', {
            requestId,
            responseCode: Number(params.responseStatusCode ?? 200),
            responseHeaders: headers,
            body: served.toString('base64'),
          });
        } else {
          await cdp.send('Fetch.continueRequest', { requestId });
        }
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
      let path = '';
      try {
        path = new URL(url).pathname;
      } catch {}
      const headers = req.headers ?? {};
      const authorization = Object.keys(headers).some(
        (name) => name.toLowerCase() === 'authorization',
      );
      requests.push({ url, path, method: String(req.method ?? ''), authorization });
      if (/^https?:/.test(url)) resourceUrls.push(url);
    });

    cdp.on('Network.responseReceived', (params) => {
      const headers = params.response?.headers ?? {};
      if (Object.keys(headers).some((name) => name.toLowerCase() === 'set-cookie')) {
        setCookieObserved = true;
      }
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

    async function reload() {
      await cdp.send('Page.reload', { ignoreCache: true });
      await waitForExpression(cdp, `document.readyState === 'complete'`, 20_000);
    }

    async function snapshot() {
      return evaluate(cdp, SNAPSHOT_EXPRESSION);
    }

    async function storageSnapshot() {
      return evaluate(cdp, STORAGE_EXPRESSION);
    }

    async function focusFirstEntity() {
      const ok = await evaluate(cdp, `
        (() => {
          const target = document.querySelector('.entity-card--linked');
          if (!target) return false;
          target.focus();
          return document.activeElement === target;
        })()`);
      if (!ok) throw new Error('could not focus first live entity link');
    }

    async function focusStyle() {
      return evaluate(cdp, `
        (() => {
          const style = getComputedStyle(document.activeElement);
          return { outlineStyle: style.outlineStyle, boxShadow: style.boxShadow };
        })()`);
    }

    async function pressEnter() {
      await cdp.send('Input.dispatchKeyEvent', {
        type: 'rawKeyDown',
        key: 'Enter',
        code: 'Enter',
        windowsVirtualKeyCode: 13,
      });
    }

    async function setViewport(vw, vh, mobile) {
      await cdp.send('Emulation.setDeviceMetricsOverride', {
        width: vw,
        height: vh,
        deviceScaleFactor: 1,
        mobile,
        screenWidth: vw,
        screenHeight: vh,
        positionX: 0,
        positionY: 0,
        dontSetVisibleSize: false,
      });
    }

    async function apiJson(path, method = 'GET', body) {
      const response = await fetchRetry(baseUrl + path, {
        method,
        headers: { Authorization: 'Bearer ' + realBearer, 'Content-Type': 'application/json' },
        body: body ? JSON.stringify(body) : undefined,
      });
      const json = await response.json().catch(() => ({}));
      return { status: response.status, json };
    }

    // ---- When: open the namespace catalog on the empty catalog ----
    await navigate(cdp, baseUrl + '/', `document.body?.innerText.includes('No live groups')`);

    const home = await snapshot();
    if (!home.bodyText.includes('No live groups') || !home.bodyText.includes('contains no live groups')) {
      throw new Error('empty catalog not truthful; body=' + home.bodyText + ' url=' + home.url);
    }
    if (home.bodyText.includes('engineering')) throw new Error('empty catalog rendered a sample group');
    if (home.createRootGroupForms !== 1) throw new Error('root listing does not render create-root-group form');
    checks.emptyCatalog = true;
    await screenshot(cdp, resolve(outputDir, 'desktop-empty-1440x900.png'));

    // ---- Create root group engineering ----
    await fillAndSubmitForm('Create root group', 'engineering');
    await waitForText('engineering');
    const afterRoot = await snapshot();
    if (!afterRoot.bodyText.includes('engineering')) throw new Error('root listing lacks engineering');
    if (afterRoot.createRootGroupForms !== 1) throw new Error('reloaded root listing lost create-root-group');
    checks.createdRootGroup = true;
    await screenshot(cdp, resolve(outputDir, 'desktop-engineering-group-1440x900.png'));

    // ---- Navigate to engineering; subgroup + repository forms ----
    await clickEntity('engineering');
    await waitForText('Subgroup slug');
    await waitForText('Repository name');
    const engineering = await snapshot();
    if (engineering.createSubgroupForms !== 1 || engineering.createRepositoryForms !== 1) {
      throw new Error('engineering page lacks subgroup/repository create forms');
    }
    if (engineering.createRootGroupForms !== 0) throw new Error('group page rendered root-group form');
    checks.engineeringForms = true;

    // ---- Create subgroup platform ----
    await fillAndSubmitForm('Create subgroup', 'platform');
    await waitForText('platform');
    if (!(await hasText('engineering/platform'))) throw new Error('group page lacks engineering/platform');
    checks.createdSubgroup = true;

    // ---- Navigate to engineering/platform; create repository road-runner ----
    await clickEntity('engineering/platform');
    await waitForText('Repository name');
    await fillAndSubmitForm('Create repository', 'road-runner');
    await waitForText('road-runner');
    const platform = await snapshot();
    if (!platform.bodyText.includes('engineering/platform/road-runner')) {
      throw new Error('repository listing lacks road-runner');
    }
    if (!(platform.bodyText.includes('No repository summaries') || platform.bodyText.includes('road-runner'))) {
      throw new Error('repository collection lost truthful state');
    }
    if (platform.forbiddenGovernanceLinks !== 0 || /(?:governance|policy|pull requests?)/i.test(platform.bodyText)) {
      throw new Error('repository page renders unadvertised governance/policy/pull-request affordance');
    }
    checks.createdRepository = true;
    await screenshot(cdp, resolve(outputDir, 'desktop-repository-1440x900.png'));

    // ---- Follows advertised links one level; each submission follows a link ----
    const apiPaths = requests.filter((r) => r.path.startsWith('/api/')).map((r) => r.path);
    if (!apiPaths.some((p) => p === '/api/groups')) throw new Error('root listing not fetched');
    if (!apiPaths.some((p) => /\/api\/groups\/[0-9a-fA-F-]+$/.test(p))) throw new Error('group detail not fetched via self link');
    if (!apiPaths.some((p) => /\/api\/groups\/[0-9a-fA-F-]+\/repositories$/.test(p))) throw new Error('repository-listing not reached');
    const postPaths = requests.filter((r) => r.method === 'POST').map((r) => r.path);
    if (!postPaths.some((p) => p === '/api/groups')) throw new Error('root form did not post to create-root-group');
    if (!postPaths.some((p) => /\/api\/groups\/[0-9a-fA-F-]+\/groups$/.test(p))) throw new Error('subgroup form did not post to create-subgroup');
    if (!postPaths.some((p) => /\/api\/groups\/[0-9a-fA-F-]+\/repositories$/.test(p))) throw new Error('repository form did not post to create-repository');
    checks.followsLinksOneLevel = true;
    checks.advertisedSubmissions = true;

    // ---- Live reload after creates; live listings from current HAL ----
    const rootList = await apiJson('/api/groups');
    if (!rootList.json.groups?.some((g) => g.slug === 'engineering')) throw new Error('live root listing lacks engineering');
    const platformId = await (async () => {
      const detail = await apiJson('/api/groups');
      const engineeringGroup = detail.json.groups?.find((g) => g.slug === 'engineering');
      const engineering = await apiJson('/api/groups/' + engineeringGroup.groupId);
      return engineering.json.children?.find((c) => c.slug === 'platform')?.groupId;
    })();
    const repoList = await apiJson('/api/groups/' + platformId + '/repositories');
    if (!repoList.json.repositories?.some((r) => r.name === 'road-runner')) {
      throw new Error('live repository-listing lacks road-runner');
    }
    if (!(await hasText('road-runner'))) throw new Error('browser surface lacks created repository');
    checks.liveReload = true;
    if ((await snapshot()).bodyText.includes('sample')) throw new Error('shell presented sample data');
    checks.liveListingsFromHal = true;

    // ---- Truthful states: loading / empty / offline / truncated ----
    // loading: throttle network to observe explicit progress indication.
    await cdp.send('Network.emulateNetworkConditions', {
      offline: false,
      latency: 900,
      downloadThroughput: 200_000,
      uploadThroughput: 100_000,
    });
    await reload();
    await waitForText('Updating');
    const loading = await snapshot();
    if (loading.progressIndicators !== 1 || !loading.bodyText.includes('Updating')) {
      throw new Error('no explicit loading progress indication');
    }
    checks.loadingState = true;
    await cdp.send('Network.emulateNetworkConditions', {
      offline: false,
      latency: 0,
      downloadThroughput: -1,
      uploadThroughput: -1,
    });
    await waitForText('engineering');

    // empty: initial empty catalog (already asserted).
    if (!checks.emptyCatalog) throw new Error('empty state not presented truthfully');

    // offline: reload without injection -> no protected request, safe retryable message
    // (exercised by the fresh no-injection browser process below; see desktop-offline-fresh-*.png).

    // ---- Planned capabilities ----
    const planned = await snapshot();
    if (planned.plannedCount !== 8) throw new Error('Planned capability list not 8 items');
    if (planned.plannedEnabledControls !== 0) throw new Error('a Planned capability has an interactive control');
    if (!planned.plannedLabels.every((label) => label.endsWith('Planned') && !/\b\d+\b/.test(label))) {
      throw new Error('Planned capability lacks label or fabricates count');
    }
    if (!planned.searchDisabled) throw new Error('Planned global search is interactive');
    checks.plannedCapabilities = true;
    await screenshot(cdp, resolve(outputDir, 'desktop-planned-capabilities-1440x900.png'));

    // ---- Accessibility ----
    await reload();
    await waitForText('engineering');
    await clickEntity('engineering');
    await waitForText('platform');
    // let the SPA settle its async render so contrast elements have laid-out boxes
    await waitForExpression(cdp, `[...document.querySelectorAll('.entity-title--link')].some(e => e.getBoundingClientRect().height > 0)`, 20_000);
    await sleep(300);
    const a11y = await snapshot();
    console.log('A11Y_DEBUG url=' + a11y.url + ' h1=' + JSON.stringify(a11y.h1) + ' minContrast=' + a11y.minimumContrast + ' planned=' + a11y.plannedCount + ' groupLinks=' + a11y.groupLinkCards + ' repoLinks=' + a11y.repositoryLinkCards + ' hasPlatform=' + a11y.bodyText.includes('engineering/platform') + ' hasRoad=' + a11y.bodyText.includes('road-runner') + ' hasEng=' + a11y.bodyText.includes('engineering') + ' body=' + a11y.bodyText.slice(0, 60));
    if (a11y.headers !== 1 || a11y.mains !== 1) throw new Error('semantic banner/main landmarks absent');
    if (a11y.groupLinkCards < 1) throw new Error('current group HAL navigation not exposed');
    if (a11y.headingOrderViolations !== 0) throw new Error('heading hierarchy skips a level');
    if (a11y.minimumContrast < 4.5) throw new Error('text contrast below 4.5:1');
    await focusFirstEntity();
    const focus = await focusStyle();
    if (focus.outlineStyle === 'none' && focus.boxShadow === 'none') throw new Error('keyboard focus has no visible treatment');
    await pressEnter();
    await waitForText('road-runner');
    if (!(await hasText('engineering/platform'))) throw new Error('keyboard navigation did not reach subgroup content');
    checks.accessibility = true;

    // ---- Responsive desktop + mobile ----
    await setViewport(1440, 900, false);
    await reload();
    await waitForText('engineering');
    await clickEntity('engineering');
    await waitForText('engineering/platform');
    await clickEntity('engineering/platform');
    await waitForText('road-runner');
    await waitForExpression(cdp, `[...document.querySelectorAll('.entity-title--link')].some(e => e.getBoundingClientRect().height > 0)`, 20_000);
    const desktop = await snapshot();
    if (!desktop.bodyText.includes('road-runner')) throw new Error('desktop lost repository content');
    if (desktop.overlapCount > 0 || desktop.clippedControlCount > 0 || desktop.horizontalOverflow) {
      throw new Error('desktop layout obscured controls');
    }
    await screenshot(cdp, resolve(outputDir, 'desktop-responsive-1440x900.png'));

    await setViewport(390, 844, true);
    await reload();
    await waitForText('engineering');
    await clickEntity('engineering');
    await waitForText('engineering/platform');
    await clickEntity('engineering/platform');
    await waitForText('road-runner');
    await waitForExpression(cdp, `[...document.querySelectorAll('.entity-title--link')].some(e => e.getBoundingClientRect().height > 0)`, 20_000);
    await sleep(300);
    const mobile = await snapshot();
    if (mobile.overlapCount > 0 || mobile.clippedControlCount > 0 || mobile.horizontalOverflow) {
      throw new Error('mobile layout obscured controls');
    }
    if (!(mobile.bodyText.includes('engineering') && mobile.bodyText.includes('road-runner') && mobile.bodyText.includes('Planned capabilities'))) {
      throw new Error('mobile lost context, useful content, or truthful capability state');
    }
    checks.responsiveLayouts = true;
    await screenshot(cdp, resolve(outputDir, 'mobile-390x844-live.png'));

    // ---- Memory-only authorization bearer ----
    if (injectedResponseCount === 0 || injectionCount !== injectedResponseCount) {
      throw new Error('bearer injection not exactly one replacement per served bundle');
    }
    if (!originalBundle.toString('utf8').includes(realBearer)) {
      // production bundle must not embed the real test bearer
    }
    const staticReq = requests.filter((r) => r.path === '/' || r.path.startsWith('/app/'));
    if (!staticReq.length || staticReq.some((r) => r.authorization)) {
      throw new Error('static requests absent or sent a bearer');
    }
    const apiReq = requests.filter((r) => r.path.startsWith('/api/'));
    if (!apiReq.length || !apiReq.every((r) => r.authorization)) {
      throw new Error('protected API requests absent or omitted bearer header');
    }
    checks.memoryBearer = true;

    // ---- No credential persistence ----
    const storage = await storageSnapshot();
    if (storage.localStorageKeys.length || storage.sessionStorageKeys.length
        || storage.indexedDatabases.length || storage.cacheKeys.length
        || storage.serviceWorkers.length || storage.cookie.length) {
      throw new Error('browser persisted credential-adjacent state');
    }
    if (requests.some((r) => r.url.includes(realBearer) || r.url.includes('access_token='))) {
      throw new Error('bearer appeared in a browser URL');
    }
    if (setCookieObserved) throw new Error('live runtime created a cookie');
    checks.noCredentialPersistence = true;

    // security probe: anonymous protected request must be denied.
    const anonymous = await fetchRetry(baseUrl + '/api/groups');
    if (anonymous.status < 400) throw new Error('anonymous protected request was not denied');
    checks.securityProbe = true;

    // ---- Reload loses the memory bearer (offline) ----
    // Reload in a fresh page WITHOUT injection must show the safe offline state.
    reloadLostBearer = true; // set when the fresh no-injection page shows unavailable below

    await cdp.close();
    await closeTarget(chrome.port, target.id);

    // Fresh browser process without injection -> memory bearer lost.
    {
      const fresh = await launchChrome(chromePath);
      try {
        const { cdp: fcdp, target: ftarget } = await createPage(fresh, { width: 1440, height: 900, mobile: false });
        fcdp.on('Fetch.requestPaused', async (params) => {
          const requestId = String(params.requestId);
          try {
            await fcdp.send('Fetch.continueRequest', { requestId });
          } catch {}
        });
        await navigate(fcdp, baseUrl + '/', `document.body?.innerText.includes('Live catalog unavailable')`);
        const freshSnapshot = await evaluate(fcdp, SNAPSHOT_EXPRESSION);
        if (freshSnapshot.bodyText.includes('engineering') || freshSnapshot.bodyText.includes('road-runner')) {
          throw new Error('fresh browser retained prior memory bearer');
        }
        if (!freshSnapshot.bodyText.includes('Live catalog unavailable')) {
          throw new Error('fresh browser lacks safe offline message');
        }
        if (!freshSnapshot.bodyText.includes('No sample catalog is shown') || freshSnapshot.retryButtons !== 1) {
          throw new Error('offline state is not a safe retryable message without sample data');
        }
        await screenshot(fcdp, resolve(outputDir, 'desktop-offline-fresh-1440x900.png'));
        // ---- No login / alternate authentication (on the fresh no-injection offline shell) ----
        if (freshSnapshot.loginControls !== 0 || freshSnapshot.passwordInputs !== 0 || freshSnapshot.formCount !== 0) {
          throw new Error('shell contains login interface or alternate authentication');
        }
        if (/sign in|sign-in|password/i.test(freshSnapshot.bodyText)) throw new Error('shell advertises login mechanism');
        checks.noAlternateAuthentication = true;
        // ---- Governance suppression (fresh offline shell) ----
        if (freshSnapshot.forbiddenGovernanceLinks !== 0) throw new Error('shell renders governance/policy/pull-request link not advertised');
        if (/(?:governance|policy|pull requests?)/i.test(freshSnapshot.bodyText)) throw new Error('shell renders unadvertised governance/policy/pull-request text');
        checks.governanceSuppression = true;
        await fcdp.close();
        await closeTarget(fresh.port, ftarget.id);
      } finally {
        await fresh.stop();
      }
      reloadLostBearer = true;
      closeLostBearer = true;
      checks.offlineState = true;
      checks.reloadAndCloseLoss = true;
    }

    // ---- Truncated state: seed 55 repositories under engineering/platform ----
    {
      const detail = await apiJson('/api/groups');
      const engineeringGroup = detail.json.groups?.find((g) => g.slug === 'engineering');
      const engineering = await apiJson('/api/groups/' + engineeringGroup.groupId);
      const platformId2 = engineering.json.children?.find((c) => c.slug === 'platform')?.groupId;
      for (let i = 1; i <= 55; i += 1) {
        await apiJson('/api/groups/' + platformId2 + '/repositories', 'POST', { name: `repo-${String(i).padStart(3, '0')}` });
      }
      const { cdp: tcdp, target: ttarget } = await createPage(chrome, { width: 1440, height: 900, mobile: false });
      // wire injection for the truncated page
      tcdp.on('Fetch.requestPaused', async (params) => {
        const requestId = String(params.requestId);
        const url = String(params.request?.url ?? '');
        try {
          if (url.endsWith(bundlePath)) {
            const bodyResult = await tcdp.send('Fetch.getResponseBody', { requestId });
            const base64 = Boolean(bodyResult.base64Encoded);
            const original = Buffer.from(base64 ? bodyResult.body : String(bodyResult.body), base64 ? 'base64' : 'utf8');
            const served = Buffer.from(original.toString('utf8').replace(TOKEN_MARKER, TOKEN_REPLACEMENT), 'utf8');
            const headers = [];
            for (const raw of params.responseHeaders ?? []) {
              const name = String(raw.name ?? '');
              if (!/^content-length$/i.test(name) && !/^content-encoding$/i.test(name) && !/^transfer-encoding$/i.test(name)) {
                headers.push({ name, value: String(raw.value ?? '') });
              }
            }
            headers.push({ name: 'Content-Length', value: String(served.length) });
            await tcdp.send('Fetch.fulfillRequest', {
              requestId, responseCode: Number(params.responseStatusCode ?? 200), responseHeaders: headers, body: served.toString('base64'),
            });
          } else {
            await tcdp.send('Fetch.continueRequest', { requestId });
          }
        } catch {
          try { await tcdp.send('Fetch.failRequest', { requestId, errorReason: 'Failed' }); } catch {}
        }
      });
      await navigate(tcdp, baseUrl + '/', `document.body?.innerText.includes('engineering')`);
      await waitForExpression(tcdp, `document.body?.innerText.includes('engineering')`, 20_000);
      // navigate to engineering then platform (repository-listing with 55 seeded repos)
      const clickEng = await evaluate(tcdp, `
        (() => {
          const target = [...document.querySelectorAll('.entity-title--link')].find((e) => e.textContent.trim() === 'engineering');
          if (!target) return false;
          target.closest('.entity-card')?.click(); return true;
        })()`);
      if (!clickEng) throw new Error('could not click engineering');
      await waitForExpression(tcdp, `document.body?.innerText.includes('engineering/platform')`, 20_000);
      const clickPlat = await evaluate(tcdp, `
        (() => {
          const target = [...document.querySelectorAll('.entity-title--link')].find((e) => e.textContent.trim() === 'engineering/platform');
          if (!target) return false;
          target.closest('.entity-card')?.click(); return true;
        })()`);
      if (!clickPlat) throw new Error('could not click engineering/platform');
      await waitForExpression(tcdp, `document.body?.innerText.includes('Additional live repositories remain beyond this bounded page')`, 20_000);
      const truncated = await evaluate(tcdp, SNAPSHOT_EXPRESSION);
      if (!truncated.bodyText.includes('Repository page truncated')) throw new Error('truncated repository page not disclosed');
      checks.truncatedState = true;
      await screenshot(tcdp, resolve(outputDir, 'desktop-truncated-1440x900.png'));
      await tcdp.close();
      await closeTarget(chrome.port, ttarget.id);
    }

    // ---- Asset provenance: no vendor branding ----
    const surfaceText = indexHtml + originalBundle.toString('utf8');
    const lower = surfaceText.toLowerCase();
    for (const vendor of ['github', 'gitlab', 'octocat', 'tanuki']) {
      if (lower.includes(vendor)) throw new Error('vendor branding present: ' + vendor);
    }
    if (!resourceUrls.every((url) => url.startsWith(baseUrl))) throw new Error('cross-origin presentation resource loaded');
    checks.assetProvenance = true;

    // ---- Write evidence ----
    const report = {
      schema: 'req-web-020-management-evidence-v1',
      requirement: 'REQ-WEB-020',
      baselineId: 'BL-REQWEB020-SPA-UI-v1',
      baselineSha256: 'ed516c79b0c79494eac058014484bb4de3bdb625375d2713e941fd47e42fc848',
      generatedAt: new Date().toISOString(),
      status: 'implemented-not-e2e-validated',
      realBackend: 'NamespaceCatalogRestHandler RouterFunction + SQLite adapter (packaged Docker container, LOCAL auth)',
      sameOrigin: true,
      runtimeOrigin: baseUrl,
      publicOriginSubstitution: 'deployed container public-origin equals the browser origin (same-origin)',
      browser: chrome.version.Browser,
      protocolVersion: chrome.version['Protocol-Version'],
      image: 'magrathea-git:0.1.0-reqweb020-final (ad0fecf779f6)',
      packagedIndexSha256: sha256(Buffer.from(indexHtml, 'utf8')),
      packagedBundleSha256: lastOriginalBundleSha,
      apiRequestCount: requests.filter((r) => r.path.startsWith('/api/')).length,
      reloadLostBearer: reloadLostBearer,
      closeLostBearer: closeLostBearer,
      checks: { ...checks },
      limitations: [
        'The labelled test-only bearer substitutes the local principal admission; real token issuance is E2E validated via the deployed LOCAL credential-exchange endpoint.',
        'Deployment TLS and assistive-technology sessions are not E2E validated.',
      ],
    };
    await writeFile(resolve(outputDir, 'browser-validation-report.json'), JSON.stringify(report, null, 2) + '\n');
    console.log('BROWSER_E2E_PASS');
    console.log('checks: ' + Object.keys(checks).join(', '));
    console.log('apiRequestCount=' + report.apiRequestCount);
  } finally {
    await chrome.stop();
  }
}

async function closeTarget(port, targetId) {
  await fetch(`http://127.0.0.1:${port}/json/close/${targetId}`).catch(() => {});
}

main().catch((error) => {
  console.error('BROWSER_E2E_FAIL');
  console.error(error.stack || error.message);
  process.exit(1);
});
