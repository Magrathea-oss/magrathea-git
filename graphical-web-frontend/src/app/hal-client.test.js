import { afterEach, describe, expect, it, vi } from 'vitest';
import { createHalClient } from './hal-client.js';

const LEGACY_EXCHANGE_PATH = '/_internal/local-credential-exchange';
const FIRST_IDEMPOTENCY_KEY = '123e4567-e89b-42d3-a456-426614174000';
const SECOND_IDEMPOTENCY_KEY = '987f6543-e21b-42d3-a456-426614174999';
const CANONICAL_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

function response(body = { _links: {} }, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
  };
}

function authorization(init) {
  return new Headers(init?.headers ?? {}).get('authorization');
}

describe('hal-client browser security boundary (REQ-WEB-020)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('uses each caller-supplied memory token only as an Authorization bearer without credential exchange', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === LEGACY_EXCHANGE_PATH) {
        return response({ access_token: 'legacy-exchanged-token' });
      }
      return response();
    });
    vi.stubGlobal('fetch', fetchMock);

    let memoryToken = 'test-only-memory-token-one';
    const client = createHalClient({ getToken: () => memoryToken });

    await client.fetchRoot();
    memoryToken = 'test-only-memory-token-two';
    await client.fetchRoot();

    expect(calls.map(({ path, init }) => ({ path, authorization: authorization(init) }))).toEqual([
      { path: '/api/groups', authorization: 'Bearer test-only-memory-token-one' },
      { path: '/api/groups', authorization: 'Bearer test-only-memory-token-two' },
    ]);

    for (const [index, { path, init }] of calls.entries()) {
      const token = index === 0 ? 'test-only-memory-token-one' : 'test-only-memory-token-two';
      expect(path).not.toContain(token);
      expect(init.body).toBeUndefined();
      expect(init.credentials).toBeUndefined();
      expect(
        [...new Headers(init.headers ?? {}).entries()].filter(([, value]) => value.includes(token)),
      ).toEqual([['authorization', `Bearer ${token}`]]);
    }
  });

  it('uses an explicitly injected credential-free request transport without reading or adding a bearer', async () => {
    const getToken = vi.fn(() => null);
    const request = vi.fn(async () => response({ groups: [], _links: {} }));
    const client = createHalClient({ getToken, request });

    await expect(client.fetchRoot()).resolves.toEqual({ groups: [], _links: {} });

    expect(getToken).not.toHaveBeenCalled();
    expect(request).toHaveBeenCalledTimes(1);
    const [path, init] = request.mock.calls[0];
    expect({
      path,
      authorization: authorization(init),
      credentials: init?.credentials,
    }).toEqual({
      path: '/api/groups',
      authorization: null,
      credentials: undefined,
    });
  });

  it('refuses a protected request before network activity when the caller has no token', async () => {
    const fetchMock = vi.fn(async () => response());
    vi.stubGlobal('fetch', fetchMock);

    const client = createHalClient({ getToken: () => null });

    await expect(client.fetchRoot()).rejects.toThrow();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('does not exchange, cache, or silently refresh credentials after an unauthorized response', async () => {
    const getToken = vi.fn(() => 'test-only-memory-token');
    const fetchMock = vi.fn(async (path) => {
      if (path === LEGACY_EXCHANGE_PATH) {
        return response({ access_token: 'legacy-exchanged-token' });
      }
      return response({ title: 'Unauthorized' }, 401);
    });
    vi.stubGlobal('fetch', fetchMock);

    const client = createHalClient({ getToken });

    await expect(client.fetchRoot()).rejects.toThrow();
    expect({
      tokenReads: getToken.mock.calls.length,
      requests: fetchMock.mock.calls.map(([path, init]) => ({ path, authorization: authorization(init) })),
    }).toEqual({
      tokenReads: 1,
      requests: [{ path: '/api/groups', authorization: 'Bearer test-only-memory-token' }],
    });
  });

  it('follows same-origin HAL hrefs and rejects cross-origin hrefs before fetching them', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === LEGACY_EXCHANGE_PATH) {
        return response({ access_token: 'legacy-exchanged-token' });
      }
      return response({ children: [] });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });

    const client = createHalClient({ getToken: () => 'test-only-memory-token' });
    await client.fetchHref('https://preview.magrathea.test/api/groups/1');

    let crossOriginError;
    try {
      await client.fetchHref('https://untrusted.example/api/groups/2');
    } catch (error) {
      crossOriginError = error;
    }

    expect.soft(crossOriginError).toBeInstanceOf(Error);
    expect(calls.map(({ path }) => path)).toEqual(['/api/groups/1']);
  });
});

describe('hal-client create affordances (REQ-WEB-020)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('createRootGroup posts the admitted slug to the advertised create-root-group href', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === '/api/groups') {
        return response({
          groups: [],
          _links: { 'urn:magrathea-git:rel:create-root-group': { href: '/api/groups/create' } },
        });
      }
      return response({ slug: 'engineering', _links: {} });
    });
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const created = await client.createRootGroup('engineering');

    expect(created.slug).toBe('engineering');
    const [listingCall, createCall] = calls;
    expect(listingCall.path).toBe('/api/groups');
    expect(createCall.path).toBe('/api/groups/create');
    expect(createCall.init.method).toBe('POST');
    expect(new Headers(createCall.init.headers).get('content-type')).toContain('application/json');
    expect(JSON.parse(createCall.init.body)).toEqual({ slug: 'engineering' });
  });

  it('createSubgroup posts the admitted slug to the advertised create-subgroup href', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === '/api/groups/1') {
        return response({
          slug: 'engineering',
          children: [],
          _links: { 'urn:magrathea-git:rel:create-subgroup': { href: '/api/groups/1/children' } },
        });
      }
      return response({ slug: 'platform', _links: {} });
    });
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const created = await client.createSubgroup('/api/groups/1', 'platform');

    expect(created.slug).toBe('platform');
    const [groupCall, createCall] = calls;
    expect(groupCall.path).toBe('/api/groups/1');
    expect(createCall.path).toBe('/api/groups/1/children');
    expect(createCall.init.method).toBe('POST');
    expect(JSON.parse(createCall.init.body)).toEqual({ slug: 'platform' });
  });

  it('createRepository posts unchanged name-only JSON with one canonical idempotency key to the advertised href (REQ-WEB-022)', async () => {
    // The real backend advertises create-repository only on the repository-listing
    // surface. The client must follow that exact affordance while preserving the
    // REQ-WEB-020 bearer and JSON transport contract.
    const listingHref = '/api/groups/1/repositories';
    const createHref = '/api/groups/1/repositories/create';
    const calls = [];
    const randomUUID = vi.fn(() => FIRST_IDEMPOTENCY_KEY);
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === listingHref) {
        return response({
          repositories: [],
          _links: { 'urn:magrathea-git:rel:create-repository': { href: createHref } },
        });
      }
      return response({ name: 'road-runner', _links: {} });
    });
    vi.stubGlobal('crypto', { randomUUID });
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const created = await client.createRepository(listingHref, 'road-runner');

    expect(created.name).toBe('road-runner');
    const [listingCall, createCall] = calls;
    const createHeaders = new Headers(createCall.init.headers);
    expect({
      listingPath: listingCall.path,
      listingMethod: listingCall.init.method,
      createPath: createCall.path,
      createMethod: createCall.init.method,
      headerCount: [...createHeaders.entries()].length,
      authorization: createHeaders.get('authorization'),
      contentType: createHeaders.get('content-type'),
      idempotencyKey: createHeaders.get('idempotency-key'),
      idempotencyKeyIsCanonical: CANONICAL_UUID.test(createHeaders.get('idempotency-key') ?? ''),
      body: createCall.init.body,
      generatedKeyCount: randomUUID.mock.calls.length,
    }).toEqual({
      listingPath: listingHref,
      listingMethod: undefined,
      createPath: createHref,
      createMethod: 'POST',
      headerCount: 3,
      authorization: 'Bearer test-only-memory-token',
      contentType: 'application/json',
      idempotencyKey: FIRST_IDEMPOTENCY_KEY,
      idempotencyKeyIsCanonical: true,
      body: '{"name":"road-runner"}',
      generatedKeyCount: 1,
    });
  });

  it('reuses the pending idempotency key and byte-identical body after a lost repository POST response (REQ-WEB-022)', async () => {
    const listingHref = '/api/groups/1/repositories';
    const createHref = '/api/groups/1/repositories/create';
    const calls = [];
    const randomUUID = vi
      .fn()
      .mockReturnValueOnce(FIRST_IDEMPOTENCY_KEY)
      .mockReturnValueOnce(SECOND_IDEMPOTENCY_KEY);
    let postAttempt = 0;
    const fetchMock = vi.fn(async (path, init = {}) => {
      calls.push({ path, init });
      if (path === listingHref && init.method !== 'POST') {
        return response({
          repositories: [],
          _links: { 'urn:magrathea-git:rel:create-repository': { href: createHref } },
        });
      }
      if (path === createHref && init.method === 'POST') {
        postAttempt += 1;
        if (postAttempt === 1) {
          throw new TypeError('connection lost after repository POST dispatch');
        }
        return response({ name: 'road-runner', _links: {} });
      }
      throw new Error(`unexpected request: ${init.method ?? 'GET'} ${path}`);
    });
    vi.stubGlobal('crypto', { randomUUID });
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    await expect(client.createRepository(listingHref, 'road-runner')).rejects.toThrow(
      'connection lost after repository POST dispatch',
    );
    await expect(client.createRepository(listingHref, 'road-runner')).resolves.toMatchObject({
      name: 'road-runner',
    });

    const postCalls = calls.filter(({ path, init }) => path === createHref && init.method === 'POST');
    expect({
      postPaths: postCalls.map(({ path }) => path),
      bodies: postCalls.map(({ init }) => init.body),
      idempotencyKeys: postCalls.map(({ init }) => new Headers(init.headers).get('idempotency-key')),
      generatedKeyCount: randomUUID.mock.calls.length,
    }).toEqual({
      postPaths: [createHref, createHref],
      bodies: ['{"name":"road-runner"}', '{"name":"road-runner"}'],
      idempotencyKeys: [FIRST_IDEMPOTENCY_KEY, FIRST_IDEMPOTENCY_KEY],
      generatedKeyCount: 1,
    });
  });

  it('refuses to create a repository when the repository-listing advertises no create-repository affordance', async () => {
    const fetchMock = vi.fn(async (path) => response({ repositories: [], _links: {} }));
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    await expect(client.createRepository('/api/groups/1/repositories', 'road-runner')).rejects.toThrow();
    // Only the listing fetch happens; no POST is synthesized where no link is advertised.
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('refuses to create when the representation advertises no create affordance', async () => {
    const fetchMock = vi.fn(async (path) => response({ groups: [], _links: {} }));
    vi.stubGlobal('fetch', fetchMock);
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    await expect(client.createRootGroup('engineering')).rejects.toThrow();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('rejects a cross-origin create href before fetching it', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      if (path === '/api/groups') {
        return response({
          groups: [],
          _links: {
            'urn:magrathea-git:rel:create-root-group': { href: 'https://untrusted.example/api/groups/create' },
          },
        });
      }
      return response();
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    let error;
    try {
      await client.createRootGroup('engineering');
    } catch (e) {
      error = e;
    }
    expect.soft(error).toBeInstanceOf(Error);
    expect(calls).toEqual(['/api/groups']);
  });
});

describe('hal-client repository code-view surfaces (REQ-WEB-001)', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('fetchTree follows the advertised code-tree href with the documented path query (one level at a time)', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      return response({ entries: [{ path: 'src', kind: 'DIRECTORY' }], _links: {} });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const tree = await client.fetchTree('/api/repositories/1/tree', 'src/main');

    expect(tree.entries[0].kind).toBe('DIRECTORY');
    expect(calls).toEqual(['/api/repositories/1/tree?path=src%2Fmain']);
  });

  it('fetchCommits follows the advertised commits href', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      return response({ commits: [{ objectId: 'abc123', parents: [] }], _links: {} });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const history = await client.fetchCommits('/api/repositories/1/commits');

    expect(history.commits[0].objectId).toBe('abc123');
    expect(calls).toEqual(['/api/repositories/1/commits']);
  });

  it('fetchPullRequests follows the advertised pull-requests href to the open-PR listing (REQ-WEB-002)', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      return response({
        repositoryId: '11111111-2222-3333-4444-555555555555',
        canonicalPath: 'engineering/platform/road-runner',
        pullRequests: ['42'],
        _links: {},
      });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const listing = await client.fetchPullRequests(
      '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
    );

    expect(listing.repositoryId).toBe('11111111-2222-3333-4444-555555555555');
    expect(listing.pullRequests).toEqual(['42']);
    expect(calls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
    ]);
  });

  it('fetchPullRequest opens the PR detail from the advertised pull-requests listing href (REQ-WEB-002)', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      return response({
        repositoryId: '11111111-2222-3333-4444-555555555555',
        canonicalPath: 'engineering/platform/road-runner',
        pullRequestId: '42',
        sourceRef: 'feature/roadmap',
        targetRef: 'main',
        status: 'OPEN',
        title: 'Add roadmap',
        _links: {},
      });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const detail = await client.fetchPullRequest(
      '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
      '42',
    );

    expect(detail.pullRequestId).toBe('42');
    expect(detail.title).toBe('Add roadmap');
    expect(calls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests/42',
    ]);
  });

  it('fetchFile opens the documented blob surface with the captured commit id and path', async () => {
    const calls = [];
    const fetchMock = vi.fn(async (path) => {
      calls.push(path);
      return response({ path: 'src/main/App.java', content: '', _links: {} });
    });
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('window', { location: { origin: 'https://preview.magrathea.test' } });
    const client = createHalClient({ getToken: () => 'test-only-memory-token' });

    const file = await client.fetchFile(
      '11111111-2222-3333-4444-555555555555',
      'abc123',
      'src/main/App.java',
    );

    expect(file.path).toBe('src/main/App.java');
    expect(calls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555/file?commitId=abc123&path=src%2Fmain%2FApp.java',
    ]);
  });
});
