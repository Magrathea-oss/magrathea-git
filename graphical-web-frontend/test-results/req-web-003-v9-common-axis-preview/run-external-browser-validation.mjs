#!/usr/bin/env node
/**
 * External V9 common-axis preview validation for REQ-WEB-003.
 *
 * The harness drives the pinned .161 preview and its protected real backend without
 * login, credential entry, browser-managed authentication, response interception,
 * or client-side data fixtures. User journeys use only Chrome DevTools Protocol
 * physical pointer and keyboard input. The checks preserve approved V8 morphology,
 * real-data truth, accessibility, navigation, and the browser credential boundary;
 * the companion geometry probe validates the V9 common-axis correction.
 */
import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { copyFile, mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = resolve(__filename, '..');
const LIVE_ORIGIN = process.env.LIVE_ORIGIN || 'http://192.168.5.161:8083';
const LIVE_DOCUMENT = `${LIVE_ORIGIN}/app/index.html`;
const LIVE_ENTRY = `${LIVE_DOCUMENT}#/groups`;
const BASELINE_ID = 'BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1';
const BASELINE_RECEIPT_SHA256 = '4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395';
const SOURCE_COMMIT = '0ae85a9ef77ccd9d82749f5296b9558fb6bbd482';
const SOURCE_TREE = '4bed6000a2f588599ba9e8fccbeb313b53c86e57';
const FEATURE_SHA256 = '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c';
const PRODUCTION_COMMIT = SOURCE_COMMIT;
const RETAINED_BASELINE_ID = 'BL-REQWEB-FORGE-UX-V3-APPROVAL-v1';
const RETAINED_V8_IMPLEMENTATION_BASELINE_ID = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';
const RETAINED_V8_IMPLEMENTATION_RECEIPT_SHA256 = 'b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9';
const JOURNEY_CATEGORY = 'trusted-journey-and-lifecycle';
const V8_CATEGORY = 'v8-morphology-and-truth';
const LOCAL_LABEL_CATEGORY = 'local-label-and-canonical-identity';
const NO_LOGIN_CATEGORY = 'no-login-security-boundary';
const REQUIREMENT_ID = 'REQ-WEB-003';
const PINNED_REMOTE_BOUNDARY = Object.freeze({
  activeManifestSha256: '4e3935fce996afedd720ab42e360a55136d1f7dcb5bff3b70952b1320220bebd',
  containerId: '22aa4eb00a9f5e7e728925e00540ebf2a1100cfc2501d7c132e9f59918d6dff6',
  imageId: 'sha256:92ead3ea59cf2258eadcab3cc0286ea886fab696a16b56745e39b2ea75de42f0',
  imageReference: 'magrathea-spa-visual:no-login-preview-v1',
  backendContainerId: 'd5db6d2cb6bda2f7c9db4b6b6db9b4c497bce90025209c4dbaa6396da0aa5fc2',
  backendImageId: 'sha256:b46a9736e7b156deaf9466b761797a2817c139b97b148d2590cb017d27a01631',
  indexSha256: '69ae57093a05c06d46c90f94e037146276937d0fcae881f7fcc5466edca2d004',
  javascriptPath: '/app/assets/index-CfyDo0_a.js',
  javascriptSha256: '37704e24db506d30f2752df870474d698b863599a55dacce198b914ab71bc3eb',
  stylesheetPath: '/app/assets/index-RRphaBW6.css',
  stylesheetSha256: 'fe9061260f93adb55810eb5e51b38800432a7443d070140b8de0c930b6573c83',
  iconManifestPath: '/app/assets/forge-icons-v3/icon-provenance.json',
  iconManifestSha256: 'bbda2ac16f129812db387d88820a31a940e3fdb132f31a07221245e3a3ccf147',
  proxySha256: 'cee3c7eab232e758951da29d0b37fb69f34d9859f63e1e9b467bd33952b2c66b',
});
const TRUSTED_EVENT_BINDING = '__reqWebPhysicalActivation';
const REPOSITORY_PATH = 'manticore/magrathea/git';
const PARENT_NAMESPACE = 'manticore/magrathea';
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/u;
const OBJECT_ID_PATTERN = /^[0-9a-f]{40}$/u;
const UNAVAILABLE_REPOSITORY_ID = '00000000-0000-4000-8000-000000000000';
const EXPECTED_ICON_PROVENANCE_SHA256 = 'bbda2ac16f129812db387d88820a31a940e3fdb132f31a07221245e3a3ccf147';
const LAYOUT_STABILITY_TIMEOUT_MS = 3_000;
const LAYOUT_STABILITY_SAMPLE_INTERVAL_MS = 80;
const LAYOUT_STABLE_SAMPLE_COUNT = 3;
const LAYOUT_STABILITY_TOLERANCE_PX = 0.5;
const EXPECTED_WIDGETS = Object.freeze({
  live: Object.freeze([
    'repository-identity',
    'current-ref',
    'latest-commit',
    'file-workbench',
    'project-document',
    'about-summary',
    'repository-collection-action',
  ]),
  derivedLive: Object.freeze([
    'code-navigation',
    'commits-navigation',
    'pull-requests-navigation',
  ]),
  planned: Object.freeze([
    'planned-branch-selector',
    'planned-branches-destination',
    'planned-tags-destination',
    'planned-go-to-file',
    'planned-add-file',
    'planned-code',
    'planned-releases',
    'planned-packages-artifacts',
    'planned-contributors',
    'planned-languages',
  ]),
});
const EXPECTED_TOOLBAR = Object.freeze([
  Object.freeze({ id: 'planned-branch-selector', label: 'main', reason: 'No selection' }),
  Object.freeze({ id: 'planned-branches-destination', label: 'Branches', reason: 'Absent' }),
  Object.freeze({ id: 'planned-tags-destination', label: 'Tags', reason: 'Absent' }),
  Object.freeze({ id: 'planned-go-to-file', label: 'Go to file', reason: 'No browser' }),
  Object.freeze({ id: 'planned-add-file', label: 'Add file', reason: 'No write' }),
  Object.freeze({ id: 'planned-code', label: 'Code', reason: 'No link' }),
]);
const EXPECTED_SIDEBAR = Object.freeze([
  Object.freeze({ id: 'planned-releases', label: 'Releases', reason: 'Release relation unavailable' }),
  Object.freeze({ id: 'planned-packages-artifacts', label: 'Packages / Artifacts', reason: 'Package or artifact relation unavailable' }),
  Object.freeze({ id: 'planned-contributors', label: 'Contributors', reason: 'Contributor relation unavailable' }),
  Object.freeze({ id: 'planned-languages', label: 'Languages', reason: 'Language data unavailable' }),
]);
const EXPECTED_SEMANTIC_ICON_IDS = Object.freeze([
  'semantic-repository',
  'semantic-codebase',
  'semantic-users',
]);
const EXPECTED_FORGE_ICON_IDS = Object.freeze([
  'forge-orbit',
  'forge-code',
  'forge-branch-ref',
  'forge-commit',
  'forge-pull-request',
  'forge-file',
  'forge-directory',
  'forge-release',
  'forge-package-artifact',
  'forge-collection',
  'forge-chevron',
]);
const SEMANTIC_DESTINATION_KEYS = Object.freeze([
  'manticore',
  'manticore/magrathea',
  'repository-code',
  'repository-commits',
  'project.md',
  'pull-requests',
  'pull-request-42',
]);
const SAME_DESTINATION_ACTION_NAMES = new Set([
  'desktop:code',
  'narrow:code',
  'keyboard-desktop:code-current',
  'keyboard-narrow:code-current',
]);
const EXPECTED_MOBILE_JOURNEY_ITEMS = Object.freeze([
  Object.freeze({ key: 'code-navigation', expectedMode: 'selected-current-inert' }),
  Object.freeze({ key: 'commits-navigation', expectedMode: 'actionable' }),
  Object.freeze({ key: 'pull-requests-navigation', expectedMode: 'actionable' }),
  Object.freeze({ key: 'latest-commit', expectedMode: 'actionable' }),
  Object.freeze({ key: 'repository-collection-action', expectedMode: 'actionable' }),
  Object.freeze({ key: 'file:pom.xml', expectedMode: 'actionable' }),
  Object.freeze({ key: 'file:project.md', expectedMode: 'actionable' }),
  Object.freeze({ key: 'directory:src', expectedMode: 'actionable' }),
]);
const EXPECTED_POINTER_ACTIONS = Object.freeze({
  desktop: Object.freeze([
    'desktop:manticore',
    'desktop:manticore-magrathea',
    'desktop:manticore-magrathea-git',
    'desktop:code',
    'desktop:commits',
    'desktop:project-md',
    'desktop:pull-requests',
    'desktop:pull-request-42',
    'desktop:groups-breadcrumb',
  ]),
  narrow: Object.freeze([
    'narrow:manticore',
    'narrow:manticore-magrathea',
    'narrow:manticore-magrathea-git',
    'narrow:code',
    'narrow:commits',
    'narrow:project-md',
    'narrow:pull-requests',
    'narrow:pull-request-42',
    'narrow:groups-breadcrumb',
  ]),
});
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
  reference: { width: 1311, height: 790, mobile: false },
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

const SENSITIVE_QUERY_NAME = /(?:auth(?:orization)?|bearer|jwt|token|credential|password|secret|api[-_]?key|bootstrap)/iu;
const JWT_VALUE = /(?:^|[^A-Za-z0-9_-])eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}(?:$|[^A-Za-z0-9_-])/u;
const AUTH_VALUE = /^(?:Bearer|Basic)\s+\S+/iu;

function inspectUrlCredentialBoundary(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    const sensitiveQueryNames = [];
    let sensitiveQueryValueCount = 0;
    for (const [name, value] of parsed.searchParams) {
      const sensitiveName = SENSITIVE_QUERY_NAME.test(name);
      const sensitiveValue = JWT_VALUE.test(` ${value} `) || AUTH_VALUE.test(value);
      if (sensitiveName) sensitiveQueryNames.push(name);
      if (sensitiveValue) sensitiveQueryValueCount += 1;
      if (sensitiveName || sensitiveValue) parsed.searchParams.set(name, '<redacted>');
    }
    const userInfoPresent = parsed.username.length > 0 || parsed.password.length > 0;
    if (userInfoPresent) {
      parsed.username = '<redacted>';
      parsed.password = '';
    }
    return {
      sanitizedUrl: parsed.href,
      sensitiveQueryNames: [...new Set(sensitiveQueryNames)].sort(),
      sensitiveQueryValueCount,
      userInfoPresent,
      malformed: false,
    };
  } catch {
    return {
      sanitizedUrl: '<unparseable-url>',
      sensitiveQueryNames: [],
      sensitiveQueryValueCount: 0,
      userInfoPresent: false,
      malformed: true,
    };
  }
}

function scanCredentialMaterial(source) {
  const patterns = {
    testBearerBootstrapMarkers: /__MAGRATHEA_TEST_BEARER__/gu,
    credentialExchangeReferences: /local-credential-exchange/gu,
    jwtValues: /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/gu,
    opaqueBearerValues: /Bearer\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/giu,
    privateKeyBlocks: /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/gu,
    assignedClientSecrets: /client[_-]?secret\s*[:=]\s*["'][^"']+["']/giu,
    assignedApiKeys: /api[_-]?key\s*[:=]\s*["'][^"']+["']/giu,
  };
  const counts = Object.fromEntries(Object.entries(patterns).map(([name, pattern]) => (
    [name, [...String(source).matchAll(pattern)].length]
  )));
  return {
    counts,
    total: Object.values(counts).reduce((sum, count) => sum + count, 0),
  };
}

function locator(selector, text = null, exact = true) {
  return { selector, text, exact };
}

function sameStringSet(actual, expected) {
  return actual.length === expected.length
    && new Set(actual).size === actual.length
    && expected.every((value) => actual.includes(value));
}

function requiredInventory(actualNames, expectedNames) {
  const counts = new Map();
  for (const name of actualNames) counts.set(name, (counts.get(name) ?? 0) + 1);
  return {
    passed: actualNames.length === expectedNames.length
      && expectedNames.every((name) => counts.get(name) === 1),
    expected: expectedNames,
    actual: actualNames,
    missing: expectedNames.filter((name) => !counts.has(name)),
    unexpected: actualNames.filter((name) => !expectedNames.includes(name)),
    duplicates: [...counts.entries()].filter(([, count]) => count > 1)
      .map(([name, count]) => ({ name, count })),
  };
}

async function inspectDeploymentAssets() {
  const evidence = {
    expectedRemoteBoundary: PINNED_REMOTE_BOUNDARY,
    verificationScope: 'Independently fetched HTTP bytes, content hashes, content-hashed paths, icon manifest, and credential-material scans. Container/image/proxy pins are corroborated separately without reading proxy configuration.',
    entry: LIVE_ENTRY,
    index: null,
    bundle: null,
    stylesheet: null,
    iconManifest: null,
    contentHashedJavascriptAndStylesheet: false,
    passed: false,
    error: null,
  };
  try {
    const indexResponse = await fetch(LIVE_DOCUMENT, { cache: 'no-store', credentials: 'omit' });
    const indexBytes = Buffer.from(await indexResponse.arrayBuffer());
    const indexSource = indexBytes.toString('utf8');
    const moduleMatch = indexSource.match(/<script[^>]+type="module"[^>]+src="([^"]+\.js)"/i);
    const stylesheetMatch = indexSource.match(/<link[^>]+href="([^"]+\.css)"/i);
    const bundleUrl = moduleMatch == null ? null : new URL(moduleMatch[1], LIVE_DOCUMENT);
    const stylesheetUrl = stylesheetMatch == null ? null : new URL(stylesheetMatch[1], LIVE_DOCUMENT);
    const iconManifestUrl = new URL(PINNED_REMOTE_BOUNDARY.iconManifestPath, LIVE_ORIGIN);
    const [bundleResponse, stylesheetResponse, iconManifestResponse] = await Promise.all([
      bundleUrl == null ? null : fetch(bundleUrl, { cache: 'no-store', credentials: 'omit' }),
      stylesheetUrl == null ? null : fetch(stylesheetUrl, { cache: 'no-store', credentials: 'omit' }),
      fetch(iconManifestUrl, { cache: 'no-store', credentials: 'omit' }),
    ]);
    const [bundleBytes, stylesheetBytes, iconManifestBytes] = await Promise.all([
      bundleResponse == null ? Buffer.alloc(0) : bundleResponse.arrayBuffer().then(Buffer.from),
      stylesheetResponse == null ? Buffer.alloc(0) : stylesheetResponse.arrayBuffer().then(Buffer.from),
      iconManifestResponse.arrayBuffer().then(Buffer.from),
    ]);
    const bundleSource = bundleBytes.toString('utf8');
    const stylesheetSource = stylesheetBytes.toString('utf8');
    const iconManifestSource = iconManifestBytes.toString('utf8');
    const scannableDeploymentSources = [
      indexSource, bundleSource, stylesheetSource, iconManifestSource,
    ];
    const forbiddenRefreshMarkers = Object.fromEntries([
      'refresh-repository-action', 'forge-refresh', 'refresh-slot', 'refresh-spacer',
    ].map((marker) => [marker, scannableDeploymentSources
      .reduce((count, source) => count + source.split(marker).length - 1, 0)]));
    const forbiddenVendorIdentifiers = Object.fromEntries([
      'github', 'gitlab', 'octicon', 'octocat', 'invertocat', 'tanuki',
    ].map((identifier) => [identifier, scannableDeploymentSources
      .reduce((count, source) => count
        + source.toLowerCase().split(identifier).length - 1, 0)]));
    const contentHashedJavascript = bundleUrl != null
      && /^index-[A-Za-z0-9_-]{8,}\.js$/.test(bundleUrl.pathname.split('/').at(-1) ?? '');
    const contentHashedStylesheet = stylesheetUrl != null
      && /^index-[A-Za-z0-9_-]{8,}\.css$/.test(stylesheetUrl.pathname.split('/').at(-1) ?? '');
    const requiredTokens = ['#eef3ef', '#0c776e', '#08282d'];

    evidence.index = {
      url: LIVE_DOCUMENT,
      status: indexResponse.status,
      sha256: sha256(indexBytes),
      expectedSha256: PINNED_REMOTE_BOUNDARY.indexSha256,
      hashMatches: sha256(indexBytes) === PINNED_REMOTE_BOUNDARY.indexSha256,
      bytes: indexBytes.length,
      credentialMaterial: scanCredentialMaterial(indexSource),
    };
    evidence.bundle = bundleUrl == null ? null : {
      url: bundleUrl.href,
      path: bundleUrl.pathname,
      status: bundleResponse.status,
      sha256: sha256(bundleBytes),
      expectedSha256: PINNED_REMOTE_BOUNDARY.javascriptSha256,
      hashMatches: sha256(bundleBytes) === PINNED_REMOTE_BOUNDARY.javascriptSha256,
      pathMatches: bundleUrl.pathname === PINNED_REMOTE_BOUNDARY.javascriptPath,
      contentHashed: contentHashedJavascript,
      bytes: bundleBytes.length,
      credentialMaterial: scanCredentialMaterial(bundleSource),
      defensiveAuthorizationRemovalPresent: bundleSource.includes('Authorization'),
      previewBoundaryPresent: bundleSource.includes('relative-preview-path.invalid')
        && bundleSource.includes('preview requests require a relative /api/** path'),
      forbiddenRefreshMarkers,
      forbiddenVendorIdentifiers,
    };
    evidence.stylesheet = stylesheetUrl == null ? null : {
      url: stylesheetUrl.href,
      path: stylesheetUrl.pathname,
      status: stylesheetResponse.status,
      sha256: sha256(stylesheetBytes),
      expectedSha256: PINNED_REMOTE_BOUNDARY.stylesheetSha256,
      hashMatches: sha256(stylesheetBytes) === PINNED_REMOTE_BOUNDARY.stylesheetSha256,
      pathMatches: stylesheetUrl.pathname === PINNED_REMOTE_BOUNDARY.stylesheetPath,
      contentHashed: contentHashedStylesheet,
      bytes: stylesheetBytes.length,
      credentialMaterial: scanCredentialMaterial(stylesheetSource),
      requiredMagratheaTokens: Object.fromEntries(
        requiredTokens.map((token) => [token, stylesheetSource.toLowerCase().includes(token)]),
      ),
    };
    evidence.iconManifest = {
      url: iconManifestUrl.href,
      path: iconManifestUrl.pathname,
      status: iconManifestResponse.status,
      sha256: sha256(iconManifestBytes),
      expectedSha256: PINNED_REMOTE_BOUNDARY.iconManifestSha256,
      hashMatches: sha256(iconManifestBytes) === PINNED_REMOTE_BOUNDARY.iconManifestSha256,
      bytes: iconManifestBytes.length,
      credentialMaterial: scanCredentialMaterial(iconManifestSource),
    };
    evidence.contentHashedJavascriptAndStylesheet = contentHashedJavascript
      && contentHashedStylesheet;
    evidence.passed = indexResponse.ok
      && evidence.index.hashMatches
      && evidence.index.credentialMaterial.total === 0
      && bundleResponse?.ok === true
      && evidence.bundle.contentHashed
      && evidence.bundle.pathMatches
      && evidence.bundle.hashMatches
      && evidence.bundle.credentialMaterial.total === 0
      && evidence.bundle.defensiveAuthorizationRemovalPresent
      && evidence.bundle.previewBoundaryPresent
      && Object.values(forbiddenRefreshMarkers).every((count) => count === 0)
      && Object.values(forbiddenVendorIdentifiers).every((count) => count === 0)
      && stylesheetResponse?.ok === true
      && evidence.stylesheet.contentHashed
      && evidence.stylesheet.pathMatches
      && evidence.stylesheet.hashMatches
      && evidence.stylesheet.credentialMaterial.total === 0
      && requiredTokens.every((token) => evidence.stylesheet.requiredMagratheaTokens[token])
      && iconManifestResponse.ok
      && evidence.iconManifest.path === PINNED_REMOTE_BOUNDARY.iconManifestPath
      && evidence.iconManifest.hashMatches
      && evidence.iconManifest.credentialMaterial.total === 0;
  } catch (error) {
    evidence.error = String(error?.message ?? error);
  }
  return evidence;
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
    stableCoordinateAdmission: source.includes('waitForStablePointerAdmission')
      && source.includes('sameSemanticActionableTarget'),
    trustedEvent: source.includes('isTrusted'),
    trustedEventMatchesAdmission: source.includes('eventMatchesAdmission')
      && source.includes('eventTargetMatchesHitTest')
      && source.includes('eventActionableMatchesAdmission'),
    destinationSpecificFreshReadiness: source.includes('canonicalDestinationHashExpression')
      && source.includes("document.querySelector('.file-blob-heading')")
      && source.includes("document.querySelector('.file-blob')"),
    explicitProvenanceDiscovery: source.includes('explicitProvenanceReference')
      && source.includes('EXPECTED_ICON_PROVENANCE_SHA256'),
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

function canonicalDestinationHashExpression(key, expectedUrl = null) {
  if (expectedUrl != null) {
    const expectedHash = new URL(expectedUrl).hash;
    if (expectedHash) return `location.hash === ${JSON.stringify(expectedHash)}`;
  }
  const uuid = '[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}';
  const objectId = '[0-9a-f]{40}';
  const patterns = {
    groups: '^#/groups$',
    manticore: `^#/groups/${uuid}$`,
    'manticore/magrathea': `^#/groups/${uuid}$`,
    'repository-collection': `^#/groups/${uuid}$`,
    'repository-code': `^#/repositories/${uuid}/code$`,
    'repository-commits': `^#/repositories/${uuid}/commits(?:/${objectId})?$`,
    'project.md': `^#/repositories/${uuid}/blob/${objectId}/project\\.md$`,
    'pull-requests': `^#/repositories/${uuid}/pull-requests$`,
    'pull-request-42': `^#/repositories/${uuid}/pull-requests/42$`,
  };
  const pattern = patterns[key];
  if (pattern == null) return 'true';
  return `new RegExp(${JSON.stringify(pattern)}, 'u').test(location.hash)`;
}

function destinationReadyExpression(key, expectedUrl = null) {
  const repositoryCanonicalIdentity = `document.querySelector('[data-widget-id="repository-identity"]')?.getAttribute('data-repository-path') === ${JSON.stringify(REPOSITORY_PATH)}`;
  const tabSemanticLabel = (widgetId) => `(() => {
    const tab = document.querySelector('[data-widget-id="${widgetId}"]');
    const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
    const dedicated = tab?.querySelector('.repository-tab-label, .section-tab__label');
    if (dedicated) return normalize(dedicated.textContent);
    const ariaLabel = normalize(tab?.getAttribute('aria-label'));
    if (ariaLabel) return ariaLabel;
    const labelledBy = normalize(tab?.getAttribute('aria-labelledby'));
    return labelledBy ? normalize(document.getElementById(labelledBy)?.textContent) : '';
  })()`;
  const selectedTab = (widgetId, label) => `(
    ${tabSemanticLabel(widgetId)} === ${JSON.stringify(label)}
    && document.querySelector('[data-widget-id="${widgetId}"]')?.getAttribute('aria-current') === 'page'
  )`;
  const codeSelected = selectedTab('code-navigation', 'Code');
  const commitsSelected = selectedTab('commits-navigation', 'Commits');
  const pullRequestsSelected = selectedTab('pull-requests-navigation', 'Pull requests');
  const settled = `document.readyState === 'complete'
    && document.querySelector('#view-region')?.getAttribute('aria-busy') !== 'true'`;
  const canonicalHash = canonicalDestinationHashExpression(key, expectedUrl);
  switch (key) {
    case 'groups':
      return `${settled} && ${canonicalHash} && Boolean(document.querySelector('.view-stack--root'))
        && document.querySelector('#view-region h1')?.textContent.trim() === 'Groups'`;
    case 'manticore':
      return `${settled} && ${canonicalHash} && Boolean(document.querySelector('.view-stack--group'))
        && String(document.querySelector('#view-region h1')?.textContent ?? '').trim().length > 0`;
    case 'manticore/magrathea':
    case 'repository-collection':
      return `${settled} && ${canonicalHash} && Boolean(document.querySelector('.view-stack--group'))
        && String(document.querySelector('#view-region h1')?.textContent ?? '').trim().length > 0
        && Boolean(document.querySelector('.entity-card--repository[data-hal-href]'))`;
    case 'repository-code':
      return `${settled} && ${canonicalHash} && ${repositoryCanonicalIdentity} && ${codeSelected}
        && (document.querySelectorAll('.file-browser-entry').length > 0
          || document.querySelectorAll('[data-widget-id="file-workbench"] tbody tr').length > 0)`;
    case 'repository-commits':
      return `${settled} && ${canonicalHash} && ${repositoryCanonicalIdentity} && ${commitsSelected}
        && document.querySelectorAll('.commit-item').length > 0`;
    case 'project.md':
      return `${settled} && ${canonicalHash} && ${repositoryCanonicalIdentity} && ${codeSelected}
        && document.querySelector('.file-blob-heading')?.textContent.trim() === 'project.md'
        && String(document.querySelector('.file-blob')?.textContent ?? '').trim().length > 0
        && !document.body.innerText.includes('File unavailable')`;
    case 'pull-requests':
      return `${settled} && ${canonicalHash} && ${repositoryCanonicalIdentity} && ${pullRequestsSelected}
        && [...document.querySelectorAll('.pull-request-entry')]
          .some((node) => node.getAttribute('data-pull-request-id') === '42'
            || /(?:PR|Pull request)\\s*#?42\\b/i.test(node.textContent))`;
    case 'pull-request-42':
      return `${settled} && ${canonicalHash} && ${repositoryCanonicalIdentity} && ${pullRequestsSelected}
        && Boolean(document.querySelector('.pull-request-detail-heading'))
        && /42/.test(document.querySelector('.pull-request-detail-heading')?.textContent ?? '')
        && Boolean(document.querySelector('.pull-request-status'))`;
    case 'unavailable-repository':
      return `${settled}
        && /unavailable|not found|forbidden|could not be loaded/i.test(document.body.innerText)`;
    default:
      throw new Error(`Unknown destination readiness key: ${key}`);
  }
}

async function waitForDestination(cdp, key, timeout = 25_000, expectedUrl = null) {
  return waitForExpression(cdp, destinationReadyExpression(key, expectedUrl), timeout);
}

async function documentIdentity(cdp) {
  const frameTree = await cdp.send('Page.getFrameTree');
  const runtime = await evaluate(cdp, `(() => ({
    href: document.URL,
    readyState: document.readyState,
    timeOrigin: performance.timeOrigin,
    navigationStart: performance.getEntriesByType('navigation')[0]?.startTime ?? null,
  }))()`);
  return {
    loaderId: frameTree.frameTree?.frame?.loaderId ?? null,
    frameId: frameTree.frameTree?.frame?.id ?? null,
    ...runtime,
  };
}

async function waitForFreshDocument(cdp, before, timeout = 20_000) {
  const deadline = Date.now() + timeout;
  let latest = null;
  while (Date.now() < deadline) {
    try {
      latest = await documentIdentity(cdp);
      if (latest.readyState === 'complete'
        && latest.loaderId != null
        && latest.loaderId !== before.loaderId
        && latest.timeOrigin !== before.timeOrigin) {
        return latest;
      }
    } catch {
      // A full navigation temporarily replaces the execution context.
    }
    await sleep(50);
  }
  throw new Error(`Fresh document was not observed; before=${JSON.stringify(before)} latest=${JSON.stringify(latest)}`);
}

async function directOpen(cdp, url, destinationKey) {
  const before = await documentIdentity(cdp);
  let blank = before;
  if (before.href !== 'about:blank') {
    await cdp.send('Page.navigate', { url: 'about:blank' });
    blank = await waitForFreshDocument(cdp, before);
  }
  const navigation = await cdp.send('Page.navigate', { url });
  const after = await waitForFreshDocument(cdp, blank);
  await waitForDestination(cdp, destinationKey, 25_000, url);
  return {
    url,
    destinationKey,
    before,
    blank: before.href === 'about:blank' ? null : blank,
    after,
    navigationLoaderId: navigation.loaderId ?? null,
    freshDocument: after.loaderId !== blank.loaderId && after.timeOrigin !== blank.timeOrigin,
  };
}

async function reloadDestination(cdp, destinationKey) {
  const before = await documentIdentity(cdp);
  await cdp.send('Page.reload', { ignoreCache: true });
  const after = await waitForFreshDocument(cdp, before);
  await waitForDestination(cdp, destinationKey, 25_000, before.href);
  return {
    destinationKey,
    before,
    after,
    freshDocument: after.loaderId !== before.loaderId && after.timeOrigin !== before.timeOrigin,
  };
}

async function openRoot(cdp) {
  return directOpen(cdp, LIVE_ENTRY, 'groups');
}

async function captureScreenshot(cdp, outputPath, viewport) {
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
    viewport: { width: viewport.width, height: viewport.height },
    image: { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) },
  };
}

async function finalizeScreenshotArtifacts(artifacts, outputDir, outcome) {
  const prefix = outcome === 'GREEN' ? 'v9-common-axis' : 'v9-common-axis-failed';
  const finalized = [];
  for (const artifact of artifacts) {
    const finalFile = artifact.file.replace(/^live-pending/u, prefix);
    if (finalFile === artifact.file) {
      throw new Error(`Unexpected pending screenshot name: ${artifact.file}`);
    }
    await copyFile(resolve(outputDir, artifact.file), resolve(outputDir, finalFile));
    await rm(resolve(outputDir, artifact.file), { force: true });
    finalized.push({ ...artifact, file: finalFile });
  }
  return finalized;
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
  const dataIdentity = (node) => Object.fromEntries((node?.getAttributeNames?.() ?? [])
    .filter((name) => name.startsWith('data-'))
    .map((name) => [name, node.getAttribute(name)]));
  const accessibleName = (node) => {
    const ariaLabel = String(node?.getAttribute?.('aria-label') ?? '').trim();
    if (ariaLabel) return ariaLabel;
    const labelledBy = String(node?.getAttribute?.('aria-labelledby') ?? '').trim();
    if (labelledBy) {
      const labelledText = labelledBy.split(/\s+/u)
        .map((id) => text(document.getElementById(id)))
        .filter(Boolean)
        .join(' ');
      if (labelledText) return labelledText;
    }
    return text(node);
  };
  const breadcrumbs = [...document.querySelectorAll('.breadcrumb-item, .namespace-breadcrumbs li')].map((item) => {
    const crumb = item.querySelector('.crumb, a, [aria-current="page"]');
    const visibleLabel = text(crumb);
    const canonicalHref = crumb?.getAttribute('href') ?? null;
    const resourceHref = crumb?.getAttribute('data-hal-href') ?? null;
    return {
      text: visibleLabel,
      visibleLabel,
      accessibleName: accessibleName(crumb),
      tag: crumb?.tagName ?? null,
      href: canonicalHref,
      canonicalHref,
      resourceHref,
      dataIdentity: dataIdentity(crumb),
      current: crumb?.getAttribute('aria-current') === 'page',
      inert: crumb?.getAttribute('aria-disabled') === 'true'
        || crumb?.classList.contains('crumb--inert') === true,
    };
  });
  const headingNode = document.querySelector('#view-region h1');
  const headingContext = headingNode?.closest('[data-widget-id], .page-heading') ?? headingNode;
  const heading = {
    visibleLabel: text(headingNode),
    accessibleName: accessibleName(headingNode),
    dataIdentity: dataIdentity(headingContext),
  };
  const entityCards = [...document.querySelectorAll('.entity-card')].map((card) => {
    const titleNode = card.querySelector('.entity-title');
    const visibleLabel = text(titleNode);
    const canonicalHref = card.getAttribute('href');
    const resourceHref = card.getAttribute('data-hal-href');
    return {
      type: card.classList.contains('entity-card--repository') ? 'repository'
        : card.classList.contains('entity-card--group') ? 'group' : 'unknown',
      visibleLabel,
      accessibleName: accessibleName(card),
      canonicalHref,
      resourceHref,
      dataIdentity: dataIdentity(card),
      visible: visible(card) && visible(titleNode),
      tag: card.tagName,
    };
  });
  const repositoryIdentityNode = document.querySelector('[data-widget-id="repository-identity"]');
  const repositoryCanonicalPath = repositoryIdentityNode?.getAttribute('data-repository-path') ?? null;
  const owningNamespaceCrumbs = breadcrumbs.slice(1, -1);
  const owningNamespaceContext = {
    visibleLabel: owningNamespaceCrumbs.map((crumb) => crumb.visibleLabel).join(' / '),
    navigable: owningNamespaceCrumbs.length > 0
      && owningNamespaceCrumbs.every((crumb) => crumb.tag === 'A'
        && typeof crumb.canonicalHref === 'string' && crumb.canonicalHref.length > 0
        && typeof crumb.resourceHref === 'string' && crumb.resourceHref.length > 0),
    crumbs: owningNamespaceCrumbs,
  };
  const repositoryTitle = text(document.querySelector('.view-stack--repository h1, [data-widget-id="repository-identity"] h1'));
  const activeTabNode = document.querySelector('.repository-tab--active, [data-widget-id="code-navigation"][aria-current="page"], [data-widget-id="commits-navigation"][aria-current="page"], [data-widget-id="pull-requests-navigation"][aria-current="page"]');
  const tabSemanticLabel = (node) => {
    const dedicated = node?.querySelector('.repository-tab-label, .section-tab__label');
    if (dedicated) return text(dedicated);
    const ariaLabel = String(node?.getAttribute('aria-label') ?? '').trim();
    if (ariaLabel) return ariaLabel;
    const labelledBy = String(node?.getAttribute('aria-labelledby') ?? '').trim();
    return labelledBy ? text(document.getElementById(labelledBy)) : '';
  };
  const activeTab = tabSemanticLabel(activeTabNode);
  const activeTabText = text(activeTabNode);
  const activeTabMetricText = text(activeTabNode?.querySelector('.repository-tab-metric-value, .section-tab__metric-value'));
  const activeTabMetricMatch = activeTabMetricText.match(/\d+/u);
  const activeTabMetric = activeTabMetricMatch == null ? null : Number(activeTabMetricMatch[0]);
  const activeTabMetricBoundary = text(activeTabNode?.querySelector('.repository-tab-metric-boundary, .section-tab__metric-boundary'));
  const blobHeading = text(document.querySelector('.file-blob-heading'));
  const pullRequestDetail = text(document.querySelector('.pull-request-detail-heading'));
  const currentRef = text(document.querySelector('[data-repository-ref], .repository-ref, [data-widget-id="current-ref"]'));
  const latestCommit = text(document.querySelector('[data-latest-commit], .latest-commit-summary, [data-widget-id="latest-commit"]'));
  const bodyText = text(document.body);
  const shellNodes = [...document.querySelectorAll('.app-header, .global-bar, .context-bar, .repository-header, .repository-identity, .repository-tab-nav, .section-tabs')];
  const visiblePlannedWidgets = [...document.querySelectorAll(
    '[data-planned-location], .capability-item, .repository-planned-widget'
  )].filter(visible).map((node) => {
    const actionables = [...node.querySelectorAll(
      'a, button, input, select, textarea, [href], [role="link"], [role="button"], [tabindex]:not([tabindex="-1"])'
    )];
    const handlerAttributes = [node, ...node.querySelectorAll('*')]
      .flatMap((candidate) => candidate.getAttributeNames()
        .filter((name) => name.toLowerCase().startsWith('on'))
        .map((name) => ({ tag: candidate.tagName, attribute: name })));
    const label = text(node.querySelector('[data-primary-label], h2, h3'));
    const status = text(node.querySelector(
      '.control-meta strong, .planned-status, .planned-badge, .planned-token'
    ));
    const directReason = text(node.querySelector('.planned-reason, .planned-item__reason'));
    const sharedCapabilityReason = text(
      node.closest('.capability-section')?.querySelector('.section-heading p')
    );
    const reason = directReason || sharedCapabilityReason;
    const box = node.getBoundingClientRect();
    const plannedLocation = node.getAttribute('data-planned-location')
      ?? (node.classList.contains('repository-planned-widget') ? 'legacy-repository' : 'catalog');
    return {
      kind: plannedLocation === 'toolbar' ? 'v8-toolbar-gap'
        : plannedLocation === 'sidebar' ? 'v8-sidebar-gap'
          : plannedLocation === 'legacy-repository' ? 'legacy-repository-gap' : 'catalog-roadmap-gap',
      location: plannedLocation,
      tag: node.tagName,
      text: text(node),
      label,
      status,
      reason,
      visible: true,
      intersectsViewport: box.bottom > 0 && box.right > 0
        && box.top < innerHeight && box.left < innerWidth,
      plannedLabelVisible: status === 'Planned' || /\bPlanned\b/i.test(text(node)),
      numberFree: !/\d/u.test(text(node)),
      reasoned: /^(?:No selection|Absent|No browser|No write|No link|Release relation unavailable|Package or artifact relation unavailable|Contributor relation unavailable|Language data unavailable)$/u.test(reason)
        || /roadmap|not active|no\b[^.]{0,120}\brelation|missing|not advertised|unavailable/iu.test(reason),
      inert: node.getAttribute('aria-disabled') === 'true'
        && (plannedLocation === 'catalog' || node.getAttribute('data-interaction') === 'none'),
      rootInteractive: node.matches(
        'a[href], button, input, select, textarea, [role="link"], [role="button"], [tabindex]:not([tabindex="-1"])'
      ),
      actionCount: actionables.length,
      hrefCount: node.querySelectorAll('[href]').length,
      handlerAttributes,
      dataWidgetId: node.getAttribute('data-widget-id'),
      dataControlId: node.getAttribute('data-control-id'),
    };
  });
  return {
    url: location.href,
    documentTitle: document.title,
    h1: heading.visibleLabel,
    heading,
    bodyText: bodyText.slice(0, 1200),
    breadcrumbs,
    entityCards,
    owningNamespaceContext,
    repositoryTitle,
    repositoryCanonicalPath,
    activeTab,
    activeTabText,
    activeTabMetric,
    activeTabMetricBoundary,
    currentRef,
    latestCommit,
    entityTitles: [...document.querySelectorAll('.entity-title--link')].map(text),
    fileEntries: [...document.querySelectorAll('.file-browser-entry, [data-widget-id="file-workbench"] tbody a')].map(text),
    blobHeading,
    blobText: text(document.querySelector('.file-blob, [data-widget-id="project-document"]')).slice(0, 1200),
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
    repositoryView: Boolean(document.querySelector('.repository-page, [data-widget-id="repository-identity"]')),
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
    visiblePlannedWidgets,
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
    heading: value.heading,
    breadcrumbs: value.breadcrumbs,
    owningNamespaceContext: value.owningNamespaceContext,
    repositoryTitle: value.repositoryTitle,
    repositoryCanonicalPath: value.repositoryCanonicalPath,
    activeTab: value.activeTab,
    activeTabText: value.activeTabText,
    activeTabMetric: value.activeTabMetric,
    activeTabMetricBoundary: value.activeTabMetricBoundary,
    currentRef: value.currentRef,
    latestCommit: value.latestCommit,
    entityTitles: value.entityTitles,
    fileEntries: value.fileEntries,
    blobHeading: value.blobHeading,
    blobContentLength: normalizedText(value.blobText).length,
    blobExcerpt: bounded(value.blobText, 160),
    commitCount: value.commitItems?.length ?? 0,
    pullRequestEntries: value.pullRequestEntries,
    pullRequestDetail: value.pullRequestDetail,
    pullRequestStatus: value.pullRequestStatus,
    rootView: value.rootView,
    groupView: value.groupView,
    repositoryView: value.repositoryView,
    unavailable: value.unavailable,
    visiblePlannedWidgets: value.visiblePlannedWidgets ?? [],
    bodyExcerpt: bounded(value.bodyText, 260),
  };
}

function compactLocation(value) {
  if (!value) return null;
  return {
    url: value.url,
    h1: value.h1,
    heading: value.heading,
    breadcrumbs: value.breadcrumbs,
    owningNamespaceContext: value.owningNamespaceContext,
    repositoryTitle: value.repositoryTitle,
    repositoryCanonicalPath: value.repositoryCanonicalPath,
    activeTab: value.activeTab,
    activeTabText: value.activeTabText,
    activeTabMetric: value.activeTabMetric,
    activeTabMetricBoundary: value.activeTabMetricBoundary,
    currentRef: value.currentRef,
    blobHeading: value.blobHeading,
    blobContentLength: value.blobContentLength,
    blobExcerpt: value.blobExcerpt,
    commitCount: value.commitCount,
    pullRequestEntries: value.pullRequestEntries,
    pullRequestDetail: value.pullRequestDetail,
    pullRequestStatus: value.pullRequestStatus,
    rootView: value.rootView,
    groupView: value.groupView,
    repositoryView: value.repositoryView,
    unavailable: value.unavailable,
    visiblePlannedWidgets: value.visiblePlannedWidgets ?? [],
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
      actionableSemanticKey: value.admission.actionableSemanticKey,
      elementFromPoint: value.admission.elementFromPoint,
      hitSemanticKey: value.admission.hitSemanticKey,
      hitActionableAncestor: value.admission.hitActionableAncestor,
      hitActionableSemanticKey: value.admission.hitActionableSemanticKey,
      hitBelongsToActionable: value.admission.hitBelongsToActionable,
      hitBelongsToTarget: value.admission.hitBelongsToTarget,
      selectedCurrent: value.admission.selectedCurrent,
      mode: value.admission.mode,
      layoutStability: value.admission.layoutStability,
      viewport: value.admission.viewport,
    },
    focus: value.focus,
    tabStopsTraversed: value.tabPath?.length,
    trustedEvent: value.trustedEvent,
    eventTargetMatchesHitTest: value.eventTargetMatchesHitTest,
    eventActionableMatchesAdmission: value.eventActionableMatchesAdmission,
    eventMatchesAdmission: value.eventMatchesAdmission,
    trustedActivation: value.trustedActivation,
    selectedInertInspection: value.selectedInertInspection,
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
  const bodyReads = new Set();
  const authorizationRequestIds = new Set();
  const cookieRequestIds = new Set();
  const sensitiveQueryRequestIds = new Set();
  const userInfoRequestIds = new Set();
  const credentialHeaderValueRequestIds = new Set();
  const setCookieResponseIds = new Set();
  const credentialHeaderValueResponseIds = new Set();
  const credentialBodyResponseIds = new Set();
  const extraInfoRequestIds = new Set();
  const extraInfoResponseIds = new Set();
  const credentialFindings = new Map();

  function add(kind, details = {}) {
    sequence += 1;
    lastActivityAt = Date.now();
    const event = { sequence, kind, ...details };
    events.push(event);
    return event;
  }

  function rememberCredentialFinding(requestId, kind, details = {}) {
    const key = `${requestId}:${kind}`;
    if (credentialFindings.has(key)) return;
    credentialFindings.set(key, {
      requestId: String(requestId),
      kind,
      ...details,
    });
  }

  function auditRequestHeaders(requestId, headers, source) {
    const entries = Object.entries(headers ?? {});
    const names = entries.map(([name]) => name.toLowerCase());
    if (names.includes('authorization') || names.includes('proxy-authorization')) {
      authorizationRequestIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'authorization-request-header', { source });
    }
    if (names.includes('cookie')) {
      cookieRequestIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'cookie-request-header', { source });
    }
    const values = entries.map(([, value]) => String(value)).join('\n');
    if (JWT_VALUE.test(` ${values} `) || /(?:^|\n)(?:Bearer|Basic)\s+\S+/iu.test(values)) {
      credentialHeaderValueRequestIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'credential-material-request-header', { source });
    }
  }

  function auditResponseHeaders(requestId, headers, source) {
    const entries = Object.entries(headers ?? {});
    const names = entries.map(([name]) => name.toLowerCase());
    if (names.includes('set-cookie') || names.includes('set-cookie2')) {
      setCookieResponseIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'set-cookie-response-header', { source });
    }
    const values = entries.map(([, value]) => String(value)).join('\n');
    if (JWT_VALUE.test(` ${values} `) || /(?:^|\n)(?:Bearer|Basic)\s+\S+/iu.test(values)) {
      credentialHeaderValueResponseIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'credential-material-response-header', { source });
    }
  }

  cdp.on('Network.requestWillBeSent', ({ requestId, request, type, initiator, redirectResponse }) => {
    const inspectedUrl = inspectUrlCredentialBoundary(request?.url ?? '');
    if (inspectedUrl.sensitiveQueryNames.length > 0 || inspectedUrl.sensitiveQueryValueCount > 0) {
      sensitiveQueryRequestIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'credential-query', {
        names: inspectedUrl.sensitiveQueryNames,
        sensitiveValueCount: inspectedUrl.sensitiveQueryValueCount,
        url: inspectedUrl.sanitizedUrl,
      });
    }
    if (inspectedUrl.userInfoPresent) {
      userInfoRequestIds.add(String(requestId));
      rememberCredentialFinding(requestId, 'url-user-info', { url: inspectedUrl.sanitizedUrl });
    }
    auditRequestHeaders(requestId, request?.headers, 'requestWillBeSent');
    if (redirectResponse) {
      add('network-redirect', {
        requestId: String(requestId),
        status: redirectResponse.status,
        url: inspectUrlCredentialBoundary(redirectResponse.url ?? '').sanitizedUrl,
      });
    }
    const record = {
      requestId: String(requestId),
      startSequence: sequence + 1,
      method: request?.method ?? 'GET',
      url: inspectedUrl.sanitizedUrl,
      type: type ?? null,
      initiatorType: initiator?.type ?? null,
      status: null,
      mimeType: null,
      finished: false,
      loadingFailed: null,
      responseBodySha256: null,
      responseBodyBytes: null,
      responseJson: null,
      responseBodyError: null,
      responseCredentialMaterial: null,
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
  cdp.on('Network.requestWillBeSentExtraInfo', ({ requestId, headers }) => {
    extraInfoRequestIds.add(String(requestId));
    auditRequestHeaders(requestId, headers, 'requestWillBeSentExtraInfo');
  });
  cdp.on('Network.responseReceived', ({ requestId, response, type }) => {
    const record = requestById.get(String(requestId));
    if (record) {
      record.status = response?.status ?? null;
      record.mimeType = response?.mimeType ?? null;
    }
    auditResponseHeaders(requestId, response?.headers, 'responseReceived');
    add('network-response', {
      requestId: String(requestId),
      status: response?.status ?? null,
      url: inspectUrlCredentialBoundary(response?.url ?? record?.url ?? '').sanitizedUrl,
      type: type ?? record?.type ?? null,
    });
  });
  cdp.on('Network.responseReceivedExtraInfo', ({ requestId, headers }) => {
    extraInfoResponseIds.add(String(requestId));
    auditResponseHeaders(requestId, headers, 'responseReceivedExtraInfo');
  });
  cdp.on('Network.loadingFinished', ({ requestId }) => {
    const record = requestById.get(String(requestId));
    if (record) record.finished = true;
    add('network-finished', { requestId: String(requestId) });
    if (!record || !/\/api\//.test(record.url) || !(record.status >= 200 && record.status < 300)) return;
    const bodyRead = cdp.send('Network.getResponseBody', { requestId }).then((result) => {
      const bytes = result.base64Encoded
        ? Buffer.from(result.body ?? '', 'base64')
        : Buffer.from(result.body ?? '', 'utf8');
      record.responseBodySha256 = sha256(bytes);
      record.responseBodyBytes = bytes.length;
      record.responseCredentialMaterial = scanCredentialMaterial(bytes.toString('utf8'));
      if (record.responseCredentialMaterial.total > 0) {
        credentialBodyResponseIds.add(String(requestId));
        rememberCredentialFinding(requestId, 'credential-material-response-body', {
          url: record.url,
          counts: record.responseCredentialMaterial.counts,
        });
      }
      try {
        record.responseJson = JSON.parse(bytes.toString('utf8'));
      } catch (error) {
        record.responseBodyError = `non-JSON response: ${String(error?.message ?? error)}`;
      }
      add('network-body-captured', {
        requestId: String(requestId),
        url: record.url,
        bytes: bytes.length,
        sha256: record.responseBodySha256,
      });
    }).catch((error) => {
      record.responseBodyError = String(error?.message ?? error);
      add('network-body-capture-failed', {
        requestId: String(requestId),
        url: record.url,
        error: record.responseBodyError,
      });
    }).finally(() => bodyReads.delete(bodyRead));
    bodyReads.add(bodyRead);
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
        url: entry.url == null ? null : inspectUrlCredentialBoundary(entry.url).sanitizedUrl,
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
      url: exceptionDetails?.url == null
        ? null : inspectUrlCredentialBoundary(exceptionDetails.url).sanitizedUrl,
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
      if (relevantPending.length === 0 && bodyReads.size === 0
        && Date.now() - lastActivityAt >= quietFor) return;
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
    credentialAudit: () => {
      const httpRequestCount = requests.filter((request) => /^https?:/iu.test(request.url)).length;
      const summary = {
        httpRequestCount,
        requestExtraInfoCount: extraInfoRequestIds.size,
        responseExtraInfoCount: extraInfoResponseIds.size,
        authorizationHeaderRequestCount: authorizationRequestIds.size,
        cookieHeaderRequestCount: cookieRequestIds.size,
        sensitiveQueryRequestCount: sensitiveQueryRequestIds.size,
        userInfoRequestCount: userInfoRequestIds.size,
        credentialMaterialRequestHeaderCount: credentialHeaderValueRequestIds.size,
        setCookieResponseCount: setCookieResponseIds.size,
        credentialMaterialResponseHeaderCount: credentialHeaderValueResponseIds.size,
        credentialMaterialResponseBodyCount: credentialBodyResponseIds.size,
        findings: [...credentialFindings.values()],
      };
      return {
        ...summary,
        passed: summary.authorizationHeaderRequestCount === 0
          && summary.cookieHeaderRequestCount === 0
          && summary.sensitiveQueryRequestCount === 0
          && summary.userInfoRequestCount === 0
          && summary.credentialMaterialRequestHeaderCount === 0
          && summary.setCookieResponseCount === 0
          && summary.credentialMaterialResponseHeaderCount === 0
          && summary.credentialMaterialResponseBodyCount === 0,
      };
    },
  };
}

function targetExpression(targetLocator, operation) {
  const serialized = JSON.stringify(targetLocator);
  const actionable = JSON.stringify(ACTIONABLE_SELECTOR);
  return `(() => {
    const locator = ${serialized};
    const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
    const tabSemanticLabel = (node) => {
      const dedicated = node?.querySelector?.('.repository-tab-label, .section-tab__label');
      if (dedicated) return normalize(dedicated.textContent);
      const ariaLabel = normalize(node?.getAttribute?.('aria-label'));
      if (ariaLabel) return ariaLabel;
      const labelledBy = normalize(node?.getAttribute?.('aria-labelledby'));
      return labelledBy ? normalize(document.getElementById(labelledBy)?.textContent) : '';
    };
    const locatorLabel = (node) => tabSemanticLabel(node)
      || normalize(node?.textContent ?? node?.getAttribute?.('aria-label'));
    const candidates = [...document.querySelectorAll(locator.selector)];
    const matches = locator.text == null ? candidates : candidates.filter((node) => {
      const actual = locatorLabel(node);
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
      const nodeKey = (node) => {
        if (!node || node.nodeType !== Node.ELEMENT_NODE) return null;
        const path = [];
        for (let current = node; current && current.nodeType === Node.ELEMENT_NODE; current = current.parentElement) {
          if (current === document.documentElement) {
            path.unshift('html');
            break;
          }
          const index = current.parentElement == null
            ? 1 : [...current.parentElement.children].indexOf(current) + 1;
          path.unshift(current.tagName.toLowerCase() + ':nth-child(' + index + ')');
        }
        return path.join('>');
      };
      const semanticKey = (node) => {
        if (!node || node.nodeType !== Node.ELEMENT_NODE) return null;
        const widget = node.closest?.('[data-widget-id]');
        return JSON.stringify({
          tag: node.tagName,
          widgetId: node.getAttribute?.('data-widget-id') ?? widget?.getAttribute?.('data-widget-id') ?? null,
          pullRequestId: node.getAttribute?.('data-pull-request-id') ?? null,
          href: node.getAttribute?.('href') ?? null,
          ariaLabel: node.getAttribute?.('aria-label') ?? null,
          label: tabSemanticLabel(node) || normalize(node.textContent).slice(0, 240),
        });
      };
      const identify = (node) => node == null ? null : ({
        tag: node.tagName,
        text: normalize(node.textContent ?? node.getAttribute('aria-label')).slice(0, 240),
        href: node.getAttribute?.('href') ?? null,
        role: node.getAttribute?.('role') ?? null,
        ariaLabel: node.getAttribute?.('aria-label') ?? null,
        disabled: node.disabled === true || node.getAttribute?.('aria-disabled') === 'true',
        className: String(node.className ?? '').slice(0, 240),
        nodeKey: nodeKey(node),
        semanticKey: semanticKey(node),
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
      const hitBelongsToTarget = Boolean(hit && target && (hit === target || target.contains(hit)));
      const selectedCurrent = target?.getAttribute?.('aria-current') === 'page'
        || target?.querySelector?.('[aria-current="page"]') != null;
      return {
        locator,
        matchCount: matches.length,
        target: identify(target),
        targetNodeKey: nodeKey(target),
        targetSemanticKey: semanticKey(target),
        visibleBoundingBox,
        visiblyRendered,
        actionableAncestor: identify(actionable),
        actionableNodeKey: nodeKey(actionable),
        actionableSemanticKey: semanticKey(actionable),
        actionableEnabled,
        elementFromPoint: identify(hit),
        hitNodeKey: nodeKey(hit),
        hitSemanticKey: semanticKey(hit),
        hitActionableAncestor: identify(hitActionable),
        hitActionableNodeKey: nodeKey(hitActionable),
        hitActionableSemanticKey: semanticKey(hitActionable),
        hitBelongsToActionable,
        hitBelongsToTarget,
        selectedCurrent,
        center,
        viewport: { width: innerWidth, height: innerHeight },
      };`}
  })()`;
}

function admitPointerSample(sample, allowSelectedInert) {
  const actionableAdmission = Boolean(
    sample?.matchCount === 1
      && sample.visiblyRendered
      && sample.visibleBoundingBox?.fullyInsideViewport
      && sample.actionableAncestor
      && sample.actionableEnabled
      && sample.elementFromPoint
      && sample.hitBelongsToActionable
      && sample.actionableSemanticKey === sample.hitActionableSemanticKey,
  );
  const selectedInertInspection = Boolean(
    allowSelectedInert
      && sample?.matchCount === 1
      && sample.visiblyRendered
      && sample.visibleBoundingBox?.fullyInsideViewport
      && sample.actionableAncestor == null
      && sample.selectedCurrent
      && sample.elementFromPoint
      && sample.hitBelongsToTarget,
  );
  const admitted = actionableAdmission || selectedInertInspection;
  return {
    ...sample,
    admitted,
    mode: actionableAdmission ? 'trusted-pointer'
      : selectedInertInspection ? 'selected-inert-inspection' : null,
    failure: admitted ? null
      : sample?.matchCount === 0 ? 'target missing'
        : sample?.matchCount > 1 ? 'target locator is ambiguous'
          : !sample?.visiblyRendered ? 'target has no visible bounding box'
            : !sample?.visibleBoundingBox?.fullyInsideViewport ? 'target bounding box is outside the viewport'
              : !sample?.actionableAncestor && !allowSelectedInert ? 'target has no actionable ancestor'
                : !sample?.actionableAncestor && !sample?.selectedCurrent ? 'inert target is not the selected current destination'
                  : !sample?.actionableEnabled && sample?.actionableAncestor ? 'actionable ancestor is disabled or ignores pointer input'
                    : !sample?.elementFromPoint ? 'elementFromPoint found no rendered hit target'
                      : sample?.actionableSemanticKey !== sample?.hitActionableSemanticKey
                        ? 'hit-tested actionable target does not match the admitted semantic target'
                        : 'elementFromPoint is covered by another target',
  };
}

function sameSemanticActionableTarget(left, right) {
  return left?.targetSemanticKey != null
    && left.targetSemanticKey === right?.targetSemanticKey
    && left.actionableSemanticKey === right?.actionableSemanticKey
    && left.hitActionableSemanticKey === right?.hitActionableSemanticKey
    && left.hitNodeKey === right?.hitNodeKey
    && left.mode === right?.mode;
}

function stablePointerGeometry(left, right) {
  const leftBox = left?.visibleBoundingBox;
  const rightBox = right?.visibleBoundingBox;
  if (leftBox == null || rightBox == null) return false;
  return ['left', 'top', 'width', 'height', 'centerX', 'centerY'].every((field) => (
    Math.abs(Number(leftBox[field]) - Number(rightBox[field])) <= LAYOUT_STABILITY_TOLERANCE_PX
  ));
}

function expectedSemanticTarget(admission) {
  return {
    targetSemanticKey: admission?.targetSemanticKey ?? null,
    actionableSemanticKey: admission?.actionableSemanticKey ?? null,
  };
}

function matchesExpectedSemanticTarget(admission, expected) {
  return expected == null || (
    admission?.targetSemanticKey === expected.targetSemanticKey
      && admission?.actionableSemanticKey === expected.actionableSemanticKey
  );
}

async function waitForStablePointerAdmission(
  cdp,
  targetLocator,
  allowSelectedInert,
  expected = null,
  timeout = LAYOUT_STABILITY_TIMEOUT_MS,
) {
  const deadline = Date.now() + timeout;
  const observedSamples = [];
  let stableSampleCount = 0;
  let previous = null;
  let last = null;
  let admittedTarget = expected;
  while (Date.now() < deadline) {
    const inspected = await evaluate(cdp, targetExpression(targetLocator, 'inspect'));
    const sample = admitPointerSample(inspected, allowSelectedInert);
    last = sample;
    if (sample.admitted && admittedTarget == null) admittedTarget = expectedSemanticTarget(sample);
    const sameExpected = sample.admitted
      && matchesExpectedSemanticTarget(sample, admittedTarget);
    const stableWithPrevious = sameExpected
      && previous != null
      && sameSemanticActionableTarget(previous, sample)
      && stablePointerGeometry(previous, sample);
    stableSampleCount = sameExpected ? (stableWithPrevious ? stableSampleCount + 1 : 1) : 0;
    previous = sameExpected ? sample : null;
    observedSamples.push({
      admitted: sample.admitted,
      failure: sample.failure,
      mode: sample.mode,
      targetSemanticKey: sample.targetSemanticKey,
      actionableSemanticKey: sample.actionableSemanticKey,
      hitActionableSemanticKey: sample.hitActionableSemanticKey,
      hitNodeKey: sample.hitNodeKey,
      visibleBoundingBox: sample.visibleBoundingBox,
    });
    if (observedSamples.length > 12) observedSamples.shift();

    if (stableSampleCount >= LAYOUT_STABLE_SAMPLE_COUNT) {
      const recomputed = admitPointerSample(
        await evaluate(cdp, targetExpression(targetLocator, 'inspect')),
        allowSelectedInert,
      );
      const finalAdmission = recomputed.admitted
        && matchesExpectedSemanticTarget(recomputed, admittedTarget)
        && sameSemanticActionableTarget(sample, recomputed)
        && stablePointerGeometry(sample, recomputed);
      if (finalAdmission) {
        return {
          ...recomputed,
          layoutStability: {
            passed: true,
            timeout,
            requiredStableSamples: LAYOUT_STABLE_SAMPLE_COUNT,
            stableSampleCount: stableSampleCount + 1,
            expectedSemanticTarget: admittedTarget,
            observedSamples,
          },
        };
      }
      stableSampleCount = 0;
      previous = null;
      last = recomputed;
    }
    await sleep(LAYOUT_STABILITY_SAMPLE_INTERVAL_MS);
  }
  return {
    ...(last ?? {}),
    admitted: false,
    mode: null,
    failure: `semantic pointer target did not remain stable for ${LAYOUT_STABLE_SAMPLE_COUNT} bounded samples`,
    layoutStability: {
      passed: false,
      timeout,
      requiredStableSamples: LAYOUT_STABLE_SAMPLE_COUNT,
      stableSampleCount,
      expectedSemanticTarget: admittedTarget,
      observedSamples,
    },
  };
}

async function armTrustedClickObservation(cdp, actionId) {
  const binding = JSON.stringify(TRUSTED_EVENT_BINDING);
  const actionable = JSON.stringify(ACTIONABLE_SELECTOR);
  await evaluate(cdp, `(() => {
    const bindingName = ${binding};
    const actionId = ${JSON.stringify(actionId)};
    const actionableSelector = ${actionable};
    const normalize = (value) => String(value ?? '').replace(/\\s+/g, ' ').trim();
    const tabSemanticLabel = (node) => {
      const dedicated = node?.querySelector?.('.repository-tab-label, .section-tab__label');
      if (dedicated) return normalize(dedicated.textContent);
      const ariaLabel = normalize(node?.getAttribute?.('aria-label'));
      if (ariaLabel) return ariaLabel;
      const labelledBy = normalize(node?.getAttribute?.('aria-labelledby'));
      return labelledBy ? normalize(document.getElementById(labelledBy)?.textContent) : '';
    };
    const nodeKey = (node) => {
      if (!node || node.nodeType !== Node.ELEMENT_NODE) return null;
      const path = [];
      for (let current = node; current && current.nodeType === Node.ELEMENT_NODE; current = current.parentElement) {
        if (current === document.documentElement) {
          path.unshift('html');
          break;
        }
        const index = current.parentElement == null
          ? 1 : [...current.parentElement.children].indexOf(current) + 1;
        path.unshift(current.tagName.toLowerCase() + ':nth-child(' + index + ')');
      }
      return path.join('>');
    };
    const semanticKey = (node) => {
      if (!node || node.nodeType !== Node.ELEMENT_NODE) return null;
      const widget = node.closest?.('[data-widget-id]');
      return JSON.stringify({
        tag: node.tagName,
        widgetId: node.getAttribute?.('data-widget-id') ?? widget?.getAttribute?.('data-widget-id') ?? null,
        pullRequestId: node.getAttribute?.('data-pull-request-id') ?? null,
        href: node.getAttribute?.('href') ?? null,
        ariaLabel: node.getAttribute?.('aria-label') ?? null,
        label: tabSemanticLabel(node) || normalize(node.textContent).slice(0, 240),
      });
    };
    const listener = (event) => {
      const actionable = event.target?.closest?.(actionableSelector) ?? null;
      globalThis[bindingName](JSON.stringify({
        actionId,
        type: event.type,
        isTrusted: event.isTrusted === true,
        button: event.button,
        detail: event.detail,
        targetTag: event.target?.tagName ?? null,
        targetText: normalize(event.target?.textContent).slice(0, 240),
        targetNodeKey: nodeKey(event.target),
        targetSemanticKey: semanticKey(event.target),
        actionableTag: actionable?.tagName ?? null,
        actionableText: normalize(actionable?.textContent).slice(0, 240),
        actionableHref: actionable?.getAttribute?.('href') ?? null,
        actionableNodeKey: nodeKey(actionable),
        actionableSemanticKey: semanticKey(actionable),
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
  allowSelectedInert = false,
}) {
  const actionId = `${viewportName}-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  const startSequence = recorder.currentSequence();
  const before = await snapshot(cdp);
  await evaluate(cdp, targetExpression(targetLocator, 'scroll'));

  const initialAdmission = await waitForStablePointerAdmission(
    cdp,
    targetLocator,
    allowSelectedInert,
  );
  let finalAdmission = initialAdmission;
  if (initialAdmission.mode === 'trusted-pointer') {
    const { x, y } = initialAdmission.center;
    await cdp.send('Input.dispatchMouseEvent', {
      type: 'mouseMoved', x, y, button: 'none', buttons: 0, pointerType: 'mouse',
    });
    finalAdmission = await waitForStablePointerAdmission(
      cdp,
      targetLocator,
      allowSelectedInert,
      expectedSemanticTarget(initialAdmission),
    );
  }
  const admission = finalAdmission;
  const selectedInertInspection = admission.mode === 'selected-inert-inspection';

  let trustedEvent = null;
  if (admission.mode === 'trusted-pointer') {
    await armTrustedClickObservation(cdp, actionId);
    const { x, y } = admission.center;
    await cdp.send('Input.dispatchMouseEvent', {
      type: 'mousePressed', x, y, button: 'left', buttons: 1,
      clickCount: 1, pointerType: 'mouse',
    });
    await cdp.send('Input.dispatchMouseEvent', {
      type: 'mouseReleased', x, y, button: 'left', buttons: 0,
      clickCount: 1, pointerType: 'mouse',
    });
    trustedEvent = await recorder.waitForTrustedEvent(actionId);
  }
  const eventTargetMatchesHitTest = Boolean(
    trustedEvent
      && trustedEvent.targetNodeKey === admission.hitNodeKey
      && trustedEvent.targetSemanticKey === admission.hitSemanticKey,
  );
  const eventActionableMatchesAdmission = Boolean(
    trustedEvent
      && trustedEvent.actionableNodeKey === admission.actionableNodeKey
      && trustedEvent.actionableSemanticKey === admission.actionableSemanticKey,
  );
  const eventMatchesAdmission = eventTargetMatchesHitTest
    && eventActionableMatchesAdmission;
  const trustedActivation = trustedEvent?.isTrusted === true
    && trustedEvent?.type === 'click'
    && eventMatchesAdmission;

  let ready = false;
  let readyError = null;
  if (!admission.admitted) {
    readyError = admission.failure;
  } else if (admission.mode === 'trusted-pointer' && !trustedActivation) {
    readyError = trustedEvent == null
      ? 'trusted click event was not observed'
      : 'trusted click target or actionable ancestor did not match final admission';
  } else {
    try {
      if (readyExpression) await waitForExpression(cdp, readyExpression, 20_000);
      ready = true;
    } catch (error) {
      readyError = String(error?.message ?? error);
    }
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
    eventTargetMatchesHitTest,
    eventActionableMatchesAdmission,
    eventMatchesAdmission,
    trustedActivation,
    selectedInertInspection,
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
    const tabSemanticLabel = (node) => {
      const dedicated = node?.querySelector?.('.repository-tab-label, .section-tab__label');
      if (dedicated) return normalize(dedicated.textContent);
      const ariaLabel = normalize(node?.getAttribute?.('aria-label'));
      if (ariaLabel) return ariaLabel;
      const labelledBy = normalize(node?.getAttribute?.('aria-labelledby'));
      return labelledBy ? normalize(document.getElementById(labelledBy)?.textContent) : '';
    };
    const candidates = [...document.querySelectorAll(locator.selector)];
    const target = (locator.text == null ? candidates : candidates.filter((node) => {
      const actual = tabSemanticLabel(node)
        || normalize(node.textContent ?? node.getAttribute('aria-label'));
      return locator.exact ? actual === locator.text : actual.includes(locator.text);
    }))[0] ?? null;
    const actionable = target?.closest(${JSON.stringify(ACTIONABLE_SELECTOR)}) ?? null;
    const active = document.activeElement;
    const style = actionable ? getComputedStyle(actionable) : null;
    const tag = actionable?.tagName ?? null;
    const implicitRole = tag === 'A' && actionable?.hasAttribute('href') ? 'link'
      : tag === 'BUTTON' ? 'button'
        : tag === 'INPUT' ? 'textbox' : null;
    const parseColor = (value) => {
      const match = String(value ?? '').match(/rgba?\\(\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)/i);
      return match == null ? null : match.slice(1, 4).map(Number);
    };
    const luminance = (rgb) => {
      const channels = rgb.map((channel) => {
        const value = channel / 255;
        return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
      });
      return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
    };
    const ratio = (left, right) => {
      if (left == null || right == null) return null;
      const values = [luminance(left), luminance(right)].sort((a, b) => b - a);
      return (values[0] + 0.05) / (values[1] + 0.05);
    };
    const effectiveBackground = (node) => {
      for (let current = node; current; current = current.parentElement) {
        const color = parseColor(getComputedStyle(current).backgroundColor);
        if (color != null && getComputedStyle(current).backgroundColor !== 'rgba(0, 0, 0, 0)') return color;
      }
      return [255, 255, 255];
    };
    const background = effectiveBackground(actionable);
    const targetBox = target?.getBoundingClientRect() ?? null;
    const targetStyle = target ? getComputedStyle(target) : null;
    return {
      targetPresent: Boolean(target),
      actionablePresent: Boolean(actionable),
      focused: Boolean(actionable && active === actionable),
      targetSelectedCurrent: target?.getAttribute?.('aria-current') === 'page'
        || target?.querySelector?.('[aria-current="page"]') != null,
      targetVisiblyRendered: Boolean(target && targetBox.width > 0 && targetBox.height > 0
        && targetStyle.display !== 'none' && targetStyle.visibility !== 'hidden'
        && Number(targetStyle.opacity) !== 0),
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
      textContrast: ratio(parseColor(style?.color), background),
      focusContrast: ratio(parseColor(style?.outlineColor), background),
    };
  })()`);
}

async function keyboardActivate({
  cdp,
  recorder,
  name,
  targetLocator,
  readyExpression,
  allowSelectedInert = false,
}) {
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
        .replace(/\\s+/g, ' ').trim().slice(0, 120),
    }))()`);
    if (tabPath.length < 20) tabPath.push(active);
    focus = await focusState(cdp, targetLocator);
  }

  const actionId = `keyboard-${Date.now()}-${Math.random().toString(16).slice(2)}`;
  let trustedEvent = null;
  let ready = false;
  let readyError = null;
  const selectedInertInspection = Boolean(allowSelectedInert
    && focus.targetPresent
    && !focus.actionablePresent
    && focus.targetSelectedCurrent
    && focus.targetVisiblyRendered);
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
  } else if (selectedInertInspection) {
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
    selectedInertInspection,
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

function routeFromRelativeHref(href) {
  if (typeof href !== 'string' || href.length === 0) return { valid: false };
  try {
    return parseCanonicalHash(new URL(href, LIVE_ENTRY).href);
  } catch {
    return { valid: false };
  }
}

function repositoryBreadcrumbCorrect(value) {
  const crumbs = value?.breadcrumbs ?? [];
  const rootRoute = routeFromRelativeHref(crumbs[0]?.canonicalHref ?? crumbs[0]?.href);
  const rootGroupRoute = routeFromRelativeHref(crumbs[1]?.canonicalHref ?? crumbs[1]?.href);
  const owningGroupRoute = routeFromRelativeHref(crumbs[2]?.canonicalHref ?? crumbs[2]?.href);
  return value?.repositoryCanonicalPath === REPOSITORY_PATH
    && crumbs.length === 4
    && rootRoute.valid && rootRoute.kind === 'groups'
    && rootGroupRoute.valid && rootGroupRoute.kind === 'group'
    && owningGroupRoute.valid && owningGroupRoute.kind === 'group'
    && rootGroupRoute.groupId !== owningGroupRoute.groupId
    && crumbs[1]?.resourceHref?.endsWith(rootGroupRoute.groupId) === true
    && crumbs[2]?.resourceHref?.endsWith(owningGroupRoute.groupId) === true
    && crumbs.at(-1)?.current === true;
}

function expectedLocalBreadcrumbs(key) {
  if (key === 'groups') return ['Groups'];
  if (key === 'manticore') return ['Groups', 'manticore'];
  if (key === 'manticore/magrathea' || key === 'repository-collection') {
    return ['Groups', 'manticore', 'magrathea'];
  }
  return ['Groups', 'manticore', 'magrathea', 'git'];
}

function labelsExactly(actual, expected) {
  return actual.length === expected.length
    && expected.every((label, index) => actual[index] === label);
}

function labelsHaveNoAncestorPrefix(labels) {
  return labels.every((label, index) => {
    if (index === 0) return label === 'Groups';
    if (label.includes('/')) return false;
    return !labels.slice(1, index).some((ancestor) => (
      label.startsWith(`${ancestor}/`) || label.startsWith(`${ancestor} /`)
    ));
  });
}

function accessibleNameContainsLocalLabel(accessibleName, localLabel) {
  return normalizedText(accessibleName).toLocaleLowerCase('en-US')
    .includes(normalizedText(localLabel).toLocaleLowerCase('en-US'));
}

function localDestinationPresentationCorrect(key, value) {
  const labels = breadcrumbTexts(value);
  const expectedBreadcrumbs = expectedLocalBreadcrumbs(key);
  const expectedHeading = key === 'groups' ? 'Groups'
    : key === 'manticore' ? 'manticore'
      : key === 'manticore/magrathea' || key === 'repository-collection'
        ? 'magrathea' : 'git';
  const repositoryDestination = expectedBreadcrumbs.length === 4;
  return value?.heading?.visibleLabel === expectedHeading
    && labelsExactly(labels, expectedBreadcrumbs)
    && labelsHaveNoAncestorPrefix(labels)
    && (!repositoryDestination || value?.repositoryCanonicalPath === REPOSITORY_PATH);
}

function parseCanonicalHash(url) {
  try {
    const parsedUrl = new URL(url);
    const hash = parsedUrl.hash;
    if (!hash.startsWith('#/') || hash.includes('?')) return { valid: false, reason: 'non-canonical hash' };
    const rawSegments = hash.slice(2).split('/');
    if (rawSegments.some((segment) => segment === '')) return { valid: false, reason: 'empty route segment' };
    const segments = rawSegments.map((segment) => {
      const decoded = decodeURIComponent(segment);
      if (encodeURIComponent(decoded) !== segment) throw new Error('non-canonical encoding');
      return decoded;
    });
    const canonicalUuid = (value) => typeof value === 'string' && UUID_PATTERN.test(value);
    // Identity routes require a canonical lowercase UUID; display paths never substitute for identity.
    if (segments[0] === 'groups') {
      if (segments.length === 1) return { valid: true, kind: 'groups', hash };
      if (segments.length === 2 && canonicalUuid(segments[1])) {
        return { valid: true, kind: 'group', groupId: segments[1], hash };
      }
      return { valid: false, reason: 'invalid group identity route', hash };
    }
    if (segments[0] !== 'repositories' || !canonicalUuid(segments[1])) {
      return { valid: false, reason: 'invalid repository identity route', hash };
    }
    const repositoryId = segments[1];
    if (segments[2] === 'code' && segments.length === 3) {
      return { valid: true, kind: 'repository-code', repositoryId, hash };
    }
    if (segments[2] === 'commits' && segments.length === 3) {
      return { valid: true, kind: 'repository-commits', repositoryId, hash };
    }
    if (segments[2] === 'commits' && segments.length === 4
      && OBJECT_ID_PATTERN.test(segments[3])) {
      return {
        valid: true,
        kind: 'repository-commit',
        repositoryId,
        objectId: segments[3],
        hash,
      };
    }
    if (segments[2] === 'blob' && segments.length >= 5 && OBJECT_ID_PATTERN.test(segments[3])) {
      return {
        valid: true,
        kind: 'repository-blob',
        repositoryId,
        commitId: segments[3],
        pathSegments: segments.slice(4),
        hash,
      };
    }
    if (segments[2] === 'pull-requests' && segments.length === 3) {
      return { valid: true, kind: 'repository-pull-requests', repositoryId, hash };
    }
    if (segments[2] === 'pull-requests' && segments.length === 4
      && normalizedText(segments[3]).length > 0) {
      return {
        valid: true,
        kind: 'repository-pull-request',
        repositoryId,
        pullRequestId: segments[3],
        hash,
      };
    }
    return { valid: false, reason: 'unknown repository destination', hash };
  } catch (error) {
    return { valid: false, reason: String(error?.message ?? error) };
  }
}

function canonicalRouteMatches(destinationKey, url) {
  const route = parseCanonicalHash(url);
  const expectedKinds = {
    manticore: 'group',
    'manticore/magrathea': 'group',
    'repository-collection': 'group',
    'repository-code': 'repository-code',
    'repository-commits': 'repository-commits',
    'project.md': 'repository-blob',
    'pull-requests': 'repository-pull-requests',
    'pull-request-42': 'repository-pull-request',
    groups: 'groups',
  };
  if (!route.valid || route.kind !== expectedKinds[destinationKey]) return false;
  if (destinationKey === 'project.md') return route.pathSegments?.join('/') === 'project.md';
  if (destinationKey === 'pull-request-42') return route.pullRequestId === '42';
  return true;
}

function destinationMatches(key, value) {
  const routeMatches = canonicalRouteMatches(key, value?.url);
  const hasRepositoryCardIdentity = value?.entityCards?.some((card) => (
    card.type === 'repository'
      && typeof card.canonicalHref === 'string'
      && typeof card.resourceHref === 'string'
  ));
  switch (key) {
    case 'manticore':
      return routeMatches && value?.groupView === true && (value?.breadcrumbs?.length ?? 0) === 2;
    case 'manticore/magrathea':
      return routeMatches && value?.groupView === true
        && (value?.breadcrumbs?.length ?? 0) === 3 && hasRepositoryCardIdentity;
    case 'repository-code':
      return routeMatches && value?.repositoryView === true
        && value?.repositoryCanonicalPath === REPOSITORY_PATH
        && value?.activeTab === 'Code' && /\bmain\b/i.test(value?.currentRef ?? '');
    case 'repository-commits':
      return routeMatches && value?.repositoryView === true
        && value?.repositoryCanonicalPath === REPOSITORY_PATH
        && value?.activeTab === 'Commits' && (value?.commitItems?.length ?? 0) > 0;
    case 'project.md':
      return routeMatches && value?.repositoryView === true
        && value?.repositoryCanonicalPath === REPOSITORY_PATH
        && value?.activeTab === 'Code' && value?.blobHeading === 'project.md'
        && normalizedText(value?.blobText).length > 0;
    case 'pull-requests':
      return routeMatches && value?.repositoryView === true
        && value?.repositoryCanonicalPath === REPOSITORY_PATH
        && value?.activeTab === 'Pull requests'
        && value?.pullRequestEntries?.some((entry) => entry.id === '42');
    case 'pull-request-42':
      return routeMatches && value?.repositoryView === true
        && value?.repositoryCanonicalPath === REPOSITORY_PATH
        && value?.activeTab === 'Pull requests'
        && /42/.test(value?.pullRequestDetail ?? '')
        && normalizedText(value?.pullRequestStatus).length > 0;
    case 'repository-collection':
      return routeMatches && value?.groupView === true
        && (value?.breadcrumbs?.length ?? 0) === 3 && hasRepositoryCardIdentity;
    case 'groups':
      return routeMatches && rootBreadcrumbCorrect(value);
    default:
      return false;
  }
}

async function inspectV3Surface(cdp, viewportName) {
  const expectedWidgets = [...EXPECTED_WIDGETS.live, ...EXPECTED_WIDGETS.derivedLive, ...EXPECTED_WIDGETS.planned];
  const expectedPlanned = [...EXPECTED_WIDGETS.planned];
  return evaluate(cdp, `(() => {
    const viewportName = ${JSON.stringify(viewportName)};
    const expectedWidgets = ${JSON.stringify(expectedWidgets)};
    const expectedPlanned = ${JSON.stringify(expectedPlanned)};
    const expectedMobileJourneyItems = ${JSON.stringify(EXPECTED_MOBILE_JOURNEY_ITEMS)};
    const text = (node) => String(node?.textContent ?? '').replace(/\\s+/g, ' ').trim();
    const accessibleText = (node) => [
      text(node),
      node?.getAttribute?.('aria-label'),
      node?.getAttribute?.('title'),
      ...[...(node?.querySelectorAll?.('[aria-label], [title]') ?? [])]
        .flatMap((child) => [child.getAttribute('aria-label'), child.getAttribute('title')]),
    ].filter(Boolean).join(' ').replace(/\\s+/g, ' ').trim();
    const visible = (node) => {
      if (!node) return false;
      const style = getComputedStyle(node);
      const box = node.getBoundingClientRect();
      return style.display !== 'none' && style.visibility !== 'hidden'
        && Number(style.opacity) !== 0 && box.width > 0 && box.height > 0;
    };
    const rect = (node) => node == null ? null : (() => {
      const box = node.getBoundingClientRect();
      return {
        top: box.top, right: box.right, bottom: box.bottom, left: box.left,
        width: box.width, height: box.height,
      };
    })();
    const follows = (left, right) => Boolean(left && right
      && (left.compareDocumentPosition(right) & Node.DOCUMENT_POSITION_FOLLOWING));
    const widget = (id) => document.querySelector('[data-widget-id="' + id + '"]');
    const widgetNodes = [...document.querySelectorAll('[data-widget-id]')];
    const widgetIds = widgetNodes.map((node) => node.dataset.widgetId);
    const widgetDetails = Object.fromEntries(expectedWidgets.map((id) => {
      const node = widget(id);
      return [id, {
        present: Boolean(node),
        visible: visible(node),
        tag: node?.tagName ?? null,
        text: text(node),
        accessibleText: accessibleText(node),
        dataIdentity: Object.fromEntries((node?.getAttributeNames?.() ?? [])
          .filter((name) => name.startsWith('data-'))
          .map((name) => [name, node.getAttribute(name)])),
        rect: rect(node),
      }];
    }));

    const planned = expectedPlanned.map((id) => {
      const node = widget(id);
      const actionables = node == null ? [] : [...node.querySelectorAll(
        'a, button, input, select, textarea, [href], [role="link"], [role="button"], [tabindex]'
      )];
      const handlerAttributes = node == null ? [] : [node, ...node.querySelectorAll('*')]
        .flatMap((candidate) => candidate.getAttributeNames()
          .filter((name) => name.toLowerCase().startsWith('on'))
          .map((name) => ({ tag: candidate.tagName, attribute: name })));
      const content = text(node);
      const missingRelationReason = /(?:no|missing|without|not)\\b[^.]{0,100}\\brelation\\b|relation\\b[^.]{0,100}\\b(?:missing|unavailable|not advertised)/i.test(content);
      return {
        id,
        present: Boolean(node),
        visible: visible(node),
        text: content,
        plannedLabelVisible: /\\bPlanned\\b/i.test(content),
        numberFree: !/\\d/.test(content),
        missingRelationReason,
        plannedActionableCount: actionables.length,
        actionableTags: actionables.map((candidate) => candidate.tagName),
        hrefCount: node == null ? 0 : node.querySelectorAll('[href]').length,
        handlerAttributes,
        dataInteraction: node?.getAttribute('data-interaction') ?? null,
      };
    });
    const plannedActionableCount = planned.reduce((total, item) => total + item.plannedActionableCount, 0);

    const imageNodes = [...document.querySelectorAll('[data-icon-id]')];
    const icons = imageNodes.map((node) => {
      const closestLabel = node.closest('[data-widget-id], a, button, header, section, nav, li');
      const source = node.getAttribute('src');
      let resolvedSource = null;
      try { resolvedSource = source == null ? null : new URL(source, document.baseURI).href; } catch {}
      return {
        id: node.getAttribute('data-icon-id'),
        tag: node.tagName,
        source,
        resolvedSource,
        local: resolvedSource != null && new URL(resolvedSource).origin === location.origin,
        complete: node.tagName === 'IMG' && node.complete && node.naturalWidth > 0 && node.naturalHeight > 0,
        alt: node.getAttribute('alt'),
        ariaHidden: node.getAttribute('aria-hidden'),
        visible: visible(node),
        rect: rect(node),
        visibleLabel: visible(closestLabel) ? text(closestLabel) : '',
      };
    });
    const provenanceNode = document.querySelector(
      'link[data-icon-provenance][href], [data-icon-provenance-href]'
    );
    const provenanceReference = provenanceNode?.getAttribute('href')
      ?? provenanceNode?.getAttribute('data-icon-provenance-href')
      ?? null;
    const explicitProvenanceReference = typeof provenanceReference === 'string'
      && provenanceReference.trim().length > 0;
    let provenanceHref = null;
    let provenanceSameOrigin = false;
    try {
      provenanceHref = explicitProvenanceReference
        ? new URL(provenanceReference, document.baseURI).href : null;
      provenanceSameOrigin = provenanceHref != null
        && new URL(provenanceHref).origin === location.origin;
    } catch {}

    const actionableSelector = 'a[href], button:not([disabled]), [role="link"], [role="button"]';
    const workbench = widget('file-workbench');
    const workbenchEntries = [...(workbench?.querySelectorAll('.file-browser-entry') ?? [])];
    const journeyNode = (key) => {
      if (key.startsWith('file:')) {
        const label = key.slice('file:'.length);
        return workbenchEntries.find((node) => text(node) === label && node.tagName === 'A') ?? null;
      }
      if (key.startsWith('directory:')) {
        const label = key.slice('directory:'.length);
        return workbenchEntries.find((node) => text(node) === label && node.tagName === 'BUTTON') ?? null;
      }
      return widget(key);
    };
    const mobileJourneyRecords = expectedMobileJourneyItems.map(({ key, expectedMode }) => {
      const node = journeyNode(key);
      const actionable = node?.matches?.(actionableSelector)
        ? node : node?.querySelector?.(actionableSelector) ?? null;
      const selectedCurrent = node?.getAttribute?.('aria-current') === 'page'
        && node?.hasAttribute?.('href') !== true
        && actionable == null;
      const mode = actionable != null ? 'actionable'
        : selectedCurrent ? 'selected-current-inert' : 'missing-or-unapproved-inert';
      return { key, expectedMode, mode, node, actionable };
    });
    const requiredActionableCount = expectedMobileJourneyItems
      .filter((item) => item.expectedMode === 'actionable').length;
    const mobileJourneyInventory = mobileJourneyRecords.map((item) => ({
      key: item.key,
      expectedMode: item.expectedMode,
      observedMode: item.mode,
      present: Boolean(item.node),
      visible: visible(item.node),
      label: item.node?.getAttribute?.('aria-label') ?? text(item.node),
      tag: item.node?.tagName ?? null,
      rect: rect(item.actionable ?? item.node),
    }));
    const mobileJourneyInventoryComplete = mobileJourneyRecords.length === expectedMobileJourneyItems.length
      && mobileJourneyRecords.every((item) => item.node != null
        && visible(item.node)
        && item.mode === item.expectedMode)
      && new Set(mobileJourneyRecords.map((item) => item.node)).size === expectedMobileJourneyItems.length;
    const controls = mobileJourneyRecords
      .filter((item) => item.mode === 'actionable' && visible(item.actionable))
      .map((item) => ({
        key: item.key,
        label: item.actionable.getAttribute('aria-label') ?? text(item.actionable),
        tag: item.actionable.tagName,
        rect: rect(item.actionable),
      }));
    const undersizedJourneyTargets = controls.filter((control) => (
      control.rect.width < 44 || control.rect.height < 44
    ));
    const overlaps = [];
    for (let leftIndex = 0; leftIndex < controls.length; leftIndex += 1) {
      for (let rightIndex = leftIndex + 1; rightIndex < controls.length; rightIndex += 1) {
        const left = controls[leftIndex];
        const right = controls[rightIndex];
        const horizontal = Math.min(left.rect.right, right.rect.right) - Math.max(left.rect.left, right.rect.left);
        const vertical = Math.min(left.rect.bottom, right.rect.bottom) - Math.max(left.rect.top, right.rect.top);
        if (horizontal > 2 && vertical > 2) overlaps.push([left.label, right.label]);
      }
    }

    const parseColor = (value) => {
      const match = String(value ?? '').match(/rgba?\\(\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)(?:\\s*,\\s*(\\d*(?:\\.\\d+)?))?/i);
      if (match == null) return null;
      return { rgb: match.slice(1, 4).map(Number), alpha: match[4] == null || match[4] === '' ? 1 : Number(match[4]) };
    };
    const luminance = (rgb) => {
      const values = rgb.map((channel) => {
        const value = channel / 255;
        return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
      });
      return 0.2126 * values[0] + 0.7152 * values[1] + 0.0722 * values[2];
    };
    const ratio = (left, right) => {
      const values = [luminance(left), luminance(right)].sort((a, b) => b - a);
      return (values[0] + 0.05) / (values[1] + 0.05);
    };
    const background = (node) => {
      for (let current = node; current; current = current.parentElement) {
        const parsed = parseColor(getComputedStyle(current).backgroundColor);
        if (parsed != null && parsed.alpha >= 0.99) return parsed.rgb;
      }
      return [255, 255, 255];
    };
    const contrastCandidates = widgetNodes.flatMap((root) => [root, ...root.querySelectorAll(
      'a, button, h1, h2, h3, p, span, strong, small, dt, dd, code'
    )]).filter((node) => visible(node) && text(node).length > 0 && [...node.children].every((child) => !visible(child) || text(child).length === 0));
    const contrastSamples = [...new Set(contrastCandidates)].map((node) => {
      const style = getComputedStyle(node);
      const foreground = parseColor(style.color)?.rgb ?? [0, 0, 0];
      return {
        text: text(node).slice(0, 100),
        ratio: ratio(foreground, background(node)),
        color: style.color,
        background: getComputedStyle(node).backgroundColor,
      };
    });

    const primary = widget('file-workbench')?.closest('section, main, article, div') ?? widget('file-workbench');
    const about = widget('about-summary');
    const pulse = widget('repository-pulse');
    const plannedShelf = widget('planned-clone-access')?.closest('section, aside, ul') ?? widget('planned-clone-access');
    const repositoryIdentity = widget('repository-identity');
    const codeNavigation = widget('code-navigation');
    const projectDocument = widget('project-document');
    const documentWidth = Math.max(document.documentElement.scrollWidth, document.body.scrollWidth);
    const clippedWidgets = expectedWidgets.map((id) => ({ id, rect: rect(widget(id)) }))
      .filter((item) => item.rect != null && (item.rect.left < -1 || item.rect.right > innerWidth + 1));
    const resourceUrls = [...new Set([
      ...performance.getEntriesByType('resource').map((entry) => entry.name),
      ...[...document.querySelectorAll('script[src], link[href], img[src]')].map((node) => {
        const reference = node.getAttribute('src') ?? node.getAttribute('href');
        try { return new URL(reference, document.baseURI).href; } catch { return null; }
      }).filter(Boolean),
    ])];
    const externalResources = resourceUrls.filter((url) => {
      try { return new URL(url).origin !== location.origin; } catch { return true; }
    });
    const ownedChrome = [...document.querySelectorAll(
      '.app-header, .global-bar, .repository-chrome, .repository-identity, .section-tabs, .repository-tab-nav, .planned-shelf'
    )].map(text).join(' ');
    const activeWidget = widget('code-navigation');
    return {
      viewportName,
      viewport: { width: innerWidth, height: innerHeight },
      documentWidth,
      horizontalOverflow: documentWidth > innerWidth + 1,
      widgetIds,
      widgetDetails,
      duplicateWidgetIds: widgetIds.filter((id, index) => widgetIds.indexOf(id) !== index),
      unexpectedWidgetIds: widgetIds.filter((id) => !expectedWidgets.includes(id)),
      missingWidgetIds: expectedWidgets.filter((id) => !widgetIds.includes(id)),
      planned,
      plannedActionableCount,
      icons,
      provenanceReference,
      explicitProvenanceReference,
      provenanceHref,
      provenanceSameOrigin,
      mobileJourneyInventory,
      mobileJourneyInventoryComplete,
      requiredActionableCount,
      controls,
      undersizedJourneyTargets,
      overlaps,
      contrastSamples,
      lowTextContrast: contrastSamples.filter((sample) => sample.ratio < 4.5),
      clippedWidgets,
      sourceOrder: {
        productBeforeRepository: follows(document.querySelector('.app-header, .global-bar'), repositoryIdentity),
        repositoryBeforeNavigation: follows(repositoryIdentity, codeNavigation),
        navigationBeforePrimary: follows(codeNavigation, primary),
        primaryBeforeSecondary: follows(primary, about) && follows(primary, pulse) && follows(primary, plannedShelf),
        projectAfterWorkbench: follows(widget('file-workbench'), projectDocument),
      },
      layout: {
        primary: rect(primary),
        about: rect(about),
        pulse: rect(pulse),
        planned: rect(plannedShelf),
        repositoryIdentity: rect(repositoryIdentity),
        codeNavigation: rect(codeNavigation),
        projectDocument: rect(projectDocument),
      },
      rootRows: [...(workbench?.querySelectorAll('tbody tr, [data-source-position]') ?? [])]
        .map((row) => text(row.querySelector('a, [data-entry-name]') ?? row).split(/\\s+/)[0]),
      selectedState: {
        codeText: text(activeWidget),
        ariaCurrent: activeWidget?.getAttribute('aria-current') ?? null,
        selectedClass: /active|selected|current/i.test(activeWidget?.className ?? ''),
      },
      visibleLabelsAndStateNotIconOnly: icons.length > 0
        && icons.every((icon) => icon.visibleLabel.length > 0)
        && text(activeWidget).length > 0
        && activeWidget?.getAttribute('aria-current') === 'page'
        && planned.every((item) => item.plannedLabelVisible),
      externalResources,
      ownedChrome,
      vendorIdentifiersInOwnedChrome: ['github', 'gitlab', 'octocat', 'invertocat', 'tanuki', 'jenkins', 'nexus']
        .filter((vendor) => ownedChrome.toLowerCase().includes(vendor)),
      bodyBackground: getComputedStyle(document.body).backgroundColor,
    };
  })()`);
}

async function inspectV8Surface(cdp, viewportName) {
  const expectedWidgets = [...EXPECTED_WIDGETS.live, ...EXPECTED_WIDGETS.derivedLive, ...EXPECTED_WIDGETS.planned];
  const expectedIconIds = [...EXPECTED_SEMANTIC_ICON_IDS, ...EXPECTED_FORGE_ICON_IDS];
  return evaluate(cdp, `(() => {
    const viewportName = ${JSON.stringify(viewportName)};
    const expectedWidgets = ${JSON.stringify(expectedWidgets)};
    const expectedToolbar = ${JSON.stringify(EXPECTED_TOOLBAR)};
    const expectedSidebar = ${JSON.stringify(EXPECTED_SIDEBAR)};
    const expectedIconIds = ${JSON.stringify(expectedIconIds)};
    const expectedMobileJourneyItems = ${JSON.stringify(EXPECTED_MOBILE_JOURNEY_ITEMS)};
    const text = (node) => String(node?.textContent ?? '').replace(/\\s+/g, ' ').trim();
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
    const follows = (left, right) => Boolean(left && right
      && (left.compareDocumentPosition(right) & Node.DOCUMENT_POSITION_FOLLOWING));
    const widget = (id) => document.querySelector('[data-widget-id="' + id + '"]');
    const byControlId = (id) => document.querySelector(
      '[data-control-id="' + id + '"],[data-widget-id="' + id + '"]'
    );
    const widgetNodes = [...document.querySelectorAll('[data-widget-id]')];
    const widgetIds = widgetNodes.map((node) => node.getAttribute('data-widget-id'));
    const widgetDetails = Object.fromEntries(expectedWidgets.map((id) => {
      const node = widget(id);
      return [id, {
        present: Boolean(node), visible: visible(node), tag: node?.tagName ?? null,
        text: text(node), rect: rect(node),
        dataIdentity: Object.fromEntries((node?.getAttributeNames?.() ?? [])
          .filter((name) => name.startsWith('data-'))
          .map((name) => [name, node.getAttribute(name)])),
      }];
    }));

    const plannedDetails = (expected, plannedLocation) => expected.map((item, index) => {
      const node = byControlId(item.id);
      const labelNode = node?.querySelector('[data-primary-label],h2,h3');
      const statusNode = node?.querySelector(
        '.control-meta strong,.planned-status,.planned-badge'
      );
      const reasonNode = node?.querySelector('.planned-reason');
      const interactiveSelector = 'a[href],button,input,select,textarea,[role="button"],'
        + '[role="link"],[tabindex]:not([tabindex="-1"])';
      const interactiveDescendants = node == null ? []
        : [...node.querySelectorAll(interactiveSelector)];
      const handlerAttributes = node == null ? [] : [node, ...node.querySelectorAll('*')]
        .flatMap((candidate) => candidate.getAttributeNames()
          .filter((name) => name.toLowerCase().startsWith('on'))
          .map((name) => ({ tag: candidate.tagName, attribute: name })));
      const parent = node?.closest(plannedLocation === 'toolbar'
        ? '.repository-toolbar' : '.repository-sidebar');
      const siblings = parent == null ? [] : [...parent.querySelectorAll(
        '[data-planned-location]'
      )].filter((candidate) => (
        candidate.getAttribute('data-planned-location') === plannedLocation
      ));
      return {
        id: item.id,
        expectedLabel: item.label,
        expectedReason: item.reason,
        expectedPosition: index,
        present: Boolean(node),
        visible: visible(node),
        location: node?.getAttribute('data-planned-location') ?? null,
        label: text(labelNode),
        status: text(statusNode),
        reason: text(reasonNode),
        text: text(node),
        position: node == null ? -1 : siblings.indexOf(node),
        rootInteractive: Boolean(node?.matches(interactiveSelector)),
        interactiveDescendantCount: interactiveDescendants.length,
        hrefCount: node?.querySelectorAll('[href]').length ?? -1,
        handlerAttributes,
        ariaDisabled: node?.getAttribute('aria-disabled') ?? null,
        interaction: node?.getAttribute('data-interaction') ?? null,
        role: node?.getAttribute('role') ?? null,
        tabIndex: node?.tabIndex ?? null,
        cursor: node == null ? null : getComputedStyle(node).cursor,
        numberFree: !/\\d/u.test(text(node)),
        rect: rect(node),
      };
    });
    const toolbar = plannedDetails(expectedToolbar, 'toolbar');
    const sidebarPlanned = plannedDetails(expectedSidebar, 'sidebar');
    const planned = [...toolbar, ...sidebarPlanned];

    const workspace = document.querySelector('.workspace-grid');
    const primary = document.querySelector('.repository-primary');
    const repositoryToolbar = document.querySelector('.repository-toolbar');
    const frame = document.querySelector('.code-browser');
    const sidebar = document.querySelector('.repository-sidebar');
    const workspaceBox = rect(workspace);
    const primaryBox = rect(primary);
    const toolbarBox = rect(repositoryToolbar);
    const frameBox = rect(frame);
    const sidebarBox = rect(sidebar);
    const toolbarGeometry = toolbar.map((item) => {
      const node = byControlId(item.id);
      const surface = node?.querySelector('[data-control-surface]');
      const reason = node?.querySelector('.planned-reason');
      const box = rect(surface);
      const style = surface == null ? null : getComputedStyle(surface);
      const range = reason == null ? null : document.createRange();
      if (range != null) range.selectNodeContents(reason);
      return {
        id: item.id,
        present: Boolean(surface),
        ...box,
        border: style == null ? null : Math.max(
          Number.parseFloat(style.borderTopWidth || '0'),
          Number.parseFloat(style.borderRightWidth || '0'),
          Number.parseFloat(style.borderBottomWidth || '0'),
          Number.parseFloat(style.borderLeftWidth || '0')),
        radius: style == null ? null : Number.parseFloat(style.borderTopLeftRadius || '0'),
        reasonBaseline: range == null ? null : range.getBoundingClientRect().bottom,
      };
    });
    const presentToolbarGeometry = toolbarGeometry.filter((item) => item.present);
    const spread = (values) => values.length === 0 ? null
      : Math.max(...values) - Math.min(...values);
    const commit = frame?.querySelector(
      '.commit-row,[data-control-id="captured-commit-summary"],'
        + '[data-widget-id="captured-commit-summary"]'
    );
    const fileRows = [...(frame?.querySelectorAll('.file-row,[data-root-entry]') ?? [])]
      .map((node) => node.closest('.file-row,tr,li') ?? node)
      .filter((node, index, all) => all.indexOf(node) === index);
    const goToFile = toolbarGeometry.find((item) => item.id === 'planned-go-to-file');
    const addFile = toolbarGeometry.find((item) => item.id === 'planned-add-file');
    const codeGeometry = toolbarGeometry.find((item) => item.id === 'planned-code');
    const geometry = {
      workspaceWidth: workspaceBox?.width ?? null,
      primaryWidth: primaryBox?.width ?? null,
      sidebarWidth: sidebarBox?.width ?? null,
      mainSidebarGap: primaryBox && sidebarBox ? sidebarBox.left - primaryBox.right : null,
      goToFileWidth: goToFile?.width ?? null,
      commitHeight: rect(commit)?.height ?? null,
      fileRowHeights: fileRows.map((row) => rect(row)?.height ?? null),
      toolbarFrameLeftDelta: toolbarBox && frameBox
        ? Math.abs(toolbarBox.left - frameBox.left) : null,
      toolbarFrameRightDelta: toolbarBox && frameBox
        ? Math.abs(toolbarBox.right - frameBox.right) : null,
      toolbarFrameVerticalDelta: toolbarBox && frameBox
        ? Math.abs(toolbarBox.bottom - frameBox.top) : null,
      sidebarTopDelta: sidebarBox && toolbarBox
        ? Math.abs(sidebarBox.top - toolbarBox.top) : null,
      controlTopSpread: spread(presentToolbarGeometry.map((item) => item.top)),
      controlHeightSpread: spread(presentToolbarGeometry.map((item) => item.height)),
      reasonBaselineSpread: spread(presentToolbarGeometry.map((item) => item.reasonBaseline)),
      toolbarSidebarIntrusion: sidebarBox == null || presentToolbarGeometry.length === 0 ? null
        : Math.max(0, Math.max(...presentToolbarGeometry.map((item) => item.right)) - sidebarBox.left),
      addCodeGap: addFile?.right != null && codeGeometry?.left != null
        ? codeGeometry.left - addFile.right : null,
      codeFrameRightDelta: codeGeometry?.right != null && frameBox != null
        ? Math.abs(codeGeometry.right - frameBox.right) : null,
      codeWidth: codeGeometry?.width ?? null,
      trailingSlot: codeGeometry?.right != null && frameBox != null
        ? Math.max(0, frameBox.right - codeGeometry.right) : null,
      controls: toolbarGeometry,
    };

    const codeRoot = byControlId('planned-code');
    const codeSurface = codeRoot?.querySelector('[data-control-surface]');
    const codeLabel = codeRoot?.querySelector('[data-primary-label]');
    const codeIcons = [...(codeSurface?.querySelectorAll('[data-icon-id]') ?? [])];
    const codeIcon = codeIcons.find((node) => node.getAttribute('data-icon-id') === 'forge-code');
    const codeChevron = codeIcons.find((node) => node.getAttribute('data-icon-id') === 'forge-chevron');
    const codeBox = rect(codeSurface);
    const codeStyle = codeSurface == null ? null : getComputedStyle(codeSurface);
    const codeMorphology = {
      present: Boolean(codeRoot && codeSurface && codeLabel && codeIcon && codeChevron),
      rootRect: rect(codeRoot), surfaceRect: codeBox,
      background: codeStyle?.backgroundColor ?? null,
      label: text(codeLabel),
      labelColor: codeLabel == null ? null : getComputedStyle(codeLabel).color,
      iconColor: codeIcon == null ? null : getComputedStyle(codeIcon).color,
      chevronColor: codeChevron == null ? null : getComputedStyle(codeChevron).color,
      order: codeSurface == null ? [] : [...codeSurface.children].map((node) => (
        node.matches('[data-primary-label]') ? text(node)
          : (node.matches('[data-icon-id]') ? node : node.querySelector('[data-icon-id]'))
            ?.getAttribute('data-icon-id') ?? text(node)
      )),
      chevronRightDelta: codeBox == null || codeChevron == null ? null
        : Math.abs(rect(codeChevron).right - (codeBox.right - 8)),
      splitBoundaryCount: codeRoot?.querySelectorAll('[data-split-boundary]').length ?? -1,
      chevronDividerWidth: codeChevron == null ? null
        : Number.parseFloat(getComputedStyle(codeChevron).borderLeftWidth || '0'),
    };

    const sidebarStyle = sidebar == null ? null : getComputedStyle(sidebar);
    const about = widget('about-summary');
    const sidebarMorphology = {
      present: Boolean(sidebar),
      aboutText: text(about),
      borderWidth: sidebarStyle == null ? null : Math.max(
        Number.parseFloat(sidebarStyle.borderTopWidth || '0'),
        Number.parseFloat(sidebarStyle.borderRightWidth || '0'),
        Number.parseFloat(sidebarStyle.borderBottomWidth || '0'),
        Number.parseFloat(sidebarStyle.borderLeftWidth || '0')),
      background: sidebarStyle?.backgroundColor ?? null,
      boxShadow: sidebarStyle?.boxShadow ?? null,
      sharedCard: Boolean(sidebar?.closest('.card,.rail-widget')
        || sidebar?.querySelector(':scope > .card,:scope > .rail-widget')),
      separatorWidths: sidebarPlanned.map((item) => {
        const node = byControlId(item.id);
        if (node == null) return null;
        const style = getComputedStyle(node);
        return Math.max(Number.parseFloat(style.borderTopWidth || '0'),
          Number.parseFloat(style.borderBottomWidth || '0'));
      }),
    };

    const refresh = {
      controlNodes: document.querySelectorAll(
        '[data-control-id*="refresh" i],[data-widget-id*="refresh" i],'
          + '[data-action*="refresh" i]'
      ).length,
      iconNodes: document.querySelectorAll(
        '[data-icon-id*="refresh" i],use[href*="refresh" i],img[src*="refresh" i]'
      ).length,
      slotNodes: document.querySelectorAll(
        '[class*="refresh-slot" i],[class*="refresh-spacer" i],[data-slot*="refresh" i]'
      ).length,
      labelledNodes: [...document.querySelectorAll(
        'a,button,[role="button"],[role="link"],[data-control-id],[data-widget-id]'
      )].filter((node) => /(?:^|\\s)Refresh(?:\\s|$)/u.test(text(node))).length,
    };

    const imageNodes = [...document.querySelectorAll('[data-icon-id]')];
    const icons = imageNodes.map((node) => {
      const source = node.getAttribute('src');
      let resolvedSource = null;
      try { resolvedSource = source == null ? null : new URL(source, document.baseURI).href; } catch {}
      const closestLabel = node.closest('[data-widget-id],a,button,header,section,nav,li');
      return {
        id: node.getAttribute('data-icon-id'), tag: node.tagName, source, resolvedSource,
        local: resolvedSource != null && new URL(resolvedSource).origin === location.origin,
        complete: node.tagName === 'IMG' && node.complete
          && node.naturalWidth > 0 && node.naturalHeight > 0,
        alt: node.getAttribute('alt'), ariaHidden: node.getAttribute('aria-hidden'),
        visible: visible(node), rect: rect(node),
        declaredWidth: Number(node.getAttribute('width')),
        declaredHeight: Number(node.getAttribute('height')),
        visibleLabel: visible(closestLabel) ? text(closestLabel) : '',
      };
    });
    const provenanceNode = document.querySelector(
      'link[data-icon-provenance][href], [data-icon-provenance-href]'
    );
    const provenanceReference = provenanceNode?.getAttribute('href')
      ?? provenanceNode?.getAttribute('data-icon-provenance-href') ?? null;
    const explicitProvenanceReference = typeof provenanceReference === 'string'
      && provenanceReference.trim().length > 0;
    let provenanceHref = null;
    let provenanceSameOrigin = false;
    try {
      provenanceHref = explicitProvenanceReference
        ? new URL(provenanceReference, document.baseURI).href : null;
      provenanceSameOrigin = provenanceHref != null
        && new URL(provenanceHref).origin === location.origin;
    } catch {}

    const workbench = widget('file-workbench');
    const workbenchEntries = [...(workbench?.querySelectorAll('.file-browser-entry') ?? [])];
    const journeyNode = (key) => {
      if (key.startsWith('file:')) {
        const label = key.slice('file:'.length);
        return workbenchEntries.find((node) => text(node) === label && node.tagName === 'A') ?? null;
      }
      if (key.startsWith('directory:')) {
        const label = key.slice('directory:'.length);
        return workbenchEntries.find((node) => text(node) === label && node.tagName === 'BUTTON') ?? null;
      }
      return widget(key);
    };
    const actionableSelector = 'a[href],button:not([disabled]),[role="link"],[role="button"]';
    const mobileJourneyInventory = expectedMobileJourneyItems.map(({ key, expectedMode }) => {
      const node = journeyNode(key);
      const actionable = node?.matches?.(actionableSelector)
        ? node : node?.querySelector?.(actionableSelector) ?? null;
      const selectedCurrent = node?.getAttribute?.('aria-current') === 'page'
        && !node?.hasAttribute?.('href') && actionable == null;
      const observedMode = actionable != null ? 'actionable'
        : selectedCurrent ? 'selected-current-inert' : 'missing-or-unapproved-inert';
      return {
        key, expectedMode, observedMode, present: Boolean(node), visible: visible(node),
        label: node?.getAttribute?.('aria-label') ?? text(node), tag: node?.tagName ?? null,
        rect: rect(actionable ?? node),
      };
    });
    const availableTargets = [...document.querySelectorAll(
      '.view-stack--repository a[href],.view-stack--repository button:not([disabled]),'
        + '.repository-tab-nav a[href],.section-tabs a[href]'
    )].filter(visible).map((node) => ({
      label: node.getAttribute('aria-label') ?? text(node), tag: node.tagName, rect: rect(node),
    }));
    const undersizedAvailableTargets = availableTargets.filter((target) => (
      target.rect.width < 44 || target.rect.height < 44
    ));
    const overlapPairs = [];
    for (let left = 0; left < availableTargets.length; left += 1) {
      for (let right = left + 1; right < availableTargets.length; right += 1) {
        const a = availableTargets[left].rect;
        const b = availableTargets[right].rect;
        const width = Math.max(0, Math.min(a.right, b.right) - Math.max(a.left, b.left));
        const height = Math.max(0, Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top));
        if (width * height > 4) overlapPairs.push([
          availableTargets[left].label, availableTargets[right].label,
        ]);
      }
    }
    const clippedAvailableTargets = availableTargets.filter((target) => (
      target.rect.left < -0.5 || target.rect.right > innerWidth + 0.5
    ));
    const horizontalOverflowRegions = [...document.querySelectorAll('body *')]
      .filter(visible).filter((node) => {
        const style = getComputedStyle(node);
        return node.scrollWidth > node.clientWidth + 1
          && ['auto', 'scroll'].includes(style.overflowX);
      }).map((node) => ({ className: String(node.className), label: text(node).slice(0, 160) }));
    const overflowLabels = [...document.querySelectorAll('.planned-overflow-label')]
      .filter(visible).map(text);
    const mobile = {
      pageOverflow: document.documentElement.scrollWidth > innerWidth + 1
        || document.body.scrollWidth > innerWidth + 1,
      primaryBeforeSidebar: follows(primary, sidebar),
      primaryAboveSidebar: Boolean(primaryBox && sidebarBox && primaryBox.top < sidebarBox.top),
      horizontalOverflowRegions,
      overflowLabels,
      availableTargets,
      undersizedAvailableTargets,
      overlapPairs,
      clippedAvailableTargets,
      canonicalPathVisible: visible(document.querySelector('.repository-identity'))
        && text(document.querySelector('.repository-identity')).includes(${JSON.stringify(REPOSITORY_PATH)}),
      selectedRefVisible: visible(widget('current-ref'))
        && /main/u.test(text(widget('current-ref'))),
      currentSectionVisible: visible(widget('code-navigation'))
        && text(widget('code-navigation')) === 'Code',
      visibleLabelsPresent: availableTargets.every((target) => String(target.label).trim().length > 0),
    };

    const parseColor = (value) => {
      const match = String(value ?? '').match(/rgba?\\(\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)(?:\\s*,\\s*(\\d*(?:\\.\\d+)?))?/i);
      if (match == null) return null;
      return { rgb: match.slice(1, 4).map(Number), alpha: match[4] == null || match[4] === '' ? 1 : Number(match[4]) };
    };
    const luminance = (rgb) => rgb.map((channel) => {
      const value = channel / 255;
      return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
    }).reduce((sum, value, index) => sum + value * [0.2126, 0.7152, 0.0722][index], 0);
    const ratio = (left, right) => {
      const values = [luminance(left), luminance(right)].sort((a, b) => b - a);
      return (values[0] + 0.05) / (values[1] + 0.05);
    };
    const background = (node) => {
      for (let current = node; current; current = current.parentElement) {
        const parsed = parseColor(getComputedStyle(current).backgroundColor);
        if (parsed != null && parsed.alpha >= 0.99) return parsed.rgb;
      }
      return [255, 255, 255];
    };
    const contrastCandidates = widgetNodes.flatMap((root) => [root, ...root.querySelectorAll(
      'a,button,h1,h2,h3,p,span,strong,small,dt,dd,code'
    )]).filter((node) => visible(node) && text(node).length > 0
      && [...node.children].every((child) => !visible(child) || text(child).length === 0));
    const contrastSamples = [...new Set(contrastCandidates)].map((node) => {
      const style = getComputedStyle(node);
      const foreground = parseColor(style.color)?.rgb ?? [0, 0, 0];
      return { text: text(node).slice(0, 100), ratio: ratio(foreground, background(node)),
        color: style.color, background: getComputedStyle(node).backgroundColor };
    });

    const resourceUrls = [...new Set([
      ...performance.getEntriesByType('resource').map((entry) => entry.name),
      ...[...document.querySelectorAll('script[src],link[href],img[src]')].map((node) => {
        const reference = node.getAttribute('src') ?? node.getAttribute('href');
        try { return new URL(reference, document.baseURI).href; } catch { return null; }
      }).filter(Boolean),
    ])];
    const externalResources = resourceUrls.filter((url) => {
      try { return new URL(url).origin !== location.origin; } catch { return true; }
    });
    const ownedChrome = [...document.querySelectorAll(
      '.app-header,.global-bar,.repository-identity,.section-tabs,.repository-tab-nav,'
        + '.repository-toolbar,.repository-sidebar .sidebar-heading,'
        + '.repository-sidebar .sidebar-summary-heading,'
        + '.repository-sidebar .planned-reason'
    )].map(text).join(' ');
    const activeWidget = widget('code-navigation');
    return {
      viewportName,
      viewport: { width: innerWidth, height: innerHeight },
      documentWidth: Math.max(document.documentElement.scrollWidth, document.body.scrollWidth),
      horizontalOverflow: Math.max(document.documentElement.scrollWidth, document.body.scrollWidth)
        > innerWidth + 1,
      widgetIds, widgetDetails,
      missingWidgetIds: expectedWidgets.filter((id) => !widgetIds.includes(id)),
      duplicateWidgetIds: widgetIds.filter((id, index) => widgetIds.indexOf(id) !== index),
      toolbar, sidebarPlanned, planned,
      structure: {
        workspace: Boolean(workspace), primary: Boolean(primary), toolbar: Boolean(repositoryToolbar),
        frame: Boolean(frame), sidebar: Boolean(sidebar),
        gridOwnsColumns: Boolean(workspace && primary && sidebar
          && primary.parentElement === workspace && sidebar.parentElement === workspace),
        toolbarThenFrame: Boolean(primary && repositoryToolbar && frame
          && repositoryToolbar.parentElement === primary && frame.parentElement === primary
          && repositoryToolbar.nextElementSibling === frame),
        primaryBeforeSidebar: follows(primary, sidebar),
        forbiddenDashboardCount: document.querySelectorAll(
          '.workspace-grid .dashboard,.workspace-grid [data-surface="dashboard"],'
            + '.workspace-grid .hero,.workspace-grid .card-runway,'
            + '.workspace-grid .repository-runway,.workspace-grid .planned-shelf,'
            + '.workspace-grid .glossy-control,.workspace-grid .glossy-asset,'
            + '.workspace-grid .rail-widget'
        ).length,
      },
      geometry, codeMorphology, sidebarMorphology, refresh,
      icons, displayedIconIds: [...new Set(icons.map((icon) => icon.id))],
      expectedIconIds,
      provenanceReference, explicitProvenanceReference, provenanceHref, provenanceSameOrigin,
      rootRows: [...(workbench?.querySelectorAll('tbody tr,[data-source-position]') ?? [])]
        .map((row) => text(row.querySelector('[data-entry-name],a,button') ?? row)),
      selectedState: { text: text(activeWidget), ariaCurrent: activeWidget?.getAttribute('aria-current') ?? null },
      sourceOrder: {
        identityBeforeNavigation: follows(widget('repository-identity'), activeWidget),
        navigationBeforeWorkspace: follows(activeWidget, workspace),
        primaryBeforeSecondary: follows(primary, sidebar),
        projectAfterWorkbench: follows(widget('file-workbench'), widget('project-document')),
      },
      mobileJourneyInventory,
      mobile,
      contrastSamples,
      lowTextContrast: contrastSamples.filter((sample) => sample.ratio < 4.5),
      externalResources,
      vendorIdentifiersInOwnedChrome: ['github', 'gitlab', 'octocat', 'invertocat', 'tanuki']
        .filter((vendor) => ownedChrome.toLowerCase().includes(vendor)),
      ownedChrome,
      bodyBackground: getComputedStyle(document.body).backgroundColor,
    };
  })()`);
}

async function inspectZoomedIcons(cdp, pageScaleFactor = 2) {
  try {
    await cdp.send('Emulation.setPageScaleFactor', { pageScaleFactor });
    await sleep(150);
    return await evaluate(cdp, `(() => {
      const icons = [...document.querySelectorAll('[data-icon-id]')].map((node) => {
        const box = node.getBoundingClientRect();
        return {
          id: node.getAttribute('data-icon-id'),
          complete: node.tagName === 'IMG' && node.complete && node.naturalWidth > 0 && node.naturalHeight > 0,
          cssWidth: box.width,
          cssHeight: box.height,
          scaledWidth: box.width * (visualViewport?.scale ?? 1),
          scaledHeight: box.height * (visualViewport?.scale ?? 1),
          clippedHorizontally: box.left < -1 || box.right > innerWidth + 1,
        };
      });
      return {
        requestedPageScaleFactor: ${JSON.stringify(pageScaleFactor)},
        observedPageScaleFactor: visualViewport?.scale ?? 1,
        icons,
      };
    })()`);
  } finally {
    await cdp.send('Emulation.setPageScaleFactor', { pageScaleFactor: 1 });
  }
}

function latestJsonRequest(requests, predicate) {
  return [...requests].reverse().find((request) => request.status >= 200
    && request.status < 300
    && request.responseJson != null
    && predicate(new URL(request.url), request.responseJson)) ?? null;
}

function deriveBackendTruth(requests, repositoryId) {
  const repository = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}`
  ));
  const tree = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}/tree`
  ));
  const commits = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}/commits`
  ));
  const project = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}/file`
      && url.searchParams.get('path') === 'project.md'
  ));
  const pullRequests = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}/pull-requests`
  ));
  const pullRequest42 = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}/pull-requests/42`
  ));
  let projectText = null;
  try {
    projectText = project?.responseJson?.content == null
      ? null : Buffer.from(project.responseJson.content, 'base64').toString('utf8');
  } catch {
    projectText = null;
  }
  return {
    repositoryId,
    repository: repository == null ? null : {
      canonicalPath: repository.responseJson.canonicalPath,
      repositoryId: repository.responseJson.repositoryId,
      parentGroupId: repository.responseJson.parentGroupId,
      relations: Object.keys(repository.responseJson._links ?? {}),
      bodySha256: repository.responseBodySha256,
    },
    tree: tree == null ? null : {
      canonicalPath: tree.responseJson.canonicalPath,
      repositoryId: tree.responseJson.repositoryId,
      ref: tree.responseJson.ref,
      commitId: tree.responseJson.commitId,
      entries: (tree.responseJson.entries ?? []).map((entry) => ({ path: entry.path, kind: entry.kind })),
      complete: tree.responseJson.page?.complete === true && tree.responseJson.page?.truncated === false,
      boundary: 'one returned root level',
      bodySha256: tree.responseBodySha256,
    },
    commits: commits == null ? null : {
      canonicalPath: commits.responseJson.canonicalPath,
      repositoryId: commits.responseJson.repositoryId,
      ref: commits.responseJson.ref,
      capturedTip: commits.responseJson.capturedTip,
      objectIds: (commits.responseJson.commits ?? []).map((commit) => commit.objectId),
      complete: commits.responseJson.page?.complete === true && commits.responseJson.page?.truncated === false,
      boundary: 'complete bounded returned history',
      bodySha256: commits.responseBodySha256,
    },
    project: project == null ? null : {
      canonicalPath: project.responseJson.canonicalPath,
      repositoryId: project.responseJson.repositoryId,
      path: project.responseJson.path,
      commitId: project.responseJson.commitId,
      text: projectText,
      bodySha256: project.responseBodySha256,
    },
    pullRequests: pullRequests == null ? null : {
      canonicalPath: pullRequests.responseJson.canonicalPath,
      repositoryId: pullRequests.responseJson.repositoryId,
      openIds: pullRequests.responseJson.pullRequests ?? [],
      boundary: 'current open pull-request collection',
      bodySha256: pullRequests.responseBodySha256,
    },
    pullRequest42: pullRequest42 == null ? null : {
      repositoryId: pullRequest42.responseJson.repositoryId ?? repositoryId,
      pullRequestId: String(pullRequest42.responseJson.pullRequestId
        ?? pullRequest42.responseJson.id ?? '42'),
      status: pullRequest42.responseJson.status ?? null,
      title: pullRequest42.responseJson.title ?? null,
      sourceRef: pullRequest42.responseJson.sourceRef ?? null,
      targetRef: pullRequest42.responseJson.targetRef ?? null,
      bodySha256: pullRequest42.responseBodySha256,
      boundary: 'deployed pull-request detail representation; SQLite backing is authority-provided provenance',
    },
  };
}

function deriveNavigationIdentities(requests, {
  manticoreGroupId,
  parentGroupId,
  repositoryId,
}) {
  const rootRequest = latestJsonRequest(requests, (url) => url.pathname === '/api/groups');
  const manticoreRequest = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/groups/${manticoreGroupId}`
  ));
  const parentRequest = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/groups/${parentGroupId}`
  ));
  const repositoryRequest = latestJsonRequest(requests, (url) => (
    url.pathname === `/api/repositories/${repositoryId}`
  ));
  const rootGroup = rootRequest?.responseJson?.groups?.find((group) => (
    group.groupId === manticoreGroupId
  ));
  const childGroup = manticoreRequest?.responseJson?.children?.find((group) => (
    group.groupId === parentGroupId
  ));
  const repositorySummary = parentRequest?.responseJson?.repositories?.find((repository) => (
    repository.repositoryId === repositoryId
  ));
  const groupIdentity = (value, request) => value == null ? null : ({
    kind: 'group',
    groupId: value.groupId,
    slug: value.slug,
    canonicalRoute: value.route,
    canonicalHref: `#/groups/${value.groupId}`,
    resourceHref: value._links?.self?.href ?? `/api/groups/${value.groupId}`,
    bodySha256: request?.responseBodySha256 ?? null,
  });
  const repositoryValue = repositoryRequest?.responseJson ?? repositorySummary;
  return {
    rootCollection: rootRequest == null ? null : {
      kind: 'group-collection',
      canonicalHref: '#/groups',
      resourceHref: '/api/groups',
      bodySha256: rootRequest.responseBodySha256,
    },
    manticore: groupIdentity(manticoreRequest?.responseJson ?? rootGroup, manticoreRequest ?? rootRequest),
    magrathea: groupIdentity(parentRequest?.responseJson ?? childGroup, parentRequest ?? manticoreRequest),
    repository: repositoryValue == null ? null : {
      kind: 'repository',
      repositoryId: repositoryValue.repositoryId,
      name: repositoryValue.name,
      canonicalPath: repositoryValue.canonicalPath,
      canonicalHref: `#/repositories/${repositoryValue.repositoryId}/code`,
      resourceHref: repositoryValue._links?.self?.href
        ?? `/api/repositories/${repositoryValue.repositoryId}`,
      parentGroupId: repositoryValue.parentGroupId ?? parentGroupId,
      bodySha256: repositoryRequest?.responseBodySha256 ?? parentRequest?.responseBodySha256 ?? null,
    },
  };
}

function cardForIdentity(snapshotValue, type, identity) {
  const stableId = identity?.groupId ?? identity?.repositoryId;
  if (stableId == null) return null;
  return snapshotValue?.entityCards?.find((card) => (
    card.type === type
      && [card.canonicalHref, card.resourceHref, ...Object.values(card.dataIdentity ?? {})]
        .some((value) => String(value ?? '').includes(stableId))
  )) ?? null;
}

function createLocalLabelJourneyEvidence({
  viewportName,
  root,
  group,
  subgroup,
  repository,
  identities,
}) {
  const rootGroupCard = cardForIdentity(root, 'group', identities.manticore);
  const childGroupCard = cardForIdentity(group, 'group', identities.magrathea);
  const repositoryCard = cardForIdentity(subgroup, 'repository', identities.repository);
  const step = ({
    key,
    snapshotValue,
    card,
    expectedHeading,
    expectedCardLabel,
    currentIdentity,
    cardIdentity,
  }) => ({
    key,
    expected: {
      heading: expectedHeading,
      cardLabel: expectedCardLabel,
      breadcrumbs: expectedLocalBreadcrumbs(key),
    },
    visiblePresentation: {
      card,
      heading: snapshotValue?.heading ?? null,
      breadcrumbLabels: breadcrumbTexts(snapshotValue),
      breadcrumbs: snapshotValue?.breadcrumbs ?? [],
      owningNamespaceContext: snapshotValue?.owningNamespaceContext ?? null,
    },
    canonicalIdentity: {
      browserLocation: snapshotValue?.url ?? null,
      repositoryCanonicalPath: snapshotValue?.repositoryCanonicalPath ?? null,
      currentResource: currentIdentity,
      cardResource: cardIdentity,
    },
  });
  return {
    viewportName,
    steps: [
      step({
        key: 'groups',
        snapshotValue: root,
        card: rootGroupCard,
        expectedHeading: 'Groups',
        expectedCardLabel: 'manticore',
        currentIdentity: identities.rootCollection,
        cardIdentity: identities.manticore,
      }),
      step({
        key: 'manticore',
        snapshotValue: group,
        card: childGroupCard,
        expectedHeading: 'manticore',
        expectedCardLabel: 'magrathea',
        currentIdentity: identities.manticore,
        cardIdentity: identities.magrathea,
      }),
      step({
        key: 'manticore/magrathea',
        snapshotValue: subgroup,
        card: repositoryCard,
        expectedHeading: 'magrathea',
        expectedCardLabel: 'git',
        currentIdentity: identities.magrathea,
        cardIdentity: identities.repository,
      }),
      step({
        key: 'repository-code',
        snapshotValue: repository,
        card: repositoryCard,
        expectedHeading: 'git',
        expectedCardLabel: 'git',
        currentIdentity: identities.repository,
        cardIdentity: identities.repository,
      }),
    ],
  };
}

function localLabelCaptureComplete(journey) {
  return journey?.steps?.length === 4 && journey.steps.every((step) => {
    const card = step.visiblePresentation.card;
    const heading = step.visiblePresentation.heading;
    const breadcrumbs = step.visiblePresentation.breadcrumbs;
    return card?.visible === true
      && typeof card.visibleLabel === 'string'
      && typeof card.accessibleName === 'string'
      && typeof card.canonicalHref === 'string'
      && typeof card.resourceHref === 'string'
      && Object.prototype.hasOwnProperty.call(card, 'dataIdentity')
      && typeof heading?.visibleLabel === 'string'
      && typeof heading?.accessibleName === 'string'
      && breadcrumbs.length === step.expected.breadcrumbs.length
      && breadcrumbs.every((crumb) => Object.prototype.hasOwnProperty.call(crumb, 'visibleLabel')
        && Object.prototype.hasOwnProperty.call(crumb, 'accessibleName')
        && Object.prototype.hasOwnProperty.call(crumb, 'canonicalHref')
        && Object.prototype.hasOwnProperty.call(crumb, 'resourceHref')
        && Object.prototype.hasOwnProperty.call(crumb, 'dataIdentity'))
      && step.canonicalIdentity.currentResource != null
      && step.canonicalIdentity.cardResource != null
      && canonicalRouteMatches(step.key, step.canonicalIdentity.browserLocation);
  });
}

function localGroupPresentationCorrect(journey) {
  const [root, group, subgroup] = journey.steps;
  return root.visiblePresentation.heading?.visibleLabel === 'Groups'
    && root.visiblePresentation.card?.visibleLabel === 'manticore'
    && group.visiblePresentation.heading?.visibleLabel === 'manticore'
    && group.visiblePresentation.card?.visibleLabel === 'magrathea'
    && subgroup.visiblePresentation.heading?.visibleLabel === 'magrathea'
    && group.canonicalIdentity.cardResource?.canonicalRoute === PARENT_NAMESPACE
    && subgroup.canonicalIdentity.currentResource?.canonicalRoute === PARENT_NAMESPACE;
}

function localRepositoryPresentationCorrect(journey) {
  const subgroup = journey.steps[2];
  const repository = journey.steps[3];
  const owningNamespace = repository.visiblePresentation.owningNamespaceContext;
  return subgroup.visiblePresentation.card?.visibleLabel === 'git'
    && repository.visiblePresentation.card?.visibleLabel === 'git'
    && repository.visiblePresentation.heading?.visibleLabel === 'git'
    && owningNamespace?.visibleLabel === 'manticore / magrathea'
    && owningNamespace?.navigable === true
    && repository.canonicalIdentity.repositoryCanonicalPath === REPOSITORY_PATH
    && repository.canonicalIdentity.currentResource?.canonicalPath === REPOSITORY_PATH
    && repository.canonicalIdentity.currentResource?.name === 'git';
}

function localBreadcrumbPresentationCorrect(journey) {
  return journey.steps.every((step) => {
    const labels = step.visiblePresentation.breadcrumbLabels;
    return labelsExactly(labels, step.expected.breadcrumbs)
      && labelsHaveNoAncestorPrefix(labels);
  });
}

function localAccessiblePresentationCorrect(journey) {
  return journey.steps.every((step) => {
    const card = step.visiblePresentation.card;
    const heading = step.visiblePresentation.heading;
    const breadcrumbs = step.visiblePresentation.breadcrumbs;
    return card?.visibleLabel === step.expected.cardLabel
      && accessibleNameContainsLocalLabel(card?.accessibleName, step.expected.cardLabel)
      && heading?.visibleLabel === step.expected.heading
      && accessibleNameContainsLocalLabel(heading?.accessibleName, step.expected.heading)
      && breadcrumbs.every((crumb, index) => (
        crumb.visibleLabel === step.expected.breadcrumbs[index]
          && accessibleNameContainsLocalLabel(
            crumb.accessibleName,
            step.expected.breadcrumbs[index],
          )
      ));
  });
}

async function inspectDisplayedIconAssets(surface, expectedIds) {
  const liveOrigin = new URL(LIVE_ORIGIN).origin;
  const displayedById = new Map(surface.icons.map((icon) => [icon.id, icon]));
  return Promise.all(expectedIds.map(async (id) => {
    const displayed = displayedById.get(id);
    const assetUrl = displayed?.resolvedSource ?? null;
    if (assetUrl == null) {
      return {
        id,
        url: null,
        local: false,
        status: null,
        contentType: null,
        actualSha256: null,
        noExternalSvgReference: false,
        noVendorIdentifier: false,
        error: 'displayed icon URL is missing',
      };
    }
    try {
      const assetResponse = await fetch(assetUrl);
      const bytes = Buffer.from(await assetResponse.arrayBuffer());
      const folded = bytes.toString('utf8').toLowerCase();
      return {
        id,
        url: assetUrl,
        local: new URL(assetUrl).origin === liveOrigin,
        status: assetResponse.status,
        contentType: assetResponse.headers.get('content-type'),
        actualSha256: sha256(bytes),
        noExternalSvgReference: !/(?:href|src)\s*=\s*["']\s*(?:https?:)?\/\//i.test(folded)
          && !/url\(\s*["']?(?:https?:)?\/\//i.test(folded)
          && !/<(?:script|image|foreignobject)\b/i.test(folded),
        noVendorIdentifier: !['github', 'gitlab', 'octocat', 'invertocat', 'tanuki', 'jenkins', 'nexus']
          .some((vendor) => folded.includes(vendor)),
        error: null,
      };
    } catch (error) {
      return {
        id,
        url: assetUrl,
        local: new URL(assetUrl).origin === liveOrigin,
        status: null,
        contentType: null,
        actualSha256: null,
        noExternalSvgReference: false,
        noVendorIdentifier: false,
        error: String(error?.message ?? error),
      };
    }
  }));
}

async function inspectIconProvenance(surface) {
  const expectedIds = [...EXPECTED_SEMANTIC_ICON_IDS, ...EXPECTED_FORGE_ICON_IDS];
  const displayedAssets = await inspectDisplayedIconAssets(surface, expectedIds);
  const registryUrl = surface.provenanceHref;
  const evidence = {
    provenanceReference: surface.provenanceReference ?? null,
    explicitProvenanceReference: surface.explicitProvenanceReference === true,
    provenanceSameOrigin: surface.provenanceSameOrigin === true,
    registryUrl,
    registryStatus: null,
    manifestSha256: null,
    expectedManifestSha256: EXPECTED_ICON_PROVENANCE_SHA256,
    baselineId: null,
    authorizationStatus: null,
    implementationReceiptId: null,
    implementationReceiptSha256: null,
    implementationStatus: null,
    ids: [],
    copiedCount: 0,
    customCount: 0,
    assets: displayedAssets,
    passed: false,
    error: null,
  };
  try {
    if (!evidence.explicitProvenanceReference || registryUrl == null) {
      throw new Error('document does not expose an explicit icon provenance metadata link');
    }
    if (!evidence.provenanceSameOrigin
      || new URL(registryUrl).origin !== new URL(LIVE_ORIGIN).origin) {
      throw new Error('icon provenance metadata link is not same-origin');
    }
    const response = await fetch(registryUrl);
    evidence.registryStatus = response.status;
    if (!response.ok) throw new Error(`icon provenance returned ${response.status}`);
    const manifestBytes = Buffer.from(await response.arrayBuffer());
    evidence.manifestSha256 = sha256(manifestBytes);
    if (evidence.manifestSha256 !== EXPECTED_ICON_PROVENANCE_SHA256) {
      throw new Error(`icon provenance manifest hash mismatch: ${evidence.manifestSha256}`);
    }
    const registry = JSON.parse(manifestBytes.toString('utf8'));
    const assets = Array.isArray(registry.assets) ? registry.assets : [];
    evidence.baselineId = registry.productionAuthorization?.receiptId
      ?? registry.proposal?.approvalBaselineId
      ?? registry.baselineId
      ?? null;
    evidence.authorizationStatus = registry.productionAuthorization?.status ?? null;
    evidence.implementationReceiptId = registry.productionImplementation?.receiptId ?? null;
    evidence.implementationReceiptSha256 = registry.productionImplementation?.receiptSha256 ?? null;
    evidence.implementationStatus = registry.productionImplementation?.status ?? null;
    evidence.ids = assets.map((asset) => asset.semanticId);
    evidence.copiedCount = assets.filter((asset) => asset.assetStatus === 'copied').length;
    evidence.customCount = assets.filter((asset) => asset.assetStatus === 'custom').length;
    const displayedById = new Map(displayedAssets.map((asset) => [asset.id, asset]));
    evidence.assets = assets.map((asset) => {
      const displayed = displayedById.get(asset.semanticId);
      const licenseStatus = normalizedText(asset.licenseStatus ?? asset.declaredLicenseStatus);
      return {
        ...displayed,
        id: asset.semanticId,
        assetStatus: asset.assetStatus,
        localHashMatches: displayed?.actualSha256 === asset.localSha256,
        sourceHashPresent: /^[0-9a-f]{64}$/u.test(asset.sourceSha256 ?? ''),
        localHashDeclared: /^[0-9a-f]{64}$/u.test(asset.localSha256 ?? ''),
        modificationRecorded: normalizedText(asset.modifications).length > 0,
        intendedRoleCount: Array.isArray(asset.intendedUiRoles) ? asset.intendedUiRoles.length : 0,
        licenseStatus,
        publicLicenseMetadataNeedsReview: /needs-review|needs review/i.test(licenseStatus),
      };
    });
    evidence.passed = evidence.explicitProvenanceReference
      && evidence.provenanceSameOrigin
      && evidence.manifestSha256 === EXPECTED_ICON_PROVENANCE_SHA256
      && evidence.baselineId === RETAINED_BASELINE_ID
      && evidence.authorizationStatus === 'authorized'
      && evidence.implementationReceiptId === RETAINED_V8_IMPLEMENTATION_BASELINE_ID
      && evidence.implementationReceiptSha256 === RETAINED_V8_IMPLEMENTATION_RECEIPT_SHA256
      && evidence.implementationStatus === 'approved'
      && sameStringSet(evidence.ids, expectedIds)
      && evidence.copiedCount === 3
      && evidence.customCount === 11
      && evidence.assets.length === 14
      && evidence.assets.every((asset) => asset.local
        && asset.status >= 200 && asset.status < 300
        && asset.localHashMatches
        && asset.sourceHashPresent
        && asset.localHashDeclared
        && asset.modificationRecorded
        && asset.intendedRoleCount > 0
        && asset.publicLicenseMetadataNeedsReview
        && asset.noExternalSvgReference
        && asset.noVendorIdentifier);
  } catch (error) {
    evidence.error = String(error?.message ?? error);
  }
  return evidence;
}

async function inspectBrowserCredentialBoundary(cdp, stage) {
  const rawPage = await evaluate(cdp, `(async () => {
    const jwt = /\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b/u;
    const bearerValue = /Bearer\\s+(?:eyJ|[A-Za-z0-9._~-]{20,})/iu;
    const bootstrap = /__MAGRATHEA_TEST_BEARER__|local-credential-exchange/iu;
    const sensitiveName = /(?:auth(?:orization)?|bearer|jwt|token|credential|password|secret|api[-_]?key|bootstrap)/iu;
    const secretMaterial = /-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|(?:client[_-]?secret|api[_-]?key)\\s*[:=]\\s*["'][^"']+["']/iu;
    const material = (value) => jwt.test(String(value))
      || bearerValue.test(String(value)) || bootstrap.test(String(value))
      || secretMaterial.test(String(value));
    const localEntries = Object.keys(localStorage).map((key) => [key, localStorage.getItem(key)]);
    const sessionEntries = Object.keys(sessionStorage).map((key) => [key, sessionStorage.getItem(key)]);
    const storageFindings = [...localEntries, ...sessionEntries]
      .filter(([key, value]) => sensitiveName.test(key) || material(value));
    const cookieText = document.cookie;
    const domSource = document.documentElement?.outerHTML ?? '';
    const globalNames = Object.getOwnPropertyNames(globalThis);
    const globalCredentialProperties = globalNames.filter((name) => (
      /^__MAGRATHEA_/u.test(name) && sensitiveName.test(name)
    ));
    let globalPrimitiveMaterialFindingCount = 0;
    for (const name of globalNames) {
      try {
        const value = globalThis[name];
        if ((typeof value === 'string' || typeof value === 'number') && material(value)) {
          globalPrimitiveMaterialFindingCount += 1;
        }
      } catch {
        // Host accessors may reject inspection; no value is persisted.
      }
    }
    const databaseNames = typeof indexedDB.databases === 'function'
      ? (await indexedDB.databases()).map((database) => database.name ?? '') : [];
    const cacheNames = 'caches' in globalThis ? await caches.keys() : [];
    let cacheEntryCount = 0;
    let sensitiveCacheEntryUrlCount = 0;
    let cacheCredentialMaterialBodyCount = 0;
    if ('caches' in globalThis) {
      for (const cacheName of cacheNames) {
        const cache = await caches.open(cacheName);
        const requests = await cache.keys();
        cacheEntryCount += requests.length;
        for (const request of requests) {
          try {
            const parsed = new URL(request.url);
            if (parsed.username || parsed.password || [...parsed.searchParams].some(
              ([name, value]) => sensitiveName.test(name) || material(value)
            )) sensitiveCacheEntryUrlCount += 1;
            const response = await cache.match(request);
            if (response != null && material(await response.clone().text())) {
              cacheCredentialMaterialBodyCount += 1;
            }
          } catch {
            sensitiveCacheEntryUrlCount += 1;
          }
        }
      }
    }
    const serviceWorkerRegistrations = 'serviceWorker' in navigator
      ? await navigator.serviceWorker.getRegistrations() : [];
    const sensitiveServiceWorkerRegistrationCount = serviceWorkerRegistrations.filter((registration) => (
      sensitiveName.test(registration.scope)
        || material(registration.active?.scriptURL ?? '')
        || material(registration.waiting?.scriptURL ?? '')
        || material(registration.installing?.scriptURL ?? '')
    )).length;
    const performanceUrls = performance.getEntriesByType('resource').map((entry) => entry.name);
    const sensitivePerformanceUrls = performanceUrls.filter((rawUrl) => {
      try {
        const url = new URL(rawUrl);
        return url.username.length > 0 || url.password.length > 0
          || [...url.searchParams].some(([name, value]) => (
            sensitiveName.test(name) || material(value)
          ));
      } catch {
        return true;
      }
    });
    const externalPerformanceUrlCount = performanceUrls.filter((rawUrl) => {
      try { return new URL(rawUrl).origin !== location.origin; } catch { return true; }
    }).length;
    const domBytes = new TextEncoder().encode(domSource);
    const loginControls = [...document.querySelectorAll('a, button, input, form')].filter((node) => {
      const label = String(node.getAttribute?.('aria-label') ?? node.textContent ?? node.value ?? '').trim();
      const action = String(node.getAttribute?.('action') ?? '');
      return /^(?:sign in|log in|login|authenticate)$/iu.test(label)
        || sensitiveName.test(action)
        || (node.tagName === 'INPUT' && String(node.type).toLowerCase() === 'password');
    });
    const currentUrlSensitive = (() => {
      try {
        const url = new URL(location.href);
        return url.username.length > 0 || url.password.length > 0
          || [...url.searchParams].some(([name, value]) => sensitiveName.test(name) || material(value));
      } catch {
        return true;
      }
    })();
    return {
      location: location.origin + location.pathname + location.hash,
      localStorageKeyCount: localEntries.length,
      sessionStorageKeyCount: sessionEntries.length,
      sensitiveStorageFindingCount: storageFindings.length,
      visibleCookieCount: cookieText.split(';').map((value) => value.trim()).filter(Boolean).length,
      cookieMaterialFindingCount: material(cookieText) ? 1 : 0,
      domBytes: domBytes.length,
      domSourceTransient: domSource,
      domCredentialMaterialFindingCount: material(domSource) ? 1 : 0,
      testBearerBootstrapGlobalPresent: Object.prototype.hasOwnProperty.call(globalThis, '__MAGRATHEA_TEST_BEARER__'),
      globalPropertyCount: globalNames.length,
      globalCredentialPropertyCount: globalCredentialProperties.length,
      globalPrimitiveMaterialFindingCount,
      indexedDbDatabaseCount: databaseNames.length,
      sensitiveIndexedDbNameCount: databaseNames.filter((name) => sensitiveName.test(name)).length,
      cacheStorageNameCount: cacheNames.length,
      sensitiveCacheNameCount: cacheNames.filter((name) => sensitiveName.test(name)).length,
      cacheEntryCount,
      sensitiveCacheEntryUrlCount,
      cacheCredentialMaterialBodyCount,
      serviceWorkerRegistrationCount: serviceWorkerRegistrations.length,
      sensitiveServiceWorkerRegistrationCount,
      performanceResourceCount: performanceUrls.length,
      externalPerformanceUrlCount,
      sensitivePerformanceUrlCount: sensitivePerformanceUrls.length,
      passwordInputCount: document.querySelectorAll('input[type="password"]').length,
      loginOrCredentialControlCount: loginControls.length,
      currentUrlSensitive,
    };
  })()`);
  const { domSourceTransient, ...page } = rawPage;
  page.domSha256 = sha256(Buffer.from(domSourceTransient, 'utf8'));
  let browserCookieCount = null;
  let browserCookieInspectionError = null;
  try {
    const { cookies = [] } = await cdp.send('Network.getAllCookies');
    browserCookieCount = cookies.length;
  } catch (error) {
    browserCookieInspectionError = String(error?.message ?? error);
  }
  const evidence = {
    stage,
    ...page,
    browserCookieCount,
    browserCookieInspectionError,
  };
  return {
    ...evidence,
    passed: evidence.sensitiveStorageFindingCount === 0
      && evidence.visibleCookieCount === 0
      && evidence.cookieMaterialFindingCount === 0
      && evidence.domCredentialMaterialFindingCount === 0
      && evidence.testBearerBootstrapGlobalPresent === false
      && evidence.globalCredentialPropertyCount === 0
      && evidence.globalPrimitiveMaterialFindingCount === 0
      && evidence.sensitiveIndexedDbNameCount === 0
      && evidence.sensitiveCacheNameCount === 0
      && evidence.sensitiveCacheEntryUrlCount === 0
      && evidence.cacheCredentialMaterialBodyCount === 0
      && evidence.sensitiveServiceWorkerRegistrationCount === 0
      && evidence.externalPerformanceUrlCount === 0
      && evidence.sensitivePerformanceUrlCount === 0
      && evidence.passwordInputCount === 0
      && evidence.loginOrCredentialControlCount === 0
      && evidence.currentUrlSensitive === false
      && evidence.browserCookieCount === 0
      && evidence.browserCookieInspectionError == null,
  };
}

async function exerciseUnavailableResponse(cdp, recorder, initialSurface) {
  const startSequence = recorder.currentSequence();
  const url = `${LIVE_DOCUMENT}#/repositories/${UNAVAILABLE_REPOSITORY_ID}/code`;
  let navigation = null;
  let readyError = null;
  try {
    navigation = await directOpen(cdp, url, 'unavailable-repository');
  } catch (error) {
    readyError = String(error?.message ?? error);
  }
  await recorder.waitForQuiet(startSequence);
  const endSequence = recorder.currentSequence();
  const state = await evaluate(cdp, `(() => {
    const text = (node) => String(node?.textContent ?? '').replace(/\\s+/g, ' ').trim();
    const derivedIds = ${JSON.stringify(EXPECTED_WIDGETS.derivedLive)};
    const derived = derivedIds.map((id) => {
      const node = document.querySelector('[data-widget-id="' + id + '"]');
      return { id, present: Boolean(node), text: text(node) };
    });
    const body = text(document.body);
    const staleDerivedValues = derived.filter((item) => item.present
      && (/\\b3\\b/.test(item.text) || /\\b2\\b/.test(item.text) || /\\b1\\b/.test(item.text)));
    return {
      bodyExcerpt: body.slice(0, 800),
      disclosedUnavailable: /unavailable|not found|forbidden|could not be loaded/i.test(body),
      staleRepositoryIdentity: body.includes(${JSON.stringify(REPOSITORY_PATH)})
        || document.querySelector('[data-widget-id="repository-identity"]')
          ?.getAttribute('data-repository-path') === ${JSON.stringify(REPOSITORY_PATH)},
      derived,
      staleDerivedValues,
    };
  })()`);
  const gate = recorder.evidenceBetween(startSequence, endSequence);
  const expectedFailures = gate.failedResponses.filter((request) => {
    try { return new URL(request.url).pathname.includes(UNAVAILABLE_REPOSITORY_ID); } catch { return false; }
  });
  const unexpectedFailedResponses = gate.failedResponses.filter((request) => !expectedFailures.includes(request));
  const expectedNetworkConsoleErrors = gate.consoleAndRuntimeErrors.filter((error) => (
    error.source === 'network'
      && error.url?.includes(UNAVAILABLE_REPOSITORY_ID)
      && /404|not found/i.test(error.text ?? '')
  ));
  const unexpectedConsoleAndRuntimeErrors = gate.consoleAndRuntimeErrors.filter((error) => (
    !expectedNetworkConsoleErrors.includes(error)
  ));
  const initialDerivedPresent = EXPECTED_WIDGETS.derivedLive.every((id) => (
    initialSurface.widgetDetails[id]?.present && initialSurface.widgetDetails[id]?.visible
  ));
  return {
    url,
    navigation,
    readyError,
    initialDerivedPresent,
    expectedFailures,
    unexpectedFailedResponses,
    expectedNetworkConsoleErrors,
    unexpectedConsoleAndRuntimeErrors,
    ...state,
    passed: initialDerivedPresent
      && navigation?.freshDocument === true
      && expectedFailures.length > 0
      && unexpectedFailedResponses.length === 0
      && unexpectedConsoleAndRuntimeErrors.length === 0
      && state.disclosedUnavailable
      && !state.staleRepositoryIdentity
      && state.staleDerivedValues.length === 0,
  };
}

async function inspectNarrowLayout(cdp) {
  await evaluate(cdp, `window.scrollTo(0, 0)`);
  await sleep(100);
  return evaluate(cdp, `(() => {
    const text = (node) => String(node?.textContent ?? '').replace(/\\s+/g, ' ').trim();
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
      '.app-header a[href]', '.global-bar a[href]', '.breadcrumbs a[href]',
      '.repository-tab-nav a[href]', '.section-tabs a[href]',
      '.repository-context-actions a[href]', '[data-widget-id="repository-collection-action"]',
      '[data-widget-id="refresh-repository-action"]',
      '.repository-section--code button:not([disabled])', '.repository-section--code a[href]',
      '[data-widget-id="file-workbench"] a[href]',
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
    const repositoryIdentity = document.querySelector('[data-widget-id="repository-identity"]');
    const title = document.querySelector('.repository-header h1, [data-widget-id="repository-identity"] h1');
    const current = document.querySelector('.crumb--current, [data-widget-id="repository-identity"] [aria-current="page"]');
    const activeTab = document.querySelector('.repository-tab--active, [data-widget-id="code-navigation"][aria-current="page"]');
    const ref = document.querySelector('[data-repository-ref], .repository-ref, [data-widget-id="current-ref"]');
    return {
      viewport: { width: innerWidth, height: innerHeight },
      title: text(title),
      repositoryCanonicalPath: repositoryIdentity?.getAttribute('data-repository-path') ?? null,
      currentBreadcrumb: text(current),
      activeTab: text(activeTab),
      selectedRef: text(ref),
      repositoryIdentityVisible: repositoryIdentity == null
        ? visible(title) : visible(repositoryIdentity),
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

async function exerciseHistory(cdp, {
  expectedBackKey: expectedBackKey = 'pull-request-42',
  expectedForwardKey: expectedForwardKey = 'repository-collection',
} = {}) {
  const initial = await cdp.send('Page.getNavigationHistory');
  const result = {
    expectedBackKey,
    expectedForwardKey,
    before: {
      currentIndex: initial.currentIndex,
      entries: (initial.entries ?? []).map(({ id, url, title }) => ({ id, url, title })),
    },
    back: null,
    forward: null,
    backReady: false,
    forwardReady: false,
    errors: [],
  };
  const currentEntry = initial.entries?.[initial.currentIndex];
  const previousEntry = initial.entries?.[initial.currentIndex - 1];
  if (!currentEntry || !previousEntry) {
    result.errors.push('Immediate Back/Forward entries are missing');
    return result;
  }
  try {
    await cdp.send('Page.navigateToHistoryEntry', { entryId: previousEntry.id });
    await waitForDestination(cdp, expectedBackKey);
    result.back = summarizeSnapshot(await snapshot(cdp));
    result.backReady = destinationMatches(expectedBackKey, await snapshot(cdp));
  } catch (error) {
    result.errors.push(`Back: ${String(error?.message ?? error)}`);
  }
  try {
    await cdp.send('Page.navigateToHistoryEntry', { entryId: currentEntry.id });
    await waitForDestination(cdp, expectedForwardKey);
    result.forward = summarizeSnapshot(await snapshot(cdp));
    result.forwardReady = destinationMatches(expectedForwardKey, await snapshot(cdp));
  } catch (error) {
    result.errors.push(`Forward: ${String(error?.message ?? error)}`);
  }
  return result;
}

async function exerciseDirectOpenAndReload(cdp, destinations) {
  const results = [];
  for (const destination of destinations) {
    const directStartUrl = destination.snapshot?.url;
    const result = {
      key: destination.key,
      url: directStartUrl ?? null,
      directMatches: false,
      reloadMatches: false,
      directFreshDocument: false,
      reloadFreshDocument: false,
      directNavigation: null,
      reloadNavigation: null,
      direct: null,
      reload: null,
      errors: [],
    };
    if (!directStartUrl) {
      result.errors.push('Required destination URL is missing');
      results.push(result);
      continue;
    }
    try {
      result.directNavigation = await directOpen(cdp, directStartUrl, destination.key);
      const directSnapshot = await snapshot(cdp);
      result.direct = summarizeSnapshot(directSnapshot);
      result.directMatches = destinationMatches(destination.key, directSnapshot);
      result.directFreshDocument = result.directNavigation.freshDocument === true;
    } catch (error) {
      result.errors.push(`Direct open: ${String(error?.message ?? error)}`);
    }
    try {
      result.reloadNavigation = await reloadDestination(cdp, destination.key);
      const reloadSnapshot = await snapshot(cdp);
      result.reload = summarizeSnapshot(reloadSnapshot);
      result.reloadMatches = destinationMatches(destination.key, reloadSnapshot);
      result.reloadFreshDocument = result.reloadNavigation.freshDocument === true;
    } catch (error) {
      result.errors.push(`Reload: ${String(error?.message ?? error)}`);
    }
    results.push(result);
  }
  return results;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.output || !args.report) {
    throw new Error('Usage: --output <screenshot-dir> --report <report-path> [--chrome <path>]');
  }
  const outputDir = resolve(__dirname, args.output);
  const reportPath = resolve(__dirname, args.report);
  await mkdir(outputDir, { recursive: true });
  await mkdir(resolve(reportPath, '..'), { recursive: true });
  const chromePath = args.chrome ?? '/usr/bin/google-chrome-stable';
  const executionPhase = args.phase ?? 'green';
  if (!['red', 'green'].includes(executionPhase)) {
    throw new Error(`Unsupported execution phase: ${executionPhase}`);
  }
  const remoteBoundaryPath = args['remote-boundary'] == null
    ? null : resolve(__dirname, args['remote-boundary']);
  const remoteRuntimeBoundary = remoteBoundaryPath == null
    ? null : JSON.parse(await readFile(remoteBoundaryPath, 'utf8'));
  const harnessSource = await readFile(__filename, 'utf8');
  const harnessSourcePolicy = sourcePolicy(harnessSource);
  if (!harnessSourcePolicy.passed) {
    throw new Error(`Harness activation policy failed: ${JSON.stringify(harnessSourcePolicy)}`);
  }

  const checks = {};
  const checkEvidence = {};
  const checkCategories = {};
  const failedAcceptance = {};
  const actions = [];
  const keyboardActions = [];
  const artifacts = [];
  const credentialBoundarySnapshots = [];
  const destinations = { desktop: [], narrow: [] };

  function recordCheck(name, passed, evidence, category = JOURNEY_CATEGORY) {
    checks[name] = passed === true;
    checkEvidence[name] = evidence;
    checkCategories[name] = category;
    if (passed !== true) failedAcceptance[name] = {
      passed: false,
      evidenceKey: name,
      category,
    };
  }

  const deploymentEvidence = await inspectDeploymentAssets();
  const remoteBoundaryAllowedKeys = [
    'schema', 'capturedAt', 'target', 'captureMode', 'containerName', 'containerId',
    'imageId', 'imageReference', 'containerStatus', 'proxyScriptSha256',
    'backendContainerName', 'backendContainerId', 'backendImageId', 'backendStatus',
    'backendPublishedPort', 'frontendTopologySha256', 'backendTopologySha256',
    'credentialInspected', 'credentialPrinted', 'credentialPersisted',
  ];
  const remoteRuntimeBoundarySafe = remoteRuntimeBoundary != null
    && Object.keys(remoteRuntimeBoundary).every((key) => remoteBoundaryAllowedKeys.includes(key))
    && !Object.keys(remoteRuntimeBoundary).some((key) => (
      /token|authorization|bearer|password|secret|credentialValue/iu.test(key)
    ))
    && remoteRuntimeBoundary.credentialInspected === false
    && remoteRuntimeBoundary.credentialPrinted === false
    && remoteRuntimeBoundary.credentialPersisted === false;
  const chrome = await launchChrome(chromePath);
  const { cdp } = await createPage(chrome, VIEWPORTS.desktop);
  const recorder = createRecorder(cdp);

  async function pointer(
    name,
    targetLocator,
    readyExpression,
    viewportName,
    journey,
    options = {},
  ) {
    const result = await physicalActivate({
      cdp,
      recorder,
      name,
      targetLocator,
      readyExpression,
      viewportName,
      journey,
      allowSelectedInert: options.allowSelectedInert === true,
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
      locator('.entity-card--group .entity-title--link'),
      destinationReadyExpression('manticore/magrathea'),
      viewportName,
      journey,
    );
  }

  async function openGit(prefix, viewportName, journey) {
    return pointer(
      `${prefix}:manticore-magrathea-git`,
      locator('.entity-card--repository .entity-title--link'),
      destinationReadyExpression('repository-code'),
      viewportName,
      journey,
    );
  }

  try {
    // Brand and Catalog are exercised from a non-root context with physical input.
    await openRoot(cdp);
    const initialRoot = await snapshot(cdp);
    credentialBoundarySnapshots.push(await inspectBrowserCredentialBoundary(cdp, 'initial-direct-root'));
    await openManticore('desktop-brand-setup', 'desktop', 'brand-from-non-root');
    const brand = await pointer(
      'desktop:brand-home-from-manticore',
      locator('.brand'),
      destinationReadyExpression('groups'),
      'desktop',
      'brand-from-non-root',
    );

    await openManticore('desktop-catalog-setup', 'desktop', 'catalog-from-non-root');
    const catalog = await pointer(
      'desktop:catalog-home-from-manticore',
      locator('.global-navigation-link, .global-navigation__link', 'Catalog', false),
      destinationReadyExpression('groups'),
      'desktop',
      'catalog-from-non-root',
    );

    // The Groups breadcrumb is activated from a non-root page. Any synthetic
    // /api/groups/repositories request is captured inside this exact action gate.
    await openManticore('desktop-groups-setup', 'desktop', 'groups-breadcrumb');
    const groupsAction = await pointer(
      'desktop:groups-breadcrumb',
      locator('.crumb', 'Groups'),
      destinationReadyExpression('groups'),
      'desktop',
      'desktop-required',
    );

    // Main desktop repository journey. Following the repository is the Code
    // destination; the selected Code control is an idempotent inspection, not a
    // fabricated repository-overview transition.
    await openRoot(cdp);
    const desktopRoot = await snapshot(cdp);
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-root-groups-1440x900.png'),
      VIEWPORTS.desktop,
    ));
    const desktopManticore = await openManticore('desktop', 'desktop', 'desktop-required');
    destinations.desktop.push({ key: 'manticore', snapshot: await snapshot(cdp), action: desktopManticore.name });
    const desktopMagrathea = await openMagrathea('desktop', 'desktop', 'desktop-required');
    destinations.desktop.push({ key: 'manticore/magrathea', snapshot: await snapshot(cdp), action: desktopMagrathea.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-subgroup-1440x900.png'),
      VIEWPORTS.desktop,
    ));
    const desktopGit = await openGit('desktop', 'desktop', 'desktop-required');
    const desktopRepositoryInitial = await snapshot(cdp);
    credentialBoundarySnapshots.push(await inspectBrowserCredentialBoundary(cdp, 'desktop-repository-code'));
    destinations.desktop.push({ key: 'repository-code', snapshot: desktopRepositoryInitial, action: desktopGit.name });
    const desktopV8Surface = await inspectV8Surface(cdp, 'desktop-1440x900');
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-code-exact-1440x900.png'),
      VIEWPORTS.desktop,
    ));
    await setViewport(cdp, VIEWPORTS.reference);
    await waitForDestination(cdp, 'repository-code');
    const referenceV8Surface = await inspectV8Surface(cdp, 'reference-1311x790');
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-code-exact-1311x790.png'),
      VIEWPORTS.reference,
    ));
    await setViewport(cdp, VIEWPORTS.desktop);
    await waitForDestination(cdp, 'repository-code');
    const desktopZoom = await inspectZoomedIcons(cdp);
    const iconProvenance = await inspectIconProvenance(desktopV8Surface);
    const desktopCode = await pointer(
      'desktop:code',
      locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
      destinationReadyExpression('repository-code'),
      'desktop',
      'desktop-required',
      { allowSelectedInert: true },
    );
    const desktopCodeInspection = await snapshot(cdp);

    const desktopCommits = await pointer(
      'desktop:commits',
      locator('.repository-tab, [data-widget-id="commits-navigation"]', 'Commits', false),
      destinationReadyExpression('repository-commits'),
      'desktop',
      'desktop-required',
    );
    const desktopCommitsSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'repository-commits', snapshot: desktopCommitsSnapshot, action: desktopCommits.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-commits-1440x900.png'),
      VIEWPORTS.desktop,
    ));

    await pointer(
      'desktop:code-before-latest-commit',
      locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
      destinationReadyExpression('repository-code'),
      'desktop',
      'desktop-supporting',
    );
    const latestCommit = await pointer(
      'desktop:latest-commit',
      locator('.latest-commit-summary, [data-widget-id="latest-commit"]'),
      destinationReadyExpression('repository-commits'),
      'desktop',
      'desktop-supporting',
    );

    await pointer(
      'desktop:code-before-project-file',
      locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
      destinationReadyExpression('repository-code'),
      'desktop',
      'desktop-supporting',
    );
    const projectFile = await pointer(
      'desktop:project-md',
      locator('.file-browser-entry, [data-widget-id="file-workbench"] a', 'project.md', false),
      destinationReadyExpression('project.md'),
      'desktop',
      'desktop-required',
    );
    const projectSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'project.md', snapshot: projectSnapshot, action: projectFile.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-project-md-1440x900.png'),
      VIEWPORTS.desktop,
    ));

    const pullRequests = await pointer(
      'desktop:pull-requests',
      locator('.repository-tab, [data-widget-id="pull-requests-navigation"]', 'Pull requests', false),
      destinationReadyExpression('pull-requests'),
      'desktop',
      'desktop-required',
    );
    const pullRequestsSnapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'pull-requests', snapshot: pullRequestsSnapshot, action: pullRequests.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-pull-requests-1440x900.png'),
      VIEWPORTS.desktop,
    ));

    const pullRequest42 = await pointer(
      'desktop:pull-request-42',
      locator('.pull-request-entry', 'PR 42', false),
      destinationReadyExpression('pull-request-42'),
      'desktop',
      'desktop-required',
    );
    const pullRequest42Snapshot = await snapshot(cdp);
    destinations.desktop.push({ key: 'pull-request-42', snapshot: pullRequest42Snapshot, action: pullRequest42.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-desktop-pull-request-42-1440x900.png'),
      VIEWPORTS.desktop,
    ));

    const historyExercise = await exerciseHistory(cdp, {
      expectedBackKey: 'pull-requests',
      expectedForwardKey: 'pull-request-42',
    });
    destinations.desktop.push({ key: 'groups', snapshot: groupsAction.after, action: groupsAction.name });

    // Narrow physical-pointer journey repeats every active destination.
    await setViewport(cdp, VIEWPORTS.narrow);
    await openRoot(cdp);
    const narrowRoot = await snapshot(cdp);
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-root-groups-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowManticore = await openManticore('narrow', 'narrow', 'narrow-required');
    destinations.narrow.push({ key: 'manticore', snapshot: await snapshot(cdp), action: narrowManticore.name });
    const narrowMagrathea = await openMagrathea('narrow', 'narrow', 'narrow-required');
    destinations.narrow.push({ key: 'manticore/magrathea', snapshot: await snapshot(cdp), action: narrowMagrathea.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-subgroup-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowGit = await openGit('narrow', 'narrow', 'narrow-required');
    const narrowRepositoryInitial = await snapshot(cdp);
    credentialBoundarySnapshots.push(await inspectBrowserCredentialBoundary(cdp, 'mobile-repository-code'));
    destinations.narrow.push({ key: 'repository-code', snapshot: narrowRepositoryInitial, action: narrowGit.name });
    const narrowLayout = await inspectNarrowLayout(cdp);
    const narrowV8Surface = await inspectV8Surface(cdp, 'mobile-390x844');
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-code-exact-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowZoom = await inspectZoomedIcons(cdp);
    const narrowCode = await pointer(
      'narrow:code',
      locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
      destinationReadyExpression('repository-code'),
      'narrow',
      'narrow-required',
      { allowSelectedInert: true },
    );
    const narrowCodeInspection = await snapshot(cdp);
    const narrowCommits = await pointer(
      'narrow:commits',
      locator('.repository-tab, [data-widget-id="commits-navigation"]', 'Commits', false),
      destinationReadyExpression('repository-commits'),
      'narrow',
      'narrow-required',
    );
    destinations.narrow.push({ key: 'repository-commits', snapshot: await snapshot(cdp), action: narrowCommits.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-commits-390x844.png'),
      VIEWPORTS.narrow,
    ));
    await pointer(
      'narrow:code-before-project-file',
      locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
      destinationReadyExpression('repository-code'),
      'narrow',
      'narrow-supporting',
    );
    const narrowProject = await pointer(
      'narrow:project-md',
      locator('.file-browser-entry, [data-widget-id="file-workbench"] a', 'project.md', false),
      destinationReadyExpression('project.md'),
      'narrow',
      'narrow-required',
    );
    destinations.narrow.push({ key: 'project.md', snapshot: await snapshot(cdp), action: narrowProject.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-project-md-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowPullRequests = await pointer(
      'narrow:pull-requests',
      locator('.repository-tab, [data-widget-id="pull-requests-navigation"]', 'Pull requests', false),
      destinationReadyExpression('pull-requests'),
      'narrow',
      'narrow-required',
    );
    destinations.narrow.push({ key: 'pull-requests', snapshot: await snapshot(cdp), action: narrowPullRequests.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-pull-requests-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowPr42 = await pointer(
      'narrow:pull-request-42',
      locator('.pull-request-entry', 'PR 42', false),
      destinationReadyExpression('pull-request-42'),
      'narrow',
      'narrow-required',
    );
    destinations.narrow.push({ key: 'pull-request-42', snapshot: await snapshot(cdp), action: narrowPr42.name });
    artifacts.push(await captureScreenshot(
      cdp,
      resolve(outputDir, 'live-pending-mobile-pull-request-42-390x844.png'),
      VIEWPORTS.narrow,
    ));
    const narrowHistoryExercise = await exerciseHistory(cdp, {
      expectedBackKey: 'pull-requests',
      expectedForwardKey: 'pull-request-42',
    });
    const narrowGroups = await pointer(
      'narrow:groups-breadcrumb',
      locator('.crumb', 'Groups'),
      destinationReadyExpression('groups'),
      'narrow',
      'narrow-required',
    );
    destinations.narrow.push({ key: 'groups', snapshot: await snapshot(cdp), action: narrowGroups.name });

    // Direct-open and reload cover the same seven semantic destinations at
    // both 1440x900 and 390x844. Repository entry and selected Code are one
    // destination; the owning namespace is already covered by its group route.
    await setViewport(cdp, VIEWPORTS.desktop);
    const desktopSemanticDestinations = SEMANTIC_DESTINATION_KEYS.map((key) => (
      destinations.desktop.find((destination) => destination.key === key)
    )).filter(Boolean);
    const desktopRestoration = (await exerciseDirectOpenAndReload(
      cdp,
      desktopSemanticDestinations,
    )).map((result) => ({ ...result, viewport: 'desktop-1440x900' }));
    await setViewport(cdp, VIEWPORTS.narrow);
    const narrowSemanticDestinations = SEMANTIC_DESTINATION_KEYS.map((key) => (
      destinations.narrow.find((destination) => destination.key === key)
    )).filter(Boolean);
    const narrowRestoration = (await exerciseDirectOpenAndReload(
      cdp,
      narrowSemanticDestinations,
    )).map((result) => ({ ...result, viewport: 'mobile-390x844' }));
    const restoration = [...desktopRestoration, ...narrowRestoration];

    async function runKeyboardJourney(viewportName, viewport) {
      await setViewport(cdp, viewport);
      await openRoot(cdp);
      const prefix = `keyboard-${viewportName}`;
      const steps = [
        {
          name: `${prefix}:manticore`,
          target: locator('.entity-title--link', 'manticore'),
          ready: destinationReadyExpression('manticore'),
        },
        {
          name: `${prefix}:manticore-magrathea`,
          target: locator('.entity-card--group .entity-title--link'),
          ready: destinationReadyExpression('manticore/magrathea'),
        },
        {
          name: `${prefix}:manticore-magrathea-git`,
          target: locator('.entity-card--repository .entity-title--link'),
          ready: destinationReadyExpression('repository-code'),
        },
        {
          name: `${prefix}:code-current`,
          target: locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
          ready: destinationReadyExpression('repository-code'),
          allowSelectedInert: true,
        },
        {
          name: `${prefix}:commits`,
          target: locator('.repository-tab, [data-widget-id="commits-navigation"]', 'Commits', false),
          ready: destinationReadyExpression('repository-commits'),
        },
        {
          name: `${prefix}:code`,
          target: locator('.repository-tab, [data-widget-id="code-navigation"]', 'Code', false),
          ready: destinationReadyExpression('repository-code'),
        },
        {
          name: `${prefix}:project-md`,
          target: locator('.file-browser-entry, [data-widget-id="file-workbench"] a', 'project.md', false),
          ready: destinationReadyExpression('project.md'),
        },
        {
          name: `${prefix}:pull-requests`,
          target: locator('.repository-tab, [data-widget-id="pull-requests-navigation"]', 'Pull requests', false),
          ready: destinationReadyExpression('pull-requests'),
        },
        {
          name: `${prefix}:pull-request-42`,
          target: locator('.pull-request-entry', 'PR 42', false),
          ready: destinationReadyExpression('pull-request-42'),
        },
      ];
      for (const step of steps) {
        const result = await keyboardActivate({
          cdp,
          recorder,
          name: step.name,
          targetLocator: step.target,
          readyExpression: step.ready,
          allowSelectedInert: step.allowSelectedInert === true,
        });
        keyboardActions.push(result);
      }
      return steps.map((step) => step.name);
    }

    const expectedDesktopKeyboardActions = await runKeyboardJourney('desktop', VIEWPORTS.desktop);
    const expectedNarrowKeyboardActions = await runKeyboardJourney('narrow', VIEWPORTS.narrow);
    const unavailableProbe = await exerciseUnavailableResponse(cdp, recorder, desktopV8Surface);
    credentialBoundarySnapshots.push(await inspectBrowserCredentialBoundary(cdp, 'final-after-restoration-keyboard-and-stale-probe'));
    const credentialPersistence = {
      snapshots: credentialBoundarySnapshots,
      bearerPersisted: credentialBoundarySnapshots.some((snapshotValue) => (
        snapshotValue.sensitiveStorageFindingCount > 0
          || snapshotValue.domCredentialMaterialFindingCount > 0
          || snapshotValue.testBearerBootstrapGlobalPresent
      )),
      cookieObserved: credentialBoundarySnapshots.some((snapshotValue) => (
        snapshotValue.visibleCookieCount > 0 || snapshotValue.browserCookieCount > 0
      )),
      passed: credentialBoundarySnapshots.length === 4
        && credentialBoundarySnapshots.every((snapshotValue) => snapshotValue.passed),
    };

    const allRequests = recorder.allRequests();
    const browserCredentialAudit = recorder.credentialAudit();
    const forbiddenGroupsRepositoryRequests = allRequests.filter((request) => {
      try {
        return new URL(request.url).pathname === '/api/groups/repositories';
      } catch {
        return false;
      }
    });
    const actionByName = (name) => actions.find((action) => action.name === name);
    const desktopRequired = EXPECTED_POINTER_ACTIONS.desktop.map(actionByName).filter(Boolean);
    const narrowRequired = EXPECTED_POINTER_ACTIONS.narrow.map(actionByName).filter(Boolean);
    const desktopActionInventory = requiredInventory(
      desktopRequired.map((action) => action.name),
      EXPECTED_POINTER_ACTIONS.desktop,
    );
    const narrowActionInventory = requiredInventory(
      narrowRequired.map((action) => action.name),
      EXPECTED_POINTER_ACTIONS.narrow,
    );
    const keyboardExpected = [...expectedDesktopKeyboardActions, ...expectedNarrowKeyboardActions];
    const keyboardActionInventory = requiredInventory(
      keyboardActions.map((action) => action.name),
      keyboardExpected,
    );
    const desktopRestorationInventory = requiredInventory(
      desktopRestoration.map((result) => result.key),
      SEMANTIC_DESTINATION_KEYS,
    );
    const narrowRestorationInventory = requiredInventory(
      narrowRestoration.map((result) => result.key),
      SEMANTIC_DESTINATION_KEYS,
    );
    const restorationInventory = {
      passed: desktopRestorationInventory.passed && narrowRestorationInventory.passed,
      expectedPerViewport: SEMANTIC_DESTINATION_KEYS,
      desktop: desktopRestorationInventory,
      mobile: narrowRestorationInventory,
      missing: [
        ...desktopRestorationInventory.missing,
        ...narrowRestorationInventory.missing,
      ],
      unexpected: [
        ...desktopRestorationInventory.unexpected,
        ...narrowRestorationInventory.unexpected,
      ],
      duplicates: [
        ...desktopRestorationInventory.duplicates,
        ...narrowRestorationInventory.duplicates,
      ],
    };
    const repositorySnapshots = destinations.desktop
      .filter((destination) => ['repository-code', 'repository-commits', 'project.md', 'pull-requests', 'pull-request-42']
        .includes(destination.key))
      .map((destination) => destination.snapshot);
    const routeEvidence = destinations.desktop
      .filter((destination) => destination.key !== 'groups')
      .map((destination) => ({
        key: destination.key,
        url: destination.snapshot?.url,
        parsed: parseCanonicalHash(destination.snapshot?.url),
        canonical: canonicalRouteMatches(destination.key, destination.snapshot?.url),
      }));
    const routeByKey = Object.fromEntries(routeEvidence.map((route) => [route.key, route]));
    const repositoryRoutes = routeEvidence.filter((route) => route.parsed?.repositoryId != null);
    const repositoryIds = [...new Set(repositoryRoutes.map((route) => route.parsed.repositoryId))];
    const manticoreGroupId = routeByKey.manticore?.parsed?.groupId ?? null;
    const parentGroupId = routeByKey['manticore/magrathea']?.parsed?.groupId ?? null;
    const identityRouteEvidence = {
      repositoryIds,
      manticoreGroupId,
      parentGroupId,
      groupIdentitiesDistinct: manticoreGroupId != null && parentGroupId != null
        && manticoreGroupId !== parentGroupId,
      repositoryIdentityStable: repositoryIds.length === 1,
      owningNamespaceIdentityStable: UUID_PATTERN.test(parentGroupId ?? ''),
    };
    const repositoryId = repositoryIds[0] ?? null;
    const backendTruth = repositoryId == null ? deriveBackendTruth([], '')
      : deriveBackendTruth(allRequests, repositoryId);
    const navigationIdentities = deriveNavigationIdentities(allRequests, {
      manticoreGroupId,
      parentGroupId,
      repositoryId,
    });
    const destinationSnapshot = (viewportName, key) => destinations[viewportName]
      .find((destination) => destination.key === key)?.snapshot ?? null;
    const localLabelJourneys = {
      desktop: createLocalLabelJourneyEvidence({
        viewportName: 'desktop-1440x900',
        root: desktopRoot,
        group: destinationSnapshot('desktop', 'manticore'),
        subgroup: destinationSnapshot('desktop', 'manticore/magrathea'),
        repository: desktopRepositoryInitial,
        identities: navigationIdentities,
      }),
      narrow: createLocalLabelJourneyEvidence({
        viewportName: 'narrow-390x844',
        root: narrowRoot,
        group: destinationSnapshot('narrow', 'manticore'),
        subgroup: destinationSnapshot('narrow', 'manticore/magrathea'),
        repository: narrowRepositoryInitial,
        identities: navigationIdentities,
      }),
    };
    const localLabelRestorationEvidence = {
      history: {
        desktop: {
          backKey: historyExercise.expectedBackKey,
          back: historyExercise.back,
          forwardKey: historyExercise.expectedForwardKey,
          forward: historyExercise.forward,
        },
        mobile: {
          backKey: narrowHistoryExercise.expectedBackKey,
          back: narrowHistoryExercise.back,
          forwardKey: narrowHistoryExercise.expectedForwardKey,
          forward: narrowHistoryExercise.forward,
        },
      },
      destinations: restoration.map((result) => ({
        viewport: result.viewport,
        key: result.key,
        url: result.url,
        direct: result.direct,
        reload: result.reload,
        directLocalLabels: localDestinationPresentationCorrect(result.key, result.direct),
        reloadLocalLabels: localDestinationPresentationCorrect(result.key, result.reload),
      })),
    };
    const historyLabelsRestored = [historyExercise, narrowHistoryExercise]
      .every((exercise) => exercise.backReady
        && exercise.forwardReady
        && localDestinationPresentationCorrect(exercise.expectedBackKey, exercise.back)
        && localDestinationPresentationCorrect(exercise.expectedForwardKey, exercise.forward));
    const localLabelsRestored = historyLabelsRestored
      && localLabelRestorationEvidence.destinations.length
        === SEMANTIC_DESTINATION_KEYS.length * 2
      && localLabelRestorationEvidence.destinations.every((result) => (
        result.directLocalLabels && result.reloadLocalLabels
      ));
    const groupPlannedDestinations = new Set([
      'groups', 'manticore', 'manticore/magrathea',
    ]);
    const plannedWidgetJourneyEvidence = ['desktop', 'narrow'].flatMap((viewportName) => (
      destinations[viewportName].map((destination) => {
        const widgets = destination.snapshot?.visiblePlannedWidgets ?? [];
        const expectedCount = groupPlannedDestinations.has(destination.key) ? 8
          : ['repository-code', 'project.md'].includes(destination.key) ? 10 : 4;
        return {
          viewport: viewportName === 'desktop' ? '1440x900' : '390x844',
          destination: destination.key,
          url: destination.snapshot?.url ?? null,
          expectedCount,
          actualCount: widgets.length,
          widgets,
          passed: widgets.length === expectedCount
            && widgets.every((widget) => widget.visible
              && widget.plannedLabelVisible
              && widget.numberFree
              && widget.reasoned
              && widget.inert
              && widget.rootInteractive === false
              && widget.actionCount === 0
              && widget.hrefCount === 0
              && widget.handlerAttributes.length === 0
              && !['A', 'BUTTON'].includes(widget.tag)),
        };
      })
    ));
    const changingRequiredActions = [...desktopRequired, ...narrowRequired]
      .filter((action) => !SAME_DESTINATION_ACTION_NAMES.has(action.name));
    const currentCodeInspections = [desktopCode, narrowCode];
    const apiEvidence = allRequests.filter((request) => /\/api\//.test(request.url)).map((request) => ({
      method: request.method,
      url: request.url,
      status: request.status,
      loadingFailed: request.loadingFailed,
      responseBodyCaptured: request.responseJson != null,
      responseBodySha256: request.responseBodySha256,
      responseBodyBytes: request.responseBodyBytes,
      responseBodyError: request.responseBodyError,
    }));
    const relevantBackendEvidence = {
      tree: apiEvidence.filter((request) => request.url.includes(`/repositories/${repositoryId}/`)
        && /\/tree(?:\?|$)/.test(request.url)),
      commits: apiEvidence.filter((request) => request.url.includes(`/repositories/${repositoryId}/`)
        && /\/commits(?:\?|$)/.test(request.url)),
      files: apiEvidence.filter((request) => request.url.includes(`/repositories/${repositoryId}/`)
        && /\/file(?:\?|$)/.test(request.url)),
      pullRequests: apiEvidence.filter((request) => request.url.includes(`/repositories/${repositoryId}/`)
        && /\/pull-requests(?:\/|\?|$)/.test(request.url)),
    };
    const rootHalResponse = latestJsonRequest(allRequests, (url) => url.pathname === '/api/groups');
    const rootHalEvidence = rootHalResponse == null ? null : {
      url: rootHalResponse.url,
      status: rootHalResponse.status,
      bodySha256: rootHalResponse.responseBodySha256,
      groupCount: Array.isArray(rootHalResponse.responseJson.groups)
        ? rootHalResponse.responseJson.groups.length : null,
      groups: (rootHalResponse.responseJson.groups ?? []).map((group) => ({
        groupId: group.groupId,
        slug: group.slug,
        canonicalRoute: group.route,
        selfHref: group._links?.self?.href ?? null,
      })),
      relations: Object.keys(rootHalResponse.responseJson._links ?? {}),
    };
    const requiredApiRequests = allRequests.filter((request) => {
      try {
        const url = new URL(request.url);
        return url.pathname.startsWith('/api/') && !url.pathname.includes(UNAVAILABLE_REPOSITORY_ID);
      } catch {
        return false;
      }
    });
    const failedRequiredApiRequests = requiredApiRequests.filter((request) => (
      Number(request.status) >= 400 || request.loadingFailed != null
    )).map((request) => ({
      method: request.method,
      url: request.url,
      status: request.status,
      loadingFailed: request.loadingFailed,
    }));
    const incompleteRequiredApiRequests = requiredApiRequests.filter((request) => (
      request.status == null && request.loadingFailed == null
    )).map((request) => ({ method: request.method, url: request.url }));
    const successfulRequiredRequestKeys = new Set(requiredApiRequests
      .filter((request) => request.status >= 200 && request.status < 300
        && request.loadingFailed == null)
      .map((request) => `${request.method} ${request.url}`));
    const incompleteWithoutSuccessfulEquivalent = incompleteRequiredApiRequests.filter((request) => (
      !successfulRequiredRequestKeys.has(`${request.method} ${request.url}`)
    ));
    const mutationApiRequests = requiredApiRequests.filter((request) => (
      !['GET', 'HEAD', 'OPTIONS'].includes(String(request.method).toUpperCase())
        || /\/(?:create|update|delete|merge)(?:\/|\?|$)/iu.test(request.url)
    )).map((request) => ({ method: request.method, url: request.url, status: request.status }));
    const authenticationEndpointRequests = allRequests.filter((request) => {
      try {
        return /(?:local-credential-exchange|\/login(?:\/|$)|\/oauth(?:\/|$)|\/token(?:\/|$))/iu
          .test(new URL(request.url).pathname);
      } catch {
        return false;
      }
    }).map((request) => ({ method: request.method, url: request.url, status: request.status }));
    const allConsoleOrPageErrors = recorder.allErrors();
    const expectedStaleProbeErrors = allConsoleOrPageErrors.filter((error) => (
      String(error.url ?? '').includes(UNAVAILABLE_REPOSITORY_ID)
        && /404|not found|failed to load resource/iu.test(error.text ?? '')
    ));
    const unexpectedConsoleOrPageErrors = allConsoleOrPageErrors.filter((error) => (
      !expectedStaleProbeErrors.includes(error)
    ));
    const realDataProvenance = {
      classification: {
        rootAndCatalog: 'observed deployed HAL response',
        repositoryObjectsAndRefs: 'observed deployed HAL over JGit-backed repository data',
        pullRequest42: 'observed deployed HAL; SQLite backing is authority-provided provenance',
      },
      rootHal: rootHalEvidence,
      navigationIdentities,
      jgitBacked: {
        repositoryId,
        canonicalPath: backendTruth.repository?.canonicalPath ?? null,
        ref: backendTruth.tree?.ref ?? null,
        capturedCommitId: backendTruth.tree?.commitId ?? null,
        rootEntries: backendTruth.tree?.entries ?? [],
        commitObjectIds: backendTruth.commits?.objectIds ?? [],
        projectPath: backendTruth.project?.path ?? null,
        projectCommitId: backendTruth.project?.commitId ?? null,
        responseBodyHashes: {
          repository: backendTruth.repository?.bodySha256 ?? null,
          tree: backendTruth.tree?.bodySha256 ?? null,
          commits: backendTruth.commits?.bodySha256 ?? null,
          project: backendTruth.project?.bodySha256 ?? null,
        },
      },
      sqliteBackedPullRequest: {
        collection: backendTruth.pullRequests,
        detail: backendTruth.pullRequest42,
        renderedDetail: pullRequest42Snapshot.pullRequestDetail,
        renderedStatus: pullRequest42Snapshot.pullRequestStatus,
      },
    };

    recordCheck('harnessRejectsSyntheticActivation', harnessSourcePolicy.passed, harnessSourcePolicy, 'harness');
    recordCheck(
      'remoteRuntimeBoundaryCorroboratedWithoutCredentialInspection',
      remoteRuntimeBoundarySafe
        && remoteRuntimeBoundary.target === '192.168.5.161:8083'
        && remoteRuntimeBoundary.captureMode === 'read-only-inspect'
        && remoteRuntimeBoundary.containerName === 'magrathea-spa-visual'
        && remoteRuntimeBoundary.containerId === PINNED_REMOTE_BOUNDARY.containerId
        && remoteRuntimeBoundary.imageId === PINNED_REMOTE_BOUNDARY.imageId
        && remoteRuntimeBoundary.imageReference === PINNED_REMOTE_BOUNDARY.imageReference
        && remoteRuntimeBoundary.containerStatus === 'running'
        && remoteRuntimeBoundary.proxyScriptSha256 === PINNED_REMOTE_BOUNDARY.proxySha256
        && remoteRuntimeBoundary.backendContainerName === 'magrathea-git-reqweb020-final'
        && remoteRuntimeBoundary.backendContainerId === PINNED_REMOTE_BOUNDARY.backendContainerId
        && remoteRuntimeBoundary.backendImageId === PINNED_REMOTE_BOUNDARY.backendImageId
        && remoteRuntimeBoundary.backendStatus === 'running'
        && remoteRuntimeBoundary.backendPublishedPort === 8082
        && /^[0-9a-f]{64}$/u.test(remoteRuntimeBoundary.frontendTopologySha256 ?? '')
        && /^[0-9a-f]{64}$/u.test(remoteRuntimeBoundary.backendTopologySha256 ?? ''),
      {
        ...remoteRuntimeBoundary,
        safetyShapeAccepted: remoteRuntimeBoundarySafe,
      },
      'harness',
    );
    recordCheck(
      'harnessRequiredActionInventoriesComplete',
      desktopActionInventory.passed
        && narrowActionInventory.passed
        && keyboardActionInventory.passed
        && restorationInventory.passed,
      {
        desktopActionInventory,
        narrowActionInventory,
        keyboardActionInventory,
        restorationInventory,
      },
      'harness',
    );
    recordCheck(
      'desktopPhysicalPointerAdmission',
      desktopActionInventory.passed
        && desktopRequired.length === EXPECTED_POINTER_ACTIONS.desktop.length
        && desktopRequired.every((action) => action.admission?.admitted === true),
      desktopRequired.map((action) => ({ name: action.name, admitted: action.admission?.admitted, failure: action.admission?.failure })),
    );
    recordCheck(
      'narrowPhysicalPointerAdmission',
      narrowActionInventory.passed
        && narrowRequired.length === EXPECTED_POINTER_ACTIONS.narrow.length
        && narrowRequired.every((action) => action.admission?.admitted === true),
      narrowRequired.map((action) => ({ name: action.name, admitted: action.admission?.admitted, failure: action.admission?.failure })),
    );
    recordCheck(
      'allPointerEventsTrusted',
      [...desktopRequired, ...narrowRequired].length
        === EXPECTED_POINTER_ACTIONS.desktop.length + EXPECTED_POINTER_ACTIONS.narrow.length
        && [...desktopRequired, ...narrowRequired].every((action) => (
          action.trustedActivation === true || (SAME_DESTINATION_ACTION_NAMES.has(action.name)
            && action.selectedInertInspection === true)
        )),
      [...desktopRequired, ...narrowRequired].map((action) => ({
        name: action.name,
        trustedEvent: action.trustedEvent,
        selectedInertInspection: action.selectedInertInspection,
      })),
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
      desktopRepositoryInitial.repositoryCanonicalPath === REPOSITORY_PATH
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
    const latestCommitExpectedCount = backendTruth.commits?.objectIds?.length ?? null;
    const latestCommitRoute = parseCanonicalHash(latestCommit.after?.url);
    const latestCommitDestinationMatches = Number.isInteger(latestCommitExpectedCount)
      && latestCommitExpectedCount > 0
      && latestCommit.after?.commitCount === latestCommitExpectedCount
      && latestCommitRoute.valid
      && latestCommitRoute.kind === 'repository-commit'
      && latestCommitRoute.repositoryId === repositoryId
      && latestCommitRoute.objectId === backendTruth.tree?.commitId;
    recordCheck(
      'latestCommitControlUsable',
      latestCommit.ready
        && latestCommit.after?.activeTab === 'Commits'
        && latestCommitDestinationMatches,
      {
        ...latestCommit,
        latestCommitExpectedCount,
        latestCommitRoute,
        latestCommitDestinationMatches,
      },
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
      repositorySnapshots.map((value) => ({
        labels: breadcrumbTexts(value),
        breadcrumbs: value?.breadcrumbs,
        repositoryCanonicalPath: value?.repositoryCanonicalPath,
      })),
    );
    recordCheck(
      'fullRepositoryTitlePreserved',
      repositorySnapshots.every((value) => value?.repositoryCanonicalPath === REPOSITORY_PATH),
      repositorySnapshots.map((value) => ({
        visibleTitle: value?.repositoryTitle,
        canonicalPath: value?.repositoryCanonicalPath,
        section: value?.activeTab,
        file: value?.blobHeading,
        pr: value?.pullRequestDetail,
      })),
    );
    recordCheck(
      'owningNamespaceContextPreservesCanonicalParentIdentity',
      desktopRepositoryInitial.owningNamespaceContext?.visibleLabel === 'manticore / magrathea'
        && desktopRepositoryInitial.owningNamespaceContext?.navigable === true
        && narrowRepositoryInitial.owningNamespaceContext?.visibleLabel === 'manticore / magrathea'
        && narrowRepositoryInitial.owningNamespaceContext?.navigable === true
        && navigationIdentities.magrathea?.groupId === parentGroupId
        && desktopRepositoryInitial.owningNamespaceContext.crumbs.at(-1)?.resourceHref
          ?.includes(parentGroupId),
      {
        desktop: desktopRepositoryInitial.owningNamespaceContext,
        mobile: narrowRepositoryInitial.owningNamespaceContext,
        parentIdentity: navigationIdentities.magrathea,
      },
    );
    recordCheck(
      'canonicalDeepLinkRoutes',
      routeEvidence.length === 7
        && routeEvidence.every((route) => route.canonical)
        && identityRouteEvidence.repositoryIdentityStable
        && identityRouteEvidence.groupIdentitiesDistinct
        && identityRouteEvidence.owningNamespaceIdentityStable,
      { routes: routeEvidence, identities: identityRouteEvidence },
    );
    const semanticDesktopLocations = SEMANTIC_DESTINATION_KEYS.map((key) => (
      destinations.desktop.find((destination) => destination.key === key)
    )).filter(Boolean);
    const uniqueSemanticUrls = new Set(semanticDesktopLocations.map((destination) => destination.snapshot?.url));
    recordCheck(
      'distinctBrowserLocations',
      semanticDesktopLocations.length === SEMANTIC_DESTINATION_KEYS.length
        && uniqueSemanticUrls.size === SEMANTIC_DESTINATION_KEYS.length
        && desktopGit.after?.url === desktopCode.after?.url
        && narrowGit.after?.url === narrowCode.after?.url,
      {
        expectedDistinct: SEMANTIC_DESTINATION_KEYS.length,
        observedDistinct: uniqueSemanticUrls.size,
        locations: semanticDesktopLocations.map((destination) => ({
          key: destination.key,
          url: destination.snapshot?.url,
        })),
        aliases: {
          repositoryEntryAndSelectedCodeDesktop: [desktopGit.after?.url, desktopCode.after?.url],
          repositoryEntryAndSelectedCodeNarrow: [narrowGit.after?.url, narrowCode.after?.url],
        },
      },
    );
    recordCheck(
      'currentCodeInspectionKeepsSingleSemanticDestination',
      currentCodeInspections.length === 2
        && currentCodeInspections.every((action) => action.ready
          && destinationMatches('repository-code', action.after)
          && action.before?.url === action.after?.url
          && (action.trustedActivation || action.selectedInertInspection)),
      currentCodeInspections.map((action) => compactAction(action)),
    );
    recordCheck(
      'activationChangesVisibleContextAndUrl',
      changingRequiredActions.length
        === EXPECTED_POINTER_ACTIONS.desktop.length + EXPECTED_POINTER_ACTIONS.narrow.length - 2
        && changingRequiredActions.every((action) => action.trustedActivation
          && action.ready && action.visibleContextChanged && action.browserUrlChanged),
      changingRequiredActions.map((action) => ({
        name: action.name,
        visibleContextChanged: action.visibleContextChanged,
        browserUrlChanged: action.browserUrlChanged,
        beforeUrl: action.before?.url,
        afterUrl: action.after?.url,
      })),
    );
    const allUserActions = [...actions, ...keyboardActions];
    recordCheck(
      'perActionConsoleAndNetworkGate',
      allUserActions.every((action) => action.actionGate?.passed === true),
      allUserActions.filter((action) => action.actionGate?.passed !== true).map((action) => ({ name: action.name, gate: action.actionGate })),
    );
    recordCheck(
      'browserBackRestoresPreviousDestination',
      [historyExercise, narrowHistoryExercise].every((exercise) => (
        exercise.expectedBackKey === 'pull-requests'
          && exercise.backReady
          && canonicalRouteMatches('pull-requests', exercise.back?.url)
          && exercise.back?.activeTab === 'Pull requests'
          && exercise.back?.pullRequestEntries?.some((entry) => entry.id === '42')
      )),
      { desktop: historyExercise, mobile: narrowHistoryExercise },
    );
    recordCheck(
      'browserForwardRestoresNextDestination',
      [historyExercise, narrowHistoryExercise].every((exercise) => (
        exercise.expectedForwardKey === 'pull-request-42'
          && exercise.forwardReady
          && canonicalRouteMatches('pull-request-42', exercise.forward?.url)
          && exercise.forward?.pullRequestDetail === 'PR 42'
      )),
      { desktop: historyExercise, mobile: narrowHistoryExercise },
    );
    recordCheck(
      'directOpenRestoresEveryDestination',
      restorationInventory.passed
        && restoration.length === SEMANTIC_DESTINATION_KEYS.length * 2
        && restoration.every((result) => result.directMatches && result.directFreshDocument),
      restoration,
    );
    recordCheck(
      'reloadRestoresEveryDestination',
      restorationInventory.passed
        && restoration.length === SEMANTIC_DESTINATION_KEYS.length * 2
        && restoration.every((result) => result.reloadMatches && result.reloadFreshDocument),
      restoration,
    );
    recordCheck(
      'harnessFreshDocumentEvidenceComplete',
      restorationInventory.passed
        && restoration.every((result) => result.directNavigation?.freshDocument === true
          && result.reloadNavigation?.freshDocument === true
          && result.errors.length === 0),
      restoration.map((result) => ({
        key: result.key,
        directFreshDocument: result.directFreshDocument,
        reloadFreshDocument: result.reloadFreshDocument,
        errors: result.errors,
      })),
      'harness',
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
      narrowLayout.repositoryCanonicalPath === REPOSITORY_PATH
        && normalizedText(narrowLayout.title).length > 0
        && /^Code\b/i.test(narrowLayout.activeTab)
        && /\bmain\b/i.test(narrowLayout.selectedRef)
        && narrowLayout.repositoryIdentityVisible && narrowLayout.breadcrumbVisible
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
      keyboardActionInventory.passed
        && keyboardActions.length === keyboardExpected.length
        && keyboardActions.every((action) => action.ready
          && ((action.focus?.focused && action.trustedActivation)
            || (SAME_DESTINATION_ACTION_NAMES.has(action.name)
              && action.selectedInertInspection))),
      keyboardActions.map((action) => ({
        name: action.name,
        focus: action.focus,
        trustedEvent: action.trustedEvent,
        selectedInertInspection: action.selectedInertInspection,
        ready: action.ready,
        readyError: action.readyError,
      })),
    );
    const reachedKeyboardActions = keyboardActions.filter((action) => (
      action.focus?.targetPresent === true && !action.selectedInertInspection
    ));
    recordCheck(
      'visibleKeyboardFocus',
      reachedKeyboardActions.length >= keyboardExpected.length - 2
        && reachedKeyboardActions.every((action) => action.focus?.focusVisible
          && action.focus?.outlineStyle !== 'none'
          && Number.parseFloat(action.focus?.outlineWidth) >= 2),
      keyboardActions.map((action) => ({
        name: action.name,
        targetPresent: action.focus?.targetPresent,
        focusVisible: action.focus?.focusVisible,
        outlineStyle: action.focus?.outlineStyle,
        outlineWidth: action.focus?.outlineWidth,
        outlineColor: action.focus?.outlineColor,
        boxShadow: action.focus?.boxShadow,
        textContrast: action.focus?.textContrast,
        focusContrast: action.focus?.focusContrast,
      })),
    );
    recordCheck(
      'accessibleActionNamesRolesAndStates',
      reachedKeyboardActions.length >= keyboardExpected.length - 2
        && reachedKeyboardActions.every((action) => normalizedText(action.focus?.accessibleName).length > 0
          && ['link', 'button'].includes(action.focus?.role)
          && action.focus?.disabled === false),
      keyboardActions.map((action) => ({
        name: action.name,
        targetPresent: action.focus?.targetPresent,
        accessibleName: action.focus?.accessibleName,
        role: action.focus?.role,
        disabled: action.focus?.disabled,
        current: action.focus?.current,
      })),
    );
    recordCheck(
      'realBackendRepositoryResourcesAvailable',
      repositoryId != null
        && ['tree', 'commits', 'files', 'pullRequests'].every((kind) => relevantBackendEvidence[kind].length > 0
          && relevantBackendEvidence[kind].some((request) => request.status >= 200 && request.status < 300)
          && relevantBackendEvidence[kind].every((request) => request.status == null || request.status < 400))
        && backendTruth.repository != null
        && backendTruth.tree != null
        && backendTruth.commits != null
        && backendTruth.project != null
        && backendTruth.pullRequests != null,
      { requests: relevantBackendEvidence, truth: backendTruth },
    );
    recordCheck(
      'harnessBackendResponseBodiesCaptured',
      repositoryId != null
        && [
          backendTruth.repository,
          backendTruth.tree,
          backendTruth.commits,
          backendTruth.project,
          backendTruth.pullRequests,
          backendTruth.pullRequest42,
        ].every((representation) => representation?.bodySha256 != null),
      backendTruth,
      'harness',
    );
    const shellLower = desktopRepositoryInitial.shellOwnedText.toLowerCase();
    recordCheck(
      'originalMagratheaIdentityWithoutVendorMarks',
      /magrathea/.test(shellLower)
        && !['github', 'gitlab', 'octocat', 'invertocat', 'tanuki'].some((vendor) => shellLower.includes(vendor)),
      { shellOwnedText: desktopRepositoryInitial.shellOwnedText },
    );
    const expectedWidgetIds = [
      ...EXPECTED_WIDGETS.live,
      ...EXPECTED_WIDGETS.derivedLive,
      ...EXPECTED_WIDGETS.planned,
    ];
    const expectedIconIds = [...EXPECTED_SEMANTIC_ICON_IDS, ...EXPECTED_FORGE_ICON_IDS];
    const widgetMatrixMatches = (surface) => sameStringSet(surface.widgetIds, expectedWidgetIds)
      && surface.missingWidgetIds.length === 0
      && surface.duplicateWidgetIds.length === 0;
    const widgetText = (surface, id) => surface.widgetDetails[id]?.text ?? '';
    const numberWithin = (actual, target, tolerance = 1) => (
      typeof actual === 'number' && Number.isFinite(actual)
        && Math.abs(actual - target) <= tolerance
    );
    const geometryMatches = (surface) => {
      const geometry = surface.geometry;
      return numberWithin(geometry.workspaceWidth, 1080)
        && numberWithin(geometry.primaryWidth, 808)
        && numberWithin(geometry.mainSidebarGap, 28)
        && numberWithin(geometry.sidebarWidth, 244)
        && numberWithin(geometry.goToFileWidth, 199)
        && numberWithin(geometry.commitHeight, 47)
        && geometry.fileRowHeights.length > 0
        && geometry.fileRowHeights.every((height) => numberWithin(height, 37))
        && geometry.controls.length === 6
        && geometry.controls.every((control) => control.present
          && numberWithin(control.height, 31)
          && numberWithin(control.border, 1, 0.25)
          && numberWithin(control.radius, 6))
        && [
          'toolbarFrameLeftDelta',
          'toolbarFrameRightDelta',
          'toolbarFrameVerticalDelta',
          'sidebarTopDelta',
          'controlTopSpread',
          'controlHeightSpread',
          'reasonBaselineSpread',
          'codeFrameRightDelta',
        ].every((name) => typeof geometry[name] === 'number' && geometry[name] <= 1)
        && geometry.toolbarSidebarIntrusion === 0
        && numberWithin(geometry.addCodeGap, 8)
        && numberWithin(geometry.codeWidth, 97)
        && geometry.trailingSlot <= 1;
    };
    const exactPlannedInventory = (surface) => {
      const expected = [...EXPECTED_TOOLBAR, ...EXPECTED_SIDEBAR];
      return surface.planned.length === expected.length
        && surface.planned.every((item, index) => {
          const contract = expected[index];
          return item.id === contract.id
            && item.present && item.visible
            && item.label === contract.label
            && item.status === 'Planned'
            && item.reason === contract.reason
            && item.position === (index < EXPECTED_TOOLBAR.length
              ? index : index - EXPECTED_TOOLBAR.length)
            && item.location === (index < EXPECTED_TOOLBAR.length ? 'toolbar' : 'sidebar')
            && item.numberFree
            && !item.rootInteractive
            && item.interactiveDescendantCount === 0
            && item.hrefCount === 0
            && item.handlerAttributes.length === 0
            && item.ariaDisabled === 'true'
            && item.interaction === 'none'
            && item.role == null
            && item.tabIndex === -1
            && item.cursor !== 'pointer';
        });
    };
    const treePaths = backendTruth.tree?.entries?.map((entry) => entry.path) ?? [];
    const commitObjectIds = backendTruth.commits?.objectIds ?? [];
    const openPullRequestIds = (backendTruth.pullRequests?.openIds ?? []).map(String);
    const plannedEvidence = desktopV8Surface.planned.map((item) => ({
      ...item,
      plannedLabelVisible: item.status === 'Planned',
      missingRelationReason: item.reason === item.expectedReason,
      plannedActionableCount: item.interactiveDescendantCount + Number(item.rootInteractive),
    }));
    const displayedIconIds = desktopV8Surface.displayedIconIds;
    const actionableKeyboardFocus = reachedKeyboardActions.filter((action) => action.focus?.focused);

    recordCheck(
      'v8ContentFirstCompositionAndSourceOrder',
      widgetMatrixMatches(desktopV8Surface)
        && widgetMatrixMatches(referenceV8Surface)
        && widgetMatrixMatches(narrowV8Surface)
        && Object.values(desktopV8Surface.structure).every((value) => (
          typeof value === 'number' ? value === 0 : value === true
        ))
        && Object.values(desktopV8Surface.sourceOrder).every(Boolean)
        && desktopV8Surface.selectedState.text === 'Code'
        && desktopV8Surface.selectedState.ariaCurrent === 'page',
      {
        expectedWidgetIds,
        desktopWidgetIds: desktopV8Surface.widgetIds,
        referenceWidgetIds: referenceV8Surface.widgetIds,
        mobileWidgetIds: narrowV8Surface.widgetIds,
        structure: desktopV8Surface.structure,
        sourceOrder: desktopV8Surface.sourceOrder,
        selectedState: desktopV8Surface.selectedState,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8ToolbarAndSidebarPlannedInventoryExact',
      exactPlannedInventory(desktopV8Surface)
        && exactPlannedInventory(referenceV8Surface)
        && exactPlannedInventory(narrowV8Surface),
      {
        expectedToolbar: EXPECTED_TOOLBAR,
        expectedSidebar: EXPECTED_SIDEBAR,
        desktop: desktopV8Surface.planned,
        reference: referenceV8Surface.planned,
        mobile: narrowV8Surface.planned,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8FinalCodeSilhouetteExactAndInert',
      desktopV8Surface.codeMorphology.present
        && numberWithin(desktopV8Surface.codeMorphology.rootRect?.width, 97)
        && numberWithin(desktopV8Surface.codeMorphology.surfaceRect?.width, 97)
        && numberWithin(desktopV8Surface.codeMorphology.surfaceRect?.height, 31)
        && desktopV8Surface.codeMorphology.background === 'rgb(12, 119, 110)'
        && desktopV8Surface.codeMorphology.label === 'Code'
        && desktopV8Surface.codeMorphology.labelColor === 'rgb(255, 255, 255)'
        && desktopV8Surface.codeMorphology.iconColor === 'rgb(255, 255, 255)'
        && desktopV8Surface.codeMorphology.chevronColor === 'rgb(255, 255, 255)'
        && numberWithin(desktopV8Surface.codeMorphology.chevronRightDelta, 0, 2)
        && desktopV8Surface.codeMorphology.splitBoundaryCount === 0
        && desktopV8Surface.codeMorphology.chevronDividerWidth === 0
        && labelsExactly(desktopV8Surface.codeMorphology.order, [
          'forge-code', 'Code', 'forge-chevron',
        ])
        && plannedEvidence.find((item) => item.id === 'planned-code')?.reason === 'No link',
      desktopV8Surface.codeMorphology,
      V8_CATEGORY,
    );
    recordCheck(
      'v8RefreshWhollyAbsent',
      Object.values(desktopV8Surface.refresh).every((count) => count === 0)
        && Object.values(referenceV8Surface.refresh).every((count) => count === 0)
        && Object.values(narrowV8Surface.refresh).every((count) => count === 0)
        && Object.values(deploymentEvidence.bundle?.forbiddenRefreshMarkers ?? { missing: 1 })
          .every((count) => count === 0)
        && !expectedIconIds.some((id) => /refresh/iu.test(id)),
      {
        desktop: desktopV8Surface.refresh,
        reference: referenceV8Surface.refresh,
        mobile: narrowV8Surface.refresh,
        packagedMarkers: deploymentEvidence.bundle?.forbiddenRefreshMarkers ?? null,
        registeredIconIds: expectedIconIds,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8BoundedDesktopGeometry1311And1440',
      FEATURE_SHA256 === '24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c'
        && referenceV8Surface.viewport.width === 1311
        && referenceV8Surface.viewport.height === 790
        && desktopV8Surface.viewport.width === 1440
        && desktopV8Surface.viewport.height === 900
        && geometryMatches(referenceV8Surface)
        && geometryMatches(desktopV8Surface),
      {
        featureSha256: FEATURE_SHA256,
        targets: {
          workspaceWidth: 1080,
          primaryWidth: 808,
          mainSidebarGap: 28,
          sidebarWidth: 244,
          goToFileWidth: 199,
          controlHeight: 31,
          commitHeight: 47,
          fileRowHeight: 37,
          roundingTolerance: 1,
        },
        reference1311x790: referenceV8Surface.geometry,
        desktop1440x900: desktopV8Surface.geometry,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8UnboxedSidebarTruthAndSeparators',
      desktopV8Surface.sidebarMorphology.present
        && desktopV8Surface.sidebarMorphology.borderWidth === 0
        && ['rgba(0, 0, 0, 0)', 'transparent'].includes(
          desktopV8Surface.sidebarMorphology.background,
        )
        && desktopV8Surface.sidebarMorphology.boxShadow === 'none'
        && desktopV8Surface.sidebarMorphology.sharedCard === false
        && desktopV8Surface.sidebarMorphology.separatorWidths.length === 4
        && desktopV8Surface.sidebarMorphology.separatorWidths.every((width) => (
          numberWithin(width, 1, 0.25)
        ))
        && desktopV8Surface.sidebarMorphology.aboutText.includes(REPOSITORY_PATH)
        && desktopV8Surface.sidebarMorphology.aboutText.includes('refs/heads/main')
        && normalizedText(backendTruth.project?.text).length > 0,
      desktopV8Surface.sidebarMorphology,
      V8_CATEGORY,
    );
    recordCheck(
      'v8RealRouteRefCommitRootEntriesTwoCommitsAndPr42',
      backendTruth.repository?.canonicalPath === REPOSITORY_PATH
        && backendTruth.repository?.repositoryId === repositoryId
        && backendTruth.tree?.canonicalPath === REPOSITORY_PATH
        && backendTruth.tree?.repositoryId === repositoryId
        && backendTruth.tree?.ref === 'refs/heads/main'
        && backendTruth.tree?.complete === true
        && OBJECT_ID_PATTERN.test(backendTruth.tree?.commitId ?? '')
        && treePaths.length > 0
        && labelsExactly(desktopV8Surface.rootRows, treePaths)
        && commitObjectIds.length === 2
        && commitObjectIds.every((objectId) => OBJECT_ID_PATTERN.test(objectId))
        && backendTruth.commits?.complete === true
        && backendTruth.commits?.capturedTip === backendTruth.tree?.commitId
        && openPullRequestIds.length === 1
        && openPullRequestIds[0] === '42'
        && backendTruth.pullRequest42?.pullRequestId === '42'
        && pullRequest42Snapshot.pullRequestDetail === 'PR 42'
        && normalizedText(pullRequest42Snapshot.pullRequestStatus).length > 0
        && widgetText(desktopV8Surface, 'repository-identity').includes('git')
        && widgetText(desktopV8Surface, 'current-ref').includes('refs/heads/main')
        && widgetText(desktopV8Surface, 'latest-commit').includes(
          backendTruth.tree?.commitId ?? '__missing__',
        ),
      {
        backendTruth,
        renderedRootRows: desktopV8Surface.rootRows,
        renderedIdentity: widgetText(desktopV8Surface, 'repository-identity'),
        renderedRef: widgetText(desktopV8Surface, 'current-ref'),
        renderedCommit: widgetText(desktopV8Surface, 'latest-commit'),
        pullRequestDetail: summarizeSnapshot(pullRequest42Snapshot),
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8NumbersOnlyFromCompleteBoundedResponses',
      treePaths.length > 0
        && commitObjectIds.length === 2
        && openPullRequestIds.length === 1
        && backendTruth.tree?.complete
        && backendTruth.commits?.complete
        && plannedEvidence.length === 10
        && plannedEvidence.every((item) => item.numberFree)
        && unavailableProbe.passed,
      {
        completeRootEntryCount: treePaths.length,
        completeBoundedCommitCount: commitObjectIds.length,
        completeOpenPullRequestCount: openPullRequestIds.length,
        planned: plannedEvidence,
        unavailableProbe,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8MobileSingleLabelledOverflowAndNoLayoutDefect',
      narrowV8Surface.viewport.width === 390
        && narrowV8Surface.viewport.height === 844
        && !narrowV8Surface.mobile.pageOverflow
        && narrowV8Surface.mobile.primaryBeforeSidebar
        && narrowV8Surface.mobile.primaryAboveSidebar
        && narrowV8Surface.mobile.horizontalOverflowRegions.length === 1
        && narrowV8Surface.mobile.horizontalOverflowRegions[0].className
          .split(/\s+/u).includes('planned-toolbar-scroll')
        && labelsExactly(narrowV8Surface.mobile.overflowLabels, [
          'Planned controls · swipe horizontally',
        ])
        && narrowV8Surface.mobile.availableTargets.length > 0
        && narrowV8Surface.mobile.undersizedAvailableTargets.length === 0
        && narrowV8Surface.mobile.overlapPairs.length === 0
        && narrowV8Surface.mobile.clippedAvailableTargets.length === 0
        && narrowV8Surface.mobile.canonicalPathVisible
        && narrowV8Surface.mobile.selectedRefVisible
        && narrowV8Surface.mobile.currentSectionVisible
        && narrowV8Surface.mobile.visibleLabelsPresent
        && narrowV8Surface.mobileJourneyInventory.length
          === EXPECTED_MOBILE_JOURNEY_ITEMS.length
        && narrowV8Surface.mobileJourneyInventory.every((item) => (
          item.present && item.visible && item.observedMode === item.expectedMode
        )),
      {
        mobile: narrowV8Surface.mobile,
        journeyInventory: narrowV8Surface.mobileJourneyInventory,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8AccessibleTextStateFocusAndContrast',
      desktopV8Surface.lowTextContrast.length === 0
        && narrowV8Surface.lowTextContrast.length === 0
        && actionableKeyboardFocus.length >= keyboardExpected.length - 2
        && actionableKeyboardFocus.every((action) => (
          normalizedText(action.focus?.accessibleName).length > 0
            && ['link', 'button'].includes(action.focus?.role)
            && action.focus?.disabled === false
            && action.focus?.focusVisible
            && Number.parseFloat(action.focus?.outlineWidth) >= 2
            && action.focus?.textContrast >= 4.5
            && action.focus?.focusContrast >= 3
        ))
        && desktopV8Surface.planned.every((item) => item.status === 'Planned')
        && desktopV8Surface.selectedState.text === 'Code'
        && desktopV8Surface.selectedState.ariaCurrent === 'page',
      {
        desktopLowTextContrast: desktopV8Surface.lowTextContrast,
        mobileLowTextContrast: narrowV8Surface.lowTextContrast,
        keyboard: actionableKeyboardFocus.map((action) => ({
          name: action.name,
          accessibleName: action.focus?.accessibleName,
          role: action.focus?.role,
          focusVisible: action.focus?.focusVisible,
          outlineWidth: action.focus?.outlineWidth,
          textContrast: action.focus?.textContrast,
          focusContrast: action.focus?.focusContrast,
        })),
      },
      V8_CATEGORY,
    );
    const zoomPass = (zoom) => zoom.observedPageScaleFactor >= 1.9
      && sameStringSet([...new Set(zoom.icons.map((icon) => icon.id))], expectedIconIds)
      && zoom.icons.every((icon) => icon.complete
        && icon.cssWidth >= 16 && icon.cssHeight >= 16
        && icon.scaledWidth >= 16 && icon.scaledHeight >= 16);
    recordCheck(
      'v8IconsRegisteredLocalLabelledAndZoomLegible',
      sameStringSet(displayedIconIds, expectedIconIds)
        && desktopV8Surface.icons.length >= expectedIconIds.length
        && desktopV8Surface.icons.every((icon) => icon.tag === 'IMG'
          && icon.local && icon.complete && icon.visible
          && icon.alt === '' && icon.ariaHidden === 'true'
          && icon.visibleLabel.length > 0
          && icon.rect.width >= 16 && icon.rect.height >= 16)
        && zoomPass(desktopZoom)
        && zoomPass(narrowZoom)
        && iconProvenance.passed,
      {
        displayedIconIds,
        expectedIconIds,
        icons: desktopV8Surface.icons,
        desktopZoom,
        mobileZoom: narrowZoom,
        provenance: iconProvenance,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8OriginalAssetsTokensAndVendorBoundary',
      desktopV8Surface.externalResources.length === 0
        && narrowV8Surface.externalResources.length === 0
        && desktopV8Surface.vendorIdentifiersInOwnedChrome.length === 0
        && narrowV8Surface.vendorIdentifiersInOwnedChrome.length === 0
        && deploymentEvidence.stylesheet != null
        && Object.values(deploymentEvidence.bundle?.forbiddenVendorIdentifiers ?? { missing: 1 })
          .every((count) => count === 0)
        && ['#eef3ef', '#0c776e', '#08282d'].every((token) => (
          deploymentEvidence.stylesheet.requiredMagratheaTokens[token] === true
        ))
        && iconProvenance.assets.length === 14
        && iconProvenance.assets.every((asset) => asset.local
          && asset.noExternalSvgReference && asset.noVendorIdentifier),
      {
        desktopExternalResources: desktopV8Surface.externalResources,
        mobileExternalResources: narrowV8Surface.externalResources,
        desktopVendorIdentifiers: desktopV8Surface.vendorIdentifiersInOwnedChrome,
        mobileVendorIdentifiers: narrowV8Surface.vendorIdentifiersInOwnedChrome,
        stylesheet: deploymentEvidence.stylesheet,
        iconAssets: iconProvenance.assets,
      },
      V8_CATEGORY,
    );
    recordCheck(
      'v8PreviewBuildBoundaryAndExactServedAssets',
      deploymentEvidence.passed
        && deploymentEvidence.contentHashedJavascriptAndStylesheet
        && deploymentEvidence.bundle?.previewBoundaryPresent
        && deploymentEvidence.bundle?.defensiveAuthorizationRemovalPresent
        && deploymentEvidence.index?.credentialMaterial?.total === 0
        && deploymentEvidence.bundle?.credentialMaterial?.total === 0
        && deploymentEvidence.stylesheet?.credentialMaterial?.total === 0
        && deploymentEvidence.iconManifest?.credentialMaterial?.total === 0,
      deploymentEvidence,
      V8_CATEGORY,
    );

    const producerCheckNamesBeforeIdentityExtension = Object.keys(checks);
    const plannedCapabilityDepthEvidence = {
      baselineId: BASELINE_ID,
      classification: 'gap-disclosure-only',
      note: 'Six toolbar and four sidebar Planned forms are gap disclosure only; they are not implemented capabilities.',
      disclosedGapCount: plannedEvidence.length,
      implementedCapabilityCount: 0,
      plannedWidgetIds: plannedEvidence.map((item) => item.id),
      missingRelationDisclosures: plannedEvidence.map((item) => ({
        id: item.id,
        label: item.label,
        reason: item.reason,
        missingRelationReason: item.missingRelationReason,
        plannedActionableCount: item.plannedActionableCount,
        hrefCount: item.hrefCount,
      })),
      advertisedRepositoryRelations: backendTruth.repository?.relations ?? [],
    };
    recordCheck(
      'v8CheckSetAndLocalIdentityEvidenceSeparated',
      producerCheckNamesBeforeIdentityExtension.length > 0
        && new Set(producerCheckNamesBeforeIdentityExtension).size
          === producerCheckNamesBeforeIdentityExtension.length
        && localLabelCaptureComplete(localLabelJourneys.desktop)
        && localLabelCaptureComplete(localLabelJourneys.narrow),
      {
        producerCheckNames: producerCheckNamesBeforeIdentityExtension,
        navigationIdentities,
        journeys: localLabelJourneys,
      },
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'localGroupCardsAndHeadingsUseLocalSlugsAtBothViewports',
      localGroupPresentationCorrect(localLabelJourneys.desktop)
        && localGroupPresentationCorrect(localLabelJourneys.narrow),
      localLabelJourneys,
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'localRepositoryCardHeadingAndOwningNamespaceAtBothViewports',
      localRepositoryPresentationCorrect(localLabelJourneys.desktop)
        && localRepositoryPresentationCorrect(localLabelJourneys.narrow),
      localLabelJourneys,
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'localBreadcrumbsAreExactSegmentsWithoutAncestorPrefixesAtBothViewports',
      localBreadcrumbPresentationCorrect(localLabelJourneys.desktop)
        && localBreadcrumbPresentationCorrect(localLabelJourneys.narrow),
      localLabelJourneys,
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'localLabelsRestoreAcrossHistoryReloadAndDirectOpen',
      localLabelsRestored,
      localLabelRestorationEvidence,
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'accessibleNamesContainRatherThanReplaceVisibleLocalLabels',
      localAccessiblePresentationCorrect(localLabelJourneys.desktop)
        && localAccessiblePresentationCorrect(localLabelJourneys.narrow),
      localLabelJourneys,
      LOCAL_LABEL_CATEGORY,
    );
    recordCheck(
      'plannedWidgetsDiscloseGapsWithoutImplementingCapabilities',
      plannedCapabilityDepthEvidence.disclosedGapCount === 10
        && plannedCapabilityDepthEvidence.implementedCapabilityCount === 0
        && plannedEvidence.every((item) => item.present
          && item.visible
          && item.plannedLabelVisible
          && item.missingRelationReason
          && item.plannedActionableCount === 0
          && item.hrefCount === 0
          && item.handlerAttributes.length === 0),
      plannedCapabilityDepthEvidence,
      LOCAL_LABEL_CATEGORY,
    );

    recordCheck(
      'noLoginPinnedRemoteAssetBoundaryMatches',
      deploymentEvidence.passed,
      deploymentEvidence,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginDirectRootGroupsUsesRealHal',
      rootHalEvidence != null
        && rootHalEvidence.status === 200
        && rootHalEvidence.bodySha256 != null
        && rootHalEvidence.groupCount > 0
        && rootHalEvidence.groups.every((group) => UUID_PATTERN.test(group.groupId)
          && normalizedText(group.slug).length > 0
          && typeof group.selfHref === 'string'
          && group.selfHref.includes(group.groupId)),
      rootHalEvidence,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginBrowserSendsNoCredentialMaterial',
      browserCredentialAudit.authorizationHeaderRequestCount === 0
        && browserCredentialAudit.cookieHeaderRequestCount === 0
        && browserCredentialAudit.sensitiveQueryRequestCount === 0
        && browserCredentialAudit.userInfoRequestCount === 0
        && browserCredentialAudit.credentialMaterialRequestHeaderCount === 0,
      browserCredentialAudit,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginBrowserReceivesAndStoresNoCredentialMaterial',
      browserCredentialAudit.setCookieResponseCount === 0
        && browserCredentialAudit.credentialMaterialResponseHeaderCount === 0
        && browserCredentialAudit.credentialMaterialResponseBodyCount === 0
        && credentialPersistence.passed
        && credentialPersistence.bearerPersisted === false
        && credentialPersistence.cookieObserved === false,
      { browserCredentialAudit, credentialPersistence },
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginJourneyContainsNoCredentialEntryOrAuthenticationEndpoint',
      authenticationEndpointRequests.length === 0
        && credentialBoundarySnapshots.length === 4
        && credentialBoundarySnapshots.every((snapshotValue) => (
          snapshotValue.passwordInputCount === 0
            && snapshotValue.loginOrCredentialControlCount === 0
            && snapshotValue.testBearerBootstrapGlobalPresent === false
        )),
      { authenticationEndpointRequests, credentialBoundarySnapshots },
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginJourneyIsReadOnlyAndDoesNotExerciseCreateControls',
      mutationApiRequests.length === 0
        && [...actions, ...keyboardActions].every((action) => !/create|delete|merge|submit/iu.test(action.name)),
      {
        mutationApiRequests,
        actionNames: [...actions, ...keyboardActions].map((action) => action.name),
      },
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginRequiredRequestsSuccessfulAndUnexpectedConsoleClean',
      requiredApiRequests.length > 0
        && failedRequiredApiRequests.length === 0
        && incompleteWithoutSuccessfulEquivalent.length === 0
        && [...actions, ...keyboardActions].every((action) => action.actionGate?.passed === true)
        && unexpectedConsoleOrPageErrors.length === 0,
      {
        requiredApiRequestCount: requiredApiRequests.length,
        failedRequiredApiRequests,
        incompleteRequiredApiRequests,
        incompleteWithoutSuccessfulEquivalent,
        expectedStaleProbeErrors,
        unexpectedConsoleOrPageErrors,
      },
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginRealDataProvenanceAndDerivedConsistencyCaptured',
      rootHalEvidence?.bodySha256 != null
        && UUID_PATTERN.test(repositoryId ?? '')
        && OBJECT_ID_PATTERN.test(backendTruth.tree?.commitId ?? '')
        && (backendTruth.commits?.objectIds ?? []).length > 0
        && backendTruth.commits.objectIds.every((objectId) => OBJECT_ID_PATTERN.test(objectId))
        && backendTruth.pullRequest42?.pullRequestId === '42'
        && backendTruth.pullRequest42?.bodySha256 != null
        && checks.v8RealRouteRefCommitRootEntriesTwoCommitsAndPr42
        && checks.v8NumbersOnlyFromCompleteBoundedResponses,
      realDataProvenance,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginUnavailableResponseClearsStaleRender',
      unavailableProbe.passed && checks.v8NumbersOnlyFromCompleteBoundedResponses,
      unavailableProbe,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginEveryVisiblePlannedWidgetIsInertNumberFreeAndReasoned',
      plannedWidgetJourneyEvidence.length
        === destinations.desktop.length + destinations.narrow.length
        && plannedWidgetJourneyEvidence.every((observation) => observation.passed),
      plannedWidgetJourneyEvidence,
      NO_LOGIN_CATEGORY,
    );
    recordCheck(
      'noLoginScreenshotInventoryCoversDesktopAndMobileJourneys',
      artifacts.length === 15
        && artifacts.filter((artifact) => artifact.viewport.width === 1440
          && artifact.viewport.height === 900).length === 7
        && artifacts.filter((artifact) => artifact.viewport.width === 1311
          && artifact.viewport.height === 790).length === 1
        && artifacts.filter((artifact) => artifact.viewport.width === 390
          && artifact.viewport.height === 844).length === 7
        && artifacts.every((artifact) => artifact.image.width === artifact.viewport.width
          && artifact.image.height === artifact.viewport.height
          && artifact.bytes > 0 && artifact.sha256.length === 64),
      artifacts,
      NO_LOGIN_CATEGORY,
    );

    const failedChecks = Object.entries(checks).filter(([, passed]) => !passed).map(([name]) => name);
    const passedChecks = Object.entries(checks).filter(([, passed]) => passed).map(([name]) => name);
    const categoryInventory = Object.fromEntries([
      'harness',
      JOURNEY_CATEGORY,
      V8_CATEGORY,
      LOCAL_LABEL_CATEGORY,
      NO_LOGIN_CATEGORY,
    ].map((category) => {
      const names = Object.keys(checks).filter((name) => checkCategories[name] === category);
      const passed = names.filter((name) => checks[name]);
      const failed = names.filter((name) => !checks[name]);
      return [category, {
        total: names.length,
        passed: passed.length,
        failed: failed.length,
        passedChecks: passed,
        failedChecks: failed,
      }];
    }));
    const failedHarnessChecks = categoryInventory.harness.failedChecks;
    const failedJourneyChecks = categoryInventory[JOURNEY_CATEGORY].failedChecks;
    const failedV8Checks = categoryInventory[V8_CATEGORY].failedChecks;
    const failedLocalIdentityChecks = categoryInventory[LOCAL_LABEL_CATEGORY].failedChecks;
    const failedNoLoginChecks = categoryInventory[NO_LOGIN_CATEGORY].failedChecks;
    const outcome = failedChecks.length === 0 ? 'GREEN' : 'RED';
    const finalizedArtifacts = await finalizeScreenshotArtifacts(artifacts, outputDir, outcome);
    const report = {
      schema: 'req-web-003-v9-common-axis-preview-browser-validation-v1',
      status: failedChecks.length === 0 ? 'validated' : 'partial',
      outcome,
      baselineId: BASELINE_ID,
      baselineReceiptSha256: BASELINE_RECEIPT_SHA256,
      sourceRevision: {
        commit: SOURCE_COMMIT,
        tree: SOURCE_TREE,
        featureSha256: FEATURE_SHA256,
        productionCommit: PRODUCTION_COMMIT,
      },
      executionPhase,
      expectedRemoteBoundary: PINNED_REMOTE_BOUNDARY,
      observedRemoteRuntimeBoundary: remoteRuntimeBoundary,
      retainedAssetAuthorizationBaselineId: RETAINED_BASELINE_ID,
      requirement: REQUIREMENT_ID,
      requirementStatus: {
        'REQ-WEB-003': failedChecks.length === 0
          ? 'implemented-and-validated-external-preview-slice' : 'partial',
        previewSecurityBoundary: failedChecks.length === 0 ? 'validated' : 'partial',
      },
      scenario: 'Validate the external V9 common-axis preview against real protected data',
      origin: LIVE_ORIGIN,
      entry: LIVE_ENTRY,
      browser: chrome.version.Browser,
      protocolVersion: chrome.version['Protocol-Version'],
      generatedAt: new Date().toISOString(),
      checks,
      checkCategories,
      passedChecks: passedChecks.length,
      passedCheckNames: passedChecks,
      failedChecks,
      failedHarnessChecks,
      failedJourneyChecks,
      failedV8Checks,
      failedLocalIdentityChecks,
      failedNoLoginChecks,
      remainingHarnessDefectCount: failedHarnessChecks.length,
      failedAcceptance,
      checkInventory: {
        total: Object.keys(checks).length,
        passed: passedChecks.length,
        failed: failedChecks.length,
        byCategory: categoryInventory,
      },
      failureSeparation: {
        harnessDefects: failedHarnessChecks,
        journeyAndLifecycleFailures: failedJourneyChecks,
        exactV8Failures: failedV8Checks,
        localIdentityFailures: failedLocalIdentityChecks,
        noLoginBoundaryFailures: failedNoLoginChecks,
      },
      acceptanceEvidence: {
        rootBreadcrumbs: checkEvidence.rootGroupsBreadcrumbCorrect,
        canonicalRoutes: routeEvidence,
        identityRoutes: identityRouteEvidence,
        distinctLocations: checkEvidence.distinctBrowserLocations,
        currentCodeSingleDestination: checkEvidence.currentCodeInspectionKeepsSingleSemanticDestination,
        owningNamespaceContext: checkEvidence.owningNamespaceContextPreservesCanonicalParentIdentity,
        narrowLayout,
      },
      localLabelEvidence: {
        navigationIdentities,
        journeys: localLabelJourneys,
        restoration: localLabelRestorationEvidence,
      },
      capabilityDepthEvidence: plannedCapabilityDepthEvidence,
      realDataProvenance,
      noLoginBoundaryEvidence: {
        deployment: deploymentEvidence,
        browserRequestAndResponseAudit: browserCredentialAudit,
        browserDomAndStorageSnapshots: credentialBoundarySnapshots,
        credentialPersistence,
        authenticationEndpointRequests,
        mutationApiRequests,
        requiredNetwork: {
          requestCount: requiredApiRequests.length,
          failedRequests: failedRequiredApiRequests,
          incompleteRequestsSupersededBySuccessfulEquivalent: incompleteRequiredApiRequests,
          incompleteWithoutSuccessfulEquivalent,
        },
        consoleAndPageErrors: {
          expectedStaleProbe: expectedStaleProbeErrors,
          unexpected: unexpectedConsoleOrPageErrors,
        },
        plannedWidgetsAcrossJourneys: plannedWidgetJourneyEvidence,
        proxyToBackendAuthenticationInference: {
          assertedWithoutCredentialCapture: requiredApiRequests.length > 0
            && failedRequiredApiRequests.length === 0
            && browserCredentialAudit.authorizationHeaderRequestCount === 0,
          basis: 'Successful protected real HAL/JGit/SQLite reads with zero browser Authorization; only the unchanged proxy-to-backend hop can satisfy the protected backend.',
          credentialCaptured: false,
        },
        sanitizedBrowserNetworkInventory: allRequests.map((request) => ({
          requestId: request.requestId,
          method: request.method,
          url: request.url,
          type: request.type,
          status: request.status,
          mimeType: request.mimeType,
          finished: request.finished,
          loadingFailed: request.loadingFailed,
          responseBodySha256: request.responseBodySha256,
          responseBodyBytes: request.responseBodyBytes,
          responseCredentialMaterial: request.responseCredentialMaterial,
        })),
        sanitization: {
          rawHeadersPersisted: false,
          credentialValuesPersisted: false,
          sensitiveQueryValuesPersisted: false,
          rawEnvironmentPersisted: false,
        },
      },
      v8Evidence: {
        backendTruth,
        reference1311x790Surface: referenceV8Surface,
        desktop1440x900Surface: desktopV8Surface,
        mobile390x844Surface: narrowV8Surface,
        desktopZoom,
        mobileZoom: narrowZoom,
        iconProvenance,
        unavailableProbe,
        deployment: deploymentEvidence,
        credentialPersistence,
      },
      harnessSource: {
        sha256: sha256(Buffer.from(harnessSource)),
        policy: harnessSourcePolicy,
      },
      requiredInventories: {
        desktopActionInventory,
        narrowActionInventory,
        keyboardActionInventory,
        restorationInventory,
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
      historyExercises: {
        desktop1440x900: {
          expectedBackKey: historyExercise.expectedBackKey,
          expectedForwardKey: historyExercise.expectedForwardKey,
          before: historyExercise.before,
          backReady: historyExercise.backReady,
          forwardReady: historyExercise.forwardReady,
          back: compactLocation(historyExercise.back),
          forward: compactLocation(historyExercise.forward),
          errors: historyExercise.errors,
        },
        mobile390x844: {
          expectedBackKey: narrowHistoryExercise.expectedBackKey,
          expectedForwardKey: narrowHistoryExercise.expectedForwardKey,
          before: narrowHistoryExercise.before,
          backReady: narrowHistoryExercise.backReady,
          forwardReady: narrowHistoryExercise.forwardReady,
          back: compactLocation(narrowHistoryExercise.back),
          forward: compactLocation(narrowHistoryExercise.forward),
          errors: narrowHistoryExercise.errors,
        },
      },
      restoration: restoration.map((result) => ({
        viewport: result.viewport,
        key: result.key,
        url: result.url,
        directMatches: result.directMatches,
        reloadMatches: result.reloadMatches,
        directFreshDocument: result.directFreshDocument,
        reloadFreshDocument: result.reloadFreshDocument,
        directNavigation: result.directNavigation,
        reloadNavigation: result.reloadNavigation,
        direct: compactLocation(result.direct),
        reload: compactLocation(result.reload),
        errors: result.errors,
      })),
      counts: {
        validationScenarios: 1,
        journeyViewports: 2,
        captureViewports: 3,
        assertions: Object.keys(checks).length,
        passedAssertions: passedChecks.length,
        failedAssertions: failedChecks.length,
        pointerActions: actions.length,
        trustedPointerActivations: actions.filter((action) => action.trustedActivation).length,
        selectedCurrentPointerInspections: actions.filter((action) => action.selectedInertInspection).length,
        keyboardActions: keyboardActions.length,
        trustedKeyboardActivations: keyboardActions.filter((action) => action.trustedActivation).length,
        selectedCurrentKeyboardInspections: keyboardActions.filter((action) => action.selectedInertInspection).length,
        canonicalDestinationsRestored: restoration.length,
        requiredApiRequests: requiredApiRequests.length,
        browserHttpRequests: browserCredentialAudit.httpRequestCount,
        browserResponses: allRequests.filter((request) => request.status != null).length,
        browserResources: allRequests.filter((request) => request.type != null).length,
        screenshots: finalizedArtifacts.length,
        unexpectedConsoleOrPageErrors: unexpectedConsoleOrPageErrors.length,
      },
      accessibilityAndResponsiveResults: {
        keyboardJourneyOperable: checks.keyboardJourneyOperable,
        visibleKeyboardFocus: checks.visibleKeyboardFocus,
        accessibleActionNamesRolesAndStates: checks.accessibleActionNamesRolesAndStates,
        desktop1311x790And1440x900Layout: checks.v8BoundedDesktopGeometry1311And1440,
        mobile390x844Layout: checks.v8MobileSingleLabelledOverflowAndNoLayoutDefect,
        mobileHitTargetsAtLeast44Px: checks.v8MobileSingleLabelledOverflowAndNoLayoutDefect,
        contrastAndFocusIndicators: checks.v8AccessibleTextStateFocusAndContrast,
        nonOverlapAndViewportBounds: checks.narrowControlsUnobscured,
      },
      backendEvidence: relevantBackendEvidence,
      forbiddenGroupsRepositoryRequests: forbiddenGroupsRepositoryRequests.map((request) => ({
        method: request.method, url: request.url, status: request.status,
      })),
      consoleAndPageErrors: {
        expectedStaleProbe: expectedStaleProbeErrors,
        unexpected: unexpectedConsoleOrPageErrors,
      },
      artifacts: finalizedArtifacts,
      evidenceBoundary: failedChecks.length === 0
        ? 'Real externally deployed V9 preview and protected backend through unchanged proxy-side out-of-band authentication; ephemeral Chrome 151 profile; cache disabled; zero browser login or credential entry; sanitized request, response, resource, DOM, global, storage, cookie, Cache Storage, IndexedDB, and service-worker audits; trusted CDP physical pointer and keyboard input; destination-specific readiness and fresh-loader evidence; no Fetch interception, fixtures, stubs, DOM activation, direct location assignment, synthetic form submission, retry-until-green, or catalog/Git mutation. Fifteen PNGs are fresh semantic visual evidence, including exact Code captures at 1311x790, 1440x900, and 390x844.'
        : 'Explicit partial V9 external evidence. The same credential-isolated real-data boundary, trusted-input policy, destination readiness, lifecycle, and sanitized audits apply; failed checks are explicit and PNGs are failure context, not completion evidence.',
      datasetRecordingRequested: false,
      datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND',
    };
    await writeFile(reportPath, `${JSON.stringify(report, null, 2)}\n`);

    if (failedChecks.length > 0) {
      throw new Error(
        `${BASELINE_ID} RED; phase=${executionPhase}; passed=${passedChecks.length}/${Object.keys(checks).length}; harness=${failedHarnessChecks.join(',') || 'none'}; journey=${failedJourneyChecks.join(',') || 'none'}; V8=${failedV8Checks.join(',') || 'none'}; local-identity=${failedLocalIdentityChecks.join(',') || 'none'}; no-login=${failedNoLoginChecks.join(',') || 'none'}`,
      );
    }
    console.log(`REQ_WEB_003_V9_EXTERNAL_VALIDATION_PASS ${BASELINE_ID} checks=${passedChecks.length} pointerActions=${actions.length} keyboardActions=${keyboardActions.length} screenshots=${finalizedArtifacts.length}`);
  } finally {
    cdp.close();
    await chrome.stop();
  }
}

main().catch((error) => {
  console.error('REQ_WEB_003_V9_EXTERNAL_VALIDATION_FAIL', error.message);
  process.exit(1);
});
