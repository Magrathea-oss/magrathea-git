import { readFile, readdir } from 'node:fs/promises';
import { extname, join, relative, resolve } from 'node:path';
import { TextDecoder } from 'node:util';

const TEXTUAL_EXTENSIONS = new Set(['html', 'js', 'css', 'json', 'svg']);
const UTF_8 = new TextDecoder('utf-8', { fatal: true });
const UNIX_USER_ROOT = /(?:^|[^A-Za-z0-9])\/(?:home|Users|root)\//u;
const TEMPORARY_ROOT = /(?:^|[^A-Za-z0-9])\/(?:(?:private\/)?tmp|var\/tmp|var\/folders)\//iu;
const FILE_URI = /(?:^|[^A-Za-z0-9])file:/iu;
const WINDOWS_DRIVE_ROOT = /(?:^|[^A-Za-z0-9])[A-Za-z]:(?:\\+|\/)/u;
const WINDOWS_USER_ROOT = /(?:[A-Za-z]:(?:\\+|\/)|\\+[^\\/]+(?:\\+|\/))Users(?:\\+|\/)/iu;
const BACKSLASH_ROOT = /(?:^|[^A-Za-z0-9])\\+(?:Users|home|root|tmp|temp)\\+/iu;
const HOME_SHORTHAND = /(?:^|[^A-Za-z0-9])~(?:\\+|\/)/u;
const PARENT_TRAVERSAL = /(?:^|[\\/])\.\.(?:[\\/]|$)/u;
const PUBLIC_REFERENCE = /^(?:https?:\/\/|(?:npm|pkg|urn):|@)\S+$/iu;
const SAFE_PROJECT_NAME = /^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/u;
const SAFE_RELATIVE_SEGMENT = /^[A-Za-z0-9](?:[A-Za-z0-9._-]*[A-Za-z0-9])?$/u;
const URI_LIKE_AMBIGUITY = /(?::|[?#]|%[0-9a-f]{2})/iu;
const GENERIC_PATH_ROOTS = new Set([
  'app',
  'assets',
  'build',
  'dev',
  'dist',
  'docs',
  'etc',
  'home',
  'icons',
  'mnt',
  'opt',
  'private',
  'proc',
  'public',
  'resources',
  'root',
  'run',
  'src',
  'srv',
  'sys',
  'target',
  'temp',
  'test',
  'tests',
  'tmp',
  'users',
  'usr',
  'var',
]);

function sanitizedOutputLabel(value) {
  return typeof value === 'string' && /^[A-Za-z0-9][A-Za-z0-9 ._-]*$/u.test(value)
    ? value
    : 'emitted output';
}

function sanitizedRelativePath(value) {
  if (typeof value !== 'string' || !/^[A-Za-z0-9][A-Za-z0-9._/-]*$/u.test(value)) {
    return 'unidentified-output-file';
  }
  const segments = value.split('/');
  return segments.some((segment) => segment === '.' || segment === '..' || segment === '')
    ? 'unidentified-output-file'
    : value;
}

function finding(relativePath, reason) {
  return Object.freeze({
    relativePath: sanitizedRelativePath(relativePath),
    reason,
  });
}

export class EmittedPathPolicyError extends Error {
  constructor(outputLabel, findings) {
    const safeLabel = sanitizedOutputLabel(outputLabel);
    const safeFindings = findings.map(({ relativePath, reason }) => (
      finding(relativePath, reason)
    ));
    const summary = safeFindings
      .map(({ relativePath, reason }) => `${relativePath} [${reason}]`)
      .join('; ');
    super(
      `Emitted output path policy rejected ${safeFindings.length} sanitized finding(s) `
        + `in ${safeLabel}: ${summary}`,
    );
    this.name = 'EmittedPathPolicyError';
    this.findingCount = safeFindings.length;
    this.findings = Object.freeze(safeFindings);
  }
}

function normalizedForPrefixComparison(value) {
  return value
    .replaceAll('\\\\', '\\')
    .replaceAll('\\/', '/')
    .replaceAll('\\', '/');
}

function containsCheckoutPrefix(value, checkoutRoot) {
  const normalizedRoot = normalizedForPrefixComparison(resolve(checkoutRoot));
  const normalizedValue = normalizedForPrefixComparison(value);
  return normalizedRoot.length > 1 && normalizedValue.includes(normalizedRoot);
}

function globalTextReasons(value, checkoutRoot) {
  const reasons = new Set();
  if (UNIX_USER_ROOT.test(value)) reasons.add('Unix user-root path');
  if (TEMPORARY_ROOT.test(value)) reasons.add('temporary-machine path');
  if (FILE_URI.test(value)) reasons.add('file URI');
  if (WINDOWS_DRIVE_ROOT.test(value)) reasons.add('Windows drive-root path');
  if (WINDOWS_USER_ROOT.test(value)) reasons.add('Windows user-root path');
  if (BACKSLASH_ROOT.test(value)) reasons.add('backslash-root path');
  if (HOME_SHORTHAND.test(value)) reasons.add('home-directory shorthand');
  if (PARENT_TRAVERSAL.test(value)) reasons.add('parent traversal');
  if (containsCheckoutPrefix(value, checkoutRoot)) reasons.add('current checkout prefix');
  return reasons;
}

function isStablePublicText(value) {
  return PUBLIC_REFERENCE.test(value)
    || (!value.includes('/')
      && !value.includes('\\')
      && !value.startsWith('.')
      && !value.startsWith('~')
      && value.trim().length > 0);
}

function isProjectQualifiedRelativePath(value) {
  if (value.startsWith('/')
      || value.includes('\\')
      || value.includes('//')
      || value.endsWith('/')
      || URI_LIKE_AMBIGUITY.test(value)) {
    return false;
  }
  const segments = value.split('/');
  if (segments.length < 3
      || !SAFE_PROJECT_NAME.test(segments[0])
      || GENERIC_PATH_ROOTS.has(segments[0])) {
    return false;
  }
  return segments.every((segment) => (
    segment !== '.'
      && segment !== '..'
      && SAFE_RELATIVE_SEGMENT.test(segment)
  ));
}

function provenancePathReasons(value, checkoutRoot) {
  const reasons = new Set();
  if (typeof value !== 'string') {
    reasons.add('non-text provenance path');
    return reasons;
  }
  if (value.trim().length === 0) reasons.add('blank provenance path');
  if (value.startsWith('/')) reasons.add('absolute provenance path');
  if (WINDOWS_DRIVE_ROOT.test(value)) reasons.add('Windows drive-root provenance path');
  if (value.includes('\\')) reasons.add('backslash provenance path');
  if (PARENT_TRAVERSAL.test(value)) reasons.add('parent traversal');
  if (HOME_SHORTHAND.test(value)) reasons.add('home-directory shorthand');
  if (FILE_URI.test(value)) reasons.add('file URI');
  if (containsCheckoutPrefix(value, checkoutRoot)) reasons.add('current checkout prefix');
  if (!isStablePublicText(value) && !isProjectQualifiedRelativePath(value)) {
    reasons.add('unqualified provenance path');
  }
  return reasons;
}

function collectProvenanceReasons(value, checkoutRoot, reasons) {
  if (Array.isArray(value)) {
    for (const nested of value) collectProvenanceReasons(nested, checkoutRoot, reasons);
    return;
  }
  if (value == null || typeof value !== 'object') return;

  if (Object.hasOwn(value, 'exactSourcePath')) {
    for (const reason of provenancePathReasons(value.exactSourcePath, checkoutRoot)) {
      reasons.add(reason);
    }
  }
  for (const nested of Object.values(value)) {
    collectProvenanceReasons(nested, checkoutRoot, reasons);
  }
}

function extension(path) {
  return extname(path).slice(1).toLowerCase();
}

async function listTextualFiles(outputRoot, current = outputRoot) {
  const entries = await readdir(current, { withFileTypes: true });
  const files = [];
  const unsupported = [];
  for (const entry of entries) {
    const path = join(current, entry.name);
    if (entry.isDirectory()) {
      const nested = await listTextualFiles(outputRoot, path);
      files.push(...nested.files);
      unsupported.push(...nested.unsupported);
    } else if (entry.isFile() && TEXTUAL_EXTENSIONS.has(extension(path))) {
      files.push(path);
    } else if (entry.isSymbolicLink() && TEXTUAL_EXTENSIONS.has(extension(path))) {
      unsupported.push(relative(outputRoot, path).replaceAll('\\', '/'));
    }
  }
  return { files, unsupported };
}

function addReasons(findings, relativePath, reasons) {
  for (const reason of reasons) findings.push(finding(relativePath, reason));
}

export async function verifyEmittedPathPolicy({
  outputRoot,
  checkoutRoot,
  outputLabel,
}) {
  const safeLabel = sanitizedOutputLabel(outputLabel);
  if (typeof outputRoot !== 'string' || typeof checkoutRoot !== 'string') {
    throw new TypeError('The emitted path policy requires output and checkout roots.');
  }

  let inventory;
  try {
    inventory = await listTextualFiles(resolve(outputRoot));
  } catch {
    throw new EmittedPathPolicyError(safeLabel, [
      finding('output-tree', 'output tree is unavailable'),
    ]);
  }

  const findings = inventory.unsupported.map((path) => (
    finding(path, 'symbolic textual output is not inspectable')
  ));
  const files = inventory.files.sort((left, right) => left.localeCompare(right));
  const extensions = new Set();

  for (const path of files) {
    const relativePath = relative(resolve(outputRoot), path).replaceAll('\\', '/');
    extensions.add(extension(path));
    let bytes;
    try {
      bytes = await readFile(path);
    } catch {
      findings.push(finding(relativePath, 'textual output is unreadable'));
      continue;
    }

    let text;
    try {
      text = UTF_8.decode(bytes);
    } catch {
      findings.push(finding(relativePath, 'textual output is not valid UTF-8'));
      continue;
    }

    const reasons = globalTextReasons(text, checkoutRoot);
    if (extension(path) === 'json') {
      try {
        collectProvenanceReasons(JSON.parse(text), checkoutRoot, reasons);
      } catch {
        reasons.add('invalid JSON');
      }
    }
    addReasons(findings, relativePath, reasons);
  }

  if (files.length === 0) {
    findings.push(finding('output-tree', 'no textual build output was available to scan'));
  }
  if (findings.length > 0) {
    throw new EmittedPathPolicyError(safeLabel, findings);
  }

  return Object.freeze({
    outputLabel: safeLabel,
    scannedFileCount: files.length,
    extensions: Object.freeze([...extensions].sort()),
  });
}
