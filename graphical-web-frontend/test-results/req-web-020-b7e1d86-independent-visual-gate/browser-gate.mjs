#!/usr/bin/env node
/**
 * Dependency-free Chrome DevTools Protocol runner for the independent
 * REQ-WEB-020 browser and visual-quality gate.
 */

import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { tmpdir } from 'node:os';
import { basename, resolve } from 'node:path';
import process from 'node:process';

function parseArgs(argv) {
  const result = {};
  for (let index = 0; index < argv.length; index += 2) {
    const key = argv[index]?.replace(/^--/, '');
    result[key] = argv[index + 1];
  }
  return result;
}

function sleep(milliseconds) {
  return new Promise((resolvePromise) => setTimeout(resolvePromise, milliseconds));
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
      this.socket.addEventListener('error', (event) => {
        clearTimeout(timer);
        reject(new Error(`WebSocket error: ${event.message ?? 'unknown'}`));
      }, { once: true });
    });
    this.socket.addEventListener('message', (event) => this.onMessage(event.data));
    this.socket.addEventListener('close', () => {
      for (const { reject } of this.pending.values()) {
        reject(new Error('CDP connection closed'));
      }
      this.pending.clear();
    });
  }

  onMessage(raw) {
    const message = JSON.parse(String(raw));
    if (message.id != null) {
      const pending = this.pending.get(message.id);
      if (!pending) return;
      this.pending.delete(message.id);
      if (message.error) {
        pending.reject(new Error(`${message.error.code}: ${message.error.message}`));
      } else {
        pending.resolve(message.result ?? {});
      }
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
    return () => this.listeners.set(method, callbacks.filter((candidate) => candidate !== callback));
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

async function closeTarget(port, targetId) {
  const path = `/json/close/${targetId}`;
  const response = await fetch(`http://127.0.0.1:${port}${path}`);
  if (!response.ok) throw new Error(`CDP HTTP ${response.status}: ${path}`);
  await response.text();
}

async function launchChrome(chromePath) {
  const profile = await mkdtemp(`${tmpdir()}/reqweb020-chrome-`);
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
  const [portLine] = activePort.trim().split(/\r?\n/);
  const port = Number(portLine);
  const version = await cdpHttp(port, '/json/version');
  return {
    child,
    port,
    profile,
    version,
    stderrChunks,
    async stop() {
      const waitForExit = (timeout) => new Promise((resolvePromise) => {
        if (child.exitCode != null || child.signalCode != null) {
          resolvePromise(true);
          return;
        }
        const timer = setTimeout(() => {
          child.off('exit', onExit);
          resolvePromise(false);
        }, timeout);
        const onExit = () => {
          clearTimeout(timer);
          resolvePromise(true);
        };
        child.once('exit', onExit);
      });
      child.kill('SIGTERM');
      if (!(await waitForExit(5_000))) {
        child.kill('SIGKILL');
        await waitForExit(5_000);
      }
      for (let attempt = 0; attempt < 5; attempt += 1) {
        try {
          await rm(profile, { recursive: true, force: true });
          break;
        } catch (error) {
          if (attempt === 4) throw error;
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

async function waitForExpression(cdp, expression, timeout = 15_000) {
  const deadline = Date.now() + timeout;
  let last;
  while (Date.now() < deadline) {
    try {
      last = await evaluate(cdp, expression);
      if (last) return last;
    } catch {
      // The execution context may be replaced while navigation is settling.
    }
    await sleep(75);
  }
  throw new Error(`Timed out waiting for expression: ${expression}; last=${JSON.stringify(last)}`);
}

async function navigate(cdp, url, readyExpression, timeout = 15_000) {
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

const INSPECTION_EXPRESSION = String.raw`(async () => {
  await document.fonts.ready;
  const round = (value) => Math.round(value * 100) / 100;
  const rect = (element) => {
    const box = element.getBoundingClientRect();
    return { x: round(box.x), y: round(box.y), width: round(box.width), height: round(box.height), right: round(box.right), bottom: round(box.bottom) };
  };
  const visible = (element) => {
    const style = getComputedStyle(element);
    const box = element.getBoundingClientRect();
    return style.display !== 'none' && style.visibility !== 'hidden' && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
  };
  const descriptor = (element) => ({
    tag: element.tagName.toLowerCase(),
    text: (element.innerText || element.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().slice(0, 160),
    href: element.getAttribute('href'),
    type: element.getAttribute('type'),
    disabled: element.matches(':disabled') || element.getAttribute('aria-disabled') === 'true',
    ariaLabel: element.getAttribute('aria-label'),
    rect: rect(element),
  });
  const controls = [...document.querySelectorAll('a[href], button, input, select, textarea, [tabindex]')]
    .filter(visible)
    .map(descriptor);
  const overlaps = [];
  const intersectsViewport = (control) => control.rect.bottom > 0 && control.rect.y < innerHeight;
  for (let leftIndex = 0; leftIndex < controls.length; leftIndex += 1) {
    for (let rightIndex = leftIndex + 1; rightIndex < controls.length; rightIndex += 1) {
      const left = controls[leftIndex];
      const right = controls[rightIndex];
      if (!intersectsViewport(left) || !intersectsViewport(right)) continue;
      const width = Math.max(0, Math.min(left.rect.right, right.rect.right) - Math.max(left.rect.x, right.rect.x));
      const height = Math.max(0, Math.min(left.rect.bottom, right.rect.bottom) - Math.max(left.rect.y, right.rect.y));
      if (width * height > 4) overlaps.push({ left: left.text, right: right.text, area: round(width * height) });
    }
  }
  const clippedControls = controls.filter((control) => control.rect.x < -0.5 || control.rect.right > innerWidth + 0.5);

  const parseColor = (value) => {
    const match = value.match(/rgba?\(([^)]+)\)/);
    if (!match) return null;
    const parts = match[1].split(/[ ,/]+/).filter(Boolean).map(Number);
    return { r: parts[0], g: parts[1], b: parts[2], a: parts.length > 3 ? parts[3] : 1 };
  };
  const composite = (foreground, background) => {
    const alpha = foreground.a + background.a * (1 - foreground.a);
    if (alpha === 0) return { r: 255, g: 255, b: 255, a: 1 };
    return {
      r: (foreground.r * foreground.a + background.r * background.a * (1 - foreground.a)) / alpha,
      g: (foreground.g * foreground.a + background.g * background.a * (1 - foreground.a)) / alpha,
      b: (foreground.b * foreground.a + background.b * background.a * (1 - foreground.a)) / alpha,
      a: alpha,
    };
  };
  const effectiveBackground = (element) => {
    const layers = [];
    let current = element;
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
    const channel = (value) => {
      const normalized = value / 255;
      return normalized <= 0.04045 ? normalized / 12.92 : ((normalized + 0.055) / 1.055) ** 2.4;
    };
    return 0.2126 * channel(color.r) + 0.7152 * channel(color.g) + 0.0722 * channel(color.b);
  };
  const contrastRatio = (left, right) => {
    const first = luminance(left);
    const second = luminance(right);
    return round((Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05));
  };
  const contrastSelectors = [
    ['brand', '.brand-copy strong'],
    ['brand-subtitle', '.brand-copy span'],
    ['global-navigation', '.global-navigation-link'],
    ['context-label', '.context-label'],
    ['page-title', '.page-heading h1'],
    ['page-description', '.page-description'],
    ['entity-link', '.entity-title--link'],
    ['entity-metadata', '.entity-meta'],
    ['planned-token', '.planned-token'],
    ['capability-copy', '.capability-copy'],
    ['capability-planned-token', '.capability-item .planned-token'],
    ['shell-status', '.shell-status'],
    ['page-eyebrow', '.page-eyebrow'],
    ['status-copy', '.status-copy p'],
    ['advertised-link', '.advertised-link'],
    ['section-description', '.section-heading p'],
  ];
  const contrasts = contrastSelectors.flatMap(([name, selector]) => {
    const element = document.querySelector(selector);
    if (!element || !visible(element)) return [];
    const style = getComputedStyle(element);
    const foreground = parseColor(style.color);
    const background = effectiveBackground(element);
    return [{
      name,
      selector,
      color: style.color,
      background: 'rgb(' + round(background.r) + ', ' + round(background.g) + ', ' + round(background.b) + ')',
      ratio: foreground ? contrastRatio(composite(foreground, background), background) : null,
      fontSizePx: Number.parseFloat(style.fontSize),
      fontWeight: style.fontWeight,
    }];
  });

  const resourceUrls = performance.getEntriesByType('resource').map((entry) => entry.name);
  const origin = location.origin;
  const entityCards = [...document.querySelectorAll('.entity-card')].map((element) => ({
    text: element.innerText.replace(/\s+/g, ' ').trim(),
    rect: rect(element),
  }));
  const view = document.querySelector('.view-region');
  const viewRect = view ? rect(view) : null;
  const totalEntityArea = entityCards.reduce((sum, card) => sum + card.rect.width * card.rect.height, 0);
  const plannedItems = [...document.querySelectorAll('.capability-item')];
  const plannedEnabledControls = plannedItems.flatMap((item) => [...item.querySelectorAll('a[href],button:not(:disabled),input:not(:disabled)')]);
  const loginControls = [...document.querySelectorAll('input[type="password"], form[action*="login" i], [href*="login" i], [href*="sign-in" i]')];
  const bodyText = document.body.innerText.replace(/\s+/g, ' ').trim();
  const serviceWorkers = navigator.serviceWorker ? await navigator.serviceWorker.getRegistrations().then((items) => items.map((item) => item.scope)) : [];
  const optionalRect = (selector) => {
    const element = document.querySelector(selector);
    return element ? rect(element) : null;
  };
  const documentRect = (element) => {
    const box = element.getBoundingClientRect();
    return {
      x: round(box.x + scrollX),
      y: round(box.y + scrollY),
      width: round(box.width),
      height: round(box.height),
      right: round(box.right + scrollX),
      bottom: round(box.bottom + scrollY),
    };
  };
  const viewportArea = innerWidth * innerHeight;
  const intersectionArea = (box) => {
    const width = Math.max(0, Math.min(box.right, innerWidth) - Math.max(box.x, 0));
    const height = Math.max(0, Math.min(box.bottom, innerHeight) - Math.max(box.y, 0));
    return width * height;
  };
  const headerElement = document.querySelector('.app-header');
  const contextElement = document.querySelector('.context-bar');
  const headingElement = document.querySelector('.page-heading');
  const capabilityElement = document.querySelector('.capability-section');
  const liveSections = [...document.querySelectorAll('.catalog-section')];
  const liveSectionRects = liveSections.map(documentRect);
  const liveSectionViewportRects = liveSections.map(rect);
  const entityDocumentRects = [...document.querySelectorAll('.entity-card')].map(documentRect);
  const capabilityDocumentRect = capabilityElement ? documentRect(capabilityElement) : null;
  const capabilityViewportRect = capabilityElement ? rect(capabilityElement) : null;
  const liveArea = liveSectionRects.reduce((sum, box) => sum + box.width * box.height, 0);
  const liveViewportArea = liveSectionViewportRects.reduce((sum, box) => sum + intersectionArea(box), 0);
  const entityArea = entityDocumentRects.reduce((sum, box) => sum + box.width * box.height, 0);
  const capabilityArea = capabilityDocumentRect
    ? capabilityDocumentRect.width * capabilityDocumentRect.height
    : 0;
  const capabilityViewportArea = capabilityViewportRect ? intersectionArea(capabilityViewportRect) : 0;
  const forbiddenVanillaLinks = controls.filter((control) =>
    /(?:governance|policy|pull-requests?)/i.test(control.href ?? '')
  );

  return {
    url: location.href,
    title: document.title,
    lang: document.documentElement.lang,
    viewport: { width: innerWidth, height: innerHeight, devicePixelRatio },
    scrollPosition: { x: scrollX, y: scrollY },
    visualViewport: window.visualViewport ? {
      width: round(window.visualViewport.width),
      height: round(window.visualViewport.height),
      offsetLeft: round(window.visualViewport.offsetLeft),
      offsetTop: round(window.visualViewport.offsetTop),
      scale: round(window.visualViewport.scale),
    } : null,
    documentSize: {
      scrollWidth: document.documentElement.scrollWidth,
      scrollHeight: document.documentElement.scrollHeight,
      bodyScrollWidth: document.body.scrollWidth,
      bodyScrollHeight: document.body.scrollHeight,
    },
    horizontalOverflow: document.documentElement.scrollWidth > innerWidth || document.body.scrollWidth > innerWidth,
    layoutRegions: {
      header: optionalRect('.app-header'),
      contextBar: optionalRect('.context-bar'),
      viewRegion: optionalRect('.view-region'),
      pageHeading: optionalRect('.page-heading'),
      catalogSections: [...document.querySelectorAll('.catalog-section')].map(rect),
      capabilitySection: optionalRect('.capability-section'),
    },
    compositionMetrics: {
      shellHeight: headerElement ? round(headerElement.getBoundingClientRect().height) : null,
      shellAndContextBottom: contextElement
        ? round(contextElement.getBoundingClientRect().bottom + scrollY)
        : (headerElement ? round(headerElement.getBoundingClientRect().bottom + scrollY) : null),
      viewRegionTop: view ? round(view.getBoundingClientRect().top + scrollY) : null,
      pageHeadingTop: headingElement ? round(headingElement.getBoundingClientRect().top + scrollY) : null,
      pageHeadingHeight: headingElement ? round(headingElement.getBoundingClientRect().height) : null,
      firstLiveSectionTop: liveSectionRects.length > 0
        ? Math.min(...liveSectionRects.map((box) => box.y))
        : null,
      firstEntityTop: entityDocumentRects.length > 0
        ? Math.min(...entityDocumentRects.map((box) => box.y))
        : null,
      liveSectionArea: round(liveArea),
      liveSectionViewportArea: round(liveViewportArea),
      liveSectionViewportRatio: round(liveViewportArea / viewportArea),
      entityArea: round(entityArea),
      entityViewportRatio: round(entityCards.reduce((sum, card) => sum + intersectionArea(card.rect), 0) / viewportArea),
      plannedSectionTop: capabilityDocumentRect?.y ?? null,
      plannedSectionHeight: capabilityDocumentRect?.height ?? null,
      plannedSectionArea: round(capabilityArea),
      plannedSectionViewportArea: round(capabilityViewportArea),
      plannedSectionViewportRatio: round(capabilityViewportArea / viewportArea),
      plannedToLiveAreaRatio: liveArea > 0 ? round(capabilityArea / liveArea) : null,
    },
    headings: [...document.querySelectorAll('h1,h2,h3,h4,h5,h6')].map((element) => ({ level: Number(element.tagName.slice(1)), text: element.innerText.trim() })),
    landmarks: {
      headers: document.querySelectorAll('header').length,
      mains: document.querySelectorAll('main').length,
      navLabels: [...document.querySelectorAll('nav')].map((element) => element.getAttribute('aria-label')),
      searchRoles: document.querySelectorAll('[role="search"]').length,
      sections: document.querySelectorAll('section').length,
    },
    controls,
    overlaps,
    clippedControls,
    entityCards,
    entityAreaRatioWithinView: viewRect ? round(totalEntityArea / (viewRect.width * viewRect.height)) : null,
    planned: {
      count: plannedItems.length,
      labels: plannedItems.map((element) => element.innerText.replace(/\s+/g, ' ').trim()),
      enabledControlCount: plannedEnabledControls.length,
      searchDisabled: document.querySelector('#global-search')?.disabled === true,
      searchStatus: document.querySelector('#global-search-status')?.innerText ?? null,
    },
    storage: {
      localStorageKeys: Object.keys(localStorage),
      sessionStorageKeys: Object.keys(sessionStorage),
      documentCookie: document.cookie,
      serviceWorkers,
    },
    externalResources: resourceUrls.filter((url) => {
      try { return new URL(url).origin !== origin; } catch { return true; }
    }),
    resourceUrls,
    visualSystem: {
      bodyBackground: getComputedStyle(document.body).backgroundImage,
      headerBackground: getComputedStyle(document.querySelector('.app-header')).backgroundColor,
      viewBackground: getComputedStyle(view).backgroundColor,
      viewBorderRadius: getComputedStyle(view).borderRadius,
      viewBoxShadow: getComputedStyle(view).boxShadow,
      pageTitleFont: getComputedStyle(document.querySelector('.page-heading h1')).fontFamily,
      pageTitleSize: getComputedStyle(document.querySelector('.page-heading h1')).fontSize,
    },
    contrasts,
    assetElements: {
      images: document.querySelectorAll('img').length,
      imageDetails: [...document.querySelectorAll('img')].map((element) => ({
        src: element.getAttribute('src'),
        resolvedSrc: element.currentSrc || element.src,
        alt: element.getAttribute('alt'),
        width: element.getBoundingClientRect().width,
        height: element.getBoundingClientRect().height,
      })),
      svgs: document.querySelectorAll('svg').length,
      externalStylesheets: [...document.styleSheets].map((sheet) => sheet.href).filter((href) => href && !href.startsWith(origin)),
      favicon: (() => {
        const element = document.querySelector('link[rel~="icon"]');
        return element ? { href: element.getAttribute('href'), resolvedHref: element.href, type: element.type } : null;
      })(),
    },
    identity: {
      brandText: document.querySelector('.brand')?.innerText.replace(/\s+/g, ' ').trim() ?? null,
      vendorTextMatches: bodyText.match(/\b(?:GitHub|GitLab|Octocat|Tanuki)\b/gi) ?? [],
      cssBrandMarkPresent: document.querySelector('.brand-mark') != null,
    },
    navigationEvidence: {
      globalLinks: document.querySelectorAll('.global-navigation a[href]').length,
      breadcrumbLinks: document.querySelectorAll('.breadcrumbs a[href]').length,
      advertisedLinks: document.querySelectorAll('[data-hal-relation][href]').length,
    },
    vanillaAffordanceSuppression: {
      kindVisible: /\bVANILLA\b/i.test(bodyText),
      forbiddenLinkCount: forbiddenVanillaLinks.length,
      forbiddenLinks: forbiddenVanillaLinks,
      forbiddenTextMatches: bodyText.match(/\b(?:governance|policy|pull requests?)\b/gi) ?? [],
    },
    loginControlCount: loginControls.length,
    bodyText: bodyText.slice(0, 4_000),
  };
})()`;

async function summarizeAccessibility(cdp) {
  const tree = await cdp.send('Accessibility.getFullAXTree');
  const roles = {};
  const namedLandmarks = [];
  for (const node of tree.nodes ?? []) {
    const role = node.role?.value ?? 'unknown';
    roles[role] = (roles[role] ?? 0) + 1;
    if (['banner', 'main', 'navigation', 'search', 'heading', 'alert', 'status'].includes(role)) {
      namedLandmarks.push({ role, name: node.name?.value ?? '' });
    }
  }
  return { nodeCount: tree.nodes?.length ?? 0, roles, namedLandmarks };
}

async function collectFocusEvidence(cdp, outputDir, count = 8) {
  await evaluate(cdp, `(() => { document.activeElement?.blur?.(); document.body.focus(); window.scrollTo(0, 0); return true; })()`);
  const path = [];
  for (let index = 0; index < count; index += 1) {
    await cdp.send('Input.dispatchKeyEvent', { type: 'rawKeyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
    await cdp.send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
    await sleep(200);
    path.push(await evaluate(cdp, `(() => {
      const element = document.activeElement;
      const style = getComputedStyle(element);
      const box = element.getBoundingClientRect();
      return {
        tag: element.tagName.toLowerCase(),
        text: (element.innerText || element.getAttribute('aria-label') || '').replace(/\\s+/g, ' ').trim(),
        id: element.id || null,
        href: element.getAttribute('href'),
        outlineStyle: style.outlineStyle,
        outlineWidth: style.outlineWidth,
        outlineColor: style.outlineColor,
        boxShadow: style.boxShadow,
        rect: { x: box.x, y: box.y, width: box.width, height: box.height },
      };
    })()`));
    if (index === 0) {
      await screenshot(cdp, resolve(outputDir, 'desktop-keyboard-focus-skip-1440x900.png'));
    }
  }
  await evaluate(cdp, `(() => { window.scrollTo(0, 0); const link = document.querySelector('.skip-link'); link.focus(); return true; })()`);
  await cdp.send('Input.dispatchKeyEvent', { type: 'rawKeyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
  await cdp.send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
  await sleep(200);
  const skipLinkActivation = await evaluate(cdp, `(() => ({
    hash: location.hash,
    activeTag: document.activeElement?.tagName.toLowerCase() ?? null,
    activeText: document.activeElement?.innerText?.replace(/\\s+/g, ' ').trim() ?? null,
    scrollY,
    targetTop: document.querySelector('#view-region')?.getBoundingClientRect().top ?? null,
  }))()`);
  await cdp.send('Input.dispatchKeyEvent', { type: 'rawKeyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
  await cdp.send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
  await sleep(200);
  skipLinkActivation.nextTabStop = await evaluate(cdp, `(() => ({
    tag: document.activeElement?.tagName.toLowerCase() ?? null,
    text: document.activeElement?.innerText?.replace(/\\s+/g, ' ').trim() ?? null,
    href: document.activeElement?.getAttribute?.('href') ?? null,
  }))()`);
  return { path, skipLinkActivation };
}

async function activateFirstCardByKeyboard(cdp) {
  const before = await evaluate(cdp, `(() => {
    const element = document.querySelector('.entity-card--linked');
    if (!element) throw new Error('keyboard activation target missing');
    element.focus();
    return {
      tag: element.tagName.toLowerCase(),
      href: element.getAttribute('href'),
      text: element.innerText.replace(/\\s+/g, ' ').trim(),
      active: document.activeElement === element,
    };
  })()`);
  await cdp.send('Input.dispatchKeyEvent', { type: 'rawKeyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
  await cdp.send('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
  await waitForExpression(cdp, `document.body?.innerText.includes('road-runner')`, 15_000);
  const after = await evaluate(cdp, `(() => ({
    pageHeading: document.querySelector('h1')?.innerText ?? null,
    repositoriesHeadingVisible: [...document.querySelectorAll('h2')].some((element) => element.innerText === 'Repositories'),
    liveRepositoryVisible: document.body.innerText.includes('engineering/road-runner'),
    breadcrumbText: document.querySelector('.breadcrumbs')?.innerText.replace(/\\s+/g, ' ').trim() ?? null,
  }))()`);
  return { before, after };
}

async function hoverFirstCard(cdp) {
  const before = await evaluate(cdp, `(() => {
    const element = document.querySelector('.entity-card:has(.entity-title--link)');
    const style = getComputedStyle(element);
    const box = element.getBoundingClientRect();
    return { rect: { x: box.x, y: box.y, width: box.width, height: box.height }, borderColor: style.borderColor, boxShadow: style.boxShadow, transform: style.transform };
  })()`);
  await cdp.send('Input.dispatchMouseEvent', {
    type: 'mouseMoved',
    x: before.rect.x + before.rect.width / 2,
    y: before.rect.y + before.rect.height / 2,
  });
  await sleep(250);
  const after = await evaluate(cdp, `(() => {
    const element = document.querySelector('.entity-card:has(.entity-title--link)');
    const style = getComputedStyle(element);
    return { borderColor: style.borderColor, boxShadow: style.boxShadow, transform: style.transform };
  })()`);
  return { before, after };
}

async function runFixtureScenario({ chrome, baseUrl, outputDir, name, scenario, viewport, readyText, action, scroll }) {
  const { cdp, target } = await createPage(chrome, viewport);
  const network = [];
  const responses = new Map();
  const consoleMessages = [];
  const pageErrors = [];
  cdp.on('Network.requestWillBeSent', ({ requestId, request, type }) => {
    const headerNames = Object.keys(request.headers ?? {}).map((value) => value.toLowerCase());
    network.push({
      requestId,
      url: request.url,
      method: request.method,
      type,
      authorizationPresent: headerNames.includes('authorization'),
    });
  });
  cdp.on('Network.responseReceived', ({ requestId, response }) => {
    responses.set(requestId, { status: response.status, mimeType: response.mimeType, fromDiskCache: response.fromDiskCache });
  });
  cdp.on('Log.entryAdded', ({ entry }) => consoleMessages.push({ level: entry.level, text: entry.text, source: entry.source }));
  cdp.on('Runtime.exceptionThrown', ({ exceptionDetails }) => pageErrors.push(exceptionDetails.text));

  const url = `${baseUrl}/?scenario=${encodeURIComponent(scenario)}`;
  await navigate(cdp, url, `document.body?.innerText.includes(${JSON.stringify(readyText)})`, scenario === 'loading' ? 5_000 : 20_000);
  if (action === 'engineering') {
    await evaluate(cdp, `(() => {
      const link = [...document.querySelectorAll('.entity-title--link')].find((element) => element.textContent.trim() === 'engineering');
      if (!link) throw new Error('engineering link missing');
      link.click();
      return true;
    })()`);
    await waitForExpression(cdp, `document.body?.innerText.includes('road-runner')`, 15_000);
  } else if (action === 'repository') {
    await evaluate(cdp, `(() => {
      const group = [...document.querySelectorAll('.entity-title--link')].find((element) => element.textContent.trim() === 'engineering');
      if (!group) throw new Error('engineering link missing');
      group.click();
      return true;
    })()`);
    await waitForExpression(cdp, `document.body?.innerText.includes('road-runner')`, 15_000);
    await evaluate(cdp, `(() => {
      const repository = [...document.querySelectorAll('.entity-title--link')].find((element) => element.textContent.trim() === 'engineering/road-runner');
      if (!repository) throw new Error('road-runner link missing');
      repository.click();
      return true;
    })()`);
    await waitForExpression(cdp, `document.body?.innerText.includes('This repository kind exposes only its currently advertised, supported navigation.')`, 15_000);
  } else if (action === 'cross-origin') {
    await evaluate(cdp, `(() => {
      const link = document.querySelector('.entity-title--link');
      if (!link) throw new Error('cross-origin fixture link missing');
      link.click();
      return true;
    })()`);
    await waitForExpression(cdp, `document.body?.innerText.includes('Live catalog unavailable')`, 15_000);
  }
  const preCaptureScrollPosition = await evaluate(cdp, `({ x: scrollX, y: scrollY })`);
  if (scroll === 'bottom') {
    await evaluate(cdp, `(() => { window.scrollTo(0, document.documentElement.scrollHeight); return true; })()`);
  } else {
    await evaluate(cdp, `(() => { window.scrollTo(0, 0); return true; })()`);
  }
  await sleep(250);
  const outputPath = resolve(outputDir, `${name}.png`);
  await screenshot(cdp, outputPath);
  const inspection = await evaluate(cdp, INSPECTION_EXPRESSION);
  const accessibility = await summarizeAccessibility(cdp);
  let focusPath = null;
  let skipLinkActivation = null;
  let hover = null;
  let keyboardActivation = null;
  if (name === 'desktop-root-single-1440x900') {
    const focusEvidence = await collectFocusEvidence(cdp, outputDir, 8);
    focusPath = focusEvidence.path;
    skipLinkActivation = focusEvidence.skipLinkActivation;
    await evaluate(cdp, `(() => { history.replaceState(null, '', location.pathname + location.search); window.scrollTo(0, 0); document.activeElement?.blur?.(); return true; })()`);
    hover = await hoverFirstCard(cdp);
    await screenshot(cdp, resolve(outputDir, 'desktop-root-single-hover-1440x900.png'));
    keyboardActivation = await activateFirstCardByKeyboard(cdp);
  }
  await closeTarget(chrome.port, target.id);
  cdp.close();

  const origin = new URL(baseUrl).origin;
  const completeNetwork = network.map((request) => ({ ...request, response: responses.get(request.requestId) ?? null }));
  const unexpectedCrossOriginRequests = completeNetwork.filter(({ url: requestUrl }) => {
    try {
      const parsed = new URL(requestUrl);
      return ['http:', 'https:'].includes(parsed.protocol) && parsed.origin !== origin;
    } catch {
      return false;
    }
  });
  return {
    name,
    scenario,
    viewport,
    screenshot: basename(outputPath),
    preCaptureScrollPosition,
    inspection,
    accessibility,
    focusPath,
    skipLinkActivation,
    hover,
    keyboardActivation,
    network: completeNetwork.map(({ requestId: _requestId, ...entry }) => entry),
    unexpectedCrossOriginRequests: unexpectedCrossOriginRequests.map(({ requestId: _requestId, ...entry }) => entry),
    consoleMessages,
    pageErrors,
  };
}

async function runReference({ chrome, outputDir }) {
  const viewport = { width: 1440, height: 900, mobile: false };
  const { cdp, target } = await createPage(chrome, viewport);
  const network = [];
  cdp.on('Network.responseReceived', ({ response, type }) => {
    if (type === 'Document' || type === 'Stylesheet' || type === 'Font') {
      network.push({ url: response.url, status: response.status, mimeType: response.mimeType, type });
    }
  });
  try {
    await navigate(cdp, 'https://jvmspec.github.io/', `document.readyState === 'complete'`, 30_000);
    await sleep(3_000);
    await screenshot(cdp, resolve(outputDir, 'quality-reference-jvmspec-1440x900.png'));
    const inspection = await evaluate(cdp, String.raw`(async () => {
      await document.fonts.ready;
      const visible = (element) => {
        const style = getComputedStyle(element);
        const box = element.getBoundingClientRect();
        return style.display !== 'none' && style.visibility !== 'hidden' && box.width > 0 && box.height > 0;
      };
      return {
        url: location.href,
        title: document.title,
        viewport: { width: innerWidth, height: innerHeight },
        documentSize: { scrollWidth: document.documentElement.scrollWidth, scrollHeight: document.documentElement.scrollHeight },
        bodyTextPreview: document.body.innerText.replace(/\s+/g, ' ').trim().slice(0, 2_000),
        visibleLinks: [...document.querySelectorAll('a[href]')].filter(visible).length,
        visibleButtons: [...document.querySelectorAll('button')].filter(visible).length,
        headings: [...document.querySelectorAll('h1,h2,h3')].filter(visible).map((element) => element.innerText.trim()).slice(0, 30),
        images: [...document.images].filter(visible).length,
        svgCount: document.querySelectorAll('svg').length,
        fontFamilies: [...new Set([...document.querySelectorAll('h1,h2,h3,p,a,button')].filter(visible).map((element) => getComputedStyle(element).fontFamily))].slice(0, 12),
        backgrounds: [...new Set([...document.querySelectorAll('header,main,section,aside,nav,body')].filter(visible).map((element) => getComputedStyle(element).backgroundColor))].slice(0, 20),
      };
    })()`);
    await closeTarget(chrome.port, target.id);
    cdp.close();
    return { status: 'captured', screenshot: 'quality-reference-jvmspec-1440x900.png', inspection, network };
  } catch (error) {
    await closeTarget(chrome.port, target.id).catch(() => {});
    cdp.close();
    return { status: 'unavailable', error: String(error), network };
  }
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args['base-url'] || !args.output) {
    throw new Error('Usage: --base-url <url> --output <dir> [--chrome <path>]');
  }
  const baseUrl = args['base-url'].replace(/\/$/, '');
  const outputDir = resolve(args.output);
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
  await mkdir(outputDir, { recursive: true });
  const chrome = await launchChrome(chromePath);
  const startedAt = new Date().toISOString();
  try {
    const fixtureMetadata = await fetch(`${baseUrl}/_fixture/metadata`).then((response) => response.json());
    const definitions = [
      { name: 'desktop-root-single-1440x900', scenario: 'single', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'engineering' },
      { name: 'desktop-root-useful-1440x900', scenario: 'useful', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'developer-experience' },
      { name: 'mobile-root-single-390x844', scenario: 'single', viewport: { width: 390, height: 844, mobile: true }, readyText: 'engineering' },
      { name: 'desktop-engineering-group-1440x900', scenario: 'useful', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'engineering', action: 'engineering' },
      { name: 'mobile-engineering-group-390x844', scenario: 'useful', viewport: { width: 390, height: 844, mobile: true }, readyText: 'engineering', action: 'engineering' },
      { name: 'desktop-loading-1440x900', scenario: 'loading', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'Updating Groups' },
      { name: 'desktop-empty-1440x900', scenario: 'empty', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'No live groups' },
      { name: 'desktop-offline-1440x900', scenario: 'offline', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'Live catalog unavailable' },
      { name: 'desktop-truncated-root-1440x900', scenario: 'truncated', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'Bounded page truncated' },
      { name: 'desktop-truncated-group-bottom-1440x900', scenario: 'truncated-group', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'engineering', action: 'engineering', scroll: 'bottom' },
      { name: 'desktop-repository-vanilla-1440x900', scenario: 'useful', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'engineering', action: 'repository' },
      { name: 'desktop-cross-origin-blocked-1440x900', scenario: 'cross-origin', viewport: { width: 1440, height: 900, mobile: false }, readyText: 'untrusted-advertised-group', action: 'cross-origin' },
    ];
    const scenarios = [];
    for (const definition of definitions) {
      process.stdout.write(`Running ${definition.name}...\n`);
      scenarios.push(await runFixtureScenario({ chrome, baseUrl, outputDir, ...definition }));
    }
    process.stdout.write('Capturing jvmspec.github.io quality reference...\n');
    const qualityReference = await runReference({ chrome, outputDir });
    const fixtureRequests = await fetch(`${baseUrl}/_fixture/requests`).then((response) => response.json());
    const report = {
      schema: 'req-web-020-independent-browser-observations-v1',
      startedAt,
      finishedAt: new Date().toISOString(),
      browser: {
        product: chrome.version.Browser,
        protocolVersion: chrome.version['Protocol-Version'],
        userAgent: chrome.version['User-Agent'],
        jsVersion: chrome.version['V8-Version'],
        executable: basename(chromePath),
        mode: 'headless=new via Chrome DevTools Protocol',
      },
      fixtureMetadata,
      fixtureLimitations: [
        'The fixture supplies same-origin HAL representations instead of a packaged backend.',
        'A clearly test-only non-secret bearer is substituted into module-local process memory at response time; dist files remain byte-for-byte unchanged.',
        'Packaged authentication, sign-in, token issuance, and reload credential-loss behavior are not end-to-end validated by this fixture.',
      ],
      scenarios,
      qualityReference,
      fixtureRequests: fixtureRequests.requests,
      chromeDiagnostics: {
        stderrLineCount: chrome.stderrChunks.join('').split(/\r?\n/).filter(Boolean).length,
        note: 'Raw Chrome process diagnostics are intentionally omitted as environment noise.',
      },
    };
    await writeFile(resolve(outputDir, 'raw-browser-observations.json'), `${JSON.stringify(report, null, 2)}\n`);
    process.stdout.write('Wrote raw-browser-observations.json\n');
  } finally {
    await chrome.stop();
  }
}

main().catch((error) => {
  console.error(error.stack ?? error);
  process.exitCode = 1;
});
