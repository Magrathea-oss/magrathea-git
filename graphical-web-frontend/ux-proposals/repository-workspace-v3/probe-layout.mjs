#!/usr/bin/env node
/** Dependency-free Chrome DevTools Protocol probes for the static V3 proposal. */

import { spawn } from 'node:child_process';
import {
  existsSync,
  mkdtempSync,
  readFileSync,
  rmSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const INDEX_URL = pathToFileURL(resolve(HERE, 'index.html')).href;
const VIEWPORTS = [
  { name: 'desktop', width: 1440, height: 900, mobile: false },
  { name: 'mobile', width: 390, height: 844, mobile: true },
];

function requireProbe(condition, message) {
  if (!condition) throw new Error(message);
}

function delay(milliseconds) {
  return new Promise((resolveDelay) => setTimeout(resolveDelay, milliseconds));
}

async function waitFor(predicate, message, timeout = 10000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    const value = await predicate();
    if (value) return value;
    await delay(50);
  }
  throw new Error(message);
}

class CdpConnection {
  constructor(url) {
    this.url = url;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
    this.socket = null;
  }

  async open() {
    this.socket = new WebSocket(this.url);
    this.socket.addEventListener('message', async (event) => {
      let raw = event.data;
      if (typeof raw !== 'string') {
        raw = Buffer.from(await raw.arrayBuffer()).toString('utf8');
      }
      const message = JSON.parse(raw);
      if (typeof message.id === 'number') {
        const pending = this.pending.get(message.id);
        if (!pending) return;
        this.pending.delete(message.id);
        if (message.error) pending.reject(new Error(`${pending.method}: ${message.error.message}`));
        else pending.resolve(message.result ?? {});
        return;
      }
      const handlers = this.listeners.get(message.method) ?? [];
      handlers.forEach((handler) => handler(message.params ?? {}));
    });
    this.socket.addEventListener('close', () => {
      for (const pending of this.pending.values()) {
        pending.reject(new Error(`CDP connection closed while awaiting ${pending.method}`));
      }
      this.pending.clear();
    });
    await new Promise((resolveOpen, rejectOpen) => {
      this.socket.addEventListener('open', resolveOpen, { once: true });
      this.socket.addEventListener('error', () => rejectOpen(new Error('CDP WebSocket failed to open')), { once: true });
    });
  }

  on(method, handler) {
    const handlers = this.listeners.get(method) ?? [];
    handlers.push(handler);
    this.listeners.set(method, handlers);
  }

  send(method, params = {}) {
    const id = this.nextId++;
    return new Promise((resolveCommand, rejectCommand) => {
      this.pending.set(id, { resolve: resolveCommand, reject: rejectCommand, method });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }

  async evaluate(expression) {
    const result = await this.send('Runtime.evaluate', {
      expression,
      returnByValue: true,
      awaitPromise: true,
    });
    if (result.exceptionDetails) {
      throw new Error(result.exceptionDetails.text ?? 'Runtime.evaluate failed');
    }
    return result.result?.value;
  }

  close() {
    this.socket?.close();
  }
}

function chromeExecutable() {
  const candidates = [
    process.env.CHROME_BIN,
    '/usr/bin/google-chrome-stable',
    '/usr/bin/google-chrome',
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
  ].filter(Boolean);
  const selected = candidates.find((candidate) => existsSync(candidate));
  if (!selected) throw new Error('Chrome executable was not found; set CHROME_BIN');
  return selected;
}

async function launchChrome() {
  const profile = mkdtempSync(join(tmpdir(), 'magrathea-v3-chrome-'));
  const stderr = [];
  const child = spawn(chromeExecutable(), [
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
  const activePortPath = join(profile, 'DevToolsActivePort');
  const activePort = await waitFor(
    () => existsSync(activePortPath) && readFileSync(activePortPath, 'utf8').trim(),
    `Chrome did not expose DevToolsActivePort. ${stderr.join('').slice(-1000)}`,
  );
  const [port] = activePort.split(/\r?\n/);
  return {
    child,
    profile,
    port,
    async close() {
      child.kill('SIGTERM');
      await Promise.race([
        new Promise((resolveExit) => child.once('exit', resolveExit)),
        delay(1500),
      ]);
      if (child.exitCode == null) child.kill('SIGKILL');
      rmSync(profile, { recursive: true, force: true });
    },
  };
}

function probeExpression(viewport) {
  return `(() => {
    const viewport = ${JSON.stringify(viewport)};
    const rect = (selector) => {
      const node = document.querySelector(selector);
      if (!node) return null;
      const value = node.getBoundingClientRect();
      return { top: value.top, right: value.right, bottom: value.bottom, left: value.left,
        width: value.width, height: value.height };
    };
    const isRendered = (node) => {
      const style = getComputedStyle(node);
      const value = node.getBoundingClientRect();
      return style.display !== 'none' && style.visibility !== 'hidden'
        && Number(style.opacity) !== 0 && value.width > 0 && value.height > 0;
    };
    const controls = [...document.querySelectorAll('a[href], button')].filter(isRendered);
    const controlMetrics = controls.map((node) => {
      const value = node.getBoundingClientRect();
      return {
        label: node.getAttribute('aria-label') || node.innerText.trim().replace(/\\s+/g, ' '),
        tag: node.tagName.toLowerCase(),
        top: value.top,
        left: value.left,
        right: value.right,
        bottom: value.bottom,
        width: value.width,
        height: value.height,
      };
    });
    const overlaps = [];
    for (let leftIndex = 0; leftIndex < controlMetrics.length; leftIndex += 1) {
      for (let rightIndex = leftIndex + 1; rightIndex < controlMetrics.length; rightIndex += 1) {
        const left = controlMetrics[leftIndex];
        const right = controlMetrics[rightIndex];
        const horizontal = Math.min(left.right, right.right) - Math.max(left.left, right.left);
        const vertical = Math.min(left.bottom, right.bottom) - Math.max(left.top, right.top);
        if (horizontal > 1 && vertical > 1) overlaps.push([left.label, right.label]);
      }
    }
    const viewportBlockers = controlMetrics
      .filter((metric) => metric.top >= 0 && metric.bottom <= innerHeight && metric.left >= 0 && metric.right <= innerWidth)
      .map((metric) => {
        const x = (metric.left + metric.right) / 2;
        const y = (metric.top + metric.bottom) / 2;
        const hit = document.elementFromPoint(x, y);
        const control = controls.find((node) => {
          const value = node.getBoundingClientRect();
          return Math.abs(value.left - metric.left) < 0.25 && Math.abs(value.top - metric.top) < 0.25;
        });
        return control && hit && (hit === control || control.contains(hit))
          ? null
          : { label: metric.label, hit: hit?.tagName ?? null };
      })
      .filter(Boolean);
    const focusVisibleRule = [...document.styleSheets].some((sheet) => {
      try { return [...sheet.cssRules].some((rule) => rule.cssText.includes(':focus-visible')); }
      catch { return false; }
    });
    const widgetIds = [...document.querySelectorAll('[data-widget-id]')]
      .map((node) => node.dataset.widgetId);
    const rootRows = [...document.querySelectorAll('.file-table tbody tr')]
      .map((row) => row.innerText.trim().split(/\\s+/)[0]);
    const planned = [...document.querySelectorAll('[data-widget-id^="planned-"]')];
    const glossySizes = [...document.querySelectorAll('img.glossy-asset')].map((image) => {
      const value = image.getBoundingClientRect();
      return { id: image.dataset.iconId, width: value.width, height: value.height };
    });
    const style = getComputedStyle(document.documentElement);
    const primary = document.querySelector('.primary-work');
    const secondary = document.querySelector('.repository-sidebar');
    const primaryRect = primary.getBoundingClientRect();
    const secondaryRect = secondary.getBoundingClientRect();
    return {
      viewport: { width: innerWidth, height: innerHeight, requested: viewport },
      readyState: document.readyState,
      title: document.title,
      tokens: {
        canvas: style.getPropertyValue('--canvas').trim(),
        accent: style.getPropertyValue('--accent').trim(),
        night: style.getPropertyValue('--night').trim(),
      },
      stylesheetRuleCount: [...document.styleSheets].reduce((count, sheet) => {
        try { return count + sheet.cssRules.length; } catch { return count; }
      }, 0),
      focusVisibleRule,
      documentWidth: document.documentElement.scrollWidth,
      documentHeight: document.documentElement.scrollHeight,
      bodyWidth: document.body.scrollWidth,
      widgetIds,
      rootRows,
      images: [...document.images].map((image) => ({
        src: image.getAttribute('src'), complete: image.complete,
        naturalWidth: image.naturalWidth, naturalHeight: image.naturalHeight,
      })),
      glossySizes,
      plannedCount: planned.length,
      plannedActionableCount: planned.reduce(
        (count, node) => count + node.querySelectorAll('a, button, input, select, textarea, [tabindex]').length,
        0,
      ),
      plannedRowsAboveFold: planned.filter((node) => node.getBoundingClientRect().top < innerHeight).length,
      controls: controlMetrics,
      controlsWithoutLabels: controlMetrics.filter((metric) => !metric.label).map((metric) => metric.tag),
      undersizedControls: controlMetrics
        .filter((metric) => metric.width < 44 || metric.height < 44)
        .map((metric) => ({ label: metric.label, width: metric.width, height: metric.height })),
      overlaps,
      viewportBlockers,
      sourceOrder: {
        primaryBeforeSecondary: Boolean(primary.compareDocumentPosition(secondary) & Node.DOCUMENT_POSITION_FOLLOWING),
        projectAfterTable: Boolean(
          document.querySelector('.file-table').compareDocumentPosition(document.querySelector('#project-document'))
          & Node.DOCUMENT_POSITION_FOLLOWING
        ),
        secondaryVisuallyAfterPrimary: secondaryRect.top >= primaryRect.bottom - 1,
      },
      layout: {
        repositoryIdentity: rect('.repository-identity'),
        tabs: rect('.section-tabs'),
        toolbar: rect('.workbench-toolbar'),
        fileTable: rect('.file-table'),
        projectDocument: rect('#project-document'),
        projectHeading: rect('#project-document-title'),
        about: rect('.about-widget'),
        pulse: rect('.pulse-widget'),
        plannedShelf: rect('.planned-shelf'),
        primary: { top: primaryRect.top, bottom: primaryRect.bottom },
        secondary: { top: secondaryRect.top, bottom: secondaryRect.bottom },
      },
    };
  })()`;
}

function validateResult(result, viewport) {
  requireProbe(result.readyState === 'complete', `${viewport.name}: document did not complete`);
  requireProbe(result.viewport.width === viewport.width && result.viewport.height === viewport.height,
    `${viewport.name}: viewport mismatch ${JSON.stringify(result.viewport)}`);
  requireProbe(result.tokens.canvas === '#eef3ef', `${viewport.name}: canvas token changed`);
  requireProbe(result.tokens.accent === '#0c776e', `${viewport.name}: accent token changed`);
  requireProbe(result.tokens.night === '#08282d', `${viewport.name}: night token changed`);
  requireProbe(result.stylesheetRuleCount > 50,
    `${viewport.name}: stylesheet did not parse (${result.stylesheetRuleCount} rules)`);
  requireProbe(result.focusVisibleRule, `${viewport.name}: visible focus rule is absent`);
  requireProbe(result.documentWidth <= viewport.width && result.bodyWidth <= viewport.width,
    `${viewport.name}: horizontal overflow (${result.documentWidth}/${result.bodyWidth} > ${viewport.width})`);
  requireProbe(result.widgetIds.length === 19 && new Set(result.widgetIds).size === 19,
    `${viewport.name}: widget inventory markers are incomplete or duplicated`);
  requireProbe(JSON.stringify(result.rootRows) === JSON.stringify(['pom.xml', 'project.md', 'src']),
    `${viewport.name}: root source order changed: ${JSON.stringify(result.rootRows)}`);
  requireProbe(result.images.every((image) => image.complete && image.naturalWidth > 0 && image.naturalHeight > 0),
    `${viewport.name}: one or more local SVGs failed to load`);
  requireProbe(result.glossySizes.every((icon) => icon.width >= 32 && icon.height >= 32),
    `${viewport.name}: glossy semantic asset rendered below 32px`);
  requireProbe(result.plannedCount === 7 && result.plannedActionableCount === 0,
    `${viewport.name}: planned surfaces must be seven inert status rows`);
  requireProbe(result.controlsWithoutLabels.length === 0, `${viewport.name}: an actionable control lacks a visible/accessibility label`);
  requireProbe(result.overlaps.length === 0, `${viewport.name}: controls overlap ${JSON.stringify(result.overlaps)}`);
  requireProbe(result.viewportBlockers.length === 0, `${viewport.name}: center hit testing found blockers ${JSON.stringify(result.viewportBlockers)}`);
  requireProbe(result.sourceOrder.primaryBeforeSecondary && result.sourceOrder.projectAfterTable,
    `${viewport.name}: semantic source order changed`);

  if (viewport.name === 'desktop') {
    requireProbe(result.layout.fileTable.bottom < viewport.height,
      `desktop: complete root file table must be above the 900px fold (${result.layout.fileTable.bottom})`);
    requireProbe(result.layout.projectHeading.top < viewport.height,
      `desktop: project document must begin above the 900px fold (${result.layout.projectHeading.top})`);
    requireProbe(result.layout.about.top < viewport.height && result.layout.pulse.top < viewport.height,
      'desktop: About and pulse widgets must be visible above the fold');
    requireProbe(result.layout.plannedShelf.top < viewport.height && result.plannedRowsAboveFold >= 3,
      `desktop: meaningful planned status widgets must be visible (${result.plannedRowsAboveFold})`);
  } else {
    requireProbe(result.undersizedControls.length === 0,
      `mobile: controls below 44px ${JSON.stringify(result.undersizedControls)}`);
    requireProbe(result.sourceOrder.secondaryVisuallyAfterPrimary,
      `mobile: secondary widgets must visually follow primary work (${JSON.stringify(result.layout)})`);
  }
}

async function main() {
  const chrome = await launchChrome();
  let cdp;
  const consoleFailures = [];
  const networkFailures = [];
  try {
    const targetResponse = await fetch(
      `http://127.0.0.1:${chrome.port}/json/new?${encodeURIComponent(INDEX_URL)}`,
      { method: 'PUT' },
    );
    requireProbe(targetResponse.ok, `Chrome target creation failed: ${targetResponse.status}`);
    const target = await targetResponse.json();
    cdp = new CdpConnection(target.webSocketDebuggerUrl);
    await cdp.open();
    cdp.on('Runtime.exceptionThrown', (params) => consoleFailures.push(params.exceptionDetails?.text ?? 'runtime exception'));
    cdp.on('Log.entryAdded', (params) => {
      if (params.entry?.level === 'error') consoleFailures.push(params.entry.text);
    });
    cdp.on('Network.loadingFailed', (params) => {
      if (!params.canceled) networkFailures.push(params.errorText ?? 'network load failed');
    });
    await Promise.all([
      cdp.send('Page.enable'),
      cdp.send('Runtime.enable'),
      cdp.send('Log.enable'),
      cdp.send('Network.enable'),
    ]);

    for (const viewport of VIEWPORTS) {
      await cdp.send('Emulation.setDeviceMetricsOverride', {
        width: viewport.width,
        height: viewport.height,
        deviceScaleFactor: 1,
        mobile: viewport.mobile,
        screenWidth: viewport.width,
        screenHeight: viewport.height,
      });
      await cdp.send('Emulation.setTouchEmulationEnabled', {
        enabled: viewport.mobile,
        maxTouchPoints: viewport.mobile ? 5 : 1,
      });
      await cdp.send('Page.navigate', { url: INDEX_URL });
      await waitFor(
        async () => cdp.evaluate(`document.readyState === 'complete' && [...document.images].every((image) => image.complete)`),
        `${viewport.name}: page did not finish loading`,
      );
      await cdp.evaluate('document.fonts?.ready ?? Promise.resolve()');
      const result = await cdp.evaluate(probeExpression(viewport));
      validateResult(result, viewport);
      console.log(`PASS Chrome ${viewport.width}x${viewport.height}: `
        + `document ${result.documentWidth}x${result.documentHeight}, `
        + `file table bottom ${Math.round(result.layout.fileTable.bottom)}px, `
        + `planned rows above fold ${result.plannedRowsAboveFold}`);
    }
    requireProbe(consoleFailures.length === 0, `Chrome console failures: ${JSON.stringify(consoleFailures)}`);
    requireProbe(networkFailures.length === 0, `Chrome network failures: ${JSON.stringify(networkFailures)}`);
    console.log('PASS Chrome layout probes: no overflow, overlap, blocked centers, load failures, or console errors');
  } finally {
    cdp?.close();
    await chrome.close();
  }
}

main().catch((failure) => {
  console.error(`FAIL: ${failure.message}`);
  process.exitCode = 1;
});
