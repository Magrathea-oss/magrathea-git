#!/usr/bin/env node
/** Browser geometry, accessibility, proportion, and capture probe for Repository Workspace V5. */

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
import { basename, dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const CAPTURE_DIR = join(HERE, 'captures');
const BASELINE_ID = 'BL-REQWEB-V5-GITHUB-CODE-REFERENCE-v1';
const BASELINE_SHA256 = 'bbd2a988dfea066b4bfc59e634c3484065251745f4e3f0b3c7e06791a71fb14d';
const REFERENCE_ID = 'SRC-2026-08-27-015';
const REFERENCE_SHA256 = '96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a';
const COMMIT = '91a23c964cfa832e77e648598177706663ded758';
const ROOT_ENTRIES = ['pom.xml', 'project.md', 'src'];
const PLANNED_TOOLBAR = [
  'planned-branches-tags',
  'planned-go-to-file',
  'planned-add-file',
  'planned-clone-code',
];
const PLANNED_SIDEBAR = [
  'planned-releases',
  'planned-packages-artifacts',
  'planned-contributors',
  'planned-languages',
];
const RUNS = [
  {
    page: 'index.html',
    name: 'desktop',
    width: 1440,
    height: 900,
    mobile: false,
    path: 'captures/repository-code-desktop-1440x900.png',
  },
  {
    page: 'index.html',
    name: 'mobile',
    width: 390,
    height: 844,
    mobile: true,
    path: 'captures/repository-code-mobile-390x844.png',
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

function sha256(path) {
  return createHash('sha256').update(readFileSync(path)).digest('hex');
}

function preflightAssets() {
  const html = readFileSync(join(HERE, 'index.html'), 'utf8');
  const css = readFileSync(join(HERE, 'styles.css'), 'utf8');
  const svg = readFileSync(join(HERE, 'icons.svg'), 'utf8');
  const rendered = `${html}\n${css}\n${svg}`.toLowerCase();
  for (const token of ['github', 'octicon', 'ds4', 'antirez', 'deepseek', 'rocm', 'gguf', 'cuda/mmq']) {
    requireProbe(!rendered.includes(token), `rendered source contains rejected vendor/reference token: ${token}`);
  }
  requireProbe(!/<(?:img|picture|canvas|iframe|object|embed)\b/i.test(html),
    'index.html contains a rendered or embedded reference asset');
  requireProbe(!/(?:linear|radial|conic)-gradient\s*\(/i.test(css), 'styles.css contains a gradient');
  requireProbe(!/(?:box|text)-shadow\s*:/i.test(css), 'styles.css contains a shadow');
  requireProbe(!/(?:^|[;{])\s*(?:backdrop-)?filter\s*:/im.test(css), 'styles.css contains a visual filter');
  requireProbe(!/<(?:linearGradient|radialGradient|filter|mask|pattern|image|foreignObject|script|style)\b/i.test(svg),
    'icons.svg contains a rejected effect or embedded asset');
  requireProbe(/:focus-visible/.test(css), 'styles.css lacks visible keyboard focus treatment');
}

class DevToolsSession {
  constructor(webSocketUrl) {
    this.webSocketUrl = webSocketUrl;
    this.socket = null;
    this.nextId = 1;
    this.pending = new Map();
  }

  async connect() {
    this.socket = new WebSocket(this.webSocketUrl);
    this.socket.addEventListener('message', async (event) => {
      let raw = event.data;
      if (typeof raw !== 'string') raw = Buffer.from(await raw.arrayBuffer()).toString('utf8');
      const message = JSON.parse(raw);
      if (!Number.isInteger(message.id)) return;
      const request = this.pending.get(message.id);
      if (!request) return;
      this.pending.delete(message.id);
      if (message.error) request.reject(new Error(`${request.method}: ${message.error.message}`));
      else request.resolve(message.result ?? {});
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
  const profile = mkdtempSync(join(tmpdir(), 'magrathea-workspace-v5-'));
  const stderr = [];
  const executable = selectedChrome();
  const child = spawn(executable, [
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
    '--font-render-hinting=none',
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
    executable,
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

function browserInspection(run) {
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
  const classLabel = (node) => node.className && typeof node.className === 'string'
    ? node.className.split(/\s+/).filter(Boolean)[0]
    : node.tagName.toLowerCase();

  const actionNodes = [...document.querySelectorAll('a[href], button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]')]
    .filter(rendered);
  const actions = actionNodes.map((node) => {
    const bounds = rectangle(node);
    const labels = [...node.querySelectorAll('[data-visible-label]')].filter(rendered).map((label) => ({
      text: clean(label.innerText),
      bounds: rectangle(label),
    }));
    return {
      id: node.dataset.controlId ?? null,
      classification: node.dataset.controlClass ?? null,
      text: clean(node.innerText),
      labels,
      bounds,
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
      label: node.dataset.controlId || classLabel(node),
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
    return target && (target === node || node.contains(target)) ? null : { id: action.id, hit: target?.tagName ?? null };
  }).filter(Boolean);

  const clippedLabels = actions.flatMap((action) => action.labels.map((label) => {
    const inside = label.bounds.left >= action.bounds.left - 1
      && label.bounds.right <= action.bounds.right + 1
      && label.bounds.top >= action.bounds.top - 1
      && label.bounds.bottom <= action.bounds.bottom + 1;
    return inside && label.text ? null : { id: action.id, text: label.text };
  })).filter(Boolean);

  const viewportEscapes = [...document.querySelectorAll('body *')].filter(rendered).map((node) => {
    if (node.closest('.planned-toolbar-scroll')) return null;
    const bounds = rectangle(node);
    return bounds.left < -0.75 || bounds.right > innerWidth + 0.75
      ? { node: node.dataset.controlId || classLabel(node), bounds }
      : null;
  }).filter(Boolean);

  const horizontalOverflowRegions = [...document.querySelectorAll('body *')].filter((node) => {
    if (!rendered(node)) return false;
    const style = getComputedStyle(node);
    return ['auto', 'scroll'].includes(style.overflowX) && node.scrollWidth > node.clientWidth + 0.75;
  }).map((node) => classLabel(node));

  const effects = [...document.querySelectorAll('body *')].filter(rendered).map((node) => {
    const style = getComputedStyle(node);
    const invalid = style.boxShadow !== 'none'
      || style.textShadow !== 'none'
      || style.filter !== 'none'
      || style.backgroundImage !== 'none';
    return invalid ? {
      node: node.dataset.controlId || classLabel(node),
      boxShadow: style.boxShadow,
      textShadow: style.textShadow,
      filter: style.filter,
      backgroundImage: style.backgroundImage,
    } : null;
  }).filter(Boolean);

  const planned = [...document.querySelectorAll('[data-planned-slot]')].map((node) => {
    const descendants = [...node.querySelectorAll('*'), node];
    const interactive = node.querySelectorAll('a, button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]').length;
    const events = descendants.flatMap((candidate) => [...candidate.attributes])
      .filter((attribute) => attribute.name.toLowerCase().startsWith('on')).length;
    const badge = node.querySelector('.planned-badge');
    const reason = node.querySelector('.planned-reason');
    return {
      id: node.dataset.controlId,
      location: node.dataset.plannedSlot,
      text: clean(node.innerText),
      badge: clean(badge?.textContent),
      reason: clean(reason?.textContent),
      badgeRendered: Boolean(badge && rendered(badge)),
      reasonRendered: Boolean(reason && rendered(reason)),
      interactive,
      events,
      cursor: getComputedStyle(node).cursor,
      bounds: rectangle(node),
    };
  });

  const icons = [...document.querySelectorAll('svg.icon')].map((node) => ({
    id: node.dataset.iconId,
    declaredSize: Number(node.dataset.iconSize),
    bounds: rectangle(node),
    href: node.querySelector('use')?.getAttribute('href') ?? null,
    filter: getComputedStyle(node).filter,
  }));

  const factValues = {};
  for (const node of document.querySelectorAll('[data-fact-key]')) {
    factValues[node.dataset.factKey] ??= [];
    factValues[node.dataset.factKey].push(node.dataset.factValue);
  }
  const rootEntries = [...document.querySelectorAll('[data-root-entry]')].map((node) => node.dataset.rootEntry);
  const objectIds = [...new Set(clean(document.body.innerText).match(/\b[0-9a-f]{40}\b/g) ?? [])];

  const identity = rectangle(document.querySelector('.repository-identity'));
  const navigation = rectangle(document.querySelector('.workspace-navigation'));
  const toolbar = rectangle(document.querySelector('.repository-toolbar'));
  const content = rectangle(document.querySelector('.content-grid'));
  const codeBrowser = rectangle(document.querySelector('.code-browser'));
  const sidebar = rectangle(document.querySelector('.repository-sidebar'));
  const commitStrip = rectangle(document.querySelector('.commit-strip'));
  const fileList = rectangle(document.querySelector('.file-list'));
  const plannedLabel = document.querySelector('.planned-overflow-label');
  const plannedScroll = document.querySelector('.planned-toolbar-scroll');
  const plannedArea = planned.reduce((total, item) => total + item.bounds.width * item.bounds.height, 0);
  const contentArea = content.width * content.height;
  const combinedColumns = codeBrowser.width + sidebar.width;
  const minimumActiveTargetWidth = Math.min(...actions.map((item) => item.bounds.width));
  const minimumActiveTargetHeight = Math.min(...actions.map((item) => item.bounds.height));
  const largestPlannedToFileListArea = Math.max(...planned.map((item) => item.bounds.width * item.bounds.height))
    / (fileList.width * fileList.height);

  return {
    run,
    readyState: document.readyState,
    viewport: { width: innerWidth, height: innerHeight },
    documentWidth: document.documentElement.scrollWidth,
    bodyWidth: document.body.scrollWidth,
    actions,
    actionOverlaps,
    siblingOverlaps,
    blockedCenters,
    clippedLabels,
    viewportEscapes,
    horizontalOverflowRegions,
    effects,
    planned,
    icons,
    factValues,
    rootEntries,
    objectIds,
    plannedOverflow: {
      clientWidth: plannedScroll.clientWidth,
      scrollWidth: plannedScroll.scrollWidth,
      overflowX: getComputedStyle(plannedScroll).overflowX,
      labelText: clean(plannedLabel?.textContent),
      labelRendered: Boolean(plannedLabel && rendered(plannedLabel)),
    },
    geometry: {
      identity,
      navigation,
      toolbar,
      content,
      codeBrowser,
      sidebar,
      commitStrip,
      fileList,
      contentTopPx: content.top,
      fileRowsTopPx: fileList.top,
      identityHeightPx: identity.height,
      navigationHeightPx: navigation.height,
      toolbarHeightPx: toolbar.height,
      toolbarToContentGapPx: Math.abs(content.top - toolbar.bottom),
      commitToRowsGapPx: Math.abs(fileList.top - commitStrip.bottom),
      fileWidthRatio: run.mobile ? null : codeBrowser.width / combinedColumns,
      sidebarWidthRatio: run.mobile ? null : sidebar.width / combinedColumns,
      plannedToPrimaryAreaRatio: plannedArea / contentArea,
      largestPlannedToFileListArea,
      minimumActiveTargetWidthPx: minimumActiveTargetWidth,
      minimumActiveTargetHeightPx: minimumActiveTargetHeight,
      sidebarFollowsPrimaryContent: sidebar.top >= codeBrowser.bottom - 0.75,
    },
  };
}

function sameValues(actual, expected) {
  return actual.length === expected.length && actual.every((value) => expected.includes(value));
}

function validateInspection(result, run) {
  const prefix = `${run.page} ${run.width}x${run.height}`;
  requireProbe(result.readyState === 'complete', `${prefix}: document did not complete`);
  requireProbe(result.viewport.width === run.width && result.viewport.height === run.height,
    `${prefix}: viewport mismatch ${JSON.stringify(result.viewport)}`);
  requireProbe(result.documentWidth <= run.width && result.bodyWidth <= run.width,
    `${prefix}: page overflow ${result.documentWidth}/${result.bodyWidth}`);
  requireProbe(result.actionOverlaps.length === 0,
    `${prefix}: active controls overlap ${JSON.stringify(result.actionOverlaps)}`);
  requireProbe(result.siblingOverlaps.length === 0,
    `${prefix}: designated siblings overlap ${JSON.stringify(result.siblingOverlaps)}`);
  requireProbe(result.blockedCenters.length === 0,
    `${prefix}: active control center is blocked ${JSON.stringify(result.blockedCenters)}`);
  requireProbe(result.clippedLabels.length === 0,
    `${prefix}: active control label is clipped ${JSON.stringify(result.clippedLabels)}`);
  requireProbe(result.viewportEscapes.length === 0,
    `${prefix}: non-overflow content escapes viewport ${JSON.stringify(result.viewportEscapes)}`);
  requireProbe(result.effects.length === 0,
    `${prefix}: dimensional or image effect rendered ${JSON.stringify(result.effects)}`);

  for (const action of result.actions) {
    requireProbe(action.id, `${prefix}: active element lacks a control ID`);
    requireProbe(['navigation', 'active-action'].includes(action.classification),
      `${prefix}: active element ${action.id} has wrong classification`);
    requireProbe(action.text && action.labels.some((label) => label.text),
      `${prefix}: icon-only active control ${action.id}`);
    if (run.mobile) {
      requireProbe(action.bounds.width >= 44 && action.bounds.height >= 44,
        `${prefix}: active target below 44px ${action.id} (${action.bounds.width.toFixed(2)}x${action.bounds.height.toFixed(2)})`);
    }
  }

  requireProbe(result.planned.length === 8, `${prefix}: planned slot count mismatch`);
  const toolbarIds = result.planned.filter((item) => item.location === 'toolbar').map((item) => item.id);
  const sidebarIds = result.planned.filter((item) => item.location === 'sidebar').map((item) => item.id);
  requireProbe(sameValues(toolbarIds, PLANNED_TOOLBAR), `${prefix}: toolbar planned IDs mismatch`);
  requireProbe(sameValues(sidebarIds, PLANNED_SIDEBAR), `${prefix}: sidebar planned IDs mismatch`);
  for (const planned of result.planned) {
    requireProbe(planned.interactive === 0 && planned.events === 0,
      `${prefix}: planned slot ${planned.id} is interactive`);
    requireProbe(planned.badge === 'Planned' && planned.badgeRendered,
      `${prefix}: planned slot ${planned.id} lacks visible status ${JSON.stringify(planned)}`);
    requireProbe(planned.reason && planned.reasonRendered,
      `${prefix}: planned slot ${planned.id} lacks visible reason ${JSON.stringify(planned)}`);
    requireProbe(!/[#\d]/.test(planned.text), `${prefix}: planned slot ${planned.id} contains a number`);
    requireProbe(planned.cursor !== 'pointer', `${prefix}: planned slot ${planned.id} uses an active cursor`);
  }

  for (const icon of result.icons) {
    requireProbe([16, 20].includes(icon.declaredSize), `${prefix}: icon ${icon.id} uses unregistered size`);
    requireProbe(Math.abs(icon.bounds.width - icon.declaredSize) < 0.25
      && Math.abs(icon.bounds.height - icon.declaredSize) < 0.25,
    `${prefix}: icon ${icon.id} rendered at wrong size`);
    requireProbe(icon.href === `./icons.svg#icon-${icon.id}`, `${prefix}: icon ${icon.id} sprite source mismatch`);
    requireProbe(icon.filter === 'none', `${prefix}: icon ${icon.id} acquired a filter`);
  }

  const values = result.factValues;
  requireProbe(sameValues(values['repository-route'], ['manticore/magrathea/git', 'manticore/magrathea/git']),
    `${prefix}: repository route facts changed`);
  requireProbe(sameValues(values.ref, ['refs/heads/main', 'refs/heads/main']), `${prefix}: canonical ref changed`);
  requireProbe(sameValues(values['local-ref'], ['main']), `${prefix}: local ref changed`);
  requireProbe(sameValues(values.commit, [COMMIT]), `${prefix}: commit changed`);
  requireProbe(sameValues(values['root-entry'], ROOT_ENTRIES), `${prefix}: root entries changed`);
  requireProbe(sameValues(values['commit-count'], ['2']), `${prefix}: commit count changed`);
  requireProbe(sameValues(values['pull-request-number'], ['42']), `${prefix}: pull request number changed`);
  requireProbe(sameValues(values['pull-request-title'], ['Document forge navigation']), `${prefix}: pull request title changed`);
  requireProbe(sameValues(values['pull-request-status'], ['OPEN']), `${prefix}: pull request status changed`);
  requireProbe(result.objectIds.length === 1 && result.objectIds[0] === COMMIT, `${prefix}: object ID set changed`);
  requireProbe(result.rootEntries.join('|') === ROOT_ENTRIES.join('|'), `${prefix}: file row order changed`);

  const geometry = result.geometry;
  requireProbe(geometry.toolbarToContentGapPx <= 1, `${prefix}: toolbar detached from content`);
  requireProbe(geometry.commitToRowsGapPx <= 1, `${prefix}: commit strip detached from file rows`);
  requireProbe(geometry.plannedToPrimaryAreaRatio <= 0.55,
    `${prefix}: planned capacity dominates (${geometry.plannedToPrimaryAreaRatio.toFixed(4)})`);
  requireProbe(geometry.largestPlannedToFileListArea <= 0.35,
    `${prefix}: an individual planned block competes with the file list`);
  requireProbe(geometry.fileRowsTopPx <= (run.mobile ? 390 : 305),
    `${prefix}: file rows begin too low (${geometry.fileRowsTopPx.toFixed(2)}px)`);

  if (run.mobile) {
    requireProbe(geometry.minimumActiveTargetWidthPx >= 44 && geometry.minimumActiveTargetHeightPx >= 44,
      `${prefix}: minimum active target below 44px`);
    requireProbe(result.horizontalOverflowRegions.length === 1
      && result.horizontalOverflowRegions[0] === 'planned-toolbar-scroll',
    `${prefix}: planned toolbar must be the only overflow ${JSON.stringify(result.horizontalOverflowRegions)}`);
    requireProbe(result.plannedOverflow.scrollWidth > result.plannedOverflow.clientWidth
      && ['auto', 'scroll'].includes(result.plannedOverflow.overflowX),
    `${prefix}: planned toolbar is not a bounded horizontal overflow`);
    requireProbe(result.plannedOverflow.labelRendered
      && result.plannedOverflow.labelText.includes('Planned toolbar capacity'),
    `${prefix}: planned toolbar overflow lacks a visible label`);
    requireProbe(geometry.sidebarFollowsPrimaryContent, `${prefix}: sidebar does not follow primary content`);
  } else {
    requireProbe(geometry.contentTopPx <= 230, `${prefix}: excessive top stack (${geometry.contentTopPx.toFixed(2)}px)`);
    requireProbe(geometry.identityHeightPx <= 58, `${prefix}: identity became a hero`);
    requireProbe(geometry.navigationHeightPx <= 50, `${prefix}: navigation too tall`);
    requireProbe(geometry.toolbarHeightPx <= 84, `${prefix}: toolbar too tall`);
    requireProbe(geometry.fileWidthRatio >= 0.70 && geometry.fileWidthRatio <= 0.78,
      `${prefix}: primary width ratio outside bounds (${geometry.fileWidthRatio.toFixed(4)})`);
    requireProbe(geometry.sidebarWidthRatio >= 0.22 && geometry.sidebarWidthRatio <= 0.30,
      `${prefix}: sidebar width ratio outside bounds (${geometry.sidebarWidthRatio.toFixed(4)})`);
    requireProbe(result.horizontalOverflowRegions.length === 0,
      `${prefix}: unexpected desktop overflow ${JSON.stringify(result.horizontalOverflowRegions)}`);
    requireProbe(result.plannedOverflow.scrollWidth <= result.plannedOverflow.clientWidth + 0.75,
      `${prefix}: desktop planned toolbar overflows`);
  }
}

function rounded(value) {
  return Math.round(value * 100) / 100;
}

function inventoryCapture(run, result, capturePath) {
  const geometry = result.geometry;
  return {
    page: run.page,
    name: run.name,
    width: run.width,
    height: run.height,
    path: run.path,
    sha256: sha256(capturePath),
    metrics: {
      contentTopPx: rounded(geometry.contentTopPx),
      fileRowsTopPx: rounded(geometry.fileRowsTopPx),
      identityHeightPx: rounded(geometry.identityHeightPx),
      navigationHeightPx: rounded(geometry.navigationHeightPx),
      toolbarHeightPx: rounded(geometry.toolbarHeightPx),
      toolbarToContentGapPx: rounded(geometry.toolbarToContentGapPx),
      commitToRowsGapPx: rounded(geometry.commitToRowsGapPx),
      fileWidthRatio: geometry.fileWidthRatio == null ? null : rounded(geometry.fileWidthRatio),
      sidebarWidthRatio: geometry.sidebarWidthRatio == null ? null : rounded(geometry.sidebarWidthRatio),
      plannedToPrimaryAreaRatio: rounded(geometry.plannedToPrimaryAreaRatio),
      minimumActiveTargetWidthPx: rounded(geometry.minimumActiveTargetWidthPx),
      minimumActiveTargetHeightPx: rounded(geometry.minimumActiveTargetHeightPx),
      documentWidthPx: result.documentWidth,
      bodyWidthPx: result.bodyWidth,
      horizontalOverflowRegions: result.horizontalOverflowRegions,
      sidebarFollowsPrimaryContent: geometry.sidebarFollowsPrimaryContent,
    },
  };
}

async function main() {
  preflightAssets();
  mkdirSync(CAPTURE_DIR, { recursive: true });
  const chrome = await launchChrome();
  let session;
  try {
    const targets = await eventually(async () => {
      const response = await fetch(`http://127.0.0.1:${chrome.port}/json/list`);
      if (!response.ok) return null;
      const values = await response.json();
      return values.find((item) => item.type === 'page' && item.webSocketDebuggerUrl) ? values : null;
    }, 'Chrome did not expose a page target');
    const target = targets.find((item) => item.type === 'page' && item.webSocketDebuggerUrl);
    session = new DevToolsSession(target.webSocketDebuggerUrl);
    await session.connect();
    await session.command('Page.enable');
    await session.command('Runtime.enable');
    const versionResult = await session.command('Browser.getVersion');
    const version = String(versionResult.product ?? '').replace(/^Chrome\//, '');
    requireProbe(version, 'Chrome version provenance missing');

    const captures = [];
    for (const run of RUNS) {
      await session.command('Emulation.setDeviceMetricsOverride', {
        width: run.width,
        height: run.height,
        deviceScaleFactor: 1,
        mobile: run.mobile,
        screenWidth: run.width,
        screenHeight: run.height,
      });
      const url = pathToFileURL(join(HERE, run.page)).href;
      await session.command('Page.navigate', { url });
      await eventually(
        () => session.evaluate('document.readyState === "complete"'),
        `${run.name}: document did not complete`,
      );
      await session.evaluate('document.fonts && document.fonts.ready ? document.fonts.ready.then(() => true) : true');
      await pause(180);
      const result = await session.evaluate(`(${browserInspection.toString()})(${JSON.stringify(run)})`);
      validateInspection(result, run);
      await session.evaluate('window.scrollTo(0, 0); true');
      const screenshot = await session.command('Page.captureScreenshot', {
        format: 'png',
        fromSurface: true,
        captureBeyondViewport: false,
      });
      const capturePath = join(HERE, run.path);
      writeFileSync(capturePath, Buffer.from(screenshot.data, 'base64'));
      captures.push(inventoryCapture(run, result, capturePath));
      const geometry = result.geometry;
      if (run.mobile) {
        console.log(
          `PASS ${run.name} ${run.width}x${run.height}: rowsTop=${geometry.fileRowsTopPx.toFixed(2)}px; `
          + `minimumTarget=${geometry.minimumActiveTargetWidthPx.toFixed(2)}x${geometry.minimumActiveTargetHeightPx.toFixed(2)}px; `
          + `overflow=${JSON.stringify(result.horizontalOverflowRegions)}; sidebarAfterPrimary=${geometry.sidebarFollowsPrimaryContent}`,
        );
      } else {
        console.log(
          `PASS ${run.name} ${run.width}x${run.height}: contentTop=${geometry.contentTopPx.toFixed(2)}px; `
          + `rowsTop=${geometry.fileRowsTopPx.toFixed(2)}px; primary=${geometry.fileWidthRatio.toFixed(4)}; `
          + `sidebar=${geometry.sidebarWidthRatio.toFixed(4)}; toolbarGap=${geometry.toolbarToContentGapPx.toFixed(2)}px; `
          + `commitGap=${geometry.commitToRowsGapPx.toFixed(2)}px`,
        );
      }
    }

    const inventory = {
      schemaVersion: 1,
      proposal: {
        baselineId: BASELINE_ID,
        baselineSha256: BASELINE_SHA256,
        referenceSourceId: REFERENCE_ID,
        referenceSha256: REFERENCE_SHA256,
        status: 'review-only',
      },
      browser: {
        engine: 'Chrome',
        version,
        deviceScaleFactor: 1,
      },
      captures,
    };
    writeFileSync(join(HERE, 'screenshot-inventory.json'), `${JSON.stringify(inventory, null, 2)}\n`);
    console.log(`PASS captures: ${captures.map((item) => `${item.path} ${item.sha256}`).join('; ')}`);
    console.log(`GREEN browser/proportion probe passed with ${basename(chrome.executable)} ${version}`);
  } finally {
    session?.close();
    await chrome.stop();
  }
}

main().catch((error) => {
  console.error(`FAIL browser/proportion probe: ${error.message}`);
  process.exitCode = 1;
});
