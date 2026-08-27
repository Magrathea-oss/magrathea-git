#!/usr/bin/env node
/** Browser alignment, morphology, accessibility, truth, and capture probe for Repository Workspace V8. */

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
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const CAPTURE_DIR = join(HERE, 'captures');
const BASELINE_ID = 'BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1';
const BASELINE_SHA256 = '977dc02bfd8c723f253069493123d730f592f07373621f0c30595955e87fbffe';
const REFERENCE_ID = 'SRC-2026-08-27-015';
const REFERENCE_SHA256 = '96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a';
const POSITIONAL_PARENT = '514be5b36f95187af71d2029fb08bee8f27e25db';
const POSITIONAL_PARENT_TREE = '136827d5e73ca055868e25c37f43c1e676c52721';
const POSITIONAL_PARENT_PROPOSAL_TREE = '5a55c151684e76a7e4ec66357a30d628868bb672';
const APPROVED_BASE = 'b84a22febf50d57ee452c8f3ddc0b5d972577ab5';
const COMMIT = '91a23c964cfa832e77e648598177706663ded758';
const ROOT_ENTRIES = ['pom.xml', 'project.md', 'src'];
const CHROME_TERM_TIMEOUT_MILLISECONDS = 1600;
const CHROME_KILL_TIMEOUT_MILLISECONDS = 1600;
const PROFILE_REMOVE_MAX_RETRIES = 5;
const PROFILE_REMOVE_RETRY_DELAY_MILLISECONDS = 100;
const RETRYABLE_PROFILE_REMOVE_CODES = new Set(['EBUSY', 'EMFILE', 'ENFILE', 'ENOTEMPTY', 'EPERM']);
const PLANNED_TOOLBAR = [
  'planned-branch-selector',
  'planned-branches-destination',
  'planned-tags-destination',
  'planned-go-to-file',
  'planned-add-file',
  'planned-code',
];
const PLANNED_SIDEBAR = [
  'planned-releases',
  'planned-packages-artifacts',
  'planned-contributors',
  'planned-languages',
];
const TOOLBAR_WIDGETS = new Set(PLANNED_TOOLBAR);
const CODE_CONTROL_ID = 'planned-code';
const SOLID_PRIMARY_BACKGROUND = 'rgb(12, 119, 110)';
const WHITE_FOREGROUND = 'rgb(255, 255, 255)';
const CODE_WIDTH_PX = 97;
const GO_TO_FILE_PARENT_WIDTH_PX = 160;
const GO_TO_FILE_WIDTH_PX = 199;
const RECLAIMED_WIDTH_PX = 39;
const RUNS = [
  {
    page: 'index.html',
    name: 'reference',
    width: 1311,
    height: 790,
    mobile: false,
    path: 'captures/repository-code-reference-1311x790.png',
  },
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

const controlInventory = JSON.parse(readFileSync(join(HERE, 'control-inventory.json'), 'utf8'));
const geometryInventory = JSON.parse(readFileSync(join(HERE, 'widget-geometry-inventory.json'), 'utf8'));
const expectedControls = new Map(controlInventory.controls.map((item) => [item.controlId, item]));
const expectedGeometryGroups = new Map(geometryInventory.geometryGroups.map((item) => [item.groupId, item]));

function requireProbe(condition, message) {
  if (!condition) throw new Error(message);
}

function pause(milliseconds) {
  return new Promise((resolvePause) => setTimeout(resolvePause, milliseconds));
}

function chromeHasExited(child) {
  return child.exitCode !== null || child.signalCode !== null;
}

async function waitForChromeExit(child, timeoutMilliseconds) {
  if (chromeHasExited(child)) return true;
  return new Promise((resolveExit) => {
    let settled = false;
    let timer;
    const finish = (exited) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      child.removeListener('exit', onExit);
      resolveExit(exited);
    };
    const onExit = () => finish(true);
    child.once('exit', onExit);
    timer = setTimeout(() => finish(chromeHasExited(child)), timeoutMilliseconds);
    if (chromeHasExited(child)) finish(true);
  });
}

export async function removeChromeProfile(profile, {
  maxRetries = PROFILE_REMOVE_MAX_RETRIES,
  retryDelayMilliseconds = PROFILE_REMOVE_RETRY_DELAY_MILLISECONDS,
  remove = (target) => rmSync(target, { recursive: true, force: true }),
  wait = pause,
} = {}) {
  if (!Number.isInteger(maxRetries) || maxRetries < 0) {
    throw new TypeError('Chrome profile maxRetries must be a non-negative integer');
  }
  if (!Number.isFinite(retryDelayMilliseconds) || retryDelayMilliseconds < 0) {
    throw new TypeError('Chrome profile retry delay must be a non-negative number');
  }
  let retries = 0;
  while (true) {
    try {
      remove(profile);
      return;
    } catch (error) {
      if (!RETRYABLE_PROFILE_REMOVE_CODES.has(error?.code) || retries >= maxRetries) throw error;
      retries += 1;
      await wait(retryDelayMilliseconds * retries);
    }
  }
}

export async function stopChrome(child, profile, {
  termTimeoutMilliseconds = CHROME_TERM_TIMEOUT_MILLISECONDS,
  killTimeoutMilliseconds = CHROME_KILL_TIMEOUT_MILLISECONDS,
  waitForExit = waitForChromeExit,
  removeProfile = removeChromeProfile,
} = {}) {
  if (!chromeHasExited(child)) {
    child.kill('SIGTERM');
    const exitedAfterTerm = await waitForExit(child, termTimeoutMilliseconds);
    if (!exitedAfterTerm) {
      child.kill('SIGKILL');
      const exitedAfterKill = await waitForExit(child, killTimeoutMilliseconds);
      if (!exitedAfterKill) throw new Error('Chrome did not exit after SIGKILL');
    }
  }
  await removeProfile(profile);
}

export function combineFailures(primary, secondary, context) {
  if (!primary) return secondary;
  const primaryMessage = primary instanceof Error ? primary.message : String(primary);
  const secondaryMessage = secondary instanceof Error ? secondary.message : String(secondary);
  return new AggregateError([primary, secondary], `${primaryMessage}; ${context}: ${secondaryMessage}`);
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
  for (const token of [
    'github', 'octicon', 'ds4', 'antirez', 'deepseek', 'rocm', 'gguf', 'cuda/mmq',
    'watch 0', 'fork 0', 'star 0', 'refresh', 'clone / code', 'icon-clone',
  ]) {
    requireProbe(!rendered.includes(token), `rendered source contains rejected vendor/reference token: ${token}`);
  }
  requireProbe(!/<(?:img|picture|canvas|iframe|video|object|embed)\b/i.test(html),
    'index.html contains a rendered or embedded raster/media asset');
  requireProbe(!/<script\b/i.test(html), 'index.html contains runtime script');
  requireProbe(!/(?:linear|radial|conic)-gradient\s*\(/i.test(css), 'styles.css contains a gradient');
  requireProbe(!/(?:box|text)-shadow\s*:/i.test(css), 'styles.css contains a shadow');
  requireProbe(!/(?:^|[;{])\s*(?:backdrop-)?filter\s*:/im.test(css), 'styles.css contains a visual filter');
  requireProbe(!/border(?:-[a-z]+)?\s*:[^;{}]*\bdashed\b/i.test(css), 'styles.css contains a dashed border');
  requireProbe(!/text-transform\s*:\s*uppercase/i.test(css), 'styles.css contains uppercase transformation');
  requireProbe(!/letter-spacing\s*:/i.test(css), 'styles.css contains explicit letter tracking');
  requireProbe(!/url\s*\(/i.test(css), 'styles.css contains an external or embedded CSS asset');
  for (const rejectedColor of ['#f5f1e5', '#b7a36f', '#6b5220']) {
    requireProbe(!css.toLowerCase().includes(rejectedColor), `styles.css contains rejected planned-card color ${rejectedColor}`);
  }
  for (const requiredToken of ['#eef3ef', '#0c776e', '#08282d']) {
    requireProbe(css.toLowerCase().includes(requiredToken), `styles.css is missing Magrathea token ${requiredToken}`);
  }
  requireProbe(/\.control-shape--primary\s*\{[^}]*color\s*:\s*#ffffff\s*;[^}]*background\s*:\s*#0c776e\s*;[^}]*border-color\s*:\s*#0c776e\s*;/is.test(css),
    'styles.css lacks the exact solid Code surface colors');
  requireProbe(!/(?:planned-control--code|control-shape--primary)[^{,]*(?::hover|:active|:focus|\[aria-pressed)/i.test(css),
    'styles.css gives the inert Code silhouette an active-state selector');
  requireProbe(/:focus-visible/.test(css), 'styles.css lacks visible keyboard focus treatment');
  requireProbe((html.match(/Planned controls · swipe horizontally/g) ?? []).length === 1,
    'index.html must contain exactly one labelled planned overflow');
  requireProbe(!/<(?:linearGradient|radialGradient|filter|mask|pattern|image|foreignObject|script|style)\b/i.test(svg),
    'icons.svg contains a rejected effect or embedded asset');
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
  const profile = mkdtempSync(join(tmpdir(), 'magrathea-workspace-v8-'));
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
      await stopChrome(child, profile);
    },
  };
}

function browserInspection(run) {
  const clean = (value) => (value ?? '').replace(/\s+/g, ' ').trim();
  const pixels = (value) => Number.parseFloat(value) || 0;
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
  const edgeWidths = (style) => ({
    top: pixels(style.borderTopWidth),
    right: pixels(style.borderRightWidth),
    bottom: pixels(style.borderBottomWidth),
    left: pixels(style.borderLeftWidth),
  });
  const edgeStyles = (style) => ({
    top: style.borderTopStyle,
    right: style.borderRightStyle,
    bottom: style.borderBottomStyle,
    left: style.borderLeftStyle,
  });
  const radii = (style) => ({
    topLeft: pixels(style.borderTopLeftRadius),
    topRight: pixels(style.borderTopRightRadius),
    bottomRight: pixels(style.borderBottomRightRadius),
    bottomLeft: pixels(style.borderBottomLeftRadius),
  });

  const actionNodes = [...document.querySelectorAll('a[href], button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]')]
    .filter(rendered);
  const actions = actionNodes.map((node) => {
    const bounds = rectangle(node);
    const labels = [...node.querySelectorAll('[data-primary-label]')].filter(rendered).map((label) => ({
      text: clean(label.innerText),
      bounds: rectangle(label),
    }));
    return {
      id: node.dataset.controlId ?? null,
      classification: node.dataset.controlClass ?? null,
      category: node.dataset.widgetCategory ?? null,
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

  const controls = [...document.querySelectorAll('[data-control-id]')].map((node) => ({
    id: node.dataset.controlId,
    classification: node.dataset.controlClass,
    category: node.dataset.widgetCategory,
    primaryLabels: [...node.querySelectorAll('[data-primary-label]')].filter(rendered).map((label) => clean(label.innerText)),
    iconIds: [...node.querySelectorAll('svg[data-icon-id]')].map((icon) => icon.dataset.iconId),
    bounds: rectangle(node),
  }));

  const toolbarWidgets = [...document.querySelectorAll('.repository-toolbar [data-control-id]')].map((node) => {
    const surface = node.querySelector('[data-control-surface]');
    if (!surface) return null;
    const style = getComputedStyle(surface);
    const label = surface.querySelector('[data-primary-label]');
    const surfaceIcons = [...surface.querySelectorAll('svg[data-icon-id]')];
    const chevron = surface.querySelector('svg[data-icon-id="chevron"]');
    const surfaceBounds = rectangle(surface);
    const chevronBounds = rectangle(chevron);
    return {
      id: node.dataset.controlId,
      category: node.dataset.widgetCategory,
      classification: node.dataset.controlClass,
      targetBounds: rectangle(node),
      visibleBounds: surfaceBounds,
      primaryLabel: clean(label?.innerText),
      primaryLabelBounds: rectangle(label),
      primaryLabelColor: label ? getComputedStyle(label).color : null,
      iconIds: surfaceIcons.map((icon) => icon.dataset.iconId),
      iconColors: surfaceIcons.map((icon) => getComputedStyle(icon).color),
      chevronBounds,
      chevronRightInsetPx: chevronBounds ? surfaceBounds.right - chevronBounds.right : null,
      borderWidthsPx: edgeWidths(style),
      borderStyles: edgeStyles(style),
      borderColors: {
        top: style.borderTopColor,
        right: style.borderRightColor,
        bottom: style.borderBottomColor,
        left: style.borderLeftColor,
      },
      radiiPx: radii(style),
      paddingPx: {
        left: pixels(style.paddingLeft),
        right: pixels(style.paddingRight),
      },
      fontSizePx: pixels(style.fontSize),
      letterSpacingPx: style.letterSpacing === 'normal' ? 0 : pixels(style.letterSpacing),
      textTransform: style.textTransform,
      cursor: getComputedStyle(node).cursor,
      foregroundColor: style.color,
      backgroundColor: style.backgroundColor,
      backgroundImage: style.backgroundImage,
      boxShadow: style.boxShadow,
      filter: style.filter,
      splitBoundaryCount: node.querySelectorAll('[data-split-boundary], .split-boundary').length,
    };
  }).filter(Boolean);

  const widgetOverlaps = [];
  for (let leftIndex = 0; leftIndex < toolbarWidgets.length; leftIndex += 1) {
    for (let rightIndex = leftIndex + 1; rightIndex < toolbarWidgets.length; rightIndex += 1) {
      if (intersects(toolbarWidgets[leftIndex].visibleBounds, toolbarWidgets[rightIndex].visibleBounds)) {
        widgetOverlaps.push([toolbarWidgets[leftIndex].id, toolbarWidgets[rightIndex].id]);
      }
    }
  }

  const widgetLabelClipping = toolbarWidgets.map((widget) => {
    const label = widget.primaryLabelBounds;
    const surface = widget.visibleBounds;
    const inside = label && label.left >= surface.left - 1 && label.right <= surface.right + 1
      && label.top >= surface.top - 1 && label.bottom <= surface.bottom + 1;
    return inside && widget.primaryLabel ? null : { id: widget.id, label: widget.primaryLabel };
  }).filter(Boolean);

  const geometryGroups = [...document.querySelectorAll('[data-geometry-group]')].map((group) => {
    const members = [...group.querySelectorAll(':scope > [data-geometry-member]')].map((node) => {
      const surface = node.querySelector('[data-control-surface]');
      return { id: node.dataset.controlId, bounds: rectangle(surface) };
    });
    const gapsPx = members.slice(1).map((member, index) => member.bounds.left - members[index].bounds.right);
    return { groupId: group.dataset.geometryGroup, memberIds: members.map((item) => item.id), gapsPx };
  });

  const planned = [...document.querySelectorAll('[data-planned-location]')].map((node) => {
    const descendants = [...node.querySelectorAll('*'), node];
    const interactive = node.querySelectorAll('a, button, input, select, textarea, summary, [tabindex], [role="button"], [role="link"]').length;
    const events = descendants.flatMap((candidate) => [...candidate.attributes])
      .filter((attribute) => attribute.name.toLowerCase().startsWith('on')).length;
    const status = node.querySelector('.control-meta strong, .planned-status');
    const reason = node.querySelector('.planned-reason');
    const primary = node.querySelector('[data-primary-label]');
    const surface = node.querySelector('[data-control-surface]');
    const meta = node.querySelector('.control-meta');
    const statusBounds = rectangle(status);
    const reasonBounds = rectangle(reason);
    return {
      id: node.dataset.controlId,
      tagName: node.tagName.toLowerCase(),
      location: node.dataset.plannedLocation,
      category: node.dataset.widgetCategory,
      dataInteraction: node.dataset.interaction ?? null,
      ariaDisabled: node.getAttribute('aria-disabled'),
      ariaPressed: node.getAttribute('aria-pressed'),
      role: node.getAttribute('role'),
      tabIndexAttribute: node.getAttribute('tabindex'),
      text: clean(node.innerText),
      primaryLabel: clean(primary?.innerText),
      status: clean(status?.textContent),
      reason: clean(reason?.textContent),
      statusRendered: Boolean(status && rendered(status)),
      reasonRendered: Boolean(reason && rendered(reason)),
      statusBounds,
      reasonBounds,
      metaBounds: rectangle(meta),
      metaOverflowPx: meta ? Math.max(0, meta.scrollWidth - meta.clientWidth) : null,
      metaSingleLine: Boolean(statusBounds && reasonBounds
        && Math.abs(statusBounds.top - reasonBounds.top) <= 1
        && Math.abs(statusBounds.bottom - reasonBounds.bottom) <= 1),
      metaOverlap: Boolean(statusBounds && reasonBounds && intersects(statusBounds, reasonBounds)),
      metaInsidePrimaryLabel: Boolean(primary && (primary.contains(status) || primary.contains(reason))),
      interactive,
      events,
      cursor: getComputedStyle(node).cursor,
      backgroundColor: surface ? getComputedStyle(surface).backgroundColor : getComputedStyle(node).backgroundColor,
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

  const typographyOffenders = [...document.querySelectorAll('body *')].filter(rendered).map((node) => {
    const style = getComputedStyle(node);
    const spacing = style.letterSpacing === 'normal' ? 0 : pixels(style.letterSpacing);
    return style.textTransform !== 'none' || spacing > 0.1
      ? { node: node.dataset.controlId || classLabel(node), textTransform: style.textTransform, letterSpacingPx: spacing }
      : null;
  }).filter(Boolean);

  const dashedBorders = [...document.querySelectorAll('body *')].filter(rendered).map((node) => {
    const styles = edgeStyles(getComputedStyle(node));
    return Object.values(styles).includes('dashed') ? node.dataset.controlId || classLabel(node) : null;
  }).filter(Boolean);

  const factValues = {};
  for (const node of document.querySelectorAll('[data-fact-key]')) {
    factValues[node.dataset.factKey] ??= [];
    factValues[node.dataset.factKey].push(node.dataset.factValue);
  }
  const rootEntries = [...document.querySelectorAll('[data-root-entry]')].map((node) => node.dataset.rootEntry);
  const objectIds = [...new Set(clean(document.body.innerText).match(/\b[0-9a-f]{40}\b/g) ?? [])];

  const identity = rectangle(document.querySelector('.repository-identity'));
  const navigation = rectangle(document.querySelector('.workspace-navigation'));
  const workspaceGridNode = document.querySelector('.workspace-grid');
  const primaryNode = document.querySelector('.repository-primary');
  const toolbarNode = document.querySelector('.repository-toolbar');
  const codeBrowserNode = document.querySelector('.code-browser');
  const sidebarNode = document.querySelector('.repository-sidebar');
  const commitNode = document.querySelector('.commit-row');
  const fileListNode = document.querySelector('.file-list');
  const workspaceGrid = rectangle(workspaceGridNode);
  const primary = rectangle(primaryNode);
  const toolbar = rectangle(toolbarNode);
  const codeBrowser = rectangle(codeBrowserNode);
  const sidebar = rectangle(sidebarNode);
  const commitRow = rectangle(commitNode);
  const fileList = rectangle(fileListNode);
  const fileRows = [...document.querySelectorAll('.file-row')].map((node) => rectangle(node));
  const codeStyle = getComputedStyle(codeBrowserNode);
  const sidebarStyle = getComputedStyle(sidebarNode);
  const sections = [...sidebarNode.querySelectorAll('.sidebar-section')].map((node) => {
    const style = getComputedStyle(node);
    return { id: node.dataset.controlId, separatorBottomPx: pixels(style.borderBottomWidth) };
  });
  const combinedColumns = codeBrowser.width + sidebar.width;
  const plannedLabelNodes = [...document.querySelectorAll('.planned-overflow-label')].filter(rendered);
  const plannedScroll = document.querySelector('.planned-toolbar-scroll');
  const activeTargetWidths = actions.map((item) => item.bounds.width);
  const activeTargetHeights = actions.map((item) => item.bounds.height);
  const visibleToolbarBounds = toolbarWidgets.map((item) => item.visibleBounds);
  const toolbarTops = visibleToolbarBounds.map((item) => item.top);
  const toolbarBottoms = visibleToolbarBounds.map((item) => item.bottom);
  const codeWidget = toolbarWidgets.find((item) => item.id === 'planned-code');
  const addFileWidget = toolbarWidgets.find((item) => item.id === 'planned-add-file');
  const goToFileWidget = toolbarWidgets.find((item) => item.id === 'planned-go-to-file');
  const codePlanned = planned.find((item) => item.id === 'planned-code');
  const actionGroupBounds = rectangle(document.querySelector('.toolbar-action-group'));
  const toolbarReasonBounds = planned
    .filter((item) => item.location === 'toolbar')
    .map((item) => item.reasonBounds);
  const reasonBaselines = toolbarReasonBounds.map((bounds) => bounds.bottom);
  const rightmostToolbarEdge = Math.max(
    ...[...toolbarNode.querySelectorAll('*')].filter(rendered).map((node) => rectangle(node).right),
  );
  const range = (values) => Math.max(...values) - Math.min(...values);
  const codeButton = {
    controlId: codeWidget.id,
    tagName: codePlanned.tagName,
    dataInteraction: codePlanned.dataInteraction,
    ariaDisabled: codePlanned.ariaDisabled,
    ariaPressed: codePlanned.ariaPressed,
    role: codePlanned.role,
    tabIndexAttribute: codePlanned.tabIndexAttribute,
    interactiveDescendantCount: codePlanned.interactive,
    inlineEventCount: codePlanned.events,
    cursor: codeWidget.cursor,
    visibleBounds: codeWidget.visibleBounds,
    targetBounds: codeWidget.targetBounds,
    iconIds: codeWidget.iconIds,
    primaryLabel: codeWidget.primaryLabel,
    status: codePlanned.status,
    reason: codePlanned.reason,
    foregroundColor: codeWidget.foregroundColor,
    primaryLabelColor: codeWidget.primaryLabelColor,
    iconColors: codeWidget.iconColors,
    backgroundColor: codeWidget.backgroundColor,
    borderWidthsPx: codeWidget.borderWidthsPx,
    borderStyles: codeWidget.borderStyles,
    borderColors: codeWidget.borderColors,
    radiiPx: codeWidget.radiiPx,
    splitBoundaryCount: codeWidget.splitBoundaryCount,
    chevronRightInsetPx: codeWidget.chevronRightInsetPx,
    addFileGapPx: codeWidget.visibleBounds.left - addFileWidget.visibleBounds.right,
    goToFileWidthPx: goToFileWidget.visibleBounds.width,
    reclaimedWidthPx: goToFileWidget.visibleBounds.width - 160,
    trailingSpacerPx: actionGroupBounds.right - codeWidget.visibleBounds.right,
    fileRightEdgeDeltaPx: run.mobile ? null : Math.abs(codeWidget.visibleBounds.right - codeBrowser.right),
    metaSingleLine: codePlanned.metaSingleLine,
    metaOverlap: codePlanned.metaOverlap,
    metaOverflowPx: codePlanned.metaOverflowPx,
    metaInsidePrimaryLabel: codePlanned.metaInsidePrimaryLabel,
    statusBounds: codePlanned.statusBounds,
    reasonBounds: codePlanned.reasonBounds,
  };

  return {
    run,
    readyState: document.readyState,
    viewport: { width: innerWidth, height: innerHeight },
    documentWidth: document.documentElement.scrollWidth,
    bodyWidth: document.body.scrollWidth,
    actions,
    controls,
    toolbarWidgets,
    codeButton,
    geometryGroups,
    planned,
    icons,
    actionOverlaps,
    siblingOverlaps,
    widgetOverlaps,
    blockedCenters,
    clippedLabels,
    widgetLabelClipping,
    viewportEscapes,
    horizontalOverflowRegions,
    effects,
    typographyOffenders,
    dashedBorders,
    factValues,
    rootEntries,
    objectIds,
    plannedOverflow: {
      clientWidth: plannedScroll.clientWidth,
      scrollWidth: plannedScroll.scrollWidth,
      overflowX: getComputedStyle(plannedScroll).overflowX,
      renderedLabelCount: plannedLabelNodes.length,
      labelText: clean(plannedLabelNodes[0]?.textContent),
    },
    geometry: {
      identity,
      navigation,
      workspaceGrid,
      primary,
      toolbar,
      codeBrowser,
      sidebar,
      commitRow,
      fileList,
      fileRows,
      contentTopPx: codeBrowser.top,
      fileRowsTopPx: fileList.top,
      toolbarToContentGapPx: Math.abs(codeBrowser.top - toolbar.bottom),
      commitToRowsGapPx: Math.abs(fileList.top - commitRow.bottom),
      mainSidebarGapPx: run.mobile ? null : sidebar.left - codeBrowser.right,
      fileWidthRatio: run.mobile ? null : codeBrowser.width / combinedColumns,
      sidebarWidthRatio: run.mobile ? null : sidebar.width / combinedColumns,
      minimumActiveTargetWidthPx: Math.min(...activeTargetWidths),
      minimumActiveTargetHeightPx: Math.min(...activeTargetHeights),
      sidebarFollowsPrimaryContent: sidebar.top >= primary.bottom - 0.75,
      alignment: {
        workspaceGridBounds: workspaceGrid,
        primaryBounds: primary,
        toolbarBounds: toolbar,
        fileFrameBounds: codeBrowser,
        sidebarBounds: sidebar,
        toolbarFileLeftEdgeDeltaPx: Math.abs(toolbar.left - codeBrowser.left),
        toolbarFileRightEdgeDeltaPx: Math.abs(toolbar.right - codeBrowser.right),
        codeFileRightEdgeDeltaPx: run.mobile ? null : Math.abs(codeWidget.visibleBounds.right - codeBrowser.right),
        sidebarToolbarTopDeltaPx: run.mobile ? null : Math.abs(sidebar.top - toolbar.top),
        toolbarSidebarIntrusionPx: run.mobile ? null : Math.max(0, rightmostToolbarEdge - sidebar.left),
        silhouetteTopSpreadPx: run.mobile ? null : range(toolbarTops),
        silhouetteBottomSpreadPx: run.mobile ? null : range(toolbarBottoms),
        reasonBaselineSpreadPx: run.mobile ? null : range(reasonBaselines),
        reasonsOutsidePrimaryCount: run.mobile ? null : toolbarReasonBounds.filter(
          (bounds) => bounds.left < primary.left - 0.75 || bounds.right > primary.right + 0.75,
        ).length,
      },
      fileFrame: {
        borderWidthsPx: edgeWidths(codeStyle),
        radiiPx: radii(codeStyle),
        backgroundColor: codeStyle.backgroundColor,
        boxShadow: codeStyle.boxShadow,
        commitRowHeightPx: commitRow.height,
        fileRowHeightsPx: fileRows.map((item) => item.height),
        historyColumnCount: document.querySelectorAll('.file-row__history').length,
      },
      sidebarFrame: {
        borderWidthsPx: edgeWidths(sidebarStyle),
        radiiPx: radii(sidebarStyle),
        backgroundColor: sidebarStyle.backgroundColor,
        boxShadow: sidebarStyle.boxShadow,
        sections,
      },
    },
  };
}

function sameValues(actual, expected) {
  return actual.length === expected.length && actual.every((value, index) => value === expected[index]);
}

function between(value, minimum, maximum) {
  return value >= minimum - 0.01 && value <= maximum + 0.01;
}

function validateInspection(result, run) {
  const prefix = `${run.page} ${run.width}x${run.height}`;
  requireProbe(result.readyState === 'complete', `${prefix}: document did not complete`);
  requireProbe(result.viewport.width === run.width && result.viewport.height === run.height,
    `${prefix}: viewport mismatch ${JSON.stringify(result.viewport)}`);
  requireProbe(result.documentWidth <= run.width && result.bodyWidth <= run.width,
    `${prefix}: page overflow ${result.documentWidth}/${result.bodyWidth}`);
  for (const [label, values] of [
    ['active controls', result.actionOverlaps],
    ['designated siblings', result.siblingOverlaps],
    ['toolbar widgets', result.widgetOverlaps],
  ]) {
    requireProbe(values.length === 0, `${prefix}: ${label} overlap ${JSON.stringify(values)}`);
  }
  requireProbe(result.blockedCenters.length === 0,
    `${prefix}: active control center is blocked ${JSON.stringify(result.blockedCenters)}`);
  requireProbe(result.clippedLabels.length === 0,
    `${prefix}: active control label is clipped ${JSON.stringify(result.clippedLabels)}`);
  requireProbe(result.widgetLabelClipping.length === 0,
    `${prefix}: toolbar widget label is clipped ${JSON.stringify(result.widgetLabelClipping)}`);
  requireProbe(result.viewportEscapes.length === 0,
    `${prefix}: non-overflow content escapes viewport ${JSON.stringify(result.viewportEscapes)}`);
  requireProbe(result.effects.length === 0,
    `${prefix}: dimensional or image effect rendered ${JSON.stringify(result.effects)}`);
  requireProbe(result.typographyOffenders.length === 0,
    `${prefix}: uppercase transformation or positive tracking rendered ${JSON.stringify(result.typographyOffenders)}`);
  requireProbe(result.dashedBorders.length === 0,
    `${prefix}: dashed border rendered ${JSON.stringify(result.dashedBorders)}`);

  requireProbe(result.controls.length === expectedControls.size, `${prefix}: control count mismatch`);
  const observedControls = new Map(result.controls.map((item) => [item.id, item]));
  requireProbe(observedControls.size === result.controls.length, `${prefix}: duplicate control ID`);
  for (const [id, expected] of expectedControls) {
    const actual = observedControls.get(id);
    requireProbe(actual, `${prefix}: missing control ${id}`);
    requireProbe(actual.category === expected.widgetCategory,
      `${prefix}: widget category mismatch for ${id}: ${actual.category}`);
    requireProbe(actual.classification === expected.classification,
      `${prefix}: classification mismatch for ${id}`);
    requireProbe(actual.primaryLabels.includes(expected.primaryLabel),
      `${prefix}: primary label mismatch for ${id}: ${JSON.stringify(actual.primaryLabels)}`);
    requireProbe(sameValues(actual.iconIds, expected.iconIds),
      `${prefix}: icon inventory mismatch for ${id}: ${JSON.stringify(actual.iconIds)}`);
  }

  for (const action of result.actions) {
    requireProbe(action.id, `${prefix}: active element lacks a control ID`);
    requireProbe(action.classification === 'navigation',
      `${prefix}: active element ${action.id} has wrong classification`);
    requireProbe(action.text && action.labels.some((label) => label.text),
      `${prefix}: icon-only active control ${action.id}`);
    if (run.mobile) {
      requireProbe(action.bounds.width >= 44 && action.bounds.height >= 44,
        `${prefix}: active target below 44px ${action.id} (${action.bounds.width.toFixed(2)}x${action.bounds.height.toFixed(2)})`);
    }
  }

  requireProbe(result.planned.length === PLANNED_TOOLBAR.length + PLANNED_SIDEBAR.length,
    `${prefix}: planned item count mismatch`);
  const toolbarIds = result.planned.filter((item) => item.location === 'toolbar').map((item) => item.id);
  const sidebarIds = result.planned.filter((item) => item.location === 'sidebar').map((item) => item.id);
  requireProbe(sameValues(toolbarIds, PLANNED_TOOLBAR), `${prefix}: toolbar planned IDs mismatch`);
  requireProbe(sameValues(sidebarIds, PLANNED_SIDEBAR), `${prefix}: sidebar planned IDs mismatch`);
  for (const planned of result.planned) {
    const expected = expectedControls.get(planned.id);
    requireProbe(planned.interactive === 0 && planned.events === 0,
      `${prefix}: planned item ${planned.id} is interactive`);
    requireProbe(planned.dataInteraction === 'none' && planned.ariaDisabled === 'true',
      `${prefix}: planned item ${planned.id} lacks inert semantics`);
    requireProbe(planned.ariaPressed === null && planned.role === null && planned.tabIndexAttribute === null,
      `${prefix}: planned item ${planned.id} acquired active semantics`);
    requireProbe(planned.status === 'Planned' && planned.statusRendered,
      `${prefix}: planned item ${planned.id} lacks visible status`);
    requireProbe(planned.reason === expected.visibleReason && planned.reasonRendered,
      `${prefix}: planned item ${planned.id} reason mismatch`);
    requireProbe(planned.primaryLabel === expected.primaryLabel,
      `${prefix}: planned item ${planned.id} primary label mismatch`);
    requireProbe(!/[#\d]/.test(planned.text), `${prefix}: planned item ${planned.id} contains a number`);
    requireProbe(planned.cursor !== 'pointer', `${prefix}: planned item ${planned.id} uses an active cursor`);
    if (planned.location === 'toolbar' && planned.id !== CODE_CONTROL_ID) {
      requireProbe(planned.backgroundColor !== SOLID_PRIMARY_BACKGROUND,
        `${prefix}: non-Code planned toolbar item ${planned.id} falsely uses primary styling`);
    }
  }

  requireProbe(result.toolbarWidgets.length === TOOLBAR_WIDGETS.size, `${prefix}: toolbar widget count mismatch`);
  requireProbe(sameValues(result.toolbarWidgets.map((item) => item.id), PLANNED_TOOLBAR),
    `${prefix}: toolbar control order mismatch`);
  for (const widget of result.toolbarWidgets) {
    requireProbe(TOOLBAR_WIDGETS.has(widget.id), `${prefix}: unexpected toolbar widget ${widget.id}`);
    requireProbe(between(widget.visibleBounds.height, 30, 32),
      `${prefix}: ${widget.id} visible height outside 30–32px (${widget.visibleBounds.height.toFixed(2)})`);
    for (const [edge, width] of Object.entries(widget.borderWidthsPx)) {
      requireProbe(between(width, 0.75, 1.25), `${prefix}: ${widget.id} ${edge} border outside tolerance (${width})`);
    }
    for (const [corner, radius] of Object.entries(widget.radiiPx)) {
      requireProbe(between(radius, 4, 8), `${prefix}: ${widget.id} ${corner} radius outside tolerance (${radius})`);
    }
    requireProbe(between(widget.paddingPx.left, 6, 10) && between(widget.paddingPx.right, 6, 10),
      `${prefix}: ${widget.id} horizontal padding outside 6–10px`);
    requireProbe(between(widget.fontSizePx, 12, 14),
      `${prefix}: ${widget.id} font size outside 12–14px (${widget.fontSizePx})`);
    requireProbe(widget.textTransform === 'none' && widget.letterSpacingPx <= 0.1,
      `${prefix}: ${widget.id} uses uppercase transformation or tracking`);
    requireProbe(widget.backgroundImage === 'none' && widget.boxShadow === 'none' && widget.filter === 'none',
      `${prefix}: ${widget.id} uses a dimensional effect`);
    const expected = expectedControls.get(widget.id);
    const expectedCategory = geometryInventory.widgetCategories.find((item) => item.category === expected.widgetCategory);
    const expectedSplit = expectedCategory.surfaceContract.splitBoundary ? 1 : 0;
    requireProbe(widget.splitBoundaryCount === expectedSplit,
      `${prefix}: ${widget.id} split-boundary mismatch`);
  }

  const code = result.codeButton;
  requireProbe(code.controlId === CODE_CONTROL_ID && code.tagName === 'div',
    `${prefix}: Code silhouette identity or noninteractive element changed`);
  requireProbe(code.dataInteraction === 'none' && code.ariaDisabled === 'true'
    && code.ariaPressed === null && code.role === null && code.tabIndexAttribute === null,
  `${prefix}: Code silhouette acquired active semantics`);
  requireProbe(code.interactiveDescendantCount === 0 && code.inlineEventCount === 0 && code.cursor !== 'pointer',
    `${prefix}: Code silhouette became interactive`);
  requireProbe(code.primaryLabel === 'Code' && sameValues(code.iconIds, ['code', 'chevron']),
    `${prefix}: Code label/icon/chevron contract changed`);
  requireProbe(between(code.visibleBounds.width, 96, 98) && between(code.visibleBounds.height, 30, 32),
    `${prefix}: Code surface is not 96–98x30–32px (${code.visibleBounds.width}x${code.visibleBounds.height})`);
  requireProbe(Object.values(code.borderWidthsPx).every((value) => Math.abs(value - 1) <= 0.01)
    && Object.values(code.borderStyles).every((value) => value === 'solid'),
  `${prefix}: Code surface does not have an exact one-pixel solid border`);
  requireProbe(Object.values(code.radiiPx).every((value) => Math.abs(value - 6) <= 0.01),
    `${prefix}: Code surface does not have an exact six-pixel radius`);
  requireProbe(code.backgroundColor === SOLID_PRIMARY_BACKGROUND
    && code.foregroundColor === WHITE_FOREGROUND
    && code.primaryLabelColor === WHITE_FOREGROUND
    && code.iconColors.length === 2
    && code.iconColors.every((color) => color === WHITE_FOREGROUND),
  `${prefix}: Code surface colors are not exact solid primary with white foreground`);
  requireProbe(Object.values(code.borderColors).every((color) => color === SOLID_PRIMARY_BACKGROUND),
    `${prefix}: Code border does not use the exact primary color`);
  requireProbe(code.splitBoundaryCount === 0, `${prefix}: Code surface contains a split divider`);
  requireProbe(between(code.chevronRightInsetPx, 8.75, 9.25),
    `${prefix}: Code chevron is not right aligned (${code.chevronRightInsetPx})`);
  requireProbe(Math.abs(code.addFileGapPx - 8) <= 0.01,
    `${prefix}: Add file to Code gap is not exactly 8px (${code.addFileGapPx})`);
  requireProbe(code.trailingSpacerPx <= 0.01,
    `${prefix}: trailing toolbar spacer follows Code (${code.trailingSpacerPx})`);
  requireProbe(code.status === 'Planned' && code.reason === 'No link',
    `${prefix}: Code external status/reason changed`);
  requireProbe(code.metaSingleLine && !code.metaOverlap && code.metaOverflowPx <= 0.01
    && !code.metaInsidePrimaryLabel,
  `${prefix}: Code Planned/No link meta is wrapped, overlapping, clipped, or internal ${JSON.stringify({ singleLine: code.metaSingleLine, overlap: code.metaOverlap, overflowPx: code.metaOverflowPx, inside: code.metaInsidePrimaryLabel, status: code.statusBounds, reason: code.reasonBounds })}`);
  if (run.mobile) {
    requireProbe(code.goToFileWidthPx >= 154,
      `${prefix}: mobile Go to file width fell below the preserved minimum`);
  } else {
    requireProbe(Math.abs(code.visibleBounds.width - CODE_WIDTH_PX) <= 0.01,
      `${prefix}: desktop Code width is not the 97px target`);
    requireProbe(Math.abs(code.goToFileWidthPx - GO_TO_FILE_WIDTH_PX) <= 0.01
      && Math.abs(code.reclaimedWidthPx - RECLAIMED_WIDTH_PX) <= 0.01,
    `${prefix}: reclaimed width did not expand Go to file (${code.goToFileWidthPx}/${code.reclaimedWidthPx})`);
    requireProbe(code.fileRightEdgeDeltaPx <= 1,
      `${prefix}: Code/file-frame right-edge drift (${code.fileRightEdgeDeltaPx})`);
  }

  requireProbe(result.geometryGroups.length === expectedGeometryGroups.size, `${prefix}: geometry group count mismatch`);
  for (const group of result.geometryGroups) {
    const expected = expectedGeometryGroups.get(group.groupId);
    requireProbe(expected, `${prefix}: unexpected geometry group ${group.groupId}`);
    requireProbe(sameValues(group.memberIds, expected.memberControlIds),
      `${prefix}: geometry group members changed for ${group.groupId}`);
    for (const gap of group.gapsPx) {
      requireProbe(between(gap, 6, 10), `${prefix}: ${group.groupId} adjacent gap outside 6–10px (${gap})`);
    }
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
  requireProbe(sameValues(result.rootEntries, ROOT_ENTRIES), `${prefix}: file row order changed`);

  const geometry = result.geometry;
  requireProbe(geometry.toolbarToContentGapPx <= 1, `${prefix}: toolbar detached from content`);
  requireProbe(geometry.commitToRowsGapPx <= 1, `${prefix}: commit row detached from file rows`);
  requireProbe(geometry.fileFrame.historyColumnCount === 0, `${prefix}: fabricated file-history column found`);
  requireProbe(geometry.sidebarFrame.boxShadow === 'none', `${prefix}: sidebar acquired a shadow`);
  requireProbe(Object.values(geometry.sidebarFrame.borderWidthsPx).every((value) => value === 0),
    `${prefix}: sidebar became an attached frame`);
  requireProbe(Object.values(geometry.sidebarFrame.radiiPx).every((value) => value === 0),
    `${prefix}: sidebar became a rounded panel`);
  requireProbe(geometry.sidebarFrame.backgroundColor === 'rgba(0, 0, 0, 0)',
    `${prefix}: sidebar acquired an enclosing surface`);
  requireProbe(geometry.sidebarFrame.sections.every((item) => between(item.separatorBottomPx, 0.75, 1.25)),
    `${prefix}: sidebar section separator drift`);

  if (run.mobile) {
    requireProbe(geometry.minimumActiveTargetWidthPx >= 44 && geometry.minimumActiveTargetHeightPx >= 44,
      `${prefix}: minimum active target below 44px`);
    requireProbe(result.horizontalOverflowRegions.length === 1
      && result.horizontalOverflowRegions[0] === 'planned-toolbar-scroll',
    `${prefix}: planned toolbar must be the only overflow ${JSON.stringify(result.horizontalOverflowRegions)}`);
    requireProbe(result.plannedOverflow.scrollWidth > result.plannedOverflow.clientWidth
      && ['auto', 'scroll'].includes(result.plannedOverflow.overflowX),
    `${prefix}: planned toolbar is not a bounded horizontal overflow`);
    requireProbe(result.plannedOverflow.renderedLabelCount === 1
      && result.plannedOverflow.labelText === 'Planned controls · swipe horizontally',
    `${prefix}: mobile overflow label mismatch`);
    requireProbe(geometry.sidebarFollowsPrimaryContent, `${prefix}: sidebar does not follow primary content`);
    requireProbe(geometry.fileFrame.fileRowHeightsPx.every((height) => height >= 44),
      `${prefix}: mobile file-row target below 44px`);
  } else {
    const alignment = geometry.alignment;
    requireProbe(alignment.toolbarFileLeftEdgeDeltaPx <= 1,
      `${prefix}: toolbar/file left-edge drift (${alignment.toolbarFileLeftEdgeDeltaPx})`);
    requireProbe(alignment.toolbarFileRightEdgeDeltaPx <= 1,
      `${prefix}: full-width or right-edge toolbar drift (${alignment.toolbarFileRightEdgeDeltaPx})`);
    requireProbe(alignment.codeFileRightEdgeDeltaPx <= 1,
      `${prefix}: Code right-edge drift (${alignment.codeFileRightEdgeDeltaPx})`);
    requireProbe(alignment.sidebarToolbarTopDeltaPx <= 1,
      `${prefix}: sidebar starts late (${alignment.sidebarToolbarTopDeltaPx})`);
    requireProbe(alignment.toolbarSidebarIntrusionPx <= 0.01,
      `${prefix}: toolbar spills into sidebar (${alignment.toolbarSidebarIntrusionPx})`);
    requireProbe(alignment.silhouetteTopSpreadPx <= 1 && alignment.silhouetteBottomSpreadPx <= 1,
      `${prefix}: toolbar silhouettes are staggered (${alignment.silhouetteTopSpreadPx}/${alignment.silhouetteBottomSpreadPx})`);
    requireProbe(alignment.reasonBaselineSpreadPx <= 1,
      `${prefix}: planned reasons are staggered (${alignment.reasonBaselineSpreadPx})`);
    requireProbe(alignment.reasonsOutsidePrimaryCount === 0,
      `${prefix}: planned reason escapes primary column`);
    requireProbe(alignment.toolbarBounds.width < alignment.workspaceGridBounds.width,
      `${prefix}: full-width toolbar occupies the desktop workspace`);
    requireProbe(result.horizontalOverflowRegions.length === 0,
      `${prefix}: unexpected desktop overflow ${JSON.stringify(result.horizontalOverflowRegions)}`);
    requireProbe(result.plannedOverflow.renderedLabelCount === 0, `${prefix}: desktop overflow label is visible`);
    requireProbe(between(geometry.fileFrame.commitRowHeightPx, 44, 48),
      `${prefix}: commit row outside 44–48px (${geometry.fileFrame.commitRowHeightPx})`);
    requireProbe(geometry.fileFrame.fileRowHeightsPx.every((height) => between(height, 36, 40)),
      `${prefix}: file row outside 36–40px ${JSON.stringify(geometry.fileFrame.fileRowHeightsPx)}`);
    requireProbe(Object.values(geometry.fileFrame.borderWidthsPx).every((value) => between(value, 0.75, 1.25)),
      `${prefix}: file frame border outside one-pixel tolerance`);
    requireProbe(between(geometry.fileFrame.radiiPx.topLeft, 4, 8)
      && between(geometry.fileFrame.radiiPx.topRight, 4, 8),
    `${prefix}: file frame top radius outside tolerance`);
    requireProbe(between(geometry.mainSidebarGapPx, 20, 32),
      `${prefix}: main/sidebar separation outside 20–32px (${geometry.mainSidebarGapPx})`);
    requireProbe(between(geometry.fileWidthRatio, 0.72, 0.78),
      `${prefix}: primary width ratio outside bounds (${geometry.fileWidthRatio})`);
    requireProbe(between(geometry.sidebarWidthRatio, 0.22, 0.28),
      `${prefix}: sidebar width ratio outside bounds (${geometry.sidebarWidthRatio})`);
  }
}

function rounded(value) {
  return Math.round(value * 100) / 100;
}

function roundedRatio(value) {
  return Math.round(value * 10000) / 10000;
}

function roundRectangle(bounds) {
  return Object.fromEntries(Object.entries(bounds).map(([key, value]) => [key, rounded(value)]));
}

function roundObject(value) {
  if (Array.isArray(value)) return value.map(roundObject);
  if (value && typeof value === 'object') {
    return Object.fromEntries(Object.entries(value).map(([key, item]) => [key, roundObject(item)]));
  }
  return typeof value === 'number' ? rounded(value) : value;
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
      documentWidthPx: result.documentWidth,
      bodyWidthPx: result.bodyWidth,
      contentTopPx: rounded(geometry.contentTopPx),
      fileRowsTopPx: rounded(geometry.fileRowsTopPx),
      toolbarToContentGapPx: rounded(geometry.toolbarToContentGapPx),
      commitToRowsGapPx: rounded(geometry.commitToRowsGapPx),
      mainSidebarGapPx: geometry.mainSidebarGapPx == null ? null : rounded(geometry.mainSidebarGapPx),
      fileWidthRatio: geometry.fileWidthRatio == null ? null : roundedRatio(geometry.fileWidthRatio),
      sidebarWidthRatio: geometry.sidebarWidthRatio == null ? null : roundedRatio(geometry.sidebarWidthRatio),
      minimumActiveTargetWidthPx: rounded(geometry.minimumActiveTargetWidthPx),
      minimumActiveTargetHeightPx: rounded(geometry.minimumActiveTargetHeightPx),
      sidebarFollowsPrimaryContent: geometry.sidebarFollowsPrimaryContent,
      horizontalOverflowRegions: result.horizontalOverflowRegions,
      renderedOverflowLabelCount: result.plannedOverflow.renderedLabelCount,
      overflowLabel: result.plannedOverflow.labelText,
      overlapCounts: {
        actions: result.actionOverlaps.length,
        siblings: result.siblingOverlaps.length,
        toolbarWidgets: result.widgetOverlaps.length,
        blockedCenters: result.blockedCenters.length,
        clippedActionLabels: result.clippedLabels.length,
        clippedWidgetLabels: result.widgetLabelClipping.length,
        viewportEscapes: result.viewportEscapes.length,
      },
      alignment: roundObject(geometry.alignment),
      toolbarWidgets: result.toolbarWidgets.map((widget) => roundObject({
        controlId: widget.id,
        widgetCategory: widget.category,
        visibleBounds: roundRectangle(widget.visibleBounds),
        targetBounds: roundRectangle(widget.targetBounds),
        primaryLabel: widget.primaryLabel,
        primaryLabelColor: widget.primaryLabelColor,
        iconIds: widget.iconIds,
        iconColors: widget.iconColors,
        chevronRightInsetPx: widget.chevronRightInsetPx,
        borderWidthsPx: widget.borderWidthsPx,
        borderStyles: widget.borderStyles,
        borderColors: widget.borderColors,
        radiiPx: widget.radiiPx,
        paddingPx: widget.paddingPx,
        fontSizePx: widget.fontSizePx,
        letterSpacingPx: widget.letterSpacingPx,
        textTransform: widget.textTransform,
        splitBoundaryCount: widget.splitBoundaryCount,
        cursor: widget.cursor,
        foregroundColor: widget.foregroundColor,
        backgroundColor: widget.backgroundColor,
      })),
      codeButton: roundObject(result.codeButton),
      geometryGroups: result.geometryGroups.map((group) => roundObject(group)),
      fileFrame: roundObject(geometry.fileFrame),
      sidebarFrame: roundObject(geometry.sidebarFrame),
      plannedItems: result.planned.map((item) => ({
        controlId: item.id,
        tagName: item.tagName,
        location: item.location,
        widgetCategory: item.category,
        dataInteraction: item.dataInteraction,
        ariaDisabled: item.ariaDisabled,
        ariaPressed: item.ariaPressed,
        role: item.role,
        tabIndexAttribute: item.tabIndexAttribute,
        primaryLabel: item.primaryLabel,
        status: item.status,
        reason: item.reason,
        metaSingleLine: item.metaSingleLine,
        metaOverlap: item.metaOverlap,
        metaOverflowPx: item.metaOverflowPx,
        metaInsidePrimaryLabel: item.metaInsidePrimaryLabel,
        interactiveDescendantCount: item.interactive,
        inlineEventCount: item.events,
        cursor: item.cursor,
      })),
      exactFactValues: result.factValues,
    },
  };
}

async function main() {
  preflightAssets();
  requireProbe(controlInventory.proposal.baselineId === BASELINE_ID, 'control inventory baseline ID mismatch');
  requireProbe(controlInventory.proposal.baselineSha256 === BASELINE_SHA256, 'control inventory baseline hash mismatch');
  requireProbe(controlInventory.proposal.referenceSourceId === REFERENCE_ID, 'control inventory reference ID mismatch');
  requireProbe(controlInventory.proposal.referenceSha256 === REFERENCE_SHA256, 'control inventory reference hash mismatch');
  requireProbe(controlInventory.proposal.positionalParentCommit === POSITIONAL_PARENT, 'control inventory parent mismatch');
  requireProbe(controlInventory.proposal.positionalParentTree === POSITIONAL_PARENT_TREE, 'control inventory parent tree mismatch');
  requireProbe(controlInventory.proposal.positionalParentProposalTree === POSITIONAL_PARENT_PROPOSAL_TREE,
    'control inventory parent proposal tree mismatch');
  requireProbe(controlInventory.proposal.approvedBaseCommit === APPROVED_BASE, 'control inventory approved base mismatch');
  mkdirSync(CAPTURE_DIR, { recursive: true });
  const chrome = await launchChrome();
  let session;
  let failure;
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
      const widgetHeights = result.toolbarWidgets.map((item) => item.visibleBounds.height);
      if (run.mobile) {
        console.log(
          `PASS ${run.name} ${run.width}x${run.height}: visibleControls=${Math.min(...widgetHeights).toFixed(2)}–${Math.max(...widgetHeights).toFixed(2)}px; `
          + `code=${result.codeButton.visibleBounds.width.toFixed(2)}x${result.codeButton.visibleBounds.height.toFixed(2)}px; `
          + `minimumTarget=${geometry.minimumActiveTargetWidthPx.toFixed(2)}x${geometry.minimumActiveTargetHeightPx.toFixed(2)}px; `
          + `overflow=${JSON.stringify(result.horizontalOverflowRegions)}; sidebarAfterPrimary=${geometry.sidebarFollowsPrimaryContent}`,
        );
      } else {
        console.log(
          `PASS ${run.name} ${run.width}x${run.height}: controls=${Math.min(...widgetHeights).toFixed(2)}–${Math.max(...widgetHeights).toFixed(2)}px; `
          + `code=${result.codeButton.visibleBounds.width.toFixed(2)}x${result.codeButton.visibleBounds.height.toFixed(2)}px `
          + `${result.codeButton.backgroundColor}/${result.codeButton.foregroundColor}; addGap=${result.codeButton.addFileGapPx.toFixed(2)}px; `
          + `goToFile=${result.codeButton.goToFileWidthPx.toFixed(2)}px; commit=${geometry.fileFrame.commitRowHeightPx.toFixed(2)}px; `
          + `rows=${geometry.fileFrame.fileRowHeightsPx.map((item) => item.toFixed(2)).join('/')}; gap=${geometry.mainSidebarGapPx.toFixed(2)}px; `
          + `edges=${geometry.alignment.toolbarFileLeftEdgeDeltaPx.toFixed(2)}/${geometry.alignment.toolbarFileRightEdgeDeltaPx.toFixed(2)}/`
          + `${geometry.alignment.codeFileRightEdgeDeltaPx.toFixed(2)}px; sidebarTop=${geometry.alignment.sidebarToolbarTopDeltaPx.toFixed(2)}px; `
          + `spreads=${geometry.alignment.silhouetteTopSpreadPx.toFixed(2)}/${geometry.alignment.silhouetteBottomSpreadPx.toFixed(2)}/${geometry.alignment.reasonBaselineSpreadPx.toFixed(2)}px`,
        );
      }
    }

    const inventory = {
      schemaVersion: 4,
      proposal: {
        baselineId: BASELINE_ID,
        baselineSha256: BASELINE_SHA256,
        referenceSourceId: REFERENCE_ID,
        referenceSha256: REFERENCE_SHA256,
        positionalParentCommit: POSITIONAL_PARENT,
        positionalParentTree: POSITIONAL_PARENT_TREE,
        positionalParentProposalTree: POSITIONAL_PARENT_PROPOSAL_TREE,
        approvedBaseCommit: APPROVED_BASE,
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
    console.log(`GREEN browser Code fidelity, alignment, morphology, semantics, and capture probe passed with ${basename(chrome.executable)} ${version}`);
  } catch (error) {
    failure = error;
  }
  try {
    session?.close();
  } catch (error) {
    failure = combineFailures(failure, error, 'DevTools session cleanup failed');
  }
  try {
    await chrome.stop();
  } catch (error) {
    failure = combineFailures(failure, error, 'Chrome cleanup failed');
  }
  if (failure) throw failure;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch((error) => {
    console.error(`FAIL browser Code fidelity, alignment, morphology, semantics, and capture probe: ${error.message}`);
    process.exitCode = 1;
  });
}
