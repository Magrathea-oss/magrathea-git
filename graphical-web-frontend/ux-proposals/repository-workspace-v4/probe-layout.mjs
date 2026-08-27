#!/usr/bin/env node
/** Browser validation and deterministic viewport capture for Repository Workspace V4. */

import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import {
  existsSync,
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const CAPTURE_DIR = join(HERE, 'captures');
const BASELINE_ID = 'BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1';
const BASELINE_SHA256 = '30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c';
const COMMIT = '91a23c964cfa832e77e648598177706663ded758';
const CANONICAL_REF = 'refs/heads/main';
const ROOT_ENTRIES = ['pom.xml', 'project.md', 'src'];
const RUNS = [
  {
    page: 'index.html',
    name: 'desktop',
    width: 1440,
    height: 900,
    mobile: false,
    path: 'captures/repository-code-desktop-1440x900.png',
    plannedCount: 8,
  },
  {
    page: 'index.html',
    name: 'mobile',
    width: 390,
    height: 844,
    mobile: true,
    path: 'captures/repository-code-mobile-390x844.png',
    plannedCount: 8,
  },
  {
    page: 'collection.html',
    name: 'desktop',
    width: 1440,
    height: 900,
    mobile: false,
    path: 'captures/repository-collection-desktop-1440x900.png',
    plannedCount: 0,
  },
  {
    page: 'collection.html',
    name: 'mobile',
    width: 390,
    height: 844,
    mobile: true,
    path: 'captures/repository-collection-mobile-390x844.png',
    plannedCount: 0,
  },
];

function requireProbe(condition, message) {
  if (!condition) throw new Error(message);
}

function pause(milliseconds) {
  return new Promise((resolvePause) => setTimeout(resolvePause, milliseconds));
}

async function eventually(check, message, timeoutMilliseconds = 12000) {
  const deadline = Date.now() + timeoutMilliseconds;
  while (Date.now() < deadline) {
    const value = await check();
    if (value) return value;
    await pause(50);
  }
  throw new Error(message);
}

function selectedChrome() {
  const candidates = [
    process.env.CHROME_BIN,
    '/usr/bin/google-chrome-stable',
    '/usr/bin/google-chrome',
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
  ].filter(Boolean);
  const executable = candidates.find((candidate) => existsSync(candidate));
  if (!executable) throw new Error('Chrome executable not found; set CHROME_BIN');
  return executable;
}

function preflightFlatAssets() {
  const svg = readFileSync(join(HERE, 'icons.svg'), 'utf8');
  const css = readFileSync(join(HERE, 'styles.css'), 'utf8');
  requireProbe(!/<(?:linearGradient|radialGradient|filter|mask|pattern|image|foreignObject|script|style)\b/i.test(svg),
    'icons.svg contains a rejected effect or embedded asset');
  requireProbe(!/(?:gradient|gloss|bevel|shadow)/i.test(svg),
    'icons.svg contains rejected dimensional-treatment metadata');
  requireProbe(!/(?:linear|radial|conic)-gradient\s*\(/i.test(css),
    'styles.css contains a gradient');
  requireProbe(!/(?:^|[;{])\s*(?:backdrop-)?filter\s*:/im.test(css),
    'styles.css contains a visual filter');
  requireProbe(!/(?:box|text)-shadow\s*:/i.test(css),
    'styles.css contains a shadow');
  requireProbe(/:focus-visible/.test(css), 'styles.css lacks visible keyboard focus treatment');
}

class DevToolsSession {
  constructor(webSocketUrl) {
    this.webSocketUrl = webSocketUrl;
    this.socket = null;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
  }

  async connect() {
    this.socket = new WebSocket(this.webSocketUrl);
    this.socket.addEventListener('message', async (event) => {
      let raw = event.data;
      if (typeof raw !== 'string') raw = Buffer.from(await raw.arrayBuffer()).toString('utf8');
      const message = JSON.parse(raw);
      if (Number.isInteger(message.id)) {
        const request = this.pending.get(message.id);
        if (!request) return;
        this.pending.delete(message.id);
        if (message.error) request.reject(new Error(`${request.method}: ${message.error.message}`));
        else request.resolve(message.result ?? {});
        return;
      }
      for (const listener of this.listeners.get(message.method) ?? []) listener(message.params ?? {});
    });
    this.socket.addEventListener('close', () => {
      for (const request of this.pending.values()) {
        request.reject(new Error(`DevTools connection closed during ${request.method}`));
      }
      this.pending.clear();
    });
    await new Promise((resolveOpen, rejectOpen) => {
      this.socket.addEventListener('open', resolveOpen, { once: true });
      this.socket.addEventListener('error', () => rejectOpen(new Error('DevTools WebSocket failed to open')), { once: true });
    });
  }

  on(method, listener) {
    const listeners = this.listeners.get(method) ?? [];
    listeners.push(listener);
    this.listeners.set(method, listeners);
  }

  command(method, params = {}) {
    const id = this.nextId;
    this.nextId += 1;
    return new Promise((resolveCommand, rejectCommand) => {
      this.pending.set(id, { resolve: resolveCommand, reject: rejectCommand, method });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }

  async evaluate(expression) {
    const response = await this.command('Runtime.evaluate', {
      expression,
      returnByValue: true,
      awaitPromise: true,
    });
    if (response.exceptionDetails) {
      throw new Error(response.exceptionDetails.exception?.description ?? response.exceptionDetails.text ?? 'Browser evaluation failed');
    }
    return response.result?.value;
  }

  close() {
    this.socket?.close();
  }
}

async function launchChrome() {
  const profile = mkdtempSync(join(tmpdir(), 'magrathea-workspace-v4-'));
  const stderr = [];
  const child = spawn(selectedChrome(), [
    '--headless=new',
    '--allow-file-access-from-files',
    '--disable-background-networking',
    '--disable-component-update',
    '--disable-default-apps',
    '--disable-dev-shm-usage',
    '--disable-extensions',
    '--disable-features=Translate,MediaRouter',
    '--disable-gpu',
    '--disable-sync',
    '--force-color-profile=srgb',
    '--force-device-scale-factor=1',
    '--hide-scrollbars',
    '--no-first-run',
    '--no-sandbox',
    '--remote-debugging-port=0',
    `--user-data-dir=${profile}`,
    'about:blank',
  ], { stdio: ['ignore', 'ignore', 'pipe'] });
  child.stderr.on('data', (chunk) => stderr.push(chunk.toString('utf8')));
  const portFile = join(profile, 'DevToolsActivePort');
  const portText = await eventually(
    () => existsSync(portFile) && readFileSync(portFile, 'utf8').trim(),
    `Chrome did not publish a debugging port. ${stderr.join('').slice(-1200)}`,
  );
  const [port] = portText.split(/\r?\n/);
  return {
    child,
    profile,
    port,
    async stop() {
      child.kill('SIGTERM');
      await Promise.race([
        new Promise((resolveExit) => child.once('exit', resolveExit)),
        pause(1600),
      ]);
      if (child.exitCode == null) child.kill('SIGKILL');
      rmSync(profile, { recursive: true, force: true });
    },
  };
}

function browserInspection(config) {
  const clean = (value) => (value ?? '').replace(/\s+/g, ' ').trim();
  const rectangle = (node) => {
    if (!node) return null;
    const value = node.getBoundingClientRect();
    return {
      top: value.top,
      right: value.right,
      bottom: value.bottom,
      left: value.left,
      width: value.width,
      height: value.height,
    };
  };
  const rendered = (node) => {
    const style = getComputedStyle(node);
    const bounds = node.getBoundingClientRect();
    return style.display !== 'none' && style.visibility !== 'hidden'
      && Number(style.opacity) !== 0 && bounds.width > 0 && bounds.height > 0;
  };
  const intersects = (left, right) => {
    const horizontal = Math.min(left.right, right.right) - Math.max(left.left, right.left);
    const vertical = Math.min(left.bottom, right.bottom) - Math.max(left.top, right.top);
    return horizontal > 0.75 && vertical > 0.75;
  };

  const actionNodes = [...document.querySelectorAll('a[href], button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]')]
    .filter(rendered);
  const actions = actionNodes.map((node) => {
    const bounds = rectangle(node);
    const labelNodes = [...node.querySelectorAll('[data-visible-label]')].filter(rendered);
    const labels = labelNodes.map((label) => ({ text: clean(label.innerText), bounds: rectangle(label) }));
    const computed = getComputedStyle(node);
    return {
      id: node.dataset.controlId ?? null,
      classification: node.dataset.controlClass ?? null,
      tag: node.tagName.toLowerCase(),
      text: clean(node.innerText),
      labels,
      bounds,
      overflowX: computed.overflowX,
      overflowY: computed.overflowY,
    };
  });

  const actionOverlaps = [];
  for (let leftIndex = 0; leftIndex < actions.length; leftIndex += 1) {
    for (let rightIndex = leftIndex + 1; rightIndex < actions.length; rightIndex += 1) {
      if (intersects(actions[leftIndex].bounds, actions[rightIndex].bounds)) {
        actionOverlaps.push([actions[leftIndex].id, actions[rightIndex].id]);
      }
    }
  }

  const siblingOverlaps = [];
  for (const parent of document.querySelectorAll('[data-probe-siblings]')) {
    const children = [...parent.children].filter(rendered).map((node) => ({
      label: node.dataset.controlId || node.className || node.tagName,
      bounds: rectangle(node),
    }));
    for (let leftIndex = 0; leftIndex < children.length; leftIndex += 1) {
      for (let rightIndex = leftIndex + 1; rightIndex < children.length; rightIndex += 1) {
        if (intersects(children[leftIndex].bounds, children[rightIndex].bounds)) {
          siblingOverlaps.push([children[leftIndex].label, children[rightIndex].label]);
        }
      }
    }
  }

  const blockedCenters = actions.map((action, index) => {
    const bounds = action.bounds;
    if (bounds.left < 0 || bounds.right > innerWidth || bounds.top < 0 || bounds.bottom > innerHeight) return null;
    const target = document.elementFromPoint((bounds.left + bounds.right) / 2, (bounds.top + bounds.bottom) / 2);
    const node = actionNodes[index];
    return target && (target === node || node.contains(target))
      ? null
      : { id: action.id, hit: target?.tagName ?? null };
  }).filter(Boolean);

  const clippedLabels = actions.flatMap((action) => action.labels.map((label) => {
    const inside = label.bounds.left >= action.bounds.left - 1
      && label.bounds.right <= action.bounds.right + 1
      && label.bounds.top >= action.bounds.top - 1
      && label.bounds.bottom <= action.bounds.bottom + 1;
    return inside && label.text ? null : { id: action.id, label };
  })).filter(Boolean);

  const plannedNodes = [...document.querySelectorAll('[data-planned-slot]')];
  const planned = plannedNodes.map((node) => {
    const interactive = node.querySelectorAll('a, button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]').length;
    const eventAttributes = [...node.querySelectorAll('*'), node]
      .flatMap((candidate) => [...candidate.attributes])
      .filter((attribute) => attribute.name.toLowerCase().startsWith('on'))
      .length;
    const status = clean(node.querySelector('.planned-label')?.innerText);
    const reason = clean(node.querySelector('small')?.innerText);
    return {
      id: node.dataset.controlId,
      tag: node.tagName.toLowerCase(),
      text: clean(node.innerText),
      status,
      reason,
      interactive,
      eventAttributes,
      cursor: getComputedStyle(node).cursor,
      inControlDeck: Boolean(node.closest('.control-deck')),
      inFactsSidebar: Boolean(node.closest('.facts-sidebar')),
      bounds: rectangle(node),
    };
  });

  const roadmapContainers = [...document.querySelectorAll('.planned-grid')].map((node) => {
    const note = node.previousElementSibling?.classList.contains('mobile-roadmap-note')
      ? node.previousElementSibling
      : null;
    return {
      clientWidth: node.clientWidth,
      scrollWidth: node.scrollWidth,
      overflowX: getComputedStyle(node).overflowX,
      noteText: clean(note?.innerText),
      noteRendered: Boolean(note && rendered(note)),
    };
  });

  const icons = [...document.querySelectorAll('svg.icon')].map((node) => {
    let geometry = { width: 0, height: 0 };
    try {
      const bounds = node.getBBox();
      geometry = { width: bounds.width, height: bounds.height };
    } catch {
      geometry = { width: 0, height: 0 };
    }
    const style = getComputedStyle(node);
    return {
      id: node.dataset.iconId,
      declaredSize: Number(node.dataset.iconSize),
      bounds: rectangle(node),
      geometry,
      filter: style.filter,
      backgroundImage: style.backgroundImage,
      boxShadow: style.boxShadow,
      useHref: node.querySelector('use')?.getAttribute('href') ?? null,
    };
  });

  const controlMarkers = [...document.querySelectorAll('[data-control-id]')].map((node) => node.dataset.controlId);
  const factValues = {};
  const facts = [];
  for (const node of document.querySelectorAll('[data-fact-key]')) {
    factValues[node.dataset.factKey] ??= [];
    factValues[node.dataset.factKey].push(node.dataset.factValue);
    facts.push({
      key: node.dataset.factKey,
      value: node.dataset.factValue,
      text: clean(node.innerText),
      rendered: rendered(node),
      bounds: rectangle(node),
      containerBounds: rectangle(node.parentElement),
    });
  }
  const rootEntries = [...document.querySelectorAll('[data-root-entry]')].map((node) => node.dataset.rootEntry);
  const fullVisibleText = clean(document.body.innerText);
  const objectIds = [...new Set(fullVisibleText.match(/\b[0-9a-f]{40}\b/g) ?? [])];
  const rootStyle = getComputedStyle(document.documentElement);
  const pageBackground = getComputedStyle(document.body).backgroundColor;

  const actionBand = rectangle(document.querySelector('.repository-action-band'));
  const workspace = rectangle(document.querySelector('#code-workspace'));
  const codeBrowser = rectangle(document.querySelector('.code-browser'));
  const factsSidebar = rectangle(document.querySelector('.facts-sidebar'));
  const collectionHero = document.querySelector('.collection-hero');
  const createControl = document.querySelector('[data-control-id="create-group-repository-action"]');
  const repositoryRows = document.querySelectorAll('.repository-row').length;

  document.activeElement?.blur?.();
  window.scrollTo(0, 0);

  return {
    config,
    readyState: document.readyState,
    title: document.title,
    viewport: { width: innerWidth, height: innerHeight },
    documentWidth: document.documentElement.scrollWidth,
    bodyWidth: document.body.scrollWidth,
    documentHeight: document.documentElement.scrollHeight,
    pageBackground,
    palette: {
      canvas: rootStyle.getPropertyValue('--canvas').trim(),
      accent: rootStyle.getPropertyValue('--accent').trim(),
      night: rootStyle.getPropertyValue('--night').trim(),
    },
    actions,
    actionOverlaps,
    siblingOverlaps,
    blockedCenters,
    clippedLabels,
    planned,
    roadmapContainers,
    icons,
    controlMarkers,
    factValues,
    facts,
    rootEntries,
    objectIds,
    fullVisibleText,
    layout: { actionBand, workspace, codeBrowser, factsSidebar },
    collection: {
      repositoryRows,
      createInsideHero: Boolean(collectionHero && createControl && collectionHero.contains(createControl)),
      disconnectedCreatePanelCount: document.querySelectorAll('.create-panel').length,
    },
  };
}

function validateInspection(result, run) {
  const prefix = `${run.page} ${run.width}x${run.height}`;
  requireProbe(result.readyState === 'complete', `${prefix}: document did not complete`);
  requireProbe(result.viewport.width === run.width && result.viewport.height === run.height,
    `${prefix}: viewport mismatch ${JSON.stringify(result.viewport)}`);
  requireProbe(result.palette.canvas === '#eef3ef', `${prefix}: wrong canvas palette token`);
  requireProbe(result.palette.accent === '#0c776e', `${prefix}: wrong accent palette token`);
  requireProbe(result.palette.night === '#08282d', `${prefix}: wrong night palette token`);
  requireProbe(result.documentWidth <= run.width && result.bodyWidth <= run.width,
    `${prefix}: unintended page overflow ${result.documentWidth}/${result.bodyWidth}`);
  requireProbe(result.actionOverlaps.length === 0,
    `${prefix}: active controls overlap ${JSON.stringify(result.actionOverlaps)}`);
  requireProbe(result.siblingOverlaps.length === 0,
    `${prefix}: designated layout siblings overlap ${JSON.stringify(result.siblingOverlaps)}`);
  requireProbe(result.blockedCenters.length === 0,
    `${prefix}: active control center is blocked ${JSON.stringify(result.blockedCenters)}`);
  requireProbe(result.clippedLabels.length === 0,
    `${prefix}: visible control label is clipped ${JSON.stringify(result.clippedLabels)}`);
  requireProbe(new Set(result.controlMarkers).size === result.controlMarkers.length,
    `${prefix}: duplicate control markers`);

  for (const action of result.actions) {
    requireProbe(action.id, `${prefix}: active element has no control ID`);
    requireProbe(['navigation', 'active-action', 'secondary-action'].includes(action.classification),
      `${prefix}: active element ${action.id} has wrong classification`);
    requireProbe(action.text && action.labels.some((label) => label.text),
      `${prefix}: unclear icon-only action ${action.id}`);
    if (run.mobile) {
      requireProbe(action.bounds.width >= 44 && action.bounds.height >= 44,
        `${prefix}: sub-44px mobile target ${action.id} (${action.bounds.width.toFixed(1)}x${action.bounds.height.toFixed(1)})`);
    }
  }

  requireProbe(result.planned.length === run.plannedCount,
    `${prefix}: planned slot count mismatch ${result.planned.length}`);
  for (const planned of result.planned) {
    requireProbe(planned.tag === 'li', `${prefix}: planned slot ${planned.id} is not a structural list item`);
    requireProbe(planned.interactive === 0 && planned.eventAttributes === 0,
      `${prefix}: planned slot ${planned.id} is active`);
    requireProbe(planned.status.toLowerCase() === 'planned', `${prefix}: planned slot ${planned.id} lacks visible status`);
    requireProbe(planned.reason, `${prefix}: planned slot ${planned.id} lacks a visible reason`);
    requireProbe(!/[#\d]/.test(planned.text), `${prefix}: planned slot ${planned.id} contains a number`);
    requireProbe(planned.cursor !== 'pointer', `${prefix}: planned slot ${planned.id} uses an active cursor`);
    requireProbe(planned.inControlDeck && !planned.inFactsSidebar,
      `${prefix}: planned slot ${planned.id} is outside its control zone`);
  }

  for (const icon of result.icons) {
    requireProbe([16, 20, 24].includes(icon.declaredSize),
      `${prefix}: icon ${icon.id} uses an unregistered size`);
    requireProbe(Math.abs(icon.bounds.width - icon.declaredSize) < 0.25
      && Math.abs(icon.bounds.height - icon.declaredSize) < 0.25,
    `${prefix}: icon ${icon.id} rendered at the wrong size`);
    requireProbe(icon.geometry.width > 0 && icon.geometry.height > 0,
      `${prefix}: icon ${icon.id} failed to render its sprite geometry`);
    requireProbe(icon.filter === 'none' && icon.backgroundImage === 'none' && icon.boxShadow === 'none',
      `${prefix}: icon ${icon.id} acquired a glossy/filter treatment`);
    requireProbe(icon.useHref === `./icons.svg#icon-${icon.id}`,
      `${prefix}: icon ${icon.id} source mismatch ${icon.useHref}`);
  }

  const routes = result.factValues['repository-route'] ?? [];
  requireProbe(routes.length > 0 && routes.every((value) => value === 'manticore/magrathea/git'),
    `${prefix}: wrong repository route`);
  requireProbe(result.objectIds.every((value) => value === COMMIT), `${prefix}: wrong captured object ID`);
  requireProbe(!result.fullVisibleText.includes('19603148-a46d-45fc-90dd-6ca40ac254cf'),
    `${prefix}: unnecessary technical repository ID is visible`);

  if (run.page === 'index.html') {
    requireProbe(JSON.stringify(result.rootEntries) === JSON.stringify(ROOT_ENTRIES),
      `${prefix}: wrong root entries or source order ${JSON.stringify(result.rootEntries)}`);
    const canonicalRefs = result.facts.filter((fact) => fact.key === 'ref');
    requireProbe(canonicalRefs.length === 2, `${prefix}: canonical ref fact count changed`);
    for (const ref of canonicalRefs) {
      requireProbe(ref.value === CANONICAL_REF && ref.text === CANONICAL_REF,
        `${prefix}: canonical ref was changed or shortened ${JSON.stringify(ref)}`);
      requireProbe(ref.rendered && ref.bounds.width > 0 && ref.bounds.height > 0,
        `${prefix}: canonical ref is not visibly rendered`);
      requireProbe(ref.containerBounds
        && ref.bounds.left >= ref.containerBounds.left - 1
        && ref.bounds.right <= ref.containerBounds.right + 1
        && ref.bounds.top >= ref.containerBounds.top - 1
        && ref.bounds.bottom <= ref.containerBounds.bottom + 1
        && ref.bounds.left >= -1
        && ref.bounds.right <= run.width + 1,
      `${prefix}: canonical ref is not legible within its fact container`);
    }
    requireProbe((result.factValues.commit ?? []).every((value) => value === COMMIT), `${prefix}: wrong commit`);
    requireProbe(JSON.stringify(result.factValues['commit-count']) === JSON.stringify(['2']), `${prefix}: wrong history fact`);
    requireProbe(JSON.stringify(result.factValues['pull-request-number']) === JSON.stringify(['42']), `${prefix}: wrong pull-request number`);
    requireProbe(JSON.stringify(result.factValues['pull-request-title']) === JSON.stringify(['Document forge navigation']),
      `${prefix}: wrong pull-request title`);
    requireProbe(JSON.stringify(result.factValues['pull-request-status']) === JSON.stringify(['OPEN']),
      `${prefix}: wrong pull-request status`);
    requireProbe(result.layout.actionBand && result.layout.workspace
      && result.layout.actionBand.bottom <= result.layout.workspace.top + 1,
    `${prefix}: action band does not remain above the primary work area`);
    requireProbe(result.planned.every((planned) => planned.bounds.top < result.layout.workspace.top),
      `${prefix}: a planned slot escaped below the stable control deck`);
    if (run.mobile) {
      requireProbe(result.layout.factsSidebar.top >= result.layout.codeBrowser.bottom - 1,
        `${prefix}: factual sidebar does not follow primary work on mobile`);
      requireProbe(result.roadmapContainers.length === 2, `${prefix}: expected two labelled planned roadmaps`);
      for (const roadmap of result.roadmapContainers) {
        requireProbe(roadmap.noteRendered && roadmap.noteText.startsWith('Planned roadmap:'),
          `${prefix}: planned overflow lacks a visible label`);
        requireProbe(roadmap.overflowX === 'auto' && roadmap.scrollWidth > roadmap.clientWidth,
          `${prefix}: planned mobile overflow is not deliberate ${JSON.stringify(roadmap)}`);
      }
    } else {
      requireProbe(result.layout.factsSidebar.left >= result.layout.codeBrowser.right - 1,
        `${prefix}: factual sidebar competes with the primary work area`);
      requireProbe(result.roadmapContainers.every((roadmap) => !roadmap.noteRendered && roadmap.scrollWidth <= roadmap.clientWidth + 1),
        `${prefix}: desktop planned capacity unexpectedly overflows`);
    }
  } else {
    requireProbe(result.collection.repositoryRows === 1, `${prefix}: collection rendered unapproved repositories`);
    requireProbe(result.collection.createInsideHero, `${prefix}: create affordance left the contextual header`);
    requireProbe(result.collection.disconnectedCreatePanelCount === 0, `${prefix}: disconnected Create panel returned`);
    requireProbe(result.roadmapContainers.length === 0, `${prefix}: unrelated repository roadmap leaked into collection`);
  }
}

function digest(buffer) {
  return createHash('sha256').update(buffer).digest('hex');
}

async function main() {
  preflightFlatAssets();
  mkdirSync(CAPTURE_DIR, { recursive: true });
  const chrome = await launchChrome();
  let session;
  const pageErrors = [];
  const loadErrors = [];
  const captures = [];
  try {
    const versionResponse = await fetch(`http://127.0.0.1:${chrome.port}/json/version`);
    requireProbe(versionResponse.ok, `Chrome version endpoint failed: ${versionResponse.status}`);
    const version = await versionResponse.json();
    console.log(`Chrome capture engine: ${version.Browser}`);

    const firstUrl = pathToFileURL(resolve(HERE, RUNS[0].page)).href;
    const targetResponse = await fetch(
      `http://127.0.0.1:${chrome.port}/json/new?${encodeURIComponent(firstUrl)}`,
      { method: 'PUT' },
    );
    requireProbe(targetResponse.ok, `Chrome target creation failed: ${targetResponse.status}`);
    const target = await targetResponse.json();
    session = new DevToolsSession(target.webSocketDebuggerUrl);
    await session.connect();
    session.on('Runtime.exceptionThrown', (params) => {
      pageErrors.push(params.exceptionDetails?.exception?.description ?? params.exceptionDetails?.text ?? 'runtime exception');
    });
    session.on('Log.entryAdded', (params) => {
      if (params.entry?.level === 'error') pageErrors.push(params.entry.text);
    });
    session.on('Network.loadingFailed', (params) => {
      if (!params.canceled) loadErrors.push(params.errorText ?? 'resource load failed');
    });
    await Promise.all([
      session.command('Page.enable'),
      session.command('Runtime.enable'),
      session.command('Log.enable'),
      session.command('Network.enable'),
    ]);

    for (const run of RUNS) {
      pageErrors.length = 0;
      loadErrors.length = 0;
      await session.command('Emulation.setDeviceMetricsOverride', {
        width: run.width,
        height: run.height,
        deviceScaleFactor: 1,
        mobile: run.mobile,
        screenWidth: run.width,
        screenHeight: run.height,
      });
      await session.command('Emulation.setTouchEmulationEnabled', {
        enabled: run.mobile,
        maxTouchPoints: run.mobile ? 5 : 1,
      });
      const url = pathToFileURL(resolve(HERE, run.page)).href;
      await session.command('Page.navigate', { url });
      await eventually(
        async () => session.evaluate('document.readyState === "complete" && document.styleSheets.length === 1'),
        `${run.page} ${run.width}x${run.height}: page did not finish loading`,
      );
      await session.evaluate('document.fonts?.ready ?? Promise.resolve()');
      await pause(120);
      const inspection = await session.evaluate(`(${browserInspection.toString()})(${JSON.stringify(run)})`);
      validateInspection(inspection, run);
      requireProbe(pageErrors.length === 0,
        `${run.page} ${run.width}x${run.height}: console errors ${JSON.stringify(pageErrors)}`);
      requireProbe(loadErrors.length === 0,
        `${run.page} ${run.width}x${run.height}: load failures ${JSON.stringify(loadErrors)}`);

      await session.evaluate('window.scrollTo(0, 0); document.activeElement?.blur?.()');
      const screenshot = await session.command('Page.captureScreenshot', {
        format: 'png',
        fromSurface: true,
        captureBeyondViewport: false,
        clip: { x: 0, y: 0, width: run.width, height: run.height, scale: 1 },
      });
      const bytes = Buffer.from(screenshot.data, 'base64');
      const capturePath = join(HERE, run.path);
      writeFileSync(capturePath, bytes);
      const sha256 = digest(bytes);
      captures.push({
        page: run.page,
        name: run.name,
        viewport: { width: run.width, height: run.height },
        path: run.path,
        sha256,
        bytes: bytes.length,
      });
      console.log(`PASS ${run.page} ${run.width}x${run.height}: document ${inspection.documentWidth}x${inspection.documentHeight}, `
        + `${inspection.actions.length} labelled active controls, ${inspection.planned.length} inert planned slots`);
    }

    const inventory = {
      schemaVersion: 1,
      proposal: {
        baselineId: BASELINE_ID,
        baselineSha256: BASELINE_SHA256,
        status: 'review-only',
      },
      captures,
    };
    writeFileSync(join(HERE, 'screenshot-inventory.json'), `${JSON.stringify(inventory, null, 2)}\n`, 'utf8');
    console.log('PASS browser capture probe: no unintended overflow, overlap, clipping, blocked controls, data drift, or active planned slots');
  } finally {
    session?.close();
    await chrome.stop();
  }
}

main().catch((failure) => {
  console.error(`FAIL: ${failure.message}`);
  process.exitCode = 1;
});
