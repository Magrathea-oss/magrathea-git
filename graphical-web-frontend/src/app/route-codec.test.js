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

const DIRECTORY_CURSOR = 'v1-64-' + 'a'.repeat(64);

const CANONICAL_ROUTES = [
  ['captured commit graph', { kind: 'repository-revision-graph', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID },
    `#/repositories/${REPOSITORY_ID}/revision/${OBJECT_ID}/graph`],
  ['continued commit graph', { kind: 'repository-revision-graph', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    cursor: 'v1-32-' + 'c'.repeat(64) }, `#/repositories/${REPOSITORY_ID}/revision/${OBJECT_ID}/graph/after/v1-32-${'c'.repeat(64)}`],
  ['root directory continuation', { kind: 'repository-tree', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: [], cursor: DIRECTORY_CURSOR }, `#/repositories/${REPOSITORY_ID}/tree/${OBJECT_ID}#page=${DIRECTORY_CURSOR}`],
  ['nested directory continuation', { kind: 'repository-tree', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: ['src', 'api # è'], cursor: DIRECTORY_CURSOR },
    `#/repositories/${REPOSITORY_ID}/tree/${OBJECT_ID}/src/api%20%23%20%C3%A8#page=${DIRECTORY_CURSOR}`],
  ['nested Git directory', { kind: 'repository-tree', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: ['src', 'api # è'] }, `#/repositories/${REPOSITORY_ID}/tree/${OBJECT_ID}/src/api%20%23%20%C3%A8`],
  ['filtered commit history', { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    author: 'Ada', message: 'body/needle +?', since: '2024-02-29' },
  `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}/author/Ada/message/body%2Fneedle%20%2B%3F/since/2024-02-29`],
  ['literal path history', { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    traversal: 'first-parent', path: 'docs/pkg[1] café' },
  `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}/traversal/first-parent/path/docs%2Fpkg%5B1%5D%20caf%C3%A9`],
  ['literal changed text', { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    changedText: ' ' }, `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}/changedText/%20`],
  ['Git changed-lines pattern', { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    patchPattern: '^[A-Z][0-9]+ =' }, `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}/patchPattern/%5E%5BA-Z%5D%5B0-9%5D%2B%20%3D`],
  ['exact changed object', { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    changedObject: 'b'.repeat(40) }, `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}/changedObject/${'b'.repeat(40)}`],
  ['blame window', { kind: 'repository-blame', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    mode: 'all', start: 65, pathSegments: ['docs', 'old + new.txt'] },
  `#/repositories/${REPOSITORY_ID}/blame/${OBJECT_ID}/all/65/path/docs/old%20%2B%20new.txt`],
  ['traced blame window', { kind: 'repository-blame', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    mode: 'repository', start: 65, movement: 'trace', pathSegments: ['docs', 'original café.txt'] },
  `#/repositories/${REPOSITORY_ID}/blame/${OBJECT_ID}/repository/65/trace/path/docs/original%20caf%C3%A9.txt`],
  ['whitespace-insensitive traced blame window', { kind: 'repository-blame', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    mode: 'repository', start: 65, movement: 'trace', whitespace: 'ignore-all', pathSegments: ['docs', 'original café.txt'] },
  `#/repositories/${REPOSITORY_ID}/blame/${OBJECT_ID}/repository/65/trace/ignore-whitespace/path/docs/original%20caf%C3%A9.txt`],
  ['first-parent blame window with other attribution choices', { kind: 'repository-blame', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    mode: 'repository', start: 65, movement: 'trace', whitespace: 'ignore-all', traversal: 'first-parent',
    pathSegments: ['docs', 'original café.txt'] },
  `#/repositories/${REPOSITORY_ID}/blame/${OBJECT_ID}/repository/65/trace/ignore-whitespace/first-parent/path/docs/original%20caf%C3%A9.txt`],
  ['file history', { kind: 'repository-file-history', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: ['folder', 'a + b.md'] }, `#/repositories/${REPOSITORY_ID}/file-history/${OBJECT_ID}/path/folder/a%20%2B%20b.md`],
  ['filtered history continuation', { kind: 'repository-file-history', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: ['path'], since: '2024-02-29', until: '2025-01-01', cursor: 'v1-16-' + 'a'.repeat(64) },
  `#/repositories/${REPOSITORY_ID}/file-history/${OBJECT_ID}/since/2024-02-29/until/2025-01-01/cursor/v1-16-${'a'.repeat(64)}/path/path`],
  ['first-parent file history continuation', { kind: 'repository-file-history', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID,
    pathSegments: ['docs', 'design + notes.txt'], since: '2024-02-29', traversal: 'first-parent', cursor: 'v1-16-' + 'b'.repeat(64) },
  `#/repositories/${REPOSITORY_ID}/file-history/${OBJECT_ID}/since/2024-02-29/traversal/first-parent/cursor/v1-16-${'b'.repeat(64)}/path/docs/design%20%2B%20notes.txt`],
  ['file finder opened in a literal folder',
    { kind: 'repository-file-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID, path: 'docs/[notes] # ü' },
    `#/repositories/${REPOSITORY_ID}/file-search/${OBJECT_ID}/path/docs/%5Bnotes%5D%20%23%20%C3%BC`],
  ['submitted file finder in a literal folder',
    { kind: 'repository-file-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID, path: 'docs/[notes] # ü', term: '.TXT' },
    `#/repositories/${REPOSITORY_ID}/file-search/${OBJECT_ID}/q/.TXT/path/docs/%5Bnotes%5D%20%23%20%C3%BC`],
  ['later filename page with a literal folder and term',
    { kind: 'repository-file-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID, path: 'docs/[notes] # ü', term: 'report', page: 3 },
    `#/repositories/${REPOSITORY_ID}/file-search/${OBJECT_ID}/q/report/page/3/path/docs/%5Bnotes%5D%20%23%20%C3%BC`],
  ['whole-word code search in a literal directory',
    { kind: 'repository-code-search', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID, term: 'flag',
      match: 'whole-word', path: 'docs/[notes] # ü' },
    `#/repositories/${REPOSITORY_ID}/code-search/${OBJECT_ID}/q/flag/whole-word/path/docs/%5Bnotes%5D%20%23%20%C3%BC`],
  ['comparison form', { kind: 'repository-compare', repositoryId: REPOSITORY_ID }, `#/repositories/${REPOSITORY_ID}/compare`],
  ...['direct', 'merge-base'].map(method => [
    `pinned comparison ${method}`,
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/${method}`,
  ]),
  ['comparison commit continuation',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct', commitPage: 2 },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/page/2`],
  ['comparison file continuation',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct', filePage: 12 },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/files/12`],
  ['comparison with both page positions',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct', commitPage: 3, filePage: 128 },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/page/3/files/128`],
  ['comparison with copy detection and both page positions',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct',
      copies: 'detect', commitPage: 3, filePage: 128 },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/copies/page/3/files/128`],
  ['split comparison on the first page',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'merge-base',
      layout: 'split' },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/merge-base/layout/split`],
  ['split comparison with copy detection and both page positions',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct',
      copies: 'detect', commitPage: 3, filePage: 128, layout: 'split' },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/copies/page/3/files/128/layout/split`],
  ['scoped split comparison with all copy sources and a literal Unicode path',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct',
      copies: 'all', whitespace: 'ignore-all', commitPage: 3, filePage: 12, layout: 'split', path: 'path/layout/split/[literal] # ü.txt' },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/copies/all/ignore-whitespace/page/3/files/12/layout/split/path/path/layout/split/%5Bliteral%5D%20%23%20%C3%BC.txt`],
  ['expanded comparison context with two page positions and a path scope',
    { kind: 'repository-compare', repositoryId: REPOSITORY_ID, base: OBJECT_ID, head: 'a'.repeat(40), method: 'direct',
      copies: 'all', whitespace: 'ignore-all', context: 10, commitPage: 3, filePage: 12, layout: 'split', path: 'docs/api' },
    `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct/copies/all/ignore-whitespace/more-context/page/3/files/12/layout/split/path/docs/api`],
  ...['code', 'commits', 'authors', 'analytics'].map(section => [
    `pinned ${section}`,
    { kind: `repository-revision-${section}`, repositoryId: REPOSITORY_ID, commitId: OBJECT_ID },
    `#/repositories/${REPOSITORY_ID}/revision/${OBJECT_ID}/${section}`,
  ]),
  ['default Analytics', { kind: 'repository-analytics', repositoryId: REPOSITORY_ID }, `#/repositories/${REPOSITORY_ID}/analytics`],
  ['recent Activity', { kind: 'repository-activity', repositoryId: REPOSITORY_ID }, `#/repositories/${REPOSITORY_ID}/activity`],
  ['older Activity', { kind: 'repository-activity', repositoryId: REPOSITORY_ID, before: GROUP_ID },
    `#/repositories/${REPOSITORY_ID}/activity/before/${GROUP_ID}`],
  ['recent review Activity', { kind: 'repository-review-activity', repositoryId: REPOSITORY_ID },
    `#/repositories/${REPOSITORY_ID}/activity/reviews`],
  ['older review Activity', { kind: 'repository-review-activity', repositoryId: REPOSITORY_ID, before: 'o.NDI' },
    `#/repositories/${REPOSITORY_ID}/activity/reviews/before/o.NDI`],
  ...['x.NDI', 'm.NDI'].map(before => [
    `review Activity before ${before}`, { kind: 'repository-review-activity', repositoryId: REPOSITORY_ID, before },
    `#/repositories/${REPOSITORY_ID}/activity/reviews/before/${before}`,
  ]),
  ['comparison against a merge parent',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40) },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}`],
  ['whitespace view of the default commit comparison',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, whitespace: 'ignore-all' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/ignore-whitespace`],
  ['whitespace view against a selected merge parent',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40), whitespace: 'ignore-all' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}/ignore-whitespace`],
  ['page of root commit changes',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, filePage: 2 },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/files/2`],
  ['file page of a selected parent and whitespace view',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40), whitespace: 'ignore-all', filePage: 3 },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}/ignore-whitespace/files/3`],
  ['literal changed file filter including a slash and Git metacharacters',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40), whitespace: 'ignore-all', filePage: 3,
      fileFilter: 'docs/[1] café+.txt' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}/ignore-whitespace/files/3/match/docs%2F%5B1%5D%20caf%C3%A9%2B.txt`],
  ['changed-source copies at the first parent',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, copies: 'detect' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/copies`],
  ['all-source copies at a selected parent with a filtered file page',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40),
      copies: 'all', whitespace: 'ignore-all', filePage: 2, fileFilter: 'docs/' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}/copies/all/ignore-whitespace/files/2/match/docs%2F`],
  ['expanded Git context at a selected parent with other display options',
    { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: OBJECT_ID, parentId: 'a'.repeat(40),
      copies: 'all', whitespace: 'ignore-all', context: 10, filePage: 2, fileFilter: 'docs/' },
    `#/repositories/${REPOSITORY_ID}/commits/${OBJECT_ID}/parents/${'a'.repeat(40)}/copies/all/ignore-whitespace/more-context/files/2/match/docs%2F`],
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
  it('rejects noncanonical comparison pages', () => {
    const first = `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct`;
    for (const page of ['1', '0', '02', '65', '%32', '2/page/3']) {
      expect(() => parse(`${first}/page/${page}`)).toThrow(RouteCodecError);
    }
    for (const suffix of ['files/1', 'files/02', 'files/129', 'files/2/page/3', 'page/2//files/3', 'files/2/files/2']) {
      expect(() => parse(`${first}/${suffix}`)).toThrow(RouteCodecError);
    }
  });

  it('rejects noncanonical comparison layouts', () => {
    const form = `#/repositories/${REPOSITORY_ID}/compare`;
    const first = `${form}/${OBJECT_ID}/${'a'.repeat(40)}/direct`;
    expect(() => parse(`${form}/layout/split`)).toThrow(RouteCodecError);
    for (const suffix of ['layout/unified', 'layout/Split', 'layout/split/files/2', 'layout/split/layout/split', 'files/1/layout/split']) {
      expect(() => parse(`${first}/${suffix}`)).toThrow(RouteCodecError);
    }
  });

  it('rejects malformed comparison path selections', () => {
    const first = `#/repositories/${REPOSITORY_ID}/compare/${OBJECT_ID}/${'a'.repeat(40)}/direct`;
    for (const suffix of ['path', 'path/..', 'path/src%2Fname', 'path/src//name', 'path/%73rc', 'path/src%5Cname',
      `path/${encodeURIComponent('é'.repeat(513))}`]) {
      expect(() => parse(`${first}/${suffix}`)).toThrow(RouteCodecError);
    }
  });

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

describe('commit search query grammar', () => {
  const root = `#/repositories/${REPOSITORY_ID}/commit-search/${OBJECT_ID}`;
  it.each(['/cursor/bad', '/author/a/author/b', '/message/%FF', '/since/2025-02-29', '/author/%00',
    '/since/2025-01-02/until/2025-01-01', '/message/m/author/a', '/author/' + 'a'.repeat(129), '/regex/true'])(
    'rejects malformed or noncanonical search location %s', value => expect(() => parse(root + value)).toThrow(RouteCodecError));
});

describe('exact file line permalinks', () => {
  const blob = { kind: 'repository-blob', repositoryId: REPOSITORY_ID, commitId: OBJECT_ID, pathSegments: ['guide #L4?.js'] };
  const base = format(blob);

  it('preserves literal file-name characters independently of the line location', () => {
    expect(format({ ...blob, lineStart: 12 })).toBe(base + '#L12');
    expect(parse(base + '#L12-L24')).toEqual({ ...blob, lineStart: 12, lineEnd: 24 });
    expect(format(parse(base + '#L12-L24'))).toBe(base + '#L12-L24');
    expect(parse(base)).toEqual(blob);
  });

  it('rejects noncanonical, reversed, unsafe and ambiguous selections', () => {
    for (const tail of ['#L0', '#L02', '#L3-L3', '#L3-L2', '#L1-2', '#L1#L2', '#L9007199254740992', '#L3?x']) {
      expect(() => parse(base + tail)).toThrow(RouteCodecError);
    }
    for (const extra of [{ lineEnd: 2 }, { lineStart: -1 }, { lineStart: 8, lineEnd: 3 }, { lineStart: '2' }]) {
      expect(() => format({ ...blob, ...extra })).toThrow(RouteCodecError);
    }
  });
});

describe('commit-pinned directory locations', () => {
  const base = `#/repositories/${REPOSITORY_ID}/tree/${OBJECT_ID}`;
  it.each(['/', '/src/', '/.', '/%2E%2E', '/a%2Fb', '/src#L1', '/src?path=elsewhere'])(
    'rejects invalid or ambiguous directory suffix %s', suffix => expect(() => parse(base + suffix)).toThrow(RouteCodecError));
});
