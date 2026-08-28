#!/usr/bin/env node
/**
 * Read-only Chrome geometry probe for the deployed REQ-WEB-003 V9 preview.
 * Desktop, boundary, and mobile CSS viewports use Chrome device metrics at scale 1,
 * matching the trusted journey harness and acceptance evidence platform. No request interception,
 * fixture, DOM activation, direct location assignment, or mutation is used.
 */
import { createHash } from 'node:crypto';
import { spawn } from 'node:child_process';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const args = Object.fromEntries(process.argv.slice(2).reduce((entries, value, index, all) => {
  if (value.startsWith('--')) entries.push([value.slice(2), all[index + 1]]);
  return entries;
}, []));
if (!args.output) throw new Error('Usage: run-external-geometry-validation.mjs --output <report-path>');

const output = resolve(root, args.output);
const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
const origin = process.env.LIVE_ORIGIN ?? 'http://192.168.5.161:8083';
const repositoryId = '19603148-a46d-45fc-90dd-6ca40ac254cf';
const repositoryPath = 'manticore/magrathea/git';
const entry = `${origin}/app/index.html#/repositories/${repositoryId}/code`;
const source = Object.freeze({
  commit: '0ae85a9ef77ccd9d82749f5296b9558fb6bbd482',
  tree: '4bed6000a2f588599ba9e8fccbeb313b53c86e57',
  featureSha256: '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c',
  baselineId: 'BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1',
  baselineReceiptSha256: '4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395',
});
const toolbarLabel = 'Planned controls · swipe horizontally';
const requiredBoundaryAxes = Object.freeze({
  '800x790': { clientWidth: 785, left: 24, right: 761 },
  '1023x790': { clientWidth: 1008, left: 24, right: 984 },
  '1024x790': { clientWidth: 1009, left: 24, right: 985 },
  '1025x790': { clientWidth: 1010, left: 24, right: 986 },
  '1127x790': { clientWidth: 1112, left: 24, right: 1088 },
  '1128x790': { clientWidth: 1113, left: 24, right: 1089 },
});
const expectedDesktop = Object.freeze({
  '1311x790': { clientWidth: 1296, left: 108, right: 1188 },
  '1440x900': { clientWidth: 1440, left: 180, right: 1260 },
});

const report = {
  schema: 'req-web-003-v9-external-common-axis-geometry-v1',
  source,
  target: '192.168.5.161:8083/app/index.html#/groups',
  canonicalRepository: { repositoryId, canonicalPath: repositoryPath, ref: 'refs/heads/main' },
  startedAt: new Date().toISOString(),
  browser: null,
  desktop: {},
  requiredBoundaries: {},
  containerThresholds: {},
  mobile: {},
  network: {},
  storage: {},
  checks: [],
  failures: [],
};

function sleep(milliseconds) {
  return new Promise((resolvePromise) => setTimeout(resolvePromise, milliseconds));
}
function normalized(value) {
  return String(value ?? '').replace(/\s+/gu, ' ').trim();
}
function closeTo(actual, expected, tolerance = 1) {
  return Number.isFinite(actual) && Math.abs(actual - expected) <= tolerance;
}
function sha256(value) {
  return createHash('sha256').update(value).digest('hex');
}
function check(name, passed, evidence) {
  const result = { name, passed: passed === true, evidence };
  report.checks.push(result);
  if (!result.passed) report.failures.push({ name, evidence });
}
function inspectUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    const sensitiveNames = [...url.searchParams.keys()].filter((name) => (
      /auth(?:orization)?|bearer|jwt|token|credential|password|secret|api[-_]?key/iu.test(name)
    ));
    return {
      sanitizedUrl: `${url.origin}${url.pathname}${url.search}${url.hash}`,
      origin: url.origin,
      methodSafe: true,
      sensitiveQuery: sensitiveNames.length > 0,
      userInfo: url.username.length > 0 || url.password.length > 0,
    };
  } catch {
    return { sanitizedUrl: '<invalid-url>', origin: '<invalid>', methodSafe: false, sensitiveQuery: true, userInfo: true };
  }
}
function hasCredentialMaterial(value) {
  const text = String(value ?? '');
  return /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/u.test(text)
    || /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/iu.test(text)
    || /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/u.test(text)
    || /(?:client[_-]?secret|api[_-]?key)\s*[:=]\s*["'][^"']+["']/iu.test(text);
}

class CdpConnection {
  constructor(url) {
    this.url = url;
    this.nextId = 1;
    this.pending = new Map();
    this.requestById = new Map();
    this.requests = [];
    this.responses = [];
    this.failures = [];
    this.consoleErrors = [];
    this.audit = {
      requestExtraInfoCount: 0,
      responseExtraInfoCount: 0,
      authorizationHeaderRequestCount: 0,
      cookieHeaderRequestCount: 0,
      credentialMaterialRequestHeaderCount: 0,
      setCookieResponseCount: 0,
      wwwAuthenticateResponseCount: 0,
      credentialMaterialResponseHeaderCount: 0,
    };
  }
  async open() {
    this.socket = new WebSocket(this.url);
    await new Promise((resolvePromise, reject) => {
      const timer = setTimeout(() => reject(new Error('Chrome DevTools WebSocket timeout')), 15_000);
      this.socket.addEventListener('open', () => { clearTimeout(timer); resolvePromise(); }, { once: true });
      this.socket.addEventListener('error', () => { clearTimeout(timer); reject(new Error('Chrome DevTools WebSocket error')); }, { once: true });
    });
    this.socket.addEventListener('message', (event) => this.onMessage(String(event.data)));
    this.socket.addEventListener('close', () => {
      for (const pending of this.pending.values()) pending.reject(new Error('Chrome DevTools connection closed'));
      this.pending.clear();
    });
  }
  onMessage(raw) {
    const message = JSON.parse(raw);
    if (message.id != null) {
      const pending = this.pending.get(message.id);
      if (!pending) return;
      this.pending.delete(message.id);
      if (message.error) pending.reject(new Error(message.error.message));
      else pending.resolve(message.result ?? {});
      return;
    }
    const params = message.params ?? {};
    if (message.method === 'Network.requestWillBeSent') {
      const rawRequest = params.request ?? {};
      const url = inspectUrl(rawRequest.url);
      const item = {
        requestId: params.requestId,
        method: rawRequest.method,
        url: url.sanitizedUrl,
        origin: url.origin,
        sensitiveQuery: url.sensitiveQuery,
        userInfo: url.userInfo,
      };
      this.requests.push(item);
      this.requestById.set(params.requestId, item);
    } else if (message.method === 'Network.requestWillBeSentExtraInfo') {
      this.audit.requestExtraInfoCount += 1;
      const headers = params.headers ?? {};
      for (const [name, value] of Object.entries(headers)) {
        if (/^authorization$/iu.test(name)) this.audit.authorizationHeaderRequestCount += 1;
        if (/^cookie$/iu.test(name)) this.audit.cookieHeaderRequestCount += 1;
        if (hasCredentialMaterial(value)) this.audit.credentialMaterialRequestHeaderCount += 1;
      }
    } else if (message.method === 'Network.responseReceived') {
      const response = params.response ?? {};
      const url = inspectUrl(response.url);
      this.responses.push({
        requestId: params.requestId,
        url: url.sanitizedUrl,
        status: Number(response.status),
        mimeType: response.mimeType ?? '',
      });
    } else if (message.method === 'Network.responseReceivedExtraInfo') {
      this.audit.responseExtraInfoCount += 1;
      for (const [name, value] of Object.entries(params.headers ?? {})) {
        if (/^set-cookie$/iu.test(name)) this.audit.setCookieResponseCount += 1;
        if (/^www-authenticate$/iu.test(name)) this.audit.wwwAuthenticateResponseCount += 1;
        if (hasCredentialMaterial(value)) this.audit.credentialMaterialResponseHeaderCount += 1;
      }
    } else if (message.method === 'Network.loadingFailed') {
      this.failures.push({ requestId: params.requestId, errorText: normalized(params.errorText), canceled: params.canceled === true });
    } else if (message.method === 'Runtime.exceptionThrown') {
      this.consoleErrors.push({ kind: 'exception', message: normalized(params.exceptionDetails?.text) });
    } else if (message.method === 'Runtime.consoleAPICalled' && ['error', 'assert'].includes(params.type)) {
      this.consoleErrors.push({ kind: params.type, message: normalized((params.args ?? []).map((item) => item.value ?? item.description).join(' ')) });
    } else if (message.method === 'Log.entryAdded' && params.entry?.level === 'error') {
      this.consoleErrors.push({ kind: 'log', message: normalized(params.entry.text) });
    }
  }
  send(method, params = {}) {
    const id = this.nextId++;
    return new Promise((resolvePromise, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error(`Chrome DevTools command timed out: ${method}`));
      }, 30_000);
      this.pending.set(id, {
        resolve: (value) => { clearTimeout(timer); resolvePromise(value); },
        reject: (error) => { clearTimeout(timer); reject(error); },
      });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }
  close() {
    this.socket?.close();
  }
}

async function waitForFile(path, timeout = 20_000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    try { return await readFile(path, 'utf8'); } catch { await sleep(50); }
  }
  throw new Error('Chrome DevTools port file did not appear');
}
async function cdpHttp(port, path, options = {}) {
  const response = await fetch(`http://127.0.0.1:${port}${path}`, options);
  if (!response.ok) throw new Error(`Chrome DevTools HTTP ${response.status}`);
  return response.json();
}
async function launchChrome() {
  const profile = await mkdtemp(resolve(tmpdir(), 'req-web-003-v9-external-chrome-'));
  const child = spawn(chromePath, [
    '--headless=new', '--no-sandbox', '--disable-dev-shm-usage',
    '--disable-background-networking', '--disable-component-update', '--disable-default-apps',
    '--disable-domain-reliability', '--disable-features=Translate,OptimizationHints,MediaRouter',
    '--disable-sync', '--metrics-recording-only', '--no-first-run', '--no-default-browser-check',
    '--force-color-profile=srgb', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank',
  ], { stdio: ['ignore', 'ignore', 'ignore'] });
  const active = await waitForFile(resolve(profile, 'DevToolsActivePort'));
  const port = Number(active.trim().split(/\r?\n/u)[0]);
  const version = await cdpHttp(port, '/json/version');
  return {
    child, profile, port, version,
    async stop() {
      child.kill('SIGTERM');
      await Promise.race([new Promise((resolvePromise) => child.once('exit', resolvePromise)), sleep(1500)]);
      if (child.exitCode == null) child.kill('SIGKILL');
      await rm(profile, { recursive: true, force: true });
    },
  };
}
async function createPage(chrome) {
  const target = await cdpHttp(chrome.port, `/json/new?${encodeURIComponent('about:blank')}`, { method: 'PUT' });
  const cdp = new CdpConnection(target.webSocketDebuggerUrl);
  await cdp.open();
  await Promise.all([
    cdp.send('Page.enable'), cdp.send('Runtime.enable'), cdp.send('Network.enable'), cdp.send('Log.enable'),
  ]);
  await cdp.send('Network.setCacheDisabled', { cacheDisabled: true });
  return cdp;
}
async function evaluate(cdp, expression) {
  const result = await cdp.send('Runtime.evaluate', {
    expression, awaitPromise: true, returnByValue: true, userGesture: true,
  });
  if (result.exceptionDetails) throw new Error(`Browser evaluation failed: ${normalized(result.exceptionDetails.text)}`);
  return result.result?.value;
}
async function waitForExpression(cdp, expression, description, timeout = 30_000) {
  const deadline = Date.now() + timeout;
  let last = null;
  while (Date.now() < deadline) {
    try {
      last = await evaluate(cdp, expression);
      if (last) return;
    } catch {
      // Navigation can replace the execution context.
    }
    await sleep(70);
  }
  throw new Error(`Timed out waiting for ${description}; last=${JSON.stringify(last)}`);
}
const codeReady = `Boolean(document.querySelector('.repository-toolbar'))
  && Boolean(document.querySelector('.code-browser'))
  && Boolean(document.querySelector('.repository-readme-content'))
  && document.querySelectorAll('.file-row').length === 3
  && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`;
async function navigate(cdp) {
  await cdp.send('Page.navigate', { url: entry });
  await waitForExpression(cdp, codeReady, 'deployed repository Code destination');
  await evaluate(cdp, 'new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)))');
}
async function setPhysicalViewport(cdp, width, height) {
  await cdp.send('Emulation.setDeviceMetricsOverride', {
    width, height, deviceScaleFactor: 1, mobile: false,
    screenWidth: width, screenHeight: height, positionX: 0, positionY: 0,
    dontSetVisibleSize: false,
  });
  await waitForExpression(cdp, `innerWidth === ${width} && innerHeight === ${height}`, `viewport ${width}x${height}`, 15_000);
  await evaluate(cdp, 'new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)))');
}
async function setMobileViewport(cdp, width, height) {
  await cdp.send('Emulation.setDeviceMetricsOverride', {
    width, height, deviceScaleFactor: 1, mobile: true,
    screenWidth: width, screenHeight: height, positionX: 0, positionY: 0,
    dontSetVisibleSize: false,
  });
  await waitForExpression(cdp, `innerWidth === ${width} && innerHeight === ${height}`, `mobile viewport ${width}x${height}`);
  await waitForExpression(cdp, codeReady, `repository Code at ${width}x${height}`);
  await evaluate(cdp, 'new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)))');
}

const surfaceExpression = String.raw`(() => {
  const numeric = (value) => Number.parseFloat(value || '0');
  const visible = (node) => { if (!node) return false; const box=node.getBoundingClientRect(); const style=getComputedStyle(node); return box.width>0 && box.height>0 && style.display!=='none' && style.visibility!=='hidden' && Number(style.opacity)!==0; };
  const box = (node, content=false) => { if (!node) return { present:false, visible:false, left:-1, right:-1, top:-1, bottom:-1, width:-1, height:-1, position:'', transform:'', normalFlow:false }; const rect=node.getBoundingClientRect(); const style=getComputedStyle(node); const left=content ? rect.left+numeric(style.borderLeftWidth)+numeric(style.paddingLeft) : rect.left; const right=content ? rect.right-numeric(style.borderRightWidth)-numeric(style.paddingRight) : rect.right; return { present:true, visible:visible(node), left, right, top:rect.top, bottom:rect.bottom, width:right-left, height:rect.height, position:style.position, transform:style.transform, normalFlow:node.isConnected && !['absolute','fixed'].includes(style.position) && style.transform==='none' }; };
  const follows=(left,right)=>Boolean(left&&right&&(left.compareDocumentPosition(right)&Node.DOCUMENT_POSITION_FOLLOWING));
  const header=document.querySelector('.global-bar__inner'); const context=document.querySelector('.context-bar'); const identity=document.querySelector('.repository-identity'); const tabs=document.querySelector('.repository-tabs'); const workspace=document.querySelector('.workspace-grid'); const primary=document.querySelector('.repository-primary'); const toolbar=document.querySelector('.repository-toolbar'); const frame=document.querySelector('.code-browser'); const readme=document.querySelector('.project-document'); const readmeContent=document.querySelector('.repository-readme-content'); const sidebar=document.querySelector('.repository-sidebar');
  const surfaces={ globalHeaderContent:box(header,true), contextBar:box(context), repositoryIdentity:box(identity), repositoryTabs:box(tabs), workspaceGrid:box(workspace), repositoryPrimary:box(primary), repositoryToolbar:box(toolbar), fileFrame:box(frame), readmeSurface:box(readme), readmeContent:box(readmeContent), sidebar:box(sidebar) };
  const actionable='a[href],button:not(:disabled),input:not(:disabled),select:not(:disabled),textarea:not(:disabled),summary,[role="button"]:not([aria-disabled="true"]),[role="link"]';
  const targets=[...new Set([...document.querySelectorAll(actionable)])].filter(visible).map((node)=>{const rect=node.getBoundingClientRect(); return {name:node.getAttribute('aria-label')||node.textContent.replace(/\s+/g,' ').trim().slice(0,120)||node.tagName.toLowerCase(),left:rect.left,right:rect.right,top:rect.top,bottom:rect.bottom,width:rect.width,height:rect.height,clipped:rect.left < -0.5 || rect.right > document.documentElement.clientWidth + 0.5};});
  let overlapCount=0; for(let left=0;left<targets.length;left+=1){for(let right=left+1;right<targets.length;right+=1){const a=targets[left],b=targets[right];const width=Math.max(0,Math.min(a.right,b.right)-Math.max(a.left,b.left));const height=Math.max(0,Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top));if(width*height>4) overlapCount+=1;}}
  const labelFor=(node)=>node.closest('.planned-toolbar-region')?.querySelector('.planned-overflow-label')??null;
  const scrollRegions=[...document.querySelectorAll('body *')].filter(visible).filter((node)=>{const style=getComputedStyle(node);return node.scrollWidth>node.clientWidth+1&&['auto','scroll'].includes(style.overflowX);}).map((node)=>{const label=labelFor(node);return {className:String(node.className),scrollWidth:node.scrollWidth,clientWidth:node.clientWidth,overflowPixels:node.scrollWidth-node.clientWidth,selectorExact:node.matches('.planned-toolbar-scroll')&&node.classList.length===1,label:label?.textContent.trim()??'',labelVisible:visible(label)};});
  const workspaceBox=workspace?.getBoundingClientRect(); const primaryBox=primary?.getBoundingClientRect(); const sidebarBox=sidebar?.getBoundingClientRect();
  const pageScrollWidth=Math.max(document.documentElement.scrollWidth,document.body.scrollWidth);
  return {
    outerWidth,outerHeight,innerWidth,innerHeight,clientWidth:document.documentElement.clientWidth,pageScrollWidth,pageOverflowPixels:Math.max(0,pageScrollWidth-document.documentElement.clientWidth),
    surfaces,targets,clippedTargets:targets.filter((target)=>target.clipped),overlapCount,
    minimumTargetWidth:Math.min(...targets.map((target)=>target.width)),minimumTargetHeight:Math.min(...targets.map((target)=>target.height)),
    normalFlowOrder:follows(identity,tabs)&&follows(tabs,workspace)&&follows(primary,sidebar),scrollRegions,
    toolbarReflow:{label:document.querySelector('.planned-overflow-label')?.textContent.trim()??'',labelVisible:visible(document.querySelector('.planned-overflow-label')),scrollWidth:document.querySelector('.planned-toolbar-scroll')?.scrollWidth??-1,clientWidth:document.querySelector('.planned-toolbar-scroll')?.clientWidth??-1},
    workspaceMode:sidebarBox&&primaryBox?(sidebarBox.top>=primaryBox.bottom-1?'stacked':'two-column'):'missing',
    internalGrid:{workspaceWidth:workspaceBox?.width??-1,primaryWidth:primaryBox?.width??-1,gap:primaryBox&&sidebarBox?sidebarBox.left-primaryBox.right:-1,sidebarWidth:sidebarBox?.width??-1},
    canonicalContext:{pathVisible:identity?.textContent.includes('manticore/magrathea/git')===true,refVisible:document.body.innerText.includes('refs/heads/main'),sectionVisible:document.querySelector('[data-widget-id="code-navigation"]')?.textContent.includes('Code')===true},
  };
})()`;

const geometryExpression = String.raw`(() => {
  const ids=['planned-branch-selector','planned-branches-destination','planned-tags-destination','planned-go-to-file','planned-add-file','planned-code'];
  const rect=(node)=>{const box=node.getBoundingClientRect();return {left:box.left,right:box.right,top:box.top,bottom:box.bottom,width:box.width,height:box.height};};
  const byId=(id)=>document.querySelector('[data-control-id="'+id+'"],[data-widget-id="'+id+'"]');
  const workspace=document.querySelector('.workspace-grid');const primary=document.querySelector('.repository-primary');const sidebar=document.querySelector('.repository-sidebar');const toolbar=document.querySelector('.repository-toolbar');const frame=document.querySelector('.code-browser');const commit=document.querySelector('.commit-row');
  const controls=ids.map((id)=>{const root=byId(id);const surface=root.querySelector('[data-control-surface]');const reason=root.querySelector('.planned-reason');const style=getComputedStyle(surface);const range=document.createRange();range.selectNodeContents(reason);return{id,...rect(surface),border:Math.max(...['Top','Right','Bottom','Left'].map((side)=>Number.parseFloat(style['border'+side+'Width']||'0'))),radius:Number.parseFloat(style.borderTopLeftRadius||'0'),reasonBaseline:range.getBoundingClientRect().bottom};});
  const workspaceBox=rect(workspace);const primaryBox=rect(primary);const sidebarBox=rect(sidebar);const toolbarBox=rect(toolbar);const frameBox=rect(frame);const code=controls.at(-1);const add=controls.at(-2);const go=controls.find((item)=>item.id==='planned-go-to-file');const spread=(values)=>Math.max(...values)-Math.min(...values);
  return {controls,workspaceWidth:workspaceBox.width,primaryWidth:primaryBox.width,sidebarWidth:sidebarBox.width,mainSidebarGap:sidebarBox.left-primaryBox.right,goToFileWidth:go.width,commitHeight:rect(commit).height,fileRowHeights:[...document.querySelectorAll('.file-row')].map((node)=>rect(node).height),toolbarFrameLeftDelta:Math.abs(toolbarBox.left-frameBox.left),toolbarFrameRightDelta:Math.abs(toolbarBox.right-frameBox.right),toolbarFrameVerticalDelta:Math.abs(toolbarBox.bottom-frameBox.top),sidebarTopDelta:Math.abs(sidebarBox.top-toolbarBox.top),controlTopSpread:spread(controls.map((item)=>item.top)),controlHeightSpread:spread(controls.map((item)=>item.height)),reasonBaselineSpread:spread(controls.map((item)=>item.reasonBaseline)),toolbarSidebarIntrusion:Math.max(0,Math.max(...controls.map((item)=>item.right))-sidebarBox.left),addCodeGap:code.left-add.right,codeFrameRightDelta:Math.abs(code.right-frameBox.right),codeWidth:code.width,codeHeight:code.height,codeBackground:getComputedStyle(byId('planned-code').querySelector('[data-control-surface]')).backgroundColor,codeLabel:byId('planned-code').querySelector('[data-primary-label]').textContent.trim(),codeDividerCount:byId('planned-code').querySelectorAll('[data-split-boundary]').length};
})()`;

function sharedOuterAxis(evidence, expected) {
  const names = ['globalHeaderContent', 'contextBar', 'repositoryIdentity', 'repositoryTabs', 'workspaceGrid'];
  return names.every((name) => closeTo(evidence.surfaces[name].left, expected.left)
    && closeTo(evidence.surfaces[name].right, expected.right));
}
function nestedInsideAxis(evidence, expected) {
  const names = ['repositoryPrimary', 'repositoryToolbar', 'fileFrame', 'readmeSurface', 'readmeContent', 'sidebar'];
  return names.every((name) => evidence.surfaces[name].left >= expected.left - 1
    && evidence.surfaces[name].right <= expected.right + 1);
}
function allNormalAndContained(evidence) {
  return Object.values(evidence.surfaces).every((surface) => surface.present && surface.visible
    && surface.normalFlow && surface.left >= -1 && surface.right <= evidence.clientWidth + 1)
    && evidence.normalFlowOrder;
}
function permittedScrollOnly(evidence) {
  return evidence.scrollRegions.length <= 1 && evidence.scrollRegions.every((region) => (
    region.selectorExact && region.labelVisible && region.label === toolbarLabel
  ));
}
function assertResponsive(key, evidence, expected) {
  check(`${key} exact requested viewport and CSS client`,
    evidence.innerWidth === Number(key.split('x')[0])
      && evidence.innerHeight === Number(key.split('x')[1])
      && evidence.clientWidth === expected.clientWidth,
    { innerWidth: evidence.innerWidth, innerHeight: evidence.innerHeight, clientWidth: evidence.clientWidth, expected });
  check(`${key} exact shared outer axis`, sharedOuterAxis(evidence, expected), {
    expected: [expected.left, expected.right],
    surfaces: Object.fromEntries(['globalHeaderContent', 'contextBar', 'repositoryIdentity', 'repositoryTabs', 'workspaceGrid']
      .map((name) => [name, [evidence.surfaces[name].left, evidence.surfaces[name].right]])),
  });
  check(`${key} zero page overflow and clipped active targets`,
    evidence.pageOverflowPixels <= 1 && evidence.clippedTargets.length === 0,
    { pageOverflowPixels: evidence.pageOverflowPixels, targetCount: evidence.targets.length, clippedTargets: evidence.clippedTargets });
  check(`${key} normal flow and measured surfaces contained`, allNormalAndContained(evidence), {
    normalFlowOrder: evidence.normalFlowOrder,
    surfaces: Object.fromEntries(Object.entries(evidence.surfaces).map(([name, value]) => [name, { left: value.left, right: value.right, normalFlow: value.normalFlow }])),
  });
  check(`${key} nested repository surfaces remain inside the shared axis`, nestedInsideAxis(evidence, expected), {
    expected: [expected.left, expected.right],
    nested: Object.fromEntries(['repositoryPrimary', 'repositoryToolbar', 'fileFrame', 'readmeSurface', 'readmeContent', 'sidebar']
      .map((name) => [name, [evidence.surfaces[name].left, evidence.surfaces[name].right]])),
  });
  check(`${key} no unauthorized horizontal scroll region`, permittedScrollOnly(evidence), evidence.scrollRegions);
}
function assertDesktop(key, evidence, geometry, expected) {
  assertResponsive(key, evidence, expected);
  check(`${key} preserved exact 1080/808/28/244 grid`,
    closeTo(geometry.workspaceWidth, 1080) && closeTo(geometry.primaryWidth, 808)
      && closeTo(geometry.mainSidebarGap, 28) && closeTo(geometry.sidebarWidth, 244), geometry);
  check(`${key} preserved exact toolbar and row morphology`,
    closeTo(geometry.goToFileWidth, 199) && closeTo(geometry.codeWidth, 97)
      && closeTo(geometry.codeHeight, 31) && geometry.codeBackground === 'rgb(12, 119, 110)'
      && geometry.codeLabel === 'Code' && geometry.codeDividerCount === 0
      && closeTo(geometry.commitHeight, 47) && geometry.fileRowHeights.length === 3
      && geometry.fileRowHeights.every((height) => closeTo(height, 37))
      && geometry.controls.every((control) => closeTo(control.height, 31)
        && closeTo(control.border, 1, 0.25) && closeTo(control.radius, 6)), geometry);
  check(`${key} preserved aligned toolbar/file/sidebar geometry`,
    ['toolbarFrameLeftDelta', 'toolbarFrameRightDelta', 'toolbarFrameVerticalDelta', 'sidebarTopDelta',
      'controlTopSpread', 'controlHeightSpread', 'reasonBaselineSpread', 'toolbarSidebarIntrusion',
      'codeFrameRightDelta'].every((name) => geometry[name] <= 1)
      && closeTo(geometry.addCodeGap, 8), geometry);
}

let chrome;
let cdp;
try {
  chrome = await launchChrome();
  report.browser = {
    product: chrome.version.Browser,
    protocolVersion: chrome.version['Protocol-Version'],
    userAgentSha256: sha256(chrome.version['User-Agent'] ?? ''),
  };
  cdp = await createPage(chrome);
  await setPhysicalViewport(cdp, 1440, 900);
  await navigate(cdp);

  for (const key of Object.keys(expectedDesktop)) {
    const [width, height] = key.split('x').map(Number);
    await setPhysicalViewport(cdp, width, height);
    const surfaces = await evaluate(cdp, surfaceExpression);
    const geometry = await evaluate(cdp, geometryExpression);
    report.desktop[key] = { surfaces, geometry };
    assertDesktop(key, surfaces, geometry, expectedDesktop[key]);
  }

  for (const [key, expected] of Object.entries(requiredBoundaryAxes)) {
    const [width, height] = key.split('x').map(Number);
    await setPhysicalViewport(cdp, width, height);
    const evidence = await evaluate(cdp, surfaceExpression);
    report.requiredBoundaries[key] = evidence;
    assertResponsive(key, evidence, expected);
  }

  for (const width of [870, 871, 872, 1142, 1143, 1144]) {
    const key = `${width}x790`;
    await setPhysicalViewport(cdp, width, 790);
    const evidence = await evaluate(cdp, surfaceExpression);
    report.containerThresholds[key] = evidence;
    check(`${key} zero overflow, clipping, and unauthorized scroll`,
      evidence.pageOverflowPixels <= 1 && evidence.clippedTargets.length === 0 && permittedScrollOnly(evidence),
      { pageOverflowPixels: evidence.pageOverflowPixels, clippedTargets: evidence.clippedTargets, scrollRegions: evidence.scrollRegions });
    check(`${key} shared normal-flow outer axis`,
      allNormalAndContained(evidence) && sharedOuterAxis(evidence, {
        left: evidence.surfaces.globalHeaderContent.left,
        right: evidence.surfaces.globalHeaderContent.right,
      }), evidence.surfaces);
    if (width === 870) check(`${key} primary below 808 capacity`, closeTo(evidence.surfaces.repositoryPrimary.width, 807), evidence.surfaces.repositoryPrimary);
    if (width === 871) check(`${key} primary at 808 capacity`, closeTo(evidence.surfaces.repositoryPrimary.width, 808), evidence.surfaces.repositoryPrimary);
    if (width === 872) check(`${key} primary above 808 capacity`, closeTo(evidence.surfaces.repositoryPrimary.width, 809), evidence.surfaces.repositoryPrimary);
    if (width === 1142) check(`${key} workspace below 1080 remains stacked`, closeTo(evidence.surfaces.workspaceGrid.width, 1079) && evidence.workspaceMode === 'stacked', { width: evidence.surfaces.workspaceGrid.width, mode: evidence.workspaceMode });
    if (width === 1143) check(`${key} workspace at 1080 becomes two-column`, closeTo(evidence.surfaces.workspaceGrid.width, 1080) && evidence.workspaceMode === 'two-column', { width: evidence.surfaces.workspaceGrid.width, mode: evidence.workspaceMode });
    if (width === 1144) check(`${key} workspace above capacity remains bounded`, closeTo(evidence.surfaces.workspaceGrid.width, 1080) && evidence.workspaceMode === 'two-column', { width: evidence.surfaces.workspaceGrid.width, mode: evidence.workspaceMode });
  }

  await setMobileViewport(cdp, 390, 844);
  const mobile = await evaluate(cdp, surfaceExpression);
  report.mobile['390x844'] = mobile;
  const mobileAxis = { left: 12, right: 378 };
  check('390x844 exact shared 12..378 axis', mobile.clientWidth === 390
    && ['globalHeaderContent', 'contextBar', 'repositoryIdentity', 'repositoryTabs', 'repositoryPrimary', 'sidebar']
      .every((name) => closeTo(mobile.surfaces[name].left, mobileAxis.left)
        && closeTo(mobile.surfaces[name].right, mobileAxis.right)), mobile.surfaces);
  check('390x844 zero page overflow, clipping, and overlap',
    mobile.pageOverflowPixels === 0 && mobile.clippedTargets.length === 0 && mobile.overlapCount === 0,
    { pageOverflowPixels: mobile.pageOverflowPixels, clippedTargets: mobile.clippedTargets, overlapCount: mobile.overlapCount });
  check('390x844 primary precedes sidebar with canonical path/ref/section visible',
    mobile.normalFlowOrder && mobile.workspaceMode === 'stacked'
      && Object.values(mobile.canonicalContext).every(Boolean),
    { normalFlowOrder: mobile.normalFlowOrder, workspaceMode: mobile.workspaceMode, canonicalContext: mobile.canonicalContext });
  check('390x844 only labelled planned-toolbar-scroll overflows',
    mobile.scrollRegions.length === 1 && permittedScrollOnly(mobile)
      && mobile.scrollRegions[0].overflowPixels > 0,
    mobile.scrollRegions);
  check('390x844 active targets are at least 44x44 CSS pixels',
    mobile.minimumTargetWidth >= 43.5 && mobile.minimumTargetHeight >= 43.5,
    { targetCount: mobile.targets.length, minimumTargetWidth: mobile.minimumTargetWidth, minimumTargetHeight: mobile.minimumTargetHeight });

  const storage = await evaluate(cdp, `(async () => {
    const databases = typeof indexedDB?.databases === 'function' ? await indexedDB.databases() : [];
    const cacheNames = typeof globalThis.caches?.keys === 'function' ? await globalThis.caches.keys() : [];
    const registrations = typeof navigator.serviceWorker?.getRegistrations === 'function' ? await navigator.serviceWorker.getRegistrations() : [];
    const dom = document.documentElement.outerHTML;
    const globals = Object.keys(globalThis).filter((name) => /auth|bearer|token|credential|password|secret|api[-_]?key/iu.test(name));
    const benignStandardGlobals = ['credentialless'];
    return { url:location.href,localStorageKeys:Object.keys(localStorage),sessionStorageKeys:Object.keys(sessionStorage),cookieLength:document.cookie.length,indexedDbNames:databases.map((entry)=>entry.name??''),cacheNames,serviceWorkerScopes:registrations.map((entry)=>entry.scope),sensitiveGlobalNames:globals,benignStandardGlobals:globals.filter((name)=>benignStandardGlobals.includes(name)),unexpectedSensitiveGlobalNames:globals.filter((name)=>!benignStandardGlobals.includes(name)),domCredentialFinding:/\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b|Bearer\\s+(?:eyJ|[A-Za-z0-9._~-]{20,})|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/iu.test(dom)};
  })()`);
  report.storage = storage;
  check('geometry browser storage, cookies, globals, caches, and service workers are clean',
    storage.localStorageKeys.length === 0 && storage.sessionStorageKeys.length === 0
      && storage.cookieLength === 0 && storage.indexedDbNames.length === 0
      && storage.cacheNames.length === 0 && storage.serviceWorkerScopes.length === 0
      && storage.unexpectedSensitiveGlobalNames.length === 0 && !storage.domCredentialFinding,
    storage);

  const requestMethods = cdp.requests.map((request) => request.method);
  const responseFailures = cdp.responses.filter((response) => response.status >= 400);
  report.network = {
    requestCount: cdp.requests.length,
    responseCount: cdp.responses.length,
    methods: Object.fromEntries([...new Set(requestMethods)].sort().map((method) => [method, requestMethods.filter((value) => value === method).length])),
    apiRequestCount: cdp.requests.filter((request) => new URL(request.url).pathname.startsWith('/api/')).length,
    mutationRequestCount: cdp.requests.filter((request) => !['GET', 'HEAD', 'OPTIONS'].includes(request.method)).length,
    crossOriginRequestCount: cdp.requests.filter((request) => request.origin !== origin).length,
    sensitiveQueryRequestCount: cdp.requests.filter((request) => request.sensitiveQuery).length,
    userInfoRequestCount: cdp.requests.filter((request) => request.userInfo).length,
    failedResponseCount: responseFailures.length,
    loadingFailureCount: cdp.failures.length,
    consoleErrorCount: cdp.consoleErrors.length,
    unexpectedResponses: responseFailures,
    loadingFailures: cdp.failures,
    consoleErrors: cdp.consoleErrors,
    ...cdp.audit,
  };
  check('geometry network is same-origin GET-only credential-free and error-free',
    report.network.requestCount > 0 && report.network.apiRequestCount > 0
      && report.network.mutationRequestCount === 0 && report.network.crossOriginRequestCount === 0
      && report.network.sensitiveQueryRequestCount === 0 && report.network.userInfoRequestCount === 0
      && report.network.failedResponseCount === 0 && report.network.loadingFailureCount === 0
      && report.network.consoleErrorCount === 0 && report.network.authorizationHeaderRequestCount === 0
      && report.network.cookieHeaderRequestCount === 0 && report.network.credentialMaterialRequestHeaderCount === 0
      && report.network.setCookieResponseCount === 0 && report.network.credentialMaterialResponseHeaderCount === 0,
    report.network);
} catch (error) {
  report.failures.push({ name: 'geometry probe execution', evidence: { message: error.message } });
} finally {
  cdp?.close();
  await chrome?.stop();
  report.finishedAt = new Date().toISOString();
  report.counts = {
    checks: report.checks.length,
    passed: report.checks.filter((item) => item.passed).length,
    failed: report.failures.length,
    desktopViewports: Object.keys(report.desktop).length,
    requiredBoundaryViewports: Object.keys(report.requiredBoundaries).length,
    thresholdViewports: Object.keys(report.containerThresholds).length,
    mobileViewports: Object.keys(report.mobile).length,
  };
  report.outcome = report.failures.length === 0 ? 'PASS' : 'FAIL';
  await mkdir(resolve(output, '..'), { recursive: true });
  await writeFile(output, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
  console.log(`REQ_WEB_003_V9_GEOMETRY_${report.outcome} checks=${report.counts.passed}/${report.counts.checks} required=${report.counts.requiredBoundaryViewports} thresholds=${report.counts.thresholdViewports}`);
  if (report.failures.length > 0) console.error(JSON.stringify(report.failures, null, 2));
}
process.exitCode = report.outcome === 'PASS' ? 0 : 1;
