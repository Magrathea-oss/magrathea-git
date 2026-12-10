import { isCommentId } from './review-conversation.js';
import { isReviewTitleQuery } from './pull-request-page.js';
import { isReviewFilePage } from './review-files.js';
import { isReviewCommitPage } from './review-commits.js';

// Framework-independent codec for canonical, identity-only forge hash routes.
// It deliberately has no access to browser location, history, DOM, or network APIs.

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/u;
const GIT_OBJECT_ID_PATTERN = /^[0-9a-f]{40}$/u;
const CONTROL_CHARACTER_PATTERN = /[\u0000-\u001f\u007f]/u;

export const MAX_PULL_REQUEST_ID_LENGTH = 128;

export class RouteCodecError extends TypeError {
  constructor(message) {
    super(message);
    this.name = 'RouteCodecError';
  }
}

function reject(message) {
  throw new RouteCodecError(message);
}

function requireRecord(value) {
  if (value == null || typeof value !== 'object' || Array.isArray(value)) {
    reject('Route descriptor must be a plain object');
  }
  const prototype = Object.getPrototypeOf(value);
  if (prototype !== Object.prototype && prototype !== null) {
    reject('Route descriptor must be a plain object');
  }
  return value;
}

function requireExactKeys(descriptor, expectedKeys) {
  const keys = Reflect.ownKeys(descriptor);
  if (keys.length !== expectedKeys.length
    || keys.some((key) => typeof key !== 'string' || !expectedKeys.includes(key))) {
    reject(`Route ${String(descriptor.kind)} has an invalid descriptor shape`);
  }
}

function requireUuid(value, label) {
  if (typeof value !== 'string' || !UUID_PATTERN.test(value)) {
    reject(`${label} must be a canonical lowercase UUID`);
  }
  return value;
}

function requireGitObjectId(value, label) {
  if (typeof value !== 'string' || !GIT_OBJECT_ID_PATTERN.test(value)) {
    reject(`${label} must be a canonical 40-character Git object ID`);
  }
  return value;
}

function requireHeadingLine(line) {
  if (!Number.isSafeInteger(line) || line < 1) reject('Invalid project document heading line');
  return line;
}

function requireOpaqueSegment(value, label, { maximumLength = null } = {}) {
  if (typeof value !== 'string' || value.trim() === '') {
    reject(`${label} must be a nonblank segment`);
  }
  if (value === '.' || value === '..') {
    reject(`${label} must not contain path traversal`);
  }
  if (value.includes('/') || value.includes('\\')) {
    reject(`${label} must not contain a path separator`);
  }
  if (CONTROL_CHARACTER_PATTERN.test(value)) {
    reject(`${label} must not contain control characters`);
  }
  if (maximumLength != null && [...value].length > maximumLength) {
    reject(`${label} exceeds its maximum length of ${maximumLength}`);
  }
  return value;
}

function encodeSegment(value, label, options) {
  const segment = requireOpaqueSegment(value, label, options);
  try {
    return encodeURIComponent(segment);
  } catch {
    reject(`${label} cannot be percent encoded`);
  }
}

function encodedCheckCursor(name) {
  if (typeof name !== 'string' || name.length === 0) reject('Missing check name');
  try { return encodeURIComponent(name); }
  catch { reject('Malformed check name'); }
}

function decodeSegment(value, label, options) {
  if (typeof value !== 'string' || value === '') {
    reject(`${label} must not be empty`);
  }

  let decoded;
  try {
    decoded = decodeURIComponent(value);
  } catch {
    reject(`${label} has malformed percent encoding`);
  }

  let canonicalEncoding;
  try {
    canonicalEncoding = encodeURIComponent(decoded);
  } catch {
    reject(`${label} has malformed Unicode content`);
  }
  if (canonicalEncoding !== value) {
    reject(`${label} is not canonically percent encoded`);
  }

  return requireOpaqueSegment(decoded, label, options);
}

function encodedUuid(value, label) {
  return encodeURIComponent(requireUuid(value, label));
}

function decodedUuid(value, label) {
  return requireUuid(decodeSegment(value, label), label);
}

function encodedLiteralPath(value) {
  if (typeof value !== 'string' || value.length > 1024 || new TextEncoder().encode(value).length > 1024) {
    reject('Invalid literal repository path');
  }
  return value.split('/').map(segment => encodeSegment(segment, 'repository path segment')).join('/');
}

function encodedGitObjectId(value, label) {
  return encodeURIComponent(requireGitObjectId(value, label));
}

function decodedGitObjectId(value, label) {
  return requireGitObjectId(decodeSegment(value, label), label);
}

function commitHistoryCursor(value) {
  if (typeof value !== 'string' || !/^v1-[1-9][0-9]{0,2}-[0-9a-f]{64}$/u.test(value)) {
    reject('Invalid commit history cursor');
  }
  return value;
}

function comparisonCommitPage(value) {
  if (!Number.isInteger(value) || value < 2 || value > 64) reject('Invalid comparison commit page');
  return value;
}

function comparisonFilePage(value) {
  if (!Number.isInteger(value) || value < 2 || value > 128) reject('Invalid comparison file page');
  return value;
}

export function isCommitFileFilter(value) {
  return typeof value === 'string' && value.trim() !== '' && [...value].length <= 128
    && !/[\u0000-\u001f\u007f-\u009f\ud800-\udfff]/u.test(value);
}

function encodedCommitFileFilter(value) {
  if (!isCommitFileFilter(value)) reject('Invalid changed file filter');
  return encodeURIComponent(value);
}

function validateHistoryWindow(key, value) {
  if (typeof value !== 'string') reject('Invalid file history window');
  if (key === 'cursor') {
    if (!/^v1-[1-9][0-9]{0,3}-[0-9a-f]{64}$/u.test(value)) reject('Invalid file history cursor');
  } else {
    const day = new Date(value + 'T00:00:00Z');
    if (!/^\d{4}-\d{2}-\d{2}$/u.test(value) || Number.isNaN(day.getTime())
      || day.toISOString().slice(0, 10) !== value) reject('Invalid file history date');
  }
}

const searchKeys = ['author', 'message', 'since', 'until', 'traversal', 'path', 'changedText',
  'patchPattern', 'changedObject', 'commitType', 'excludeCommit', 'pathHistory', 'ancestryPath', 'cursor'];

function searchSegments(descriptor) {
  if (['changedText', 'patchPattern', 'changedObject'].filter(key => Object.hasOwn(descriptor, key)).length > 1) {
    reject('Conflicting commit change filters');
  }
  const keys = ['kind', 'repositoryId', 'commitId'];
  const segments = [];
  for (const key of searchKeys) {
    if (!Object.hasOwn(descriptor, key)) continue;
    const value = descriptor[key];
    const changeFilter = key === 'changedText' || key === 'patchPattern';
    if (key === 'author' || key === 'message' || changeFilter) {
      if (typeof value !== 'string' || !(changeFilter ? value : value.trim()) || [...value].length > 128
          || /[\u0000-\u001f\u007f-\u009f]/u.test(value)) reject('Invalid search term');
    } else if (key === 'traversal') {
      if (value !== 'first-parent') reject('Invalid commit traversal');
    } else if (key === 'path') {
      encodedLiteralPath(value);
    } else if (key === 'changedObject' || key === 'excludeCommit') {
      requireGitObjectId(value, key);
    } else if (key === 'commitType') {
      if (!['merges', 'no-merges'].includes(value)) reject('Invalid commit type filter');
    } else if (key === 'pathHistory') {
      if (value !== 'full' || !Object.hasOwn(descriptor, 'path')) reject('Full Git history requires a literal path');
    } else if (key === 'ancestryPath') {
      if (value !== 'true' || !Object.hasOwn(descriptor, 'excludeCommit')) reject('Git ancestry path requires an excluded commit');
    } else validateHistoryWindow(key, value);
    keys.push(key);
    try { segments.push(key, encodeURIComponent(value)); }
    catch { reject('Invalid search text encoding'); }
  }
  if (descriptor.since && descriptor.until && descriptor.since > descriptor.until) reject('Reversed search date range');
  requireExactKeys(descriptor, keys);
  return segments;
}

const fileHistoryKeys = ['since', 'until', 'traversal', 'cursor'];

function historySegments(descriptor) {
  const keys = ['kind', 'repositoryId', 'commitId', 'pathSegments'];
  const segments = [];
  for (const key of fileHistoryKeys) {
    if (!Object.hasOwn(descriptor, key)) continue;
    const value = descriptor[key];
    if (key === 'traversal') {
      if (value !== 'first-parent') reject('Invalid file history traversal');
    } else validateHistoryWindow(key, value);
    keys.push(key);
    segments.push(key, value);
  }
  requireExactKeys(descriptor, keys);
  if (descriptor.since && descriptor.until && descriptor.since > descriptor.until) reject('Reversed date range');
  if (!Array.isArray(descriptor.pathSegments) || !descriptor.pathSegments.length) reject('File history needs a path');
  return [...segments, 'path', ...descriptor.pathSegments.map(segment => encodeSegment(segment, 'path segment'))];
}

function immutableDescriptor(descriptor) {
  return Object.freeze(descriptor);
}

function lineFragment(descriptor) {
  const keys = ['kind', 'repositoryId', 'commitId', 'pathSegments'];
  if (!Object.hasOwn(descriptor, 'lineStart')) {
    requireExactKeys(descriptor, keys);
    return '';
  }
  const { lineStart, lineEnd } = descriptor;
  const range = Object.hasOwn(descriptor, 'lineEnd');
  requireExactKeys(descriptor, range ? [...keys, 'lineStart', 'lineEnd'] : [...keys, 'lineStart']);
  if (!Number.isSafeInteger(lineStart) || lineStart < 1
      || (range && (!Number.isSafeInteger(lineEnd) || lineEnd <= lineStart))) reject('Invalid file line selection');
  return range ? `#L${lineStart}-L${lineEnd}` : `#L${lineStart}`;
}

/**
 * Canonical descriptor union accepted by {@link format} and returned by {@link parse}:
 *
 * - `{ kind: 'groups' }`
 * - `{ kind: 'group', groupId, after? }`
 * - `{ kind: 'repository-code', repositoryId }`
 * - `{ kind: 'repository-analytics', repositoryId }`
 * - `{ kind: 'repository-revision-analytics', repositoryId, commitId }`
 * - `{ kind: 'repository-branches', repositoryId, integration? }`
 * - `{ kind: 'repository-settings', repositoryId }`
 * - `{ kind: 'repository-tags', repositoryId, tagOrder?, mergedInto?, pointsAt? }`
 * - `{ kind: 'repository-commits', repositoryId }`
 * - `{ kind: 'repository-revision-code', repositoryId, commitId, headingLine? }`
 * - `{ kind: 'repository-revision-commits', repositoryId, commitId }`
 * - `{ kind: 'repository-commit', repositoryId, objectId }`
 * - `{ kind: 'repository-compare', repositoryId, base?, head?, method?, ancestor?, copies?, renames?, whitespace?, patchEquivalence?, commitSide?, commitPage?, filePage?, layout?, path? }`
 * - `{ kind: 'repository-tree', repositoryId, commitId, pathSegments }`
 * - `{ kind: 'repository-blob', repositoryId, commitId, pathSegments, lineStart?, lineEnd? }`
 * - `{ kind: 'repository-pull-requests', repositoryId }`
 * - `{ kind: 'repository-pull-request', repositoryId, pullRequestId }`
 *
 * Descriptors preserve stable resource identifiers and shareable selections.
 * Display labels and transient presentation state stay outside this contract.
 */

/**
 * Formats an exact route descriptor as its canonical hash location.
 *
 * @param {object} value identity-only route descriptor
 * @returns {string} canonical hash beginning with `#/`
 * @throws {RouteCodecError} when the descriptor is unknown, incomplete, or invalid
 */
export function format(value) {
  const descriptor = requireRecord(value);

  switch (descriptor.kind) {
    case 'groups':
      requireExactKeys(descriptor, ['kind']);
      return '#/groups';

    case 'group': {
      const paged = Object.hasOwn(descriptor, 'after');
      requireExactKeys(descriptor, paged ? ['kind', 'groupId', 'after'] : ['kind', 'groupId']);
      const groupId = encodedUuid(descriptor.groupId, 'groupId');
      if (paged && (typeof descriptor.after !== 'string' || !/^v1-[A-Za-z0-9_-]{1,232}$/u.test(descriptor.after))) {
        reject('Invalid group repository cursor');
      }
      return `#/groups/${groupId}${paged ? '/repositories/after/' + descriptor.after : ''}`;
    }

    case 'repository-code': {
      requireExactKeys(descriptor, ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/code`;
    }

    case 'repository-activity': {
      const continued = Object.hasOwn(descriptor, 'before');
      requireExactKeys(descriptor, continued ? ['kind', 'repositoryId', 'before'] : ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const window = continued ? `/before/${encodedUuid(descriptor.before, 'activity cursor')}` : '';
      return `#/repositories/${repositoryId}/activity${window}`;
    }

    case 'repository-review-activity': {
      const continued = Object.hasOwn(descriptor, 'before');
      requireExactKeys(descriptor, continued ? ['kind', 'repositoryId', 'before'] : ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      if (continued && !isReviewActivityCursor(descriptor.before)) reject('Invalid review activity cursor');
      const window = continued ? `/before/${descriptor.before}` : '';
      return `#/repositories/${repositoryId}/activity/reviews${window}`;
    }

    case 'repository-tags': {
      const sorted = Object.hasOwn(descriptor, 'tagOrder');
      const merged = Object.hasOwn(descriptor, 'mergedInto');
      const exactObject = Object.hasOwn(descriptor, 'pointsAt');
      requireExactKeys(descriptor, ['kind', 'repositoryId', ...(sorted ? ['tagOrder'] : []),
        ...(merged ? ['mergedInto'] : []), ...(exactObject ? ['pointsAt'] : [])]);
      const slug = { 'version-desc': 'version', 'date-desc': 'date' };
      if (sorted && !Object.hasOwn(slug, descriptor.tagOrder)) reject('Unknown tag order');
      const range = merged ? '/merged/' + encodedGitObjectId(descriptor.mergedInto, 'mergedInto') : '';
      const exact = exactObject ? '/at/' + encodedGitObjectId(descriptor.pointsAt, 'pointsAt') : '';
      return `#/repositories/${encodedUuid(descriptor.repositoryId, 'repositoryId')}/tags${sorted ? '/' + slug[descriptor.tagOrder] : ''}${range}${exact}`;
    }

    case 'repository-branches': {
      const filtered = Object.hasOwn(descriptor, 'integration');
      requireExactKeys(descriptor, filtered ? ['kind', 'repositoryId', 'integration'] : ['kind', 'repositoryId']);
      if (filtered && !['merged', 'unmerged'].includes(descriptor.integration)) reject('Unknown branch integration filter');
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/branches${filtered ? '/' + descriptor.integration : ''}`;
    }

    case 'repository-settings':
    case 'repository-analytics':
    case 'repository-commits': {
      requireExactKeys(descriptor, ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/${descriptor.kind.slice('repository-'.length)}`;
    }

    case 'repository-revision-code':
    case 'repository-revision-authors':
    case 'repository-revision-analytics':
    case 'repository-revision-commits':
    case 'repository-revision-graph': {
      const section = descriptor.kind.slice('repository-revision-'.length);
      const continued = ['commits', 'graph'].includes(section) && Object.hasOwn(descriptor, 'cursor');
      const heading = section === 'code' && Object.hasOwn(descriptor, 'headingLine');
      const keys = ['kind', 'repositoryId', 'commitId'];
      requireExactKeys(descriptor, continued ? [...keys, 'cursor'] : heading ? [...keys, 'headingLine'] : keys);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const commitId = encodedGitObjectId(descriptor.commitId, 'commitId');
      const after = continued ? `/after/${commitHistoryCursor(descriptor.cursor)}` : '';
      const target = heading ? `/heading/${requireHeadingLine(descriptor.headingLine)}` : '';
      return `#/repositories/${repositoryId}/revision/${commitId}/${section}${after}${target}`;
    }

    case 'repository-compare': {
      const selected = Object.hasOwn(descriptor, 'base');
      const ancestor = selected && Object.hasOwn(descriptor, 'ancestor');
      const continued = selected && Object.hasOwn(descriptor, 'commitPage');
      const baseCommits = selected && Object.hasOwn(descriptor, 'commitSide');
      const files = selected && Object.hasOwn(descriptor, 'filePage');
      const copies = selected && Object.hasOwn(descriptor, 'copies');
      const renames = selected && Object.hasOwn(descriptor, 'renames');
      const whitespace = selected && Object.hasOwn(descriptor, 'whitespace');
      const context = selected && Object.hasOwn(descriptor, 'context');
      const equivalence = selected && Object.hasOwn(descriptor, 'patchEquivalence');
      const layout = selected && Object.hasOwn(descriptor, 'layout');
      const scoped = selected && Object.hasOwn(descriptor, 'path');
      const keys = selected ? ['kind', 'repositoryId', 'base', 'head', 'method'] : ['kind', 'repositoryId'];
      requireExactKeys(descriptor, [...keys, ...(ancestor ? ['ancestor'] : []), ...(continued ? ['commitPage'] : []),
        ...(baseCommits ? ['commitSide'] : []),
        ...(files ? ['filePage'] : []),
        ...(copies ? ['copies'] : []), ...(renames ? ['renames'] : []), ...(whitespace ? ['whitespace'] : []), ...(context ? ['context'] : []),
        ...(equivalence ? ['patchEquivalence'] : []), ...(layout ? ['layout'] : []), ...(scoped ? ['path'] : [])]);
      const href = `#/repositories/${encodedUuid(descriptor.repositoryId, 'repositoryId')}/compare`;
      if (!selected) return href;
      if (!['direct', 'merge-base'].includes(descriptor.method)) reject('Unknown comparison method');
      if (ancestor && descriptor.method !== 'merge-base') reject('An ancestor requires a merge-base comparison');
      if (copies && !['detect', 'all'].includes(descriptor.copies)) reject('Unknown comparison copy option');
      if (renames && (descriptor.renames !== 'off' || copies)) reject('Invalid comparison rename option');
      if (whitespace && descriptor.whitespace !== 'ignore-all') reject('Unknown comparison whitespace option');
      if (context && descriptor.context !== 10) reject('Invalid comparison diff context');
      if (equivalence && descriptor.patchEquivalence !== 'mark') reject('Invalid comparison patch equivalence');
      if (layout && descriptor.layout !== 'split') reject('Unknown comparison layout');
      if (baseCommits && descriptor.commitSide !== 'base') reject('Unknown comparison commit side');
      const copySelection = copies ? (descriptor.copies === 'all' ? '/copies/all' : '/copies') : '';
      const ancestorSelection = ancestor ? `/ancestor/${encodedGitObjectId(descriptor.ancestor, 'ancestor')}` : '';
      const page = continued ? `/page/${comparisonCommitPage(descriptor.commitPage)}` : '';
      const filePage = files ? `/files/${comparisonFilePage(descriptor.filePage)}` : '';
      const path = scoped ? `/path/${encodedLiteralPath(descriptor.path)}` : '';
      return `${href}/${encodedGitObjectId(descriptor.base, 'base')}/${encodedGitObjectId(descriptor.head, 'head')}/${descriptor.method}${ancestorSelection}${copySelection}${renames ? '/no-renames' : ''}${whitespace ? '/ignore-whitespace' : ''}${context ? '/more-context' : ''}${equivalence ? '/mark-equivalent' : ''}${baseCommits ? '/base-commits' : ''}${page}${filePage}${layout ? '/layout/split' : ''}${path}`;
    }

    case 'repository-commit': {
      const hasParent = Object.hasOwn(descriptor, 'parentId');
      const hasCopies = Object.hasOwn(descriptor, 'copies');
      const hasWhitespace = Object.hasOwn(descriptor, 'whitespace');
      const hasContext = Object.hasOwn(descriptor, 'context');
      const hasFilePage = Object.hasOwn(descriptor, 'filePage');
      const hasFileFilter = Object.hasOwn(descriptor, 'fileFilter');
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'objectId', ...(hasParent ? ['parentId'] : []),
        ...(hasCopies ? ['copies'] : []),
        ...(hasWhitespace ? ['whitespace'] : []), ...(hasContext ? ['context'] : []),
        ...(hasFilePage ? ['filePage'] : []), ...(hasFileFilter ? ['fileFilter'] : [])]);
      if (hasCopies && !['detect', 'all'].includes(descriptor.copies)) reject('Invalid commit copy option');
      if (hasWhitespace && descriptor.whitespace !== 'ignore-all') reject('Invalid commit whitespace selection');
      if (hasContext && descriptor.context !== 10) reject('Invalid commit diff context');
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const objectId = encodedGitObjectId(descriptor.objectId, 'objectId');
      const suffix = hasParent ? `/parents/${encodedGitObjectId(descriptor.parentId, 'parentId')}` : '';
      const copies = hasCopies ? (descriptor.copies === 'all' ? '/copies/all' : '/copies') : '';
      const filePage = hasFilePage ? `/files/${comparisonFilePage(descriptor.filePage)}` : '';
      const filter = hasFileFilter ? `/match/${encodedCommitFileFilter(descriptor.fileFilter)}` : '';
      return `#/repositories/${repositoryId}/commits/${objectId}${suffix}${copies}${hasWhitespace ? '/ignore-whitespace' : ''}${hasContext ? '/more-context' : ''}${filePage}${filter}`;
    }

    case 'repository-file-tree':
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'commitId']);
      return `#/repositories/${encodedUuid(descriptor.repositoryId, 'repositoryId')}/file-tree/${encodedGitObjectId(descriptor.commitId, 'commitId')}`;

    case 'repository-file-search':
    case 'repository-code-search': {
      const keys = ['kind', 'repositoryId', 'commitId'];
      const section = descriptor.kind === 'repository-file-search' ? 'file-search' : 'code-search';
      const location = `#/repositories/${encodedUuid(descriptor.repositoryId, 'repositoryId')}/${section}/${encodedGitObjectId(descriptor.commitId, 'commitId')}`;
      const scoped = Object.hasOwn(descriptor, 'path');
      const paged = section === 'file-search' && Object.hasOwn(descriptor, 'page');
      const wholeWord = section === 'code-search' && Object.hasOwn(descriptor, 'match');
      if (scoped) keys.push('path');
      const path = scoped ? `/path/${encodedLiteralPath(descriptor.path)}` : '';
      if (!Object.hasOwn(descriptor, 'term')) {
        requireExactKeys(descriptor, keys);
        return location + path;
      }
      requireExactKeys(descriptor, [...keys, 'term', ...(paged ? ['page'] : []), ...(wholeWord ? ['match'] : [])]);
      if (paged && (!Number.isInteger(descriptor.page) || descriptor.page < 2 || descriptor.page > 200)) reject('Invalid filename search page');
      if (wholeWord && descriptor.match !== 'whole-word') reject('Invalid code search matching mode');
      const term = descriptor.term;
      if (typeof term !== 'string' || !term.trim() || [...term].length > 128
          || /[\u0000-\u001f\u007f-\u009f]/u.test(term)) reject('Invalid search term');
      try {
        return location + '/q/' + encodeURIComponent(term) + (paged ? '/page/' + descriptor.page : '')
          + (wholeWord ? '/whole-word' : '') + path;
      }
      catch { return reject('Invalid search encoding'); }
    }

    case 'repository-commit-search': {
      const id = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const oid = encodedGitObjectId(descriptor.commitId, 'commitId');
      return ['#', 'repositories', id, 'commit-search', oid, ...searchSegments(descriptor)].join('/');
    }

    case 'repository-blame': {
      const keys = ['kind', 'repositoryId', 'commitId', 'pathSegments', 'mode', 'start'];
      const hasMovement = Object.hasOwn(descriptor, 'movement');
      const hasWhitespace = Object.hasOwn(descriptor, 'whitespace');
      const hasTraversal = Object.hasOwn(descriptor, 'traversal');
      requireExactKeys(descriptor, [...keys, ...(hasMovement ? ['movement'] : []), ...(hasWhitespace ? ['whitespace'] : []),
        ...(hasTraversal ? ['traversal'] : [])]);
      const { mode, start, pathSegments, movement, whitespace, traversal } = descriptor;
      if (!['repository', 'all'].includes(mode) || !Number.isSafeInteger(start) || start < 1 || start > 16384
          || (hasMovement && movement !== 'trace') || (hasWhitespace && whitespace !== 'ignore-all')
          || (hasTraversal && traversal !== 'first-parent')
          || !Array.isArray(pathSegments) || !pathSegments.length) reject('Invalid blame location');
      const id = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const oid = encodedGitObjectId(descriptor.commitId, 'commitId');
      const selection = (hasMovement ? '/trace' : '') + (hasWhitespace ? '/ignore-whitespace' : '') + (hasTraversal ? '/first-parent' : '');
      return `#/repositories/${id}/blame/${oid}/${mode}/${start}${selection}/path/${pathSegments.map(s => encodeSegment(s, 'path segment')).join('/')}`;
    }

    case 'repository-file-history': {
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const oid = encodedGitObjectId(descriptor.commitId, 'commitId');
      return `#/repositories/${repositoryId}/file-history/${oid}/${historySegments(descriptor).join('/')}`;
    }

    case 'repository-tree': {
      const keys = ['kind', 'repositoryId', 'commitId', 'pathSegments'];
      const hasCursor = Object.hasOwn(descriptor, 'cursor');
      requireExactKeys(descriptor, hasCursor ? [...keys, 'cursor'] : keys);
      if (!Array.isArray(descriptor.pathSegments)) reject('Directory path must be an array');
      const path = descriptor.pathSegments.map(part => '/' + encodeSegment(part, 'path segment')).join('');
      if (hasCursor && !/^v1-[1-9][0-9]{0,9}-[0-9a-f]{64}$/u.test(descriptor.cursor)) reject('Invalid directory cursor');
      return `#/repositories/${encodedUuid(descriptor.repositoryId, 'repositoryId')}/tree/${encodedGitObjectId(descriptor.commitId, 'commitId')}${path}${hasCursor ? '#page=' + descriptor.cursor : ''}`;
    }

    case 'repository-submodule':
    case 'repository-symlink':
    case 'repository-raw-file':
    case 'repository-blob': {
      const section = descriptor.kind === 'repository-raw-file' ? 'raw' : descriptor.kind.slice('repository-'.length);
      if (section !== 'blob') requireExactKeys(descriptor, ['kind', 'repositoryId', 'commitId', 'pathSegments']);
      const fragment = section === 'blob' ? lineFragment(descriptor) : '';
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const commitId = encodedGitObjectId(descriptor.commitId, 'commitId');
      if (!Array.isArray(descriptor.pathSegments) || descriptor.pathSegments.length === 0) {
        reject('pathSegments must be a nonempty array');
      }
      const path = descriptor.pathSegments
        .map((segment) => encodeSegment(segment, 'path segment'))
        .join('/');
      return `#/repositories/${repositoryId}/${section}/${commitId}/${path}${fragment}`;
    }

    case 'repository-review-conversation': {
      const keys = ['kind', 'repositoryId', 'pullRequestId'];
      if (Object.hasOwn(descriptor, 'after')) keys.push('after');
      requireExactKeys(descriptor, keys);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const review = encodeSegment(descriptor.pullRequestId, 'pullRequestId', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH });
      const base = `#/repositories/${repositoryId}/reviews/${review}/conversation`;
      if (!Object.hasOwn(descriptor, 'after')) return base;
      if (!isCommentId(descriptor.after)) reject('Invalid comment cursor');
      return `${base}/after/${descriptor.after}`;
    }

    case 'repository-pull-requests': {
      const hasCursor = Object.hasOwn(descriptor, 'after');
      const filtered = Object.hasOwn(descriptor, 'reviewState');
      const searched = Object.hasOwn(descriptor, 'reviewQuery');
      if (filtered && !['closed', 'merged'].includes(descriptor.reviewState)) reject('Unknown pull request state');
      requireExactKeys(descriptor, ['kind', 'repositoryId', ...(filtered ? ['reviewState'] : []),
        ...(searched ? ['reviewQuery'] : []), ...(hasCursor ? ['after'] : [])]);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      let base = `#/repositories/${repositoryId}/pull-requests`;
      if (filtered || searched) base += '/list/' + (descriptor.reviewState ?? 'open');
      if (searched) {
        if (!isReviewTitleQuery(descriptor.reviewQuery)) reject('Invalid review title search');
        try { base += '/search/' + encodeURIComponent(descriptor.reviewQuery); }
        catch { reject('Invalid review title encoding'); }
      }
      return hasCursor ? base + '/after/' + encodeSegment(descriptor.after, 'after', {
        maximumLength: MAX_PULL_REQUEST_ID_LENGTH,
      }) : base;
    }

    case 'repository-pull-request': {
      const fileWindow = Object.hasOwn(descriptor, 'filePage');
      const fileLocation = Object.hasOwn(descriptor, 'fileComment');
      const commitWindow = Object.hasOwn(descriptor, 'commitPage');
      const checks = Object.hasOwn(descriptor, 'checks');
      const checkContinuation = checks && Object.hasOwn(descriptor, 'checkAfter');
      const split = Object.hasOwn(descriptor, 'layout');
      if (split && (!(fileWindow || fileLocation) || descriptor.layout !== 'split')) reject('Invalid review diff layout');
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'pullRequestId',
        ...(fileWindow ? ['filePage'] : fileLocation ? ['fileComment'] : commitWindow ? ['commitPage'] : checks ? ['checks'] : []),
        ...(checkContinuation ? ['checkAfter'] : []), ...(split ? ['layout'] : [])]);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const pullRequestId = encodeSegment(descriptor.pullRequestId, 'pullRequestId', {
        maximumLength: MAX_PULL_REQUEST_ID_LENGTH,
      });
      if (fileWindow && !isReviewFilePage(descriptor.filePage)) reject('Invalid review file page');
      if (fileLocation && !isCommentId(descriptor.fileComment)) reject('Invalid review comment location');
      if (commitWindow && !isReviewCommitPage(descriptor.commitPage)) reject('Invalid review commit page');
      if (checks && descriptor.checks !== true) reject('Invalid checks selection');
      const checkSuffix = checks ? '/checks' + (checkContinuation ? '/after/' + encodedCheckCursor(descriptor.checkAfter) : '') : '';
      return `#/repositories/${repositoryId}/pull-requests/${pullRequestId}`
        + (fileWindow ? '/files/' + descriptor.filePage : fileLocation ? '/files/at/' + descriptor.fileComment
          : commitWindow ? '/commits/' + descriptor.commitPage : checkSuffix) + (split ? '/split' : '');
    }

    default:
      reject('Unknown route descriptor kind');
  }
}

/**
 * Parses one canonical hash location into a deeply immutable identity descriptor.
 * Non-hash inputs, query-bearing hashes, and non-canonical encodings are rejected.
 *
 * @param {string} hash canonical hash beginning with `#/`
 * @returns {Readonly<object>} discriminated immutable route descriptor
 * @throws {RouteCodecError} when the location is malformed or unsupported
 */
export function parse(hash) {
  if (typeof hash !== 'string' || !hash.startsWith('#/') || hash.includes('?')) {
    reject('Route input must be a query-free canonical hash');
  }

  const segments = hash.slice(2).split('/');
  if (segments.some((segment) => segment === '')) {
    reject('Route must not contain empty segments');
  }

  if (segments[0] === 'groups') {
    if (segments.length === 1) {
      return immutableDescriptor({ kind: 'groups' });
    }
    if (segments.length === 2) {
      return immutableDescriptor({
        kind: 'group',
        groupId: decodedUuid(segments[1], 'groupId'),
      });
    }
    if (segments.length === 5 && segments[2] === 'repositories' && segments[3] === 'after'
      && /^v1-[A-Za-z0-9_-]{1,232}$/u.test(segments[4])) {
      return immutableDescriptor({ kind: 'group', groupId: decodedUuid(segments[1], 'groupId'), after: segments[4] });
    }
    reject('Group route has extra segments');
  }

  if (segments[0] !== 'repositories' || segments.length < 3) {
    reject('Unknown or incomplete route');
  }

  const repositoryId = decodedUuid(segments[1], 'repositoryId');
  const section = segments[2];

  if (section === 'activity') {
    if (segments.length === 3) return immutableDescriptor({ kind: 'repository-activity', repositoryId });
    if (segments.length === 5 && segments[3] === 'before') {
      return immutableDescriptor({ kind: 'repository-activity', repositoryId, before: decodedUuid(segments[4], 'activity cursor') });
    }
    if (segments[3] === 'reviews') {
      if (segments.length === 4) return immutableDescriptor({ kind: 'repository-review-activity', repositoryId });
      if (segments.length === 6 && segments[4] === 'before' && isReviewActivityCursor(segments[5])) {
        return immutableDescriptor({ kind: 'repository-review-activity', repositoryId, before: segments[5] });
      }
    }
    reject('Invalid repository activity location');
  }

  if (section === 'revision') {
    const continued = segments.length === 7 && ['commits', 'graph'].includes(segments[4]) && segments[5] === 'after';
    const heading = segments.length === 7 && segments[4] === 'code' && segments[5] === 'heading'
      && /^[1-9][0-9]*$/u.test(segments[6]);
    if (!continued && !heading && (segments.length !== 5 || !['code', 'authors', 'analytics', 'commits', 'graph'].includes(segments[4]))) {
      reject('Revision route requires an exact commit and a supported destination');
    }
    return immutableDescriptor({
      kind: `repository-revision-${segments[4]}`,
      repositoryId,
      commitId: decodedGitObjectId(segments[3], 'commitId'),
      ...(continued ? { cursor: commitHistoryCursor(segments[6]) } : {}),
      ...(heading ? { headingLine: requireHeadingLine(Number(segments[6])) } : {}),
    });
  }

  if (section === 'code') {
    if (segments.length !== 3) reject('Code route has extra segments');
    return immutableDescriptor({ kind: 'repository-code', repositoryId });
  }

  if (section === 'tags') {
    const sorted = ['version', 'date'].includes(segments[3]);
    let filterIndex = sorted ? 4 : 3;
    const route = { kind: 'repository-tags', repositoryId, ...(sorted ? { tagOrder: segments[3] + '-desc' } : {}) };
    if (segments.length >= filterIndex + 2 && segments[filterIndex] === 'merged') {
      route.mergedInto = decodedGitObjectId(segments[filterIndex + 1], 'mergedInto');
      filterIndex += 2;
    }
    if (segments.length === filterIndex + 2 && segments[filterIndex] === 'at') {
      route.pointsAt = decodedGitObjectId(segments[filterIndex + 1], 'pointsAt');
      filterIndex += 2;
    }
    if (segments.length === filterIndex) return immutableDescriptor(route);
    reject('Invalid tag inventory selection');
  }

  if (section === 'branches') {
    if (segments.length === 3) return immutableDescriptor({ kind: 'repository-branches', repositoryId });
    if (segments.length === 4 && ['merged', 'unmerged'].includes(segments[3])) {
      return immutableDescriptor({ kind: 'repository-branches', repositoryId, integration: segments[3] });
    }
    reject('Unknown branch integration filter');
  }

  if (['settings', 'analytics'].includes(section)) {
    if (segments.length !== 3) reject('Repository section route has extra segments');
    return immutableDescriptor({ kind: `repository-${section}`, repositoryId });
  }

  if (section === 'compare') {
    if (segments.length === 3) return immutableDescriptor({ kind: 'repository-compare', repositoryId });
    const hasAncestor = segments[6] === 'ancestor';
    if (hasAncestor && segments[5] !== 'merge-base') reject('Invalid comparison ancestor');
    const ancestor = hasAncestor ? decodedGitObjectId(segments[7], 'ancestor') : undefined;
    const copyStart = hasAncestor ? 8 : 6;
    const copies = segments[copyStart] === 'copies';
    const allSources = copies && segments[copyStart + 1] === 'all';
    const afterCopies = copyStart + Number(copies) + Number(allSources);
    const renames = segments[afterCopies] === 'no-renames';
    if (renames && copies) reject('Invalid comparison rename option');
    const afterRenames = afterCopies + Number(renames);
    const whitespace = segments[afterRenames] === 'ignore-whitespace';
    const afterWhitespace = afterRenames + Number(whitespace);
    const context = segments[afterWhitespace] === 'more-context';
    const equivalenceStart = afterWhitespace + Number(context);
    const equivalence = segments[equivalenceStart] === 'mark-equivalent';
    const sideStart = equivalenceStart + Number(equivalence);
    const baseCommits = segments[sideStart] === 'base-commits';
    const pageStart = sideStart + Number(baseCommits);
    const scope = segments.indexOf('path', pageStart);
    const optionsEnd = scope < 0 ? segments.length : scope;
    const split = segments[optionsEnd - 2] === 'layout' && segments[optionsEnd - 1] === 'split';
    const pageEnd = optionsEnd - (split ? 2 : 0);
    const pages = segments.slice(pageStart, pageEnd).join('/').match(/^(?:page\/([1-9][0-9]?))?(?:\/?files\/([1-9][0-9]{0,2}))?$/u);
    if (segments.length < 6 || !pages || !['direct', 'merge-base'].includes(segments[5])) reject('Invalid comparison location');
    const [, commitPage, filePage] = pages;
    if (pageEnd !== pageStart + (commitPage ? 2 : 0) + (filePage ? 2 : 0)) reject('Invalid comparison pages');
    const path = scope < 0 ? undefined : segments.slice(scope + 1).map(part => decodeSegment(part, 'comparison path segment')).join('/');
    if (path !== undefined) encodedLiteralPath(path);
    return immutableDescriptor({ kind: 'repository-compare', repositoryId, base: decodedGitObjectId(segments[3], 'base'),
      head: decodedGitObjectId(segments[4], 'head'), method: segments[5],
      ...(hasAncestor ? { ancestor } : {}),
      ...(copies ? { copies: allSources ? 'all' : 'detect' } : {}),
      ...(renames ? { renames: 'off' } : {}),
      ...(whitespace ? { whitespace: 'ignore-all' } : {}),
      ...(context ? { context: 10 } : {}),
      ...(equivalence ? { patchEquivalence: 'mark' } : {}),
      ...(baseCommits ? { commitSide: 'base' } : {}),
      ...(commitPage ? { commitPage: comparisonCommitPage(Number(commitPage)) } : {}),
      ...(filePage ? { filePage: comparisonFilePage(Number(filePage)) } : {}),
      ...(split ? { layout: 'split' } : {}), ...(path === undefined ? {} : { path }) });
  }

  if (section === 'commits') {
    if (segments.length === 3) {
      return immutableDescriptor({ kind: 'repository-commits', repositoryId });
    }
    const hasFileFilter = segments.at(-2) === 'match';
    let fileFilter;
    if (hasFileFilter) {
      try { fileFilter = decodeURIComponent(segments.at(-1)); }
      catch { reject('Invalid changed file filter encoding'); }
      if (encodedCommitFileFilter(fileFilter) !== segments.at(-1)) reject('Noncanonical changed file filter');
    }
    const beforeFilter = segments.length - (hasFileFilter ? 2 : 0);
    const hasFilePage = segments[beforeFilter - 2] === 'files';
    const page = hasFilePage ? comparisonFilePage(Number(segments[beforeFilter - 1])) : undefined;
    if (hasFilePage && String(page) !== segments[beforeFilter - 1]) reject('Noncanonical commit file page');
    const beforePage = beforeFilter - (hasFilePage ? 2 : 0);
    const hasContext = segments[beforePage - 1] === 'more-context';
    const beforeContext = beforePage - Number(hasContext);
    const whitespace = segments[beforeContext - 1] === 'ignore-whitespace';
    const beforeWhitespace = beforeContext - Number(whitespace);
    const allSources = segments[beforeWhitespace - 2] === 'copies' && segments[beforeWhitespace - 1] === 'all';
    const hasCopies = allSources || segments[beforeWhitespace - 1] === 'copies';
    const length = beforeWhitespace - Number(hasCopies) - Number(allSources);
    const selection = { ...(hasCopies ? { copies: allSources ? 'all' : 'detect' } : {}),
      ...(hasContext ? { context: 10 } : {}),
      ...(whitespace ? { whitespace: 'ignore-all' } : {}), ...(hasFilePage ? { filePage: page } : {}),
      ...(hasFileFilter ? { fileFilter } : {}) };
    if (length === 4) {
      return immutableDescriptor({
        kind: 'repository-commit',
        repositoryId,
        objectId: decodedGitObjectId(segments[3], 'objectId'),
        ...selection,
      });
    }
    if (length === 6 && segments[4] === 'parents') {
      return immutableDescriptor({ kind: 'repository-commit', repositoryId,
        objectId: decodedGitObjectId(segments[3], 'objectId'), parentId: decodedGitObjectId(segments[5], 'parentId'), ...selection });
    }
    reject('Commits route has extra segments');
  }

  if (section === 'file-tree') {
    if (segments.length !== 4) reject('File tree requires an exact commit');
    return immutableDescriptor({ kind: 'repository-file-tree', repositoryId, commitId: decodedGitObjectId(segments[3], 'commitId') });
  }

  if (section === 'file-search' || section === 'code-search') {
    const route = { kind: 'repository-' + section, repositoryId, commitId: decodedGitObjectId(segments[3], 'commitId') };
    let index = 4;
    if (segments.length >= 6 && segments[index] === 'q') {
      try { route.term = decodeURIComponent(segments[5]); }
      catch { reject('Invalid search encoding'); }
      index += 2;
    }
    if (section === 'file-search' && segments[index] === 'page' && segments.length > index + 1) {
      route.page = Number(segments[index + 1]);
      index += 2;
    }
    if (section === 'code-search' && segments[index] === 'whole-word') {
      route.match = 'whole-word';
      index++;
    }
    if (segments[index] === 'path' && segments.length > index + 1) {
      route.path = segments.slice(index + 1).map(part => decodeSegment(part, 'search path segment')).join('/');
    }
    if (format(route) !== hash) reject('Invalid search location');
    return immutableDescriptor(route);
  }

  if (section === 'commit-search') {
    const route = { kind: 'repository-commit-search', repositoryId, commitId: decodedGitObjectId(segments[3], 'commitId') };
    for (let i = 4; i < segments.length; i += 2) {
      const key = segments[i];
      if (!searchKeys.includes(key) || Object.hasOwn(route, key) || i + 1 >= segments.length) reject('Invalid search criteria');
      try { route[key] = decodeURIComponent(segments[i + 1]); }
      catch { reject('Invalid search text encoding'); }
    }
    if (format(route) !== hash) reject('Commit search location must be canonical');
    return immutableDescriptor(route);
  }

  if (section === 'blame') {
    const traced = segments[6] === 'trace';
    const afterTrace = traced ? 7 : 6;
    const whitespace = segments[afterTrace] === 'ignore-whitespace';
    const afterWhitespace = afterTrace + Number(whitespace);
    const firstParent = segments[afterWhitespace] === 'first-parent';
    const pathIndex = afterWhitespace + Number(firstParent);
    if (segments[pathIndex] !== 'path') reject('Blame needs a path');
    const route = { kind: 'repository-blame', repositoryId, commitId: decodedGitObjectId(segments[3], 'commitId'),
      mode: segments[4], start: Number(segments[5]),
      ...(traced ? { movement: 'trace' } : {}),
      ...(whitespace ? { whitespace: 'ignore-all' } : {}),
      ...(firstParent ? { traversal: 'first-parent' } : {}),
      pathSegments: Object.freeze(segments.slice(pathIndex + 1).map(part => decodeSegment(part, 'path segment'))) };
    if (format(route) !== hash) reject('Blame location must be canonical');
    return immutableDescriptor(route);
  }

  if (section === 'file-history') {
    const commitId = decodedGitObjectId(segments[3], 'commitId');
    const window = {};
    let index = 4;
    for (const key of fileHistoryKeys) {
      if (segments[index] !== key) continue;
      window[key] = segments[index + 1];
      index += 2;
    }
    if (segments[index] !== 'path') reject('File history needs a path');
    const pathSegments = Object.freeze(segments.slice(index + 1).map(part => decodeSegment(part, 'path segment')));
    const route = { kind: 'repository-file-history', repositoryId, commitId, pathSegments, ...window };
    if (format(route) !== hash) reject('File history location must be canonical');
    return immutableDescriptor(route);
  }

  if (section === 'tree') {
    const [location, page, ...extra] = segments.slice(3).join('/').split('#');
    const [oid, ...path] = location.split('/');
    if (extra.length || (page != null && !page.startsWith('page='))) reject('Invalid directory location');
    const route = { kind: 'repository-tree', repositoryId, commitId: decodedGitObjectId(oid, 'commitId'),
      pathSegments: Object.freeze(path.map(part => decodeSegment(part, 'path segment'))) };
    if (page != null) route.cursor = page.slice('page='.length);
    if (format(route) !== hash) reject('Directory location must be canonical');
    return immutableDescriptor(route);
  }
  if (['raw', 'submodule', 'symlink'].includes(section)) {
    const route = { kind: section === 'raw' ? 'repository-raw-file' : 'repository-' + section,
      repositoryId, commitId: decodedGitObjectId(segments[3], 'commitId'),
      pathSegments: Object.freeze(segments.slice(4).map(part => decodeSegment(part, 'path segment'))) };
    if (format(route) !== hash) reject('Invalid pinned entry location');
    return immutableDescriptor(route);
  }

  if (section === 'blob') {
    if (segments.length < 5) reject('Blob route requires a commit ID and path');
    const commitId = decodedGitObjectId(segments[3], 'commitId');
    const location = segments.slice(4).join('/');
    const [path, fragment, ...extra] = location.split('#');
    const descriptor = { kind: 'repository-blob', repositoryId, commitId,
      pathSegments: Object.freeze(path.split('/').map(segment => decodeSegment(segment, 'path segment'))) };
    if (fragment !== undefined) {
      const match = /^L([1-9][0-9]*)(?:-L([1-9][0-9]*))?$/u.exec(fragment);
      if (extra.length || !match) reject('Invalid file line location');
      descriptor.lineStart = Number(match[1]);
      if (match[2]) descriptor.lineEnd = Number(match[2]);
      lineFragment(descriptor);
    }
    return immutableDescriptor(descriptor);
  }

  if (section === 'reviews') {
    const more = segments.length === 7 && segments[5] === 'after' && isCommentId(segments[6]);
    if (segments[4] !== 'conversation' || (segments.length !== 5 && !more)) reject('Invalid conversation route');
    return immutableDescriptor({ kind: 'repository-review-conversation', repositoryId,
      pullRequestId: decodeSegment(segments[3], 'pullRequestId', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }),
      ...(more ? { after: segments[6] } : {}) });
  }

  if (section === 'pull-requests') {
    if (segments.length === 3) {
      return immutableDescriptor({ kind: 'repository-pull-requests', repositoryId });
    }
    if (segments.length === 5 && segments[3] === 'after') {
      return immutableDescriptor({ kind: 'repository-pull-requests', repositoryId,
        after: decodeSegment(segments[4], 'after', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }) });
    }
    if (segments[3] === 'list' && segments[5] === 'search' && ['open', 'closed', 'merged'].includes(segments[4])) {
      const continued = segments.length === 9 && segments[7] === 'after';
      if (segments.length !== 7 && !continued) reject('Invalid title search page');
      let reviewQuery;
      try { reviewQuery = decodeURIComponent(segments[6]); }
      catch { reject('Invalid review title encoding'); }
      const route = { kind: 'repository-pull-requests', repositoryId, reviewQuery,
        ...(segments[4] !== 'open' ? { reviewState: segments[4] } : {}),
        ...(continued ? { after: decodeSegment(segments[8], 'after', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }) } : {}) };
      if (format(route) !== hash) reject('Title search location must be canonical');
      return immutableDescriptor(route);
    }
    if (segments[3] === 'list' && ['closed', 'merged'].includes(segments[4])) {
      const continued = segments.length === 7 && segments[5] === 'after';
      if (segments.length !== 5 && !continued) reject('Invalid terminal pull-request page');
      return immutableDescriptor({ kind: 'repository-pull-requests', repositoryId, reviewState: segments[4],
        ...(continued ? { after: decodeSegment(segments[6], 'after', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }) } : {}) });
    }
    if (segments[4] === 'checks') {
      const continued = segments.length === 7 && segments[5] === 'after';
      if (segments.length !== 5 && !continued) reject('Invalid checks page');
      let checkAfter;
      try { if (continued) checkAfter = decodeURIComponent(segments[6]); }
      catch { reject('Malformed check cursor'); }
      const route = { kind: 'repository-pull-request', repositoryId, checks: true,
        pullRequestId: decodeSegment(segments[3], 'pullRequestId', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }),
        ...(continued ? { checkAfter } : {}) };
      if (format(route) !== hash) reject('Check page location must be canonical');
      return immutableDescriptor(route);
    }
    const split = segments[4] === 'files' && segments.at(-1) === 'split';
    const reviewLength = segments.length - (split ? 1 : 0);
    if (reviewLength === 7 && segments[4] === 'files' && segments[5] === 'at' && isCommentId(segments[6])) {
      const route = { kind: 'repository-pull-request', repositoryId,
        pullRequestId: decodeSegment(segments[3], 'pullRequestId', { maximumLength: MAX_PULL_REQUEST_ID_LENGTH }),
        fileComment: segments[6], ...(split ? { layout: 'split' } : {}) };
      if (format(route) !== hash) reject('Review location must be canonical');
      return immutableDescriptor(route);
    }
    if (reviewLength === 4 || (reviewLength === 6 && ['files', 'commits'].includes(segments[4]))) {
      const route = {
        kind: 'repository-pull-request',
        repositoryId,
        pullRequestId: decodeSegment(segments[3], 'pullRequestId', {
          maximumLength: MAX_PULL_REQUEST_ID_LENGTH,
        }),
        ...(reviewLength === 6 ? { [segments[4] === 'files' ? 'filePage' : 'commitPage']: Number(segments[5]) } : {}),
        ...(split ? { layout: 'split' } : {}),
      };
      if (format(route) !== hash) reject('Review location must be canonical');
      return immutableDescriptor(route);
    }
    reject('Pull-request route has extra segments');
  }

  reject('Unknown repository section');
}

export function isRepositoryCodeOverview(route) {
  return route?.kind === 'repository-code' || route?.kind === 'repository-revision-code';
}

export function isReviewActivityCursor(value) {
  return typeof value === 'string'
    && (/^[oxm]\.[A-Za-z0-9_-]{1,683}$/u.test(value) || (value.startsWith('c.') && isCommentId(value.slice(2))));
}

export function isRepositoryActivityRoute(route) {
  return route?.kind === 'repository-activity' || route?.kind === 'repository-review-activity';
}

export function isRepositoryAnalyticsRoute(route) {
  return route?.kind === 'repository-analytics' || route?.kind === 'repository-revision-analytics';
}
