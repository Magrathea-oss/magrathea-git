import { describe, expect, it } from 'vitest';
import {
  MAX_PULL_REQUEST_ID_LENGTH,
  RouteCodecError,
  format,
  parse,
} from './route-codec.js';

const GROUP_ID = '01234567-89ab-cdef-0123-456789abcdef';
const REPOSITORY_ID = '11111111-2222-3333-4444-555555555555';
const OBJECT_ID = '0123456789abcdef0123456789abcdef01234567';

const CANONICAL_ROUTES = [
  ['group collection', { kind: 'groups' }, '#/groups'],
  ['group detail', { kind: 'group', groupId: GROUP_ID }, `#/groups/${GROUP_ID}`],
  [
    'repository code',
    { kind: 'repository-code', repositoryId: REPOSITORY_ID },
    `#/repositories/${REPOSITORY_ID}/code`,
  ],
  [
    'repository commits',
    { kind: 'repository-commits', repositoryId: REPOSITORY_ID },
    `#/repositories/${REPOSITORY_ID}/commits`,
  ],
  [
    'repository commit',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}`,
  ],
  [
    'repository blob',
    {
      kind: 'repository-blob',
      repositoryId: REPOSITORY_ID,
      commitId: OBJECT_ID,
      pathSegments: ['src', 'main.js'],
    },
    `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/src/main.js`,
  ],
  [
    'repository pull-request collection',
    { kind: 'repository-pull-requests', repositoryId: REPOSITORY_ID },
    `#/repositories/${REPOSITORY_ID}/pull-requests`,
  ],
  [
    'repository pull-request detail',
    {
      kind: 'repository-pull-request',
      repositoryId: REPOSITORY_ID,
      pullRequestId: 'change-42',
    },
    `#/repositories/${REPOSITORY_ID}/pull-requests/change-42`,
  ],
];

describe('pure route codec canonical locations (BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1)', () => {
  it.each(CANONICAL_ROUTES)('formats and parses the %s route', (_name, descriptor, hash) => {
    expect(format(descriptor)).toBe(hash);

    const parsed = parse(hash);
    expect(parsed).toEqual(descriptor);
    expect(Object.isFrozen(parsed)).toBe(true);
    expect(format(parsed)).toBe(hash);
  });

  it('encodes and decodes each nested Unicode file-path segment without losing spacing', () => {
    const descriptor = {
      kind: 'repository-blob',
      repositoryId: REPOSITORY_ID,
      commitId: OBJECT_ID,
      pathSegments: ['docs', 'Release notes', 'café 日本語 #1.md'],
    };
    const hash = `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}`
      + '/docs/Release%20notes/caf%C3%A9%20%E6%97%A5%E6%9C%AC%E8%AA%9E%20%231.md';

    expect(format(descriptor)).toBe(hash);
    const parsed = parse(hash);
    expect(parsed).toEqual(descriptor);
    expect(Object.isFrozen(parsed.pathSegments)).toBe(true);
    expect(() => parsed.pathSegments.push('mutated')).toThrow(TypeError);
  });

  it('treats pull-request IDs as bounded opaque segments rather than numbers', () => {
    const descriptor = {
      kind: 'repository-pull-request',
      repositoryId: REPOSITORY_ID,
      pullRequestId: 'review α ? #7',
    };
    const hash = `#/repositories/${REPOSITORY_ID}/pull-requests/review%20%CE%B1%20%3F%20%237`;

    expect(format(descriptor)).toBe(hash);
    expect(parse(hash)).toEqual(descriptor);
    expect(format({
      ...descriptor,
      pullRequestId: 'x'.repeat(MAX_PULL_REQUEST_ID_LENGTH),
    })).toHaveLength(
      `#/repositories/${REPOSITORY_ID}/pull-requests/`.length
        + MAX_PULL_REQUEST_ID_LENGTH,
    );
  });

  it.each([
    ['plain path', '/groups'],
    ['fragment without slash', '#groups'],
    ['absolute URL', 'https://forge.example/app/index.html#/groups'],
    ['empty input', ''],
    ['query on collection', '#/groups?view=all'],
    ['query on detail', `#/groups/${GROUP_ID}?admin=true`],
    ['query on repository section', `#/repositories/${REPOSITORY_ID}/code?tab=tree`],
  ])('rejects non-hash input or query pollution: %s', (_name, hash) => {
    expect(() => parse(hash)).toThrow(RouteCodecError);
  });

  it.each([
    ['bare percent', `#/groups/${GROUP_ID.slice(0, -1)}%`],
    ['truncated UTF-8', `#/repositories/${REPOSITORY_ID}/pull-requests/%E2%82`],
    ['invalid UTF-8', `#/repositories/${REPOSITORY_ID}/pull-requests/%FF`],
    ['over-encoded static-safe character', `#/groups/%30${GROUP_ID.slice(1)}`],
  ])('rejects malformed or non-canonical percent encoding: %s', (_name, hash) => {
    expect(() => parse(hash)).toThrow(RouteCodecError);
  });

  it.each([
    ['trailing group segment', '#/groups/'],
    ['empty path component', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/src//main.js`],
    ['blank path component', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/%20`],
    ['blank pull-request ID', `#/repositories/${REPOSITORY_ID}/pull-requests/%20%20`],
    ['dot traversal', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/.`],
    ['dot-dot traversal', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/..`],
    ['encoded dot-dot traversal', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/%2E%2E`],
    ['encoded slash', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/etc%2Fpasswd`],
    ['encoded backslash', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}/..%5Csecret`],
  ])('rejects blank or traversal-capable segments: %s', (_name, hash) => {
    expect(() => parse(hash)).toThrow(RouteCodecError);
  });

  it.each([
    ['short group UUID', '#/groups/01234567-89ab-cdef-0123'],
    ['non-hex repository UUID', '#/repositories/11111111-2222-3333-4444-55555555555z/code'],
    ['short commit object ID', `#/repositories/${REPOSITORY_ID}/commits/abc123`],
    [
      'non-hex blob commit ID',
      `#/repositories/${REPOSITORY_ID}/blob/${'g'.repeat(40)}/README.md`,
    ],
  ])('rejects invalid stable identities: %s', (_name, hash) => {
    expect(() => parse(hash)).toThrow(RouteCodecError);
  });

  it.each([
    ['unknown root', '#/projects'],
    ['repository without section', `#/repositories/${REPOSITORY_ID}`],
    ['unknown repository section', `#/repositories/${REPOSITORY_ID}/issues`],
    ['extra group segment', `#/groups/${GROUP_ID}/repositories`],
    ['extra code segment', `#/repositories/${REPOSITORY_ID}/code/extra`],
    ['extra commit segment', `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/extra`],
    [
      'extra pull-request detail segment',
      `#/repositories/${REPOSITORY_ID}/pull-requests/change-42/extra`,
    ],
    ['blob without path', `#/repositories/${REPOSITORY_ID}/blob/${OBJECT_ID}`],
  ])('rejects unknown, incomplete, or extra route sections: %s', (_name, hash) => {
    expect(() => parse(hash)).toThrow(RouteCodecError);
  });

  it.each([
    ['null descriptor', null],
    ['unknown discriminant', { kind: 'repository-issues', repositoryId: REPOSITORY_ID }],
    ['invalid UUID', { kind: 'group', groupId: 'group-1' }],
    [
      'invalid object ID',
      { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: 'abc123' },
    ],
    [
      'path supplied as a string',
      {
        kind: 'repository-blob',
        repositoryId: REPOSITORY_ID,
        commitId: OBJECT_ID,
        pathSegments: 'src/main.js',
      },
    ],
    [
      'empty blob path',
      {
        kind: 'repository-blob',
        repositoryId: REPOSITORY_ID,
        commitId: OBJECT_ID,
        pathSegments: [],
      },
    ],
    [
      'path traversal component',
      {
        kind: 'repository-blob',
        repositoryId: REPOSITORY_ID,
        commitId: OBJECT_ID,
        pathSegments: ['src', '..', 'secret'],
      },
    ],
    [
      'overlong pull-request ID',
      {
        kind: 'repository-pull-request',
        repositoryId: REPOSITORY_ID,
        pullRequestId: 'x'.repeat(MAX_PULL_REQUEST_ID_LENGTH + 1),
      },
    ],
    [
      'fabricated display name',
      { kind: 'group', groupId: GROUP_ID, displayName: 'Engineering' },
    ],
  ])('strictly rejects an invalid descriptor: %s', (_name, descriptor) => {
    expect(() => format(descriptor)).toThrow(RouteCodecError);
  });

  it('runs in the Node test environment without browser globals', () => {
    expect(typeof window).toBe('undefined');
    expect(typeof document).toBe('undefined');
    expect(typeof location).toBe('undefined');

    expect(parse(format({ kind: 'groups' }))).toEqual({ kind: 'groups' });
  });
});
