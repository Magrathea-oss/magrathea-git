import { afterEach, describe, expect, it, vi } from 'vitest';
import { createHalClient } from './hal-client.js';

const LEGACY_EXCHANGE_PATH = '/_internal/local-credential-exchange';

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
