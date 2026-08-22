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

function encodedGitObjectId(value, label) {
  return encodeURIComponent(requireGitObjectId(value, label));
}

function decodedGitObjectId(value, label) {
  return requireGitObjectId(decodeSegment(value, label), label);
}

function immutableDescriptor(descriptor) {
  return Object.freeze(descriptor);
}

function immutableBlobDescriptor(repositoryId, commitId, pathSegments) {
  return immutableDescriptor({
    kind: 'repository-blob',
    repositoryId,
    commitId,
    pathSegments: Object.freeze([...pathSegments]),
  });
}

/**
 * Canonical descriptor union accepted by {@link format} and returned by {@link parse}:
 *
 * - `{ kind: 'groups' }`
 * - `{ kind: 'group', groupId }`
 * - `{ kind: 'repository-code', repositoryId }`
 * - `{ kind: 'repository-commits', repositoryId }`
 * - `{ kind: 'repository-commit', repositoryId, objectId }`
 * - `{ kind: 'repository-blob', repositoryId, commitId, pathSegments }`
 * - `{ kind: 'repository-pull-requests', repositoryId }`
 * - `{ kind: 'repository-pull-request', repositoryId, pullRequestId }`
 *
 * Descriptors contain stable resource identity only. Display names and other
 * presentation state are intentionally not part of this contract.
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
      requireExactKeys(descriptor, ['kind', 'groupId']);
      const groupId = encodedUuid(descriptor.groupId, 'groupId');
      return `#/groups/${groupId}`;
    }

    case 'repository-code': {
      requireExactKeys(descriptor, ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/code`;
    }

    case 'repository-commits': {
      requireExactKeys(descriptor, ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/commits`;
    }

    case 'repository-commit': {
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'objectId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const objectId = encodedGitObjectId(descriptor.objectId, 'objectId');
      return `#/repositories/${repositoryId}/commits/${objectId}`;
    }

    case 'repository-blob': {
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'commitId', 'pathSegments']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const commitId = encodedGitObjectId(descriptor.commitId, 'commitId');
      if (!Array.isArray(descriptor.pathSegments) || descriptor.pathSegments.length === 0) {
        reject('pathSegments must be a nonempty array');
      }
      const path = descriptor.pathSegments
        .map((segment) => encodeSegment(segment, 'path segment'))
        .join('/');
      return `#/repositories/${repositoryId}/blob/${commitId}/${path}`;
    }

    case 'repository-pull-requests': {
      requireExactKeys(descriptor, ['kind', 'repositoryId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      return `#/repositories/${repositoryId}/pull-requests`;
    }

    case 'repository-pull-request': {
      requireExactKeys(descriptor, ['kind', 'repositoryId', 'pullRequestId']);
      const repositoryId = encodedUuid(descriptor.repositoryId, 'repositoryId');
      const pullRequestId = encodeSegment(descriptor.pullRequestId, 'pullRequestId', {
        maximumLength: MAX_PULL_REQUEST_ID_LENGTH,
      });
      return `#/repositories/${repositoryId}/pull-requests/${pullRequestId}`;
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
    reject('Group route has extra segments');
  }

  if (segments[0] !== 'repositories' || segments.length < 3) {
    reject('Unknown or incomplete route');
  }

  const repositoryId = decodedUuid(segments[1], 'repositoryId');
  const section = segments[2];

  if (section === 'code') {
    if (segments.length !== 3) reject('Code route has extra segments');
    return immutableDescriptor({ kind: 'repository-code', repositoryId });
  }

  if (section === 'commits') {
    if (segments.length === 3) {
      return immutableDescriptor({ kind: 'repository-commits', repositoryId });
    }
    if (segments.length === 4) {
      return immutableDescriptor({
        kind: 'repository-commit',
        repositoryId,
        objectId: decodedGitObjectId(segments[3], 'objectId'),
      });
    }
    reject('Commits route has extra segments');
  }

  if (section === 'blob') {
    if (segments.length < 5) reject('Blob route requires a commit ID and path');
    const commitId = decodedGitObjectId(segments[3], 'commitId');
    const pathSegments = segments.slice(4)
      .map((segment) => decodeSegment(segment, 'path segment'));
    return immutableBlobDescriptor(repositoryId, commitId, pathSegments);
  }

  if (section === 'pull-requests') {
    if (segments.length === 3) {
      return immutableDescriptor({ kind: 'repository-pull-requests', repositoryId });
    }
    if (segments.length === 4) {
      return immutableDescriptor({
        kind: 'repository-pull-request',
        repositoryId,
        pullRequestId: decodeSegment(segments[3], 'pullRequestId', {
          maximumLength: MAX_PULL_REQUEST_ID_LENGTH,
        }),
      });
    }
    reject('Pull-request route has extra segments');
  }

  reject('Unknown repository section');
}
