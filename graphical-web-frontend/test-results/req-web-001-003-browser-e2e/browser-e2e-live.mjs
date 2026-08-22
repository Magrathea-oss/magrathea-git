#!/usr/bin/env node
/**
 * Truthful live browser RED gate for the single REQ-WEB-003 scenario.
 *
 * The harness drives the deployed .161 application and its real backend. User
 * journey activation is performed only with Chrome DevTools Protocol physical
 * mouse input at the admitted rendered-control centre. DOM activation methods,
 * synthetic navigation, response interception, and client-side fixtures are not
 * used. Every action records hit testing, the actionable ancestor, a trusted
 * browser event, and an action-bounded console/network gate.
 */
import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = resolve(__filename, '..');
const LIVE_ORIGIN = process.env.LIVE_ORIGIN || 'http://192.168.5.161:8083';
const LIVE_ENTRY = `${LIVE_ORIGIN}/app/index.html`;
const BASELINE_ID = 'BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1';
const REQUIREMENT_ID = 'REQ-WEB-003';
const TRUSTED_EVENT_BINDING = '__reqWebPhysicalActivation';
const REPOSITORY_PATH = 'manticore/magrathea/git';
const PARENT_NAMESPACE = 'manticore/magrathea';
const ACTIONABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'summary',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[role="link"]',
  '[role="button"]',
].join(',');
const VIEWPORTS = Object.freeze({
  desktop: { width: 1440, height: 900, mobile: false },
  narrow: { width: 390, height: 844, mobile: true },
});

function parseArgs(argv) {
  const parsed = {};
  for (let index = 0; index < argv.length; index += 1) {
    const key = argv[index]?.replace(/^--/, '');
    parsed[key] = argv[index + 1];
  }
  return parsed;
}

function sleep(milliseconds) {
  return new Promise((resolvePromise) => setTimeout(resolvePromise, milliseconds));
}

function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}

function normalizedText(value) {
  return String(value ?? '').replace(/\s+/g, ' ').trim();
}

function bounded(value, maximum = 400) {
  const text = normalizedText(value);
  return text.length <= maximum ? text : `${text.slice(0, maximum)}…`;
}

function locator(selector, text = null, exact = true) {
  return { selector, text, exact };
}

function sourcePolicy(source) {
  const forbidden = {
    domClickCalls: [...source.matchAll(/\.\s*click\s*\(/g)].length,
    directLocationAssignments: [...source.matchAll(/\b(?:window\.)?location(?:\.href)?\s*=(?!=)/g)].length,
    directLocationMethods: [...source.matchAll(/\b(?:window\.)?location\.(?:assign|replace)\s*\(/g)].length,
    syntheticSubmitDispatches: [...source.matchAll(/dispatchEvent\s*\(\s*new\s+(?:Event|SubmitEvent)\s*\(\s*['"]submit['"]/g)].length,
    submitMethodCalls: [...source.matchAll(/\.(?:requestSubmit|submit)\s*\(/g)].length,
    fetchInterception: [...source.matchAll(/Fetch\.(?:enable|fulfillRequest|continueRequest)/g)].length,
  };
  const required = {
    cdpMouseInput: source.includes("Input.dispatchMouseEvent"),
    pressedAndReleased: source.includes("mousePressed") && source.includes("mouseReleased"),
    boundingBox: source.includes('getBoundingClientRect'),
    hitTest: source.includes('elementFromPoint'),
    actionableAncestor: source.includes('actionableAncestor'),
    trustedEvent: source.includes('isTrusted'),
    networkGate: source.includes('Network.responseReceived') && source.includes('Network.loadingFailed'),
    consoleGate: source.includes('Runtime.exceptionThrown') && source.includes('Log.entryAdded'),
  };
  return {
    passed: Object.values(forbidden).every((count) => count === 0)
      && Object.values(required).every(Boolean),
    forbidden,
    required,
  };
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
    this.socket.addEventListener('message', (event) => {
      const message = JSON.parse(String(event.data));
      if (message.id != null) {
        const pending = this.pending.get(message.id);
        if (!pending) return;
        this.pending.delete(message.id);
        if (message.error) {
          pending.reject(new Error(`${message.error.code ?? ''} ${message.error.message}`.trim()));
        } else {
          pending.resolve(message.result ?? {});
        }
        return;
      }
      for (const callback of [...(this.listeners.get(message.method) ?? [])]) {
        callback(message.params ?? {});
      }
    });
    this.socket.addEventListener('close', () => {
      for (const pending of this.pending.values()) {
        pending.reject(new Error('CDP connection closed'));
      }
      this.pending.clear();
    });
  }

  send(method, params = {}) {
    const id = this.nextId;
    this.nextId += 1;
    return new Promise((resolvePromise, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error(`${method} timed out`));
      }, 30_000);
      this.pending.set(id, {
        resolve: (result) => {
          clearTimeout(timer);
          resolvePromise(result);
        },
        reject: (error) => {
          clearTimeout(timer);
          reject(new Error(`${method} failed: ${error.message}`));
        },
      });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }

  on(method, callback) {
    const listeners = this.listeners.get(method) ?? [];
    listeners.push(callback);
    this.listeners.set(method, listeners);
    return () => this.listeners.set(method, listeners.filter((candidate) => candidate !== callback));
  }

  close() {
    this.socket?.close();
  }
}

async function waitForFile(path, timeout = 15_000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    try {
      return (await readFile(path, 'utf8')).trim();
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
  const profile = await mkdtemp(`${tmpdir()}/reqweb003-physical-chrome-`);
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
  const port = Number(activePort.split(/\r?\n/)[0]);
  const version = await cdpHttp(port, '/json/version');
  return {
    child,
    port,
    profile,
    version,
    async stop() {
      child.kill('SIGTERM');
      await sleep(400);
      child.kill('SIGKILL').catch?.(() => {});
      await rm(profile, { recursive: true, force: true });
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
  await cdp.send('Network.setCacheDisabled', { cacheDisabled: true });
  await cdp.send('Runtime.addBinding', { name: TRUSTED_EVENT_BINDING });
  await setViewport(cdp, viewport);
  return { cdp, target };
}

async function setViewport(cdp, viewport) {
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
}

async function evaluate(cdp, expression) {
  const result = await cdp.send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
  });
  if (result.exceptionDetails) {
    throw new Error(`Runtime.evaluate failed: ${result.exceptionDetails.text}`);
  }
  return result.result?.value;
}

async function waitForExpression(cdp, expression, timeout = 20_000) {
  const deadline = Date.now() + timeout;
  let lastValue;
  while (Date.now() < deadline) {
    try {
      lastValue = await evaluate(cdp, expression);
      if (lastValue) return lastValue;
    } catch {
      // The execution context may be replaced by a real document navigation.
    }
    await sleep(80);
  }
  throw new Error(`Timed out waiting for expression; last=${JSON.stringify(lastValue)}; expression=${expression}`);
}

async function directOpen(cdp, url) {
  await cdp.send('Page.navigate', { url });
  await waitForExpression(cdp, `document.readyState === 'complete'`, 20_000);
  await sleep(150);
}

async function waitForApplicationSettled(cdp, timeout = 25_000) {
  await waitForExpression(cdp, `Boolean(document.querySelector('#view-region'))
    && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'
    && Boolean(document.querySelector('#view-region h1'))`, timeout);
}

async function openRoot(cdp) {
  await directOpen(cdp, LIVE_ENTRY);
  await waitForExpression(cdp, `Boolean(document.querySelector('.view-stack--root'))
    && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'
    && document.querySelector('h1')?.textContent.trim() === 'Groups'`, 25_000);
}

async function captureScreenshot(cdp, outputPath) {
  const result = await cdp.send('Page.captureScreenshot', {
    format: 'png',
    fromSurface: true,
    captureBeyondViewport: false,
  });
  const bytes = Buffer.from(result.data, 'base64');
  await writeFile(outputPath, bytes);
  return {
    file: outputPath.split('/').at(-1),
    sha256: sha256(bytes),
    bytes: bytes.length,
  };
}

const SNAPSHOT_EXPRESSION = String.raw`(() => {
  const text = (node) => (node?.textContent ?? '').replace(/\s+/g, ' ').trim();
  const visible = (node) => {
    if (!node) return false;
    const style = getComputedStyle(node);
    const box = node.getBoundingClientRect();
    return style.display !== 'none' && style.visibility !== 'hidden'
      && Number(style.opacity) !== 0 && box.width > 0 && box.height > 0;
  };
  const breadcrumbs = [...document.querySelectorAll('.breadcrumb-item')].map((item) => {
    const crumb = item.querySelector('.crumb');
    return {
      text: text(crumb),
      tag: crumb?.tagName ?? null,
      href: crumb?.getAttribute('href') ?? null,
      current: crumb?.getAttribute('aria-current') === 'page',
      inert: crumb?.getAttribute('aria-disabled') === 'true'
        || crumb?.classList.contains('crumb--inert') === true,
    };
  });
  const repositoryTitle = text(document.querySelector('.view-stack--repository h1'));
  const activeTab = text(document.querySelector('.repository-tab--active'));
  const blobHeading = text(document.querySelector('.file-blob-heading'));
  const pullRequestDetail = text(document.querySelector('.pull-request-detail-heading'));
  const currentRef = text(document.querySelector('[data-repository-ref], .repository-ref'));
  const latestCommit = text(document.querySelector('[data-latest-commit], .latest-commit-summary'));
  const bodyText = text(document.body);
  const shellNodes = [...document.querySelectorAll('.app-header, .context-bar, .repository-header, .repository-tab-nav')];
  return {
    url: location.href,
    documentTitle: document.title,
    h1: text(document.querySelector('#view-region h1')),
    bodyText: bodyText.slice(0, 1200),
    breadcrumbs,
    repositoryTitle,
    activeTab,
    currentRef,
    latestCommit,
    entityTitles: [...document.querySelectorAll('.entity-title--link')].map(text),
    fileEntries: [...document.querySelectorAll('.file-browser-entry')].map(text),
    blobHeading,
    blobText: text(document.querySelector('.file-blob')).slice(0, 500),
    commitItems: [...document.querySelectorAll('.commit-item')].map(text).slice(0, 12),
    pullRequestEntries: [...document.querySelectorAll('.pull-request-entry')].map((node) => ({
      text: text(node),
      id: node.getAttribute('data-pull-request-id'),
    })),
    pullRequestDetail,
    pullRequestStatus: text(document.querySelector('.pull-request-status')),
    repositoryCollectionVisible: [...document.querySelectorAll('.repository-context-action')]
      .some((node) => text(node) === 'Repository collection' && visible(node)),
    rootView: Boolean(document.querySelector('.view-stack--root')),
    groupView: Boolean(document.querySelector('.view-stack--group')),
    repositoryView: Boolean(document.querySelector('.repository-page')),
    unavailable: [...document.querySelectorAll('.status-panel')].map(text)
      .filter((value) => /unavailable|forbidden|not found/i.test(value)),
    genericPlannedCapabilityGridCount: document.querySelectorAll('.repository-page .capability-section').length,
    advertisedNavigationHeadingCount: [...document.querySelectorAll('.repository-page h2, .repository-page h3')]
      .filter((node) => text(node) === 'Advertised navigation').length,
    createAnotherRepositoryCount: [...document.querySelectorAll('.repository-page summary, .repository-page button, .repository-page h2, .repository-page h3')]
      .filter((node) => /create another repository/i.test(text(node))).length,
    shellOwnedText: shellNodes.map(text).join(' '),
    plannedControls: [...document.querySelectorAll('.global-navigation-link--planned, [aria-disabled="true"]')]
      .map((node) => ({
        tag: node.tagName,
        text: text(node),
        href: node.getAttribute('href'),
        disabled: node.getAttribute('aria-disabled') === 'true' || node.disabled === true,
      })),
    signature: [
      text(document.querySelector('#view-region h1')),
      activeTab,
      currentRef,
      blobHeading,
      pullRequestDetail,
      [...document.querySelectorAll('.file-browser-entry')].map(text).join('|'),
      [...document.querySelectorAll('.commit-item')].map(text).join('|'),
      [...document.querySelectorAll('.pull-request-entry')].map(text).join('|'),
      [...document.querySelectorAll('.status-panel')].map(text).join('|'),
    ].join(' :: '),
  };
})()`;

async function snapshot(cdp) {
  return evaluate(cdp, SNAPSHOT_EXPRESSION);
}

function summarizeSnapshot(value) {
  if (!value) return null;
  return {
    url: value.url,
    h1: value.h1,
    breadcrumbs: value.breadcrumbs,
    repositoryTitle: value.repositoryTitle,
    activeTab: value.activeTab,
    currentRef: value.currentRef,
    latestCommit: value.latestCommit,
    entityTitles: value.entityTitles,
    fileEntries: value.fileEntries,
    blobHeading: value.blobHeading,
    commitCount: value.commitItems?.length ?? 0,
    pullRequestEntries: value.pullRequestEntries,
    pullRequestDetail: value.pullRequestDetail,
    pullRequestStatus: value.pullRequestStatus,
    unavailable: value.unavailable,
    bodyExcerpt: bounded(value.bodyText, 260),
  };
}

function compactLocation(value) {
  if (!value) return null;
  return {
    url: value.url,
    h1: value.h1,
    breadcrumbs: value.breadcrumbs,
    repositoryTitle: value.repositoryTitle,
    activeTab: value.activeTab,
    currentRef: value.currentRef,
    blobHeading: value.blobHeading,
    commitCount: value.commitCount,
    pullRequestEntries: value.pullRequestEntries,
    pullRequestDetail: value.pullRequestDetail,
    pullRequestStatus: value.pullRequestStatus,
    unavailable: value.unavailable,
  };
}

function compactAction(value) {
  return {
    name: value.name,
    viewport: value.viewport,
    journey: value.journey,
    locator: value.locator,
    admission: value.admission == null ? undefined : {
      admitted: value.admission.admitted,
      failure: value.admission.failure,
      matchCount: value.admission.matchCount,
      visibleBoundingBox: value.admission.visibleBoundingBox,
      actionableAncestor: value.admission.actionableAncestor,
      elementFromPoint: value.admission.elementFromPoint,
      hitActionableAncestor: value.admission.hitActionableAncestor,
      hitBelongsToActionable: value.admission.hitBelongsToActionable,
      viewport: value.admission.viewport,
    },
    focus: value.focus,
    tabStopsTraversed: value.tabPath?.length,
    trustedEvent: value.trustedEvent,
    trustedActivation: value.trustedActivation,
    ready: value.ready,
    readyError: value.readyError,
    visibleContextChanged: value.visibleContextChanged,
    browserUrlChanged: value.browserUrlChanged,
    before: compactLocation(value.before),
    after: compactLocation(value.after),
    actionGate: value.actionGate,
  };
}

function createRecorder(cdp) {
  let sequence = 0;
  let lastActivityAt = Date.now();
  const events = [];
  const requests = [];
  const requestById = new Map();
  const trustedEvents = new Map();

  function add(kind, details = {}) {
    sequence += 1;
    lastActivityAt = Date.now();
    const event = { sequence, kind, ...details };
    events.push(event);
    return event;
  }

  cdp.on('Network.requestWillBeSent', ({ requestId, request, type, initiator, redirectResponse }) => {
    if (redirectResponse) {
      add('network-redirect', {
        requestId: String(requestId),
        status: redirectResponse.status,
        url: redirectResponse.url,
      });
    }
    const record = {
      requestId: String(requestId),
      startSequence: sequence + 1,
      method: request?.method ?? 'GET',
      url: request?.url ?? '',
      type: type ?? null,
      initiatorType: initiator?.type ?? null,
      status: null,
      mimeType: null,
      finished: false,
      loadingFailed: null,
    };
    requests.push(record);
    requestById.set(String(requestId), record);
    add('network-request', {
      requestId: record.requestId,
      method: record.method,
      url: record.url,
      type: record.type,
    });
  });
  cdp.on('Network.responseReceived', ({ requestId, response, type }) => {
    const record = requestById.get(String(requestId));
    if (record) {
      record.status = response?.status ?? null;
      record.mimeType = response?.mimeType ?? null;
    }
    add('network-response', {
      requestId: String(requestId),
      status: response?.status ?? null,
      url: response?.url ?? record?.url ?? '',
      type: type ?? record?.type ?? null,
    });
  });
  cdp.on('Network.loadingFinished', ({ requestId }) => {
    const record = requestById.get(String(requestId));
    if (record) record.finished = true;
    add('network-finished', { requestId: String(requestId) });
  });
  cdp.on('Network.loadingFailed', ({ requestId, errorText, blockedReason, canceled }) => {
    const record = requestById.get(String(requestId));
    if (record) {
      record.finished = true;
      record.loadingFailed = errorText ?? 'unknown network failure';
    }
    add('network-failed', {
      requestId: String(requestId),
      url: record?.url ?? '',
      errorText: errorText ?? '',
      blockedReason: blockedReason ?? null,
      canceled: canceled === true,
    });
  });
  cdp.on('Log.entryAdded', ({ entry }) => {
    if (entry?.level === 'error') {
      add('console-error', {
        source: entry.source ?? null,
        text: bounded(entry.text, 600),
        url: entry.url ?? null,
      });
    }
  });
  cdp.on('Runtime.consoleAPICalled', ({ type, args }) => {
    if (type === 'error' || type === 'assert') {
      add('console-error', {
        source: 'console-api',
        text: bounded((args ?? []).map((arg) => arg.value ?? arg.description ?? '').join(' '), 600),
        url: null,
      });
    }
  });
  cdp.on('Runtime.exceptionThrown', ({ exceptionDetails }) => {
    add('uncaught-exception', {
      text: bounded(exceptionDetails?.exception?.description ?? exceptionDetails?.text, 800),
      url: exceptionDetails?.url ?? null,
      lineNumber: exceptionDetails?.lineNumber ?? null,
      columnNumber: exceptionDetails?.columnNumber ?? null,
    });
  });
  cdp.on('Runtime.bindingCalled', ({ name, payload }) => {
    if (name !== TRUSTED_EVENT_BINDING) return;
    try {
      const parsed = JSON.parse(payload);
      trustedEvents.set(parsed.actionId, parsed);
      add('trusted-event', parsed);
    } catch (error) {
      add('binding-error', { text: String(error) });
    }
  });

  function currentSequence() {
    return sequence;
  }

  async function waitForQuiet(startSequence, timeout = 8_000, quietFor = 250) {
    const deadline = Date.now() + timeout;
    while (Date.now() < deadline) {
      const relevantPending = requests.filter((request) => request.startSequence > startSequence
        && /^https?:/i.test(request.url)
        && request.finished !== true
        && request.status == null);
      if (relevantPending.length === 0 && Date.now() - lastActivityAt >= quietFor) return;
      await sleep(50);
    }
  }

  async function waitForTrustedEvent(actionId, timeout = 3_000) {
    const deadline = Date.now() + timeout;
    while (Date.now() < deadline) {
      if (trustedEvents.has(actionId)) return trustedEvents.get(actionId);
      await sleep(25);
    }
    return null;
  }

  function evidenceBetween(startSequence, endSequence = sequence) {
    const relatedRequests = requests
      .filter((request) => request.startSequence > startSequence
        && request.startSequence <= endSequence
        && /^https?:/i.test(request.url))
      .map((request) => ({
        method: request.method,
        url: request.url,
        type: request.type,
        status: request.status,
        loadingFailed: request.loadingFailed,
      }));
    const failedResponses = relatedRequests.filter((request) => (
      Number(request.status) >= 400 || request.loadingFailed != null
    ));
    const consoleAndRuntimeErrors = events
      .filter((event) => event.sequence > startSequence
        && event.sequence <= endSequence
        && (event.kind === 'console-error' || event.kind === 'uncaught-exception'))
      .map(({ sequence: eventSequence, kind, ...event }) => ({ eventSequence, kind, ...event }));
    return {
      passed: failedResponses.length === 0 && consoleAndRuntimeErrors.length === 0,
      requests: relatedRequests.slice(0, 30),
      failedResponses,
      consoleAndRuntimeErrors,
    };
  }

  return {
    currentSequence,
    waitForQuiet,
    waitForTrustedEvent,
    evidenceBetween,
    allRequests: () => requests.map((request) => ({ ...request })),
    allErrors: () => events.filter((event) => event.kind === 'console-error'
      || event.kind === 'uncaught-exception'),
  };
}

function targetExpression(targetLocator, operation) {
  const serialized = JSON.stringify(targetLocator);
  const actionable = JSON.stringify(ACTIONABLE_SELECTOR);
  return `(() => {
    const locator = ${serialized};
    const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
    const candidates = [...document.querySelectorAll(locator.selector)];
    const matches = locator.text == null ? candidates : candidates.filter((node) => {
      const actual = normalize(node.textContent ?? node.getAttribute('aria-label'));
      return locator.exact ? actual === locator.text : actual.includes(locator.text);
    });
    const target = matches[0] ?? null;
    ${operation === 'scroll' ? `
      if (target) target.scrollIntoView({ block: 'center', inline: 'center', behavior: 'auto' });
      return { found: Boolean(target), matchCount: matches.length };` : `
      const actionable = target?.closest(${actionable}) ?? null;
      const box = target?.getBoundingClientRect() ?? null;
      const style = target ? getComputedStyle(target) : null;
      const actionableStyle = actionable ? getComputedStyle(actionable) : null;
      const center = box ? { x: box.left + box.width / 2, y: box.top + box.height / 2 } : null;
      const hit = center && center.x >= 0 && center.x <= innerWidth
        && center.y >= 0 && center.y <= innerHeight
        ? document.elementFromPoint(center.x, center.y) : null;
      const hitActionable = hit?.closest?.(${actionable}) ?? null;
      const identify = (node) => node == null ? null : ({
        tag: node.tagName,
        text: normalize(node.textContent ?? node.getAttribute('aria-label')).slice(0, 240),
        href: node.getAttribute?.('href') ?? null,
        role: node.getAttribute?.('role') ?? null,
        ariaLabel: node.getAttribute?.('aria-label') ?? null,
        disabled: node.disabled === true || node.getAttribute?.('aria-disabled') === 'true',
        className: String(node.className ?? '').slice(0, 240),
      });
      const visibleBoundingBox = box == null ? null : {
        x: box.x, y: box.y, top: box.top, right: box.right,
        bottom: box.bottom, left: box.left, width: box.width, height: box.height,
        centerX: center.x, centerY: center.y,
        fullyInsideViewport: box.left >= 0 && box.top >= 0
          && box.right <= innerWidth && box.bottom <= innerHeight,
      };
      const visiblyRendered = Boolean(target && box && box.width > 0 && box.height > 0
        && style.display !== 'none' && style.visibility !== 'hidden'
        && Number(style.opacity) !== 0 && style.pointerEvents !== 'none');
      const actionableEnabled = Boolean(actionable && !actionable.disabled
        && actionable.getAttribute('aria-disabled') !== 'true'
        && actionableStyle.pointerEvents !== 'none');
      const hitBelongsToActionable = Boolean(hit && actionable
        && (hit === actionable || actionable.contains(hit))
        && hitActionable === actionable);
      return {
        locator,
        matchCount: matches.length,
        target: identify(target),
        visibleBoundingBox,
        visiblyRendered,
        actionableAncestor: identify(actionable),
        actionableEnabled,
        elementFromPoint: identify(hit),
        hitActionableAncestor: identify(hitActionable),
        hitBelongsToActionable,
        center,
        viewport: { width: innerWidth, height: innerHeight },
      };`}
  })()`;
}

async function armTrustedClickObservation(cdp, actionId) {
  const binding = JSON.stringify(TRUSTED_EVENT_BINDING);
  const actionable = JSON.stringify(ACTIONABLE_SELECTOR);
  await evaluate(cdp, `(() => {
    const bindingName = ${binding};
    const actionId = ${JSON.stringify(actionId)};
    const actionableSelector = ${actionable};
    const listener = (event) => {
      const actionable = event.target?.closest?.(actionableSelector) ?? null;
      globalThis[bindingName](JSON.stringify({
        actionId,
        type: event.type,
        isTrusted: event.isTrusted === true,
        button: event.button,
        detail: event.detail,
        targetTag: event.target?.tagName ?? null,
        targetText: String(event.target?.textContent ?? '').replace(/\\s+/g, ' ').trim().slice(0, 240),
        actionableTag: actionable?.tagName ?? null,
        actionableText: String(actionable?.textContent ?? '').replace(/\\s+/g, ' ').trim().slice(0, 240),
        actionableHref: actionable?.getAttribute?.('href') ?? null,
      }));
    };
    document.addEventListener('click', listener, { capture: true, once: true });
    return true;
  })()`);
}

async function physicalActivate({
  cdp,
  recorder,
  name,
  targetLocator,
  readyExpression,
  viewportName,
  journey,
}) {
  const actionId = `${viewportName}-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  const startSequence = recorder.currentSequence();
  const before = await snapshot(cdp);
  await evaluate(cdp, targetExpression(targetLocator, 'scroll'));
  await sleep(80);
  const admission = await evaluate(cdp, targetExpression(targetLocator, 'inspect'));
  admission.admitted = Boolean(
    admission.matchCount === 1
      && admission.visiblyRendered
      && admission.visibleBoundingBox?.fullyInsideViewport
      && admission.actionableAncestor
      && admission.actionableEnabled
      && admission.elementFromPoint
      && admission.hitBelongsToActionable,
  );
  admission.failure = admission.admitted ? null
    : admission.matchCount === 0 ? 'target missing'
      : admission.matchCount > 1 ? 'target locator is ambiguous'
        : !admission.visiblyRendered ? 'target has no visible actionable bounding box'
          : !admission.visibleBoundingBox?.fullyInsideViewport ? 'target bounding box is outside the viewport'
            : !admission.actionableAncestor ? 'target has no actionable ancestor'
              : !admission.actionableEnabled ? 'actionable ancestor is disabled or ignores pointer input'
                : !admission.elementFromPoint ? 'elementFromPoint found no rendered hit target'
                  : 'elementFromPoint is covered by another actionable target';

  let trustedEvent = null;
  let ready = false;
  let readyError = null;
  if (admission.admitted) {
    await armTrustedClickObservation(cdp, actionId);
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
    trustedEvent = await recorder.waitForTrustedEvent(actionId);
    try {
      if (readyExpression) await waitForExpression(cdp, readyExpression, 20_000);
      ready = true;
    } catch (error) {
      readyError = String(error?.message ?? error);
    }
  } else {
    readyError = admission.failure;
  }
  await recorder.waitForQuiet(startSequence);
  const endSequence = recorder.currentSequence();
  let after;
  try {
    after = await snapshot(cdp);
  } catch (error) {
    after = { url: null, signature: '', bodyText: String(error) };
  }
  const actionEvidence = recorder.evidenceBetween(startSequence, endSequence);
  return {
    name,
    viewport: viewportName,
    journey,
    locator: targetLocator,
    admission,
    trustedEvent,
    trustedActivation: trustedEvent?.isTrusted === true && trustedEvent?.type === 'click',
    ready,
    readyError,
    visibleContextChanged: before.signature !== after.signature,
    browserUrlChanged: before.url !== after.url,
    before: summarizeSnapshot(before),
    after: summarizeSnapshot(after),
    actionGate: actionEvidence,
  };
}

async function pressKey(cdp, key, code, virtualKeyCode, modifiers = 0) {
  const text = key === 'Enter' ? '\r' : undefined;
  await cdp.send('Input.dispatchKeyEvent', {
    type: key === 'Tab' ? 'rawKeyDown' : 'keyDown',
    key,
    code,
    windowsVirtualKeyCode: virtualKeyCode,
    nativeVirtualKeyCode: virtualKeyCode,
    modifiers,
    ...(text == null ? {} : { text, unmodifiedText: text }),
  });
  await cdp.send('Input.dispatchKeyEvent', {
    type: 'keyUp', key, code, windowsVirtualKeyCode: virtualKeyCode,
    nativeVirtualKeyCode: virtualKeyCode, modifiers,
  });
}

async function focusState(cdp, targetLocator) {
  return evaluate(cdp, `(() => {
    const locator = ${JSON.stringify(targetLocator)};
    const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
    const candidates = [...document.querySelectorAll(locator.selector)];
    const target = (locator.text == null ? candidates : candidates.filter((node) => {
      const actual = normalize(node.textContent ?? node.getAttribute('aria-label'));
      return locator.exact ? actual === locator.text : actual.includes(locator.text);
    }))[0] ?? null;
    const actionable = target?.closest(${JSON.stringify(ACTIONABLE_SELECTOR)}) ?? null;
    const active = document.activeElement;
    const style = actionable ? getComputedStyle(actionable) : null;
    const tag = actionable?.tagName ?? null;
    const implicitRole = tag === 'A' && actionable?.hasAttribute('href') ? 'link'
      : tag === 'BUTTON' ? 'button'
        : tag === 'INPUT' ? 'textbox' : null;
    return {
      targetPresent: Boolean(target),
      actionablePresent: Boolean(actionable),
      focused: Boolean(actionable && active === actionable),
      tag,
      text: normalize(actionable?.textContent),
      accessibleName: actionable?.getAttribute('aria-label') ?? normalize(actionable?.textContent),
      role: actionable?.getAttribute('role') ?? implicitRole,
      disabled: actionable?.disabled === true || actionable?.getAttribute('aria-disabled') === 'true',
      current: actionable?.getAttribute('aria-current') ?? null,
      focusVisible: Boolean(actionable?.matches?.(':focus-visible')),
      outlineStyle: style?.outlineStyle ?? null,
      outlineWidth: style?.outlineWidth ?? null,
      outlineColor: style?.outlineColor ?? null,
      boxShadow: style?.boxShadow ?? null,
    };
  })()`);
}

async function keyboardActivate({ cdp, recorder, name, targetLocator, readyExpression }) {
  const startSequence = recorder.currentSequence();
  const before = await snapshot(cdp);
  const tabPath = [];
  let focus = await focusState(cdp, targetLocator);
  for (let index = 0; index < 80 && focus.targetPresent && !focus.focused; index += 1) {
    await pressKey(cdp, 'Tab', 'Tab', 9);
    await sleep(25);
    const active = await evaluate(cdp, `(() => ({
      tag: document.activeElement?.tagName ?? null,
      text: String(document.activeElement?.textContent ?? document.activeElement?.getAttribute?.('aria-label') ?? '')
        .replace(/\s+/g, ' ').trim().slice(0, 120),
    }))()`);
    if (tabPath.length < 20) tabPath.push(active);
    focus = await focusState(cdp, targetLocator);
  }

  const actionId = `keyboard-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  let trustedEvent = null;
  let ready = false;
  let readyError = null;
  if (focus.focused) {
    await armTrustedClickObservation(cdp, actionId);
    await pressKey(cdp, 'Enter', 'Enter', 13);
    trustedEvent = await recorder.waitForTrustedEvent(actionId);
    try {
      await waitForExpression(cdp, readyExpression, 20_000);
      ready = true;
    } catch (error) {
      readyError = String(error?.message ?? error);
    }
  } else {
    readyError = focus.targetPresent ? 'target could not be reached with Tab' : 'target missing';
  }
  await recorder.waitForQuiet(startSequence);
  const endSequence = recorder.currentSequence();
  const after = await snapshot(cdp);
  return {
    name,
    locator: targetLocator,
    tabPath,
    focus,
    trustedEvent,
    trustedActivation: trustedEvent?.isTrusted === true,
    ready,
    readyError,
    visibleContextChanged: before.signature !== after.signature,
    browserUrlChanged: before.url !== after.url,
    before: summarizeSnapshot(before),
    after: summarizeSnapshot(after),
    actionGate: recorder.evidenceBetween(startSequence, endSequence),
  };
}

function breadcrumbTexts(value) {
  return (value?.breadcrumbs ?? []).map((crumb) => crumb.text);
}

function rootBreadcrumbCorrect(value) {
  const crumbs = value?.breadcrumbs ?? [];
  return value?.h1 === 'Groups'
    && crumbs.length === 1
    && crumbs[0]?.text === 'Groups'
    && crumbs[0]?.current === true;
}

function repositoryBreadcrumbCorrect(value) {
  const expected = ['Groups', 'manticore', PARENT_NAMESPACE, REPOSITORY_PATH];
  const crumbs = value?.breadcrumbs ?? [];
  return expected.every((label, index) => crumbs[index]?.text === label)
    && crumbs.length === expected.length
    && crumbs.at(-1)?.current === true;
}

function routeText(url) {
  try {
    const parsed = new URL(url);
    return decodeURIComponent(`${parsed.pathname}${parsed.search}${parsed.hash}`).toLowerCase();
  } catch {
    return '';
  }
}

function canonicalRouteMatches(destination, url) {
  const route = routeText(url);
  const namespaceTokens = destination.canonicalPath?.toLowerCase().split('/').filter(Boolean) ?? [];
  let cursor = 0;
  const namespacePresent = namespaceTokens.every((token) => {
    const found = route.indexOf(token, cursor);
    if (found < 0) return false;
    cursor = found + token.length;
    return true;
  });
  if (!namespacePresent) return false;
  if (destination.section === 'commits' && !/commit/.test(route)) return false;
  if (destination.section === 'pull-requests' && !/pull|request|pr/.test(route)) return false;
  if (destination.file && !route.includes(destination.file.toLowerCase())) return false;
  if (destination.pullRequest && !route.includes(String(destination.pullRequest))) return false;
  return true;
}

function destinationMatches(key, value) {
  switch (key) {
    case 'manticore':
      return value?.groupView === true && value?.h1 === 'manticore';
    case 'manticore/magrathea':
      return value?.groupView === true && value?.h1 === PARENT_NAMESPACE;
    case 'repository-code':
      return value?.repositoryView === true && value?.repositoryTitle === REPOSITORY_PATH
        && value?.activeTab === 'Code' && /\bmain\b/i.test(value?.currentRef ?? '');
    case 'repository-commits':
      return value?.repositoryView === true && value?.repositoryTitle === REPOSITORY_PATH
        && value?.activeTab === 'Commits' && (value?.commitItems?.length ?? 0) > 0;
    case 'project.md':
      return value?.repositoryView === true && value?.repositoryTitle === REPOSITORY_PATH
        && value?.activeTab === 'Code' && value?.blobHeading === 'project.md'
        && normalizedText(value?.blobText).length > 0;
    case 'pull-requests':
      return value?.repositoryView === true && value?.repositoryTitle === REPOSITORY_PATH
        && value?.activeTab === 'Pull requests'
        && value?.pullRequestEntries?.some((entry) => entry.id === '42');
    case 'pull-request-42':
      return value?.repositoryView === true && value?.repositoryTitle === REPOSITORY_PATH
        && value?.activeTab === 'Pull requests'
        && /42/.test(value?.pullRequestDetail ?? '')
        && normalizedText(value?.pullRequestStatus).length > 0;
    case 'repository-collection':
      return value?.groupView === true && value?.h1 === PARENT_NAMESPACE
        && value?.bodyText?.includes(REPOSITORY_PATH);
    case 'groups':
      return rootBreadcrumbCorrect(value);
    default:
      return false;
  }
}

async function inspectNarrowLayout(cdp) {
  await evaluate(cdp, `window.scrollTo(0, 0)`);
  await sleep(100);
  return evaluate(cdp, `(() => {
    const text = (node) => String(node?.textContent ?? '').replace(/\s+/g, ' ').trim();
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
    const selectors = [
      '.app-header a[href]', '.breadcrumbs a[href]', '.repository-tab-nav a[href]',
      '.repository-context-actions a[href]', '.repository-section--code button:not([disabled])',
      '.repository-section--code a[href]',
    ].join(',');
    const controls = [...document.querySelectorAll(selectors)].filter(visible).map((node) => ({
      text: text(node), rect: rect(node),
    }));
    const overlaps = [];
    for (let left = 0; left < controls.length; left += 1) {
      for (let right = left + 1; right < controls.length; right += 1) {
        const a = controls[left].rect;
        const b = controls[right].rect;
        const width = Math.min(a.right, b.right) - Math.max(a.left, b.left);
        const height = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
        if (width > 2 && height > 2) overlaps.push([controls[left].text, controls[right].text]);
      }
    }
    const clipped = controls.filter(({ rect: box }) => box.left < -1 || box.right > innerWidth + 1);
    const title = document.querySelector('.repository-header h1');
    const current = document.querySelector('.crumb--current');
    const activeTab = document.querySelector('.repository-tab--active');
    const ref = document.querySelector('[data-repository-ref], .repository-ref');
    return {
      viewport: { width: innerWidth, height: innerHeight },
      title: text(title),
      currentBreadcrumb: text(current),
      activeTab: text(activeTab),
      selectedRef: text(ref),
      titleVisible: visible(title),
      breadcrumbVisible: visible(current),
      activeTabVisible: visible(activeTab),
      selectedRefVisible: visible(ref),
      controls,
      overlaps,
      clipped,
    };
  })()`);
}

async function exerciseHistory(cdp) {
  const initial = await cdp.send('Page.getNavigationHistory');
  const result = {
    before: {
      currentIndex: initial.currentIndex,
      entries: (initial.entries ?? []).map(({ id, url, title }) => ({ id, url, title })),
    },
    back: null,
    forward: null,
  };
  const currentEntry = initial.entries?.[initial.currentIndex];
  const previousEntry = initial.entries?.[initial.currentIndex - 1];
  if (!currentEntry || !previousEntry) return result;
  await cdp.send('Page.navigateToHistoryEntry', { entryId: previousEntry.id });
  await sleep(400);
  await waitForExpression(cdp, `document.readyState === 'complete'`, 10_000);
  result.back = summarizeSnapshot(await snapshot(cdp));
  await cdp.send('Page.navigateToHistoryEntry', { entryId: currentEntry.id });
  await sleep(400);
  await waitForExpression(cdp, `document.readyState === 'complete'`, 10_000);
  result.forward = summarizeSnapshot(await snapshot(cdp));
  return result;
}

async function exerciseDirectOpenAndReload(cdp, destinations) {
  const results = [];
  for (const destination of destinations) {
    const directStartUrl = destination.snapshot?.url;
    if (!directStartUrl) {
      results.push({ key: destination.key, url: null, directMatches: false, reloadMatches: false });
      continue;
    }
    await directOpen(cdp, directStartUrl);
    await waitForApplicationSettled(cdp);
    const directSnapshot = await snapshot(cdp);
    await cdp.send('Page.reload', { ignoreCache: true });
    await waitForExpression(cdp, `document.readyState === 'complete'`, 20_000);
    await waitForApplicationSettled(cdp);
    const reloadSnapshot = await snapshot(cdp);
    results.push({
      key: destination.key,
      url: directStartUrl,
      directMatches: destinationMatches(destination.key, directSnapshot),
      reloadMatches: destinationMatches(destination.key, reloadSnapshot),
      direct: summarizeSnapshot(directSnapshot),
      reload: summarizeSnapshot(reloadSnapshot),
    });
  }
  return results;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.output) throw new Error('Usage: --output <dir> [--chrome <path>]');
  const outputDir = resolve(__dirname, args.output);
  await mkdir(outputDir, { recursive: true });
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
  const harnessSource = await readFile(__filename, 'utf8');
  const harnessSourcePolicy = sourcePolicy(harnessSource);
  if (!harnessSourcePolicy.passed) {
    throw new Error(`Harness activation policy failed: ${JSON.stringify(harnessSourcePolicy)}`);
  }

  const checks = {};
  const checkEvidence = {};
  const failedAcceptance = {};
  const actions = [];
  const keyboardActions = [];
  const artifacts = [];
  const destinations = { desktop: [], narrow: [] };

  function recordCheck(name, passed, evidence) {
    checks[name] = passed === true;
    checkEvidence[name] = evidence;
    if (passed !== true) failedAcceptance[name] = { passed: false, evidenceKey: name };
  }

  const chrome = await launchChrome(chromePath);
  const { cdp } = await createPage(chrome, VIEWPORTS.desktop);
  const recorder = createRecorder(cdp);

  async function pointer(name, targetLocator, readyExpression, viewportName, journey) {
    const result = await physicalActivate({
      cdp, recorder, name, targetLocator, readyExpression, viewportName, journey,
    });
    actions.push(result);
    return result;
  }

  async function openManticore(prefix, viewportName, journey) {
    return pointer(
      `${prefix}:manticore`,
      locator('.entity-title--link', 'manticore'),
      `document.querySelector('.view-stack--group h1')?.textContent.trim() === 'manticore'
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      viewportName,
      journey,
    );
  }

  async function openMagrathea(prefix, viewportName, journey) {
    return pointer(
      `${prefix}:manticore-magrathea`,
      locator('.entity-title--link', PARENT_NAMESPACE),
      `document.querySelector('.view-stack--group h1')?.textContent.trim() === ${JSON.stringify(PARENT_NAMESPACE)}
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      viewportName,
      journey,
    );
  }

  async function openGit(prefix, viewportName, journey) {
    return pointer(
      `${prefix}:manticore-magrathea-git`,
      locator('.entity-title--link', REPOSITORY_PATH),
      `document.querySelector('.view-stack--repository h1')?.textContent.trim() === ${JSON.stringify(REPOSITORY_PATH)}
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'
        && Boolean(document.querySelector('.repository-page'))`,
      viewportName,
      journey,
    );
  }

  try {
    // Brand and Catalog are exercised from a non-root context with physical input.
    await openRoot(cdp);
    const initialRoot = await snapshot(cdp);
    artifacts.push(await captureScreenshot(cdp, resolve(outputDir, 'live-red-root-1440x900.png')));
    await openManticore('desktop-brand-setup', 'desktop', 'brand-from-non-root');
    const brand = await pointer(
      'desktop:brand-home-from-manticore',
      locator('.brand'),
      `Boolean(document.querySelector('.view-stack--root'))
        && document.querySelector('h1')?.textContent.trim() === 'Groups'
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'desktop',
      'brand-from-non-root',
    );

    await openManticore('desktop-catalog-setup', 'desktop', 'catalog-from-non-root');
    const catalog = await pointer(
      'desktop:catalog-home-from-manticore',
      locator('.global-navigation-link', 'Catalog', false),
      `Boolean(document.querySelector('.view-stack--root'))
        && document.querySelector('h1')?.textContent.trim() === 'Groups'
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'desktop',
      'catalog-from-non-root',
    );

    // The Groups breadcrumb is activated from a non-root page. Any synthetic
    // /api/groups/repositories request is captured inside this exact action gate.
    await openManticore('desktop-groups-setup', 'desktop', 'groups-breadcrumb');
    const groupsAction = await pointer(
      'desktop:groups-breadcrumb',
      locator('.crumb', 'Groups'),
      `Boolean(document.querySelector('.view-stack--root'))
        && document.querySelector('h1')?.textContent.trim() === 'Groups'
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'desktop',
      'desktop-required',
    );

    // Main desktop repository journey.
    await openRoot(cdp);
    const desktopRoot = await snapshot(cdp);
    const desktopManticore = await openManticore('desktop', 'desktop', 'desktop-required');
    destinations.desktop.push({ key: 'manticore', snapshot: await snapshot(cdp), action: desktopManticore.name });
    const desktopMagrathea = await openMagrathea('desktop', 'desktop', 'desktop-required');
    destinations.desktop.push({ key: 'manticore/magrathea', snapshot: await snapshot(cdp), action: desktopMagrathea.name });
    const desktopGit = await openGit('desktop', 'desktop', 'desktop-required');
    const desktopRepositoryInitial = await snapshot(cdp);
    destinations.desktop.push({ key: 'repository-code', snapshot: desktopRepositoryInitial, action: desktopGit.name });
    artifacts.push(await captureScreenshot(cdp, resolve(outputDir, 'live-red-repository-code-1440x900.png')));

    const desktopCode = await pointer(
      'desktop:code',
      locator('.repository-tab', 'Code'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
        && document.querySelectorAll('.file-browser-entry').length > 0`,
      'desktop',
      'desktop-required',
    );
    destinations.desktop[2] = { key: 'repository-code', snapshot: await snapshot(cdp), action: desktopCode.name };

    const desktopCommits = await pointer(
      'desktop:commits',
      locator('.repository-tab', 'Commits'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'
        && document.querySelectorAll('.commit-item').length > 0`,
      'desktop',
      'desktop-required',
    );
    const desktopCommitsSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'repository-commits', snapshot: desktopCommitsSnapshot, action: desktopCommits.name });

    await pointer(
      'desktop:code-before-latest-commit',
      locator('.repository-tab', 'Code'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
        && Boolean(document.querySelector('.latest-commit-summary'))`,
      'desktop',
      'desktop-supporting',
    );
    const latestCommit = await pointer(
      'desktop:latest-commit',
      locator('.latest-commit-summary'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'
        && document.querySelectorAll('.commit-item').length > 0`,
      'desktop',
      'desktop-supporting',
    );

    await pointer(
      'desktop:code-before-project-file',
      locator('.repository-tab', 'Code'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
        && [...document.querySelectorAll('.file-browser-entry')]
          .some((node) => node.textContent.trim() === 'project.md')`,
      'desktop',
      'desktop-supporting',
    );
    const projectFile = await pointer(
      'desktop:project-md',
      locator('.file-browser-entry', 'project.md'),
      `document.querySelector('.file-blob-heading')?.textContent.trim() === 'project.md'
        || document.body.innerText.includes('File unavailable')`,
      'desktop',
      'desktop-required',
    );
    const projectSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'project.md', snapshot: projectSnapshot, action: projectFile.name });

    const pullRequests = await pointer(
      'desktop:pull-requests',
      locator('.repository-tab', 'Pull requests'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Pull requests'
        && (document.querySelectorAll('.pull-request-entry').length > 0
          || document.body.innerText.includes('Pull requests unavailable'))`,
      'desktop',
      'desktop-required',
    );
    const pullRequestsSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'pull-requests', snapshot: pullRequestsSnapshot, action: pullRequests.name });
    artifacts.push(await captureScreenshot(cdp, resolve(outputDir, 'live-red-pull-requests-1440x900.png')));

    const pullRequest42 = await pointer(
      'desktop:pull-request-42',
      locator('.pull-request-entry', 'PR 42'),
      `Boolean(document.querySelector('.pull-request-detail-heading'))
        || document.body.innerText.includes('Pull request unavailable')`,
      'desktop',
      'desktop-required',
    );
    const pullRequest42Snapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'pull-request-42', snapshot: pullRequest42Snapshot, action: pullRequest42.name });

    const repositoryCollection = await pointer(
      'desktop:repository-collection',
      locator('.repository-context-action', 'Repository collection'),
      `Boolean(document.querySelector('.view-stack--group'))
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'desktop',
      'desktop-supporting',
    );
    const collectionSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'repository-collection', snapshot: collectionSnapshot, action: repositoryCollection.name });
    destinations.desktop.push({ key: 'groups', snapshot: groupsAction.after, action: groupsAction.name });

    const historyExercise = await exerciseHistory(cdp);

    // Narrow physical-pointer journey repeats every advertised destination.
    await setViewport(cdp, VIEWPORTS.narrow);
    await openRoot(cdp);
    const narrowManticore = await openManticore('narrow', 'narrow', 'narrow-required');
    destinations.narrow.push({ key: 'manticore', snapshot: await snapshot(cdp), action: narrowManticore.name });
    const narrowMagrathea = await openMagrathea('narrow', 'narrow', 'narrow-required');
    destinations.narrow.push({ key: 'manticore/magrathea', snapshot: await snapshot(cdp), action: narrowMagrathea.name });
    const narrowGit = await openGit('narrow', 'narrow', 'narrow-required');
    const narrowRepositoryInitial = await snapshot(cdp);
    destinations.narrow.push({ key: 'repository-code', snapshot: narrowRepositoryInitial, action: narrowGit.name });
    const narrowLayout = await inspectNarrowLayout(cdp);
    artifacts.push(await captureScreenshot(cdp, resolve(outputDir, 'live-red-repository-code-390x844.png')));

    const narrowCode = await pointer(
      'narrow:code', locator('.repository-tab', 'Code'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
        && document.querySelectorAll('.file-browser-entry').length > 0`,
      'narrow', 'narrow-required',
    );
    destinations.narrow[2] = { key: 'repository-code', snapshot: await snapshot(cdp), action: narrowCode.name };
    const narrowCommits = await pointer(
      'narrow:commits', locator('.repository-tab', 'Commits'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'
        && document.querySelectorAll('.commit-item').length > 0`,
      'narrow', 'narrow-required',
    );
    destinations.narrow.push({ key: 'repository-commits', snapshot: await snapshot(cdp), action: narrowCommits.name });
    await pointer(
      'narrow:code-before-project-file', locator('.repository-tab', 'Code'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
        && [...document.querySelectorAll('.file-browser-entry')]
          .some((node) => node.textContent.trim() === 'project.md')`,
      'narrow', 'narrow-supporting',
    );
    const narrowProject = await pointer(
      'narrow:project-md', locator('.file-browser-entry', 'project.md'),
      `document.querySelector('.file-blob-heading')?.textContent.trim() === 'project.md'
        || document.body.innerText.includes('File unavailable')`,
      'narrow', 'narrow-required',
    );
    destinations.narrow.push({ key: 'project.md', snapshot: await snapshot(cdp), action: narrowProject.name });
    const narrowPullRequests = await pointer(
      'narrow:pull-requests', locator('.repository-tab', 'Pull requests'),
      `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Pull requests'
        && (document.querySelectorAll('.pull-request-entry').length > 0
          || document.body.innerText.includes('Pull requests unavailable'))`,
      'narrow', 'narrow-required',
    );
    destinations.narrow.push({ key: 'pull-requests', snapshot: await snapshot(cdp), action: narrowPullRequests.name });
    const narrowPr42 = await pointer(
      'narrow:pull-request-42', locator('.pull-request-entry', 'PR 42'),
      `Boolean(document.querySelector('.pull-request-detail-heading'))
        || document.body.innerText.includes('Pull request unavailable')`,
      'narrow', 'narrow-required',
    );
    destinations.narrow.push({ key: 'pull-request-42', snapshot: await snapshot(cdp), action: narrowPr42.name });
    const narrowCollection = await pointer(
      'narrow:repository-collection', locator('.repository-context-action', 'Repository collection'),
      `Boolean(document.querySelector('.view-stack--group'))
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'narrow', 'narrow-supporting',
    );
    destinations.narrow.push({ key: 'repository-collection', snapshot: await snapshot(cdp), action: narrowCollection.name });
    const narrowGroups = await pointer(
      'narrow:groups-breadcrumb', locator('.crumb', 'Groups'),
      `Boolean(document.querySelector('.view-stack--root'))
        && document.querySelector('h1')?.textContent.trim() === 'Groups'
        && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      'narrow', 'narrow-required',
    );
    destinations.narrow.push({ key: 'groups', snapshot: await snapshot(cdp), action: narrowGroups.name });

    // Browser URLs captured at the actual destinations are directly opened and
    // reloaded. This deliberately demonstrates whether URL state alone restores
    // each view; no client state is injected.
    await setViewport(cdp, VIEWPORTS.desktop);
    const restoration = await exerciseDirectOpenAndReload(cdp, destinations.desktop.filter(
      (destination) => destination.key !== 'groups',
    ));

    // Narrow keyboard-only traversal uses actual Tab and Enter key events.
    await setViewport(cdp, VIEWPORTS.narrow);
    await openRoot(cdp);
    const keyboardSteps = [
      {
        name: 'keyboard:manticore', target: locator('.entity-title--link', 'manticore'),
        ready: `document.querySelector('.view-stack--group h1')?.textContent.trim() === 'manticore'
          && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      },
      {
        name: 'keyboard:manticore-magrathea', target: locator('.entity-title--link', PARENT_NAMESPACE),
        ready: `document.querySelector('.view-stack--group h1')?.textContent.trim() === ${JSON.stringify(PARENT_NAMESPACE)}
          && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`,
      },
      {
        name: 'keyboard:manticore-magrathea-git', target: locator('.entity-title--link', REPOSITORY_PATH),
        ready: `document.querySelector('.view-stack--repository h1')?.textContent.trim() === ${JSON.stringify(REPOSITORY_PATH)}
          && Boolean(document.querySelector('.repository-page'))`,
      },
      {
        name: 'keyboard:commits', target: locator('.repository-tab', 'Commits'),
        ready: `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'
          && document.querySelectorAll('.commit-item').length > 0`,
      },
      {
        name: 'keyboard:code', target: locator('.repository-tab', 'Code'),
        ready: `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'
          && [...document.querySelectorAll('.file-browser-entry')]
            .some((node) => node.textContent.trim() === 'project.md')`,
      },
      {
        name: 'keyboard:project-md', target: locator('.file-browser-entry', 'project.md'),
        ready: `document.querySelector('.file-blob-heading')?.textContent.trim() === 'project.md'
          || document.body.innerText.includes('File unavailable')`,
      },
      {
        name: 'keyboard:pull-requests', target: locator('.repository-tab', 'Pull requests'),
        ready: `document.querySelector('.repository-tab--active')?.textContent.trim() === 'Pull requests'
          && (document.querySelectorAll('.pull-request-entry').length > 0
            || document.body.innerText.includes('Pull requests unavailable'))`,
      },
      {
        name: 'keyboard:pull-request-42', target: locator('.pull-request-entry', 'PR 42'),
        ready: `Boolean(document.querySelector('.pull-request-detail-heading'))
          || document.body.innerText.includes('Pull request unavailable')`,
      },
    ];
    for (const step of keyboardSteps) {
      const result = await keyboardActivate({
        cdp, recorder, name: step.name, targetLocator: step.target, readyExpression: step.ready,
      });
      keyboardActions.push(result);
      if (!result.ready) break;
    }

    const allRequests = recorder.allRequests();
    const forbiddenGroupsRepositoryRequests = allRequests.filter((request) => {
      try {
        return new URL(request.url).pathname === '/api/groups/repositories';
      } catch {
        return false;
      }
    });
    const actionByName = (name) => actions.find((action) => action.name === name);
    const desktopRequired = actions.filter((action) => action.journey === 'desktop-required');
    const narrowRequired = actions.filter((action) => action.journey === 'narrow-required');
    const repositorySnapshots = destinations.desktop
      .filter((destination) => ['repository-code', 'repository-commits', 'project.md', 'pull-requests', 'pull-request-42']
        .includes(destination.key))
      .map((destination) => destination.snapshot);
    const routeExpectations = [
      { key: 'manticore', canonicalPath: 'manticore' },
      { key: 'manticore/magrathea', canonicalPath: PARENT_NAMESPACE },
      { key: 'repository-code', canonicalPath: REPOSITORY_PATH, section: 'code' },
      { key: 'repository-commits', canonicalPath: REPOSITORY_PATH, section: 'commits' },
      { key: 'project.md', canonicalPath: REPOSITORY_PATH, section: 'code', file: 'project.md' },
      { key: 'pull-requests', canonicalPath: REPOSITORY_PATH, section: 'pull-requests' },
      { key: 'pull-request-42', canonicalPath: REPOSITORY_PATH, section: 'pull-requests', pullRequest: 42 },
      { key: 'repository-collection', canonicalPath: PARENT_NAMESPACE },
    ];
    const routeEvidence = destinations.desktop
      .filter((destination) => destination.key !== 'groups')
      .map((destination) => {
        const expected = routeExpectations.find((candidate) => candidate.key === destination.key);
        return {
          key: destination.key,
          url: destination.snapshot?.url,
          canonical: expected ? canonicalRouteMatches(expected, destination.snapshot?.url) : false,
        };
      });
    const successfulRequiredActions = [...desktopRequired, ...narrowRequired]
      .filter((action) => action.trustedActivation && action.ready);
    const apiEvidence = allRequests.filter((request) => /\/api\//.test(request.url)).map((request) => ({
      method: request.method,
      url: request.url,
      status: request.status,
      loadingFailed: request.loadingFailed,
    }));
    const relevantBackendEvidence = {
      tree: apiEvidence.filter((request) => /\/tree(?:\?|$)/.test(request.url)),
      commits: apiEvidence.filter((request) => /\/commits(?:\?|$)/.test(request.url)),
      files: apiEvidence.filter((request) => /\/file(?:\?|$)/.test(request.url)),
      pullRequests: apiEvidence.filter((request) => /\/pull-requests(?:\/|\?|$)/.test(request.url)),
    };

    recordCheck('harnessRejectsSyntheticActivation', harnessSourcePolicy.passed, harnessSourcePolicy);
    recordCheck(
      'desktopPhysicalPointerAdmission',
      desktopRequired.every((action) => action.admission?.admitted === true),
      desktopRequired.map((action) => ({ name: action.name, admitted: action.admission?.admitted, failure: action.admission?.failure })),
    );
    recordCheck(
      'narrowPhysicalPointerAdmission',
      narrowRequired.every((action) => action.admission?.admitted === true),
      narrowRequired.map((action) => ({ name: action.name, admitted: action.admission?.admitted, failure: action.admission?.failure })),
    );
    recordCheck(
      'allPointerEventsTrusted',
      [...desktopRequired, ...narrowRequired].every((action) => action.trustedActivation === true),
      [...desktopRequired, ...narrowRequired].map((action) => ({ name: action.name, trustedEvent: action.trustedEvent })),
    );
    recordCheck(
      'brandReturnsHomeFromNonRoot',
      brand.ready && brand.after?.h1 === 'Groups' && brand.after?.entityTitles?.includes('manticore'),
      brand,
    );
    recordCheck(
      'catalogReturnsHomeFromNonRoot',
      catalog.ready && catalog.after?.h1 === 'Groups' && catalog.after?.entityTitles?.includes('manticore'),
      catalog,
    );
    recordCheck(
      'rootGroupsBreadcrumbCorrect',
      [initialRoot, desktopRoot, brand.after, catalog.after, groupsAction.after, narrowGroups.after]
        .every(rootBreadcrumbCorrect),
      [initialRoot, desktopRoot, brand.after, catalog.after, groupsAction.after, narrowGroups.after]
        .map((value) => ({ h1: value?.h1, breadcrumbs: value?.breadcrumbs })),
    );
    recordCheck(
      'groupsNeverRequestsSyntheticRepositoryCollection',
      forbiddenGroupsRepositoryRequests.length === 0,
      forbiddenGroupsRepositoryRequests.map((request) => ({ url: request.url, status: request.status })),
    );
    recordCheck(
      'canonicalNamespaceJourneyDesktop',
      desktopManticore.ready && desktopMagrathea.ready && desktopGit.ready
        && destinations.desktop.slice(0, 3).every((destination) => destinationMatches(destination.key, destination.snapshot)),
      destinations.desktop.slice(0, 3).map((destination) => ({ key: destination.key, snapshot: summarizeSnapshot(destination.snapshot) })),
    );
    recordCheck(
      'canonicalNamespaceJourneyNarrow',
      narrowManticore.ready && narrowMagrathea.ready && narrowGit.ready
        && destinations.narrow.slice(0, 3).every((destination) => destinationMatches(destination.key, destination.snapshot)),
      destinations.narrow.slice(0, 3).map((destination) => ({ key: destination.key, snapshot: summarizeSnapshot(destination.snapshot) })),
    );
    recordCheck(
      'repositoryCodeShowsMainLatestCommitAndProjectFile',
      desktopRepositoryInitial.repositoryTitle === REPOSITORY_PATH
        && /\bmain\b/i.test(desktopRepositoryInitial.currentRef)
        && normalizedText(desktopRepositoryInitial.latestCommit).length > 0
        && desktopRepositoryInitial.fileEntries.includes('project.md'),
      summarizeSnapshot(desktopRepositoryInitial),
    );
    recordCheck(
      'commitsDestinationUsable',
      destinationMatches('repository-commits', desktopCommitsSnapshot)
        && destinationMatches('repository-commits', destinations.narrow.find((item) => item.key === 'repository-commits')?.snapshot),
      { desktop: summarizeSnapshot(desktopCommitsSnapshot), narrow: summarizeSnapshot(destinations.narrow.find((item) => item.key === 'repository-commits')?.snapshot) },
    );
    recordCheck(
      'latestCommitControlUsable',
      latestCommit.ready && latestCommit.after?.activeTab === 'Commits' && latestCommit.after?.commitCount > 0,
      latestCommit,
    );
    recordCheck(
      'projectFileDestinationUsable',
      destinationMatches('project.md', projectSnapshot)
        && destinationMatches('project.md', destinations.narrow.find((item) => item.key === 'project.md')?.snapshot),
      { desktop: summarizeSnapshot(projectSnapshot), narrow: summarizeSnapshot(destinations.narrow.find((item) => item.key === 'project.md')?.snapshot) },
    );
    recordCheck(
      'pullRequestsCollectionUsable',
      destinationMatches('pull-requests', pullRequestsSnapshot)
        && destinationMatches('pull-requests', destinations.narrow.find((item) => item.key === 'pull-requests')?.snapshot),
      { desktop: summarizeSnapshot(pullRequestsSnapshot), narrow: summarizeSnapshot(destinations.narrow.find((item) => item.key === 'pull-requests')?.snapshot) },
    );
    recordCheck(
      'pullRequest42Usable',
      destinationMatches('pull-request-42', pullRequest42Snapshot)
        && destinationMatches('pull-request-42', destinations.narrow.find((item) => item.key === 'pull-request-42')?.snapshot),
      { desktop: summarizeSnapshot(pullRequest42Snapshot), narrow: summarizeSnapshot(destinations.narrow.find((item) => item.key === 'pull-request-42')?.snapshot) },
    );
    recordCheck(
      'canonicalRepositoryBreadcrumbPreserved',
      repositorySnapshots.every(repositoryBreadcrumbCorrect),
      repositorySnapshots.map((value) => breadcrumbTexts(value)),
    );
    recordCheck(
      'fullRepositoryTitlePreserved',
      repositorySnapshots.every((value) => value?.repositoryTitle === REPOSITORY_PATH),
      repositorySnapshots.map((value) => ({ title: value?.repositoryTitle, section: value?.activeTab, file: value?.blobHeading, pr: value?.pullRequestDetail })),
    );
    recordCheck(
      'repositoryCollectionPreservesFullNamespace',
      destinationMatches('repository-collection', collectionSnapshot)
        && destinationMatches('repository-collection', destinations.narrow.find((item) => item.key === 'repository-collection')?.snapshot),
      { desktop: summarizeSnapshot(collectionSnapshot), narrow: summarizeSnapshot(destinations.narrow.find((item) => item.key === 'repository-collection')?.snapshot) },
    );
    recordCheck(
      'canonicalDeepLinkRoutes',
      routeEvidence.every((route) => route.canonical),
      routeEvidence,
    );
    const advertisedDesktopLocations = destinations.desktop.filter((destination) => destination.key !== 'groups');
    const uniqueDesktopUrls = new Set(advertisedDesktopLocations.map((destination) => destination.snapshot?.url));
    recordCheck(
      'distinctBrowserLocations',
      uniqueDesktopUrls.size === advertisedDesktopLocations.length,
      { expectedDistinct: advertisedDesktopLocations.length, observedDistinct: uniqueDesktopUrls.size, locations: advertisedDesktopLocations.map((destination) => ({ key: destination.key, url: destination.snapshot?.url })) },
    );
    recordCheck(
      'activationChangesVisibleContextAndUrl',
      successfulRequiredActions.length > 0
        && successfulRequiredActions.every((action) => action.visibleContextChanged && action.browserUrlChanged),
      successfulRequiredActions.map((action) => ({ name: action.name, visibleContextChanged: action.visibleContextChanged, browserUrlChanged: action.browserUrlChanged, beforeUrl: action.before?.url, afterUrl: action.after?.url })),
    );
    const allUserActions = [...actions, ...keyboardActions];
    recordCheck(
      'perActionConsoleAndNetworkGate',
      allUserActions.every((action) => action.actionGate?.passed === true),
      allUserActions.filter((action) => action.actionGate?.passed !== true).map((action) => ({ name: action.name, gate: action.actionGate })),
    );
    recordCheck(
      'browserBackRestoresPreviousDestination',
      historyExercise.back != null && destinationMatches('pull-requests', historyExercise.back),
      historyExercise,
    );
    recordCheck(
      'browserForwardRestoresNextDestination',
      historyExercise.forward != null && destinationMatches('repository-collection', historyExercise.forward),
      historyExercise,
    );
    recordCheck(
      'directOpenRestoresEveryDestination',
      restoration.every((result) => result.directMatches),
      restoration,
    );
    recordCheck(
      'reloadRestoresEveryDestination',
      restoration.every((result) => result.reloadMatches),
      restoration,
    );
    recordCheck(
      'repositoryWorkSurfaceHasNoGenericCapabilityGrid',
      desktopRepositoryInitial.genericPlannedCapabilityGridCount === 0
        && desktopRepositoryInitial.advertisedNavigationHeadingCount === 0,
      {
        genericPlannedCapabilityGridCount: desktopRepositoryInitial.genericPlannedCapabilityGridCount,
        advertisedNavigationHeadingCount: desktopRepositoryInitial.advertisedNavigationHeadingCount,
      },
    );
    recordCheck(
      'repositoryWorkSurfaceHasNoUnrelatedCreateAnotherControl',
      desktopRepositoryInitial.createAnotherRepositoryCount === 0,
      { createAnotherRepositoryCount: desktopRepositoryInitial.createAnotherRepositoryCount },
    );
    recordCheck(
      'narrowCanonicalContextVisible',
      narrowLayout.title === REPOSITORY_PATH
        && narrowLayout.currentBreadcrumb === REPOSITORY_PATH
        && narrowLayout.activeTab === 'Code'
        && /\bmain\b/i.test(narrowLayout.selectedRef)
        && narrowLayout.titleVisible && narrowLayout.breadcrumbVisible
        && narrowLayout.activeTabVisible && narrowLayout.selectedRefVisible,
      narrowLayout,
    );
    recordCheck(
      'narrowControlsUnobscured',
      narrowLayout.overlaps.length === 0 && narrowLayout.clipped.length === 0,
      narrowLayout,
    );
    recordCheck(
      'keyboardJourneyOperable',
      keyboardActions.length === keyboardSteps.length
        && keyboardActions.every((action) => action.focus?.focused && action.trustedActivation && action.ready),
      keyboardActions.map((action) => ({ name: action.name, focus: action.focus, trustedEvent: action.trustedEvent, ready: action.ready, readyError: action.readyError })),
    );
    const reachedKeyboardActions = keyboardActions.filter((action) => action.focus?.targetPresent === true);
    recordCheck(
      'visibleKeyboardFocus',
      reachedKeyboardActions.length > 0
        && reachedKeyboardActions.every((action) => action.focus?.focusVisible
          && action.focus?.outlineStyle !== 'none'
          && Number.parseFloat(action.focus?.outlineWidth) >= 2),
      keyboardActions.map((action) => ({ name: action.name, targetPresent: action.focus?.targetPresent, focusVisible: action.focus?.focusVisible, outlineStyle: action.focus?.outlineStyle, outlineWidth: action.focus?.outlineWidth, outlineColor: action.focus?.outlineColor, boxShadow: action.focus?.boxShadow })),
    );
    recordCheck(
      'accessibleActionNamesRolesAndStates',
      reachedKeyboardActions.length > 0
        && reachedKeyboardActions.every((action) => normalizedText(action.focus?.accessibleName).length > 0
          && ['link', 'button'].includes(action.focus?.role)
          && action.focus?.disabled === false),
      keyboardActions.map((action) => ({ name: action.name, targetPresent: action.focus?.targetPresent, accessibleName: action.focus?.accessibleName, role: action.focus?.role, disabled: action.focus?.disabled, current: action.focus?.current })),
    );
    recordCheck(
      'realBackendRepositoryResourcesAvailable',
      ['tree', 'commits', 'files', 'pullRequests'].every((kind) => relevantBackendEvidence[kind].length > 0
        && relevantBackendEvidence[kind].some((request) => request.status >= 200 && request.status < 300)
        && relevantBackendEvidence[kind].every((request) => request.status == null || request.status < 400)),
      relevantBackendEvidence,
    );
    const shellLower = desktopRepositoryInitial.shellOwnedText.toLowerCase();
    recordCheck(
      'originalMagratheaIdentityWithoutVendorMarks',
      /magrathea/.test(shellLower)
        && !['github', 'gitlab', 'octocat', 'invertocat', 'tanuki'].some((vendor) => shellLower.includes(vendor)),
      { shellOwnedText: desktopRepositoryInitial.shellOwnedText },
    );
    recordCheck(
      'plannedControlsTruthfullyNonInteractive',
      desktopRepositoryInitial.plannedControls.length > 0
        && desktopRepositoryInitial.plannedControls.every((control) => control.disabled
          && control.href == null && /planned/i.test(control.text)),
      desktopRepositoryInitial.plannedControls,
    );

    const failedChecks = Object.entries(checks).filter(([, passed]) => !passed).map(([name]) => name);
    const passedChecks = Object.entries(checks).filter(([, passed]) => passed).map(([name]) => name);
    const report = {
      schema: 'req-web-003-trusted-browser-red-v1',
      status: failedChecks.length === 0 ? 'implemented-and-validated' : 'partial',
      outcome: failedChecks.length === 0 ? 'GREEN' : 'RED',
      baselineId: BASELINE_ID,
      requirement: REQUIREMENT_ID,
      scenario: 'Navigate a task-focused repository through reliable browser locations',
      origin: LIVE_ORIGIN,
      browser: chrome.version.Browser,
      protocolVersion: chrome.version['Protocol-Version'],
      generatedAt: new Date().toISOString(),
      checks,
      passedChecks: passedChecks.length,
      passedCheckNames: passedChecks,
      failedChecks,
      failedAcceptance,
      checkInventory: {
        total: Object.keys(checks).length,
        passed: passedChecks.length,
        failed: failedChecks.length,
      },
      acceptanceEvidence: {
        rootBreadcrumbs: checkEvidence.rootGroupsBreadcrumbCorrect,
        canonicalRoutes: routeEvidence,
        distinctLocations: checkEvidence.distinctBrowserLocations,
        repositoryCollection: checkEvidence.repositoryCollectionPreservesFullNamespace,
        repositoryWorkSurface: {
          genericPlannedCapabilityGridCount: desktopRepositoryInitial.genericPlannedCapabilityGridCount,
          advertisedNavigationHeadingCount: desktopRepositoryInitial.advertisedNavigationHeadingCount,
          createAnotherRepositoryCount: desktopRepositoryInitial.createAnotherRepositoryCount,
        },
        narrowLayout,
      },
      harnessSource: {
        sha256: sha256(Buffer.from(harnessSource)),
        policy: harnessSourcePolicy,
      },
      actions: actions.map(compactAction),
      keyboardActions: keyboardActions.map(compactAction),
      destinations: {
        desktop: destinations.desktop.map((destination) => ({
          key: destination.key,
          action: destination.action,
          snapshot: compactLocation(summarizeSnapshot(destination.snapshot)),
        })),
        narrow: destinations.narrow.map((destination) => ({
          key: destination.key,
          action: destination.action,
          snapshot: compactLocation(summarizeSnapshot(destination.snapshot)),
        })),
      },
      historyExercise: {
        before: historyExercise.before,
        back: compactLocation(historyExercise.back),
        forward: compactLocation(historyExercise.forward),
      },
      restoration: restoration.map((result) => ({
        key: result.key,
        url: result.url,
        directMatches: result.directMatches,
        reloadMatches: result.reloadMatches,
        direct: compactLocation(result.direct),
        reload: compactLocation(result.reload),
      })),
      backendEvidence: relevantBackendEvidence,
      forbiddenGroupsRepositoryRequests: forbiddenGroupsRepositoryRequests.map((request) => ({
        method: request.method, url: request.url, status: request.status,
      })),
      uncaughtOrConsoleErrors: recorder.allErrors(),
      artifacts,
      evidenceBoundary: 'Real deployed frontend and backend through the .161 auto-auth proxy; cache disabled; no Fetch interception, fixtures, stubs, DOM activation, direct location assignment, or synthetic link submission.',
      datasetRecordingRequested: false,
      datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
    };
    const reportPath = resolve(outputDir, 'live-browser-validation-report.json');
    await writeFile(reportPath, `${JSON.stringify(report, null, 2)}\n`);

    if (failedChecks.length > 0) {
      throw new Error(
        `${BASELINE_ID} RED; passed=${passedChecks.length}/${Object.keys(checks).length}; failed acceptance checks=${failedChecks.join(',')}`,
      );
    }
    console.log(`LIVE_BROWSER_E2E_PASS ${BASELINE_ID} checks=${passedChecks.length}`);
  } finally {
    cdp.close();
    await chrome.stop();
  }
}

main().catch((error) => {
  console.error('LIVE_BROWSER_E2E_FAIL', error.message);
  process.exit(1);
});
