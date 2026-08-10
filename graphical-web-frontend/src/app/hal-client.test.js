import { describe, it, expect, beforeEach, vi } from 'vitest';
import { createHalClient } from './hal-client.js';

describe('hal-client live backend (REQ-WEB-020)', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('performs the credential exchange and sends the bearer on API fetches', async () => {
    const calls = [];
    globalThis.fetch = vi.fn(async (path, init) => {
      calls.push({ path, auth: init?.headers?.['Authorization'] });
      if (path === '/_internal/local-credential-exchange') {
        return { ok: true, json: async () => ({ access_token: 'tok', token_type: 'Bearer', expires_in: 900 }) };
      }
      return { ok: true, json: async () => ({ _links: {} }) };
    });

    const client = createHalClient({ getToken: () => null });
    await client.fetchRoot();

    expect(calls.length).toBe(2);
    expect(calls[0].path).toBe('/_internal/local-credential-exchange');
    expect(calls[0].auth).toBeUndefined();
    expect(calls[1].path).toBe('/api/groups');
    expect(calls[1].auth).toBe('Bearer tok');
  });

  it('normalizes an absolute HAL href to a same-origin path', async () => {
    const paths = [];
    globalThis.fetch = vi.fn(async (path, init) => {
      paths.push(path);
      if (path === '/_internal/local-credential-exchange') {
        return { ok: true, json: async () => ({ access_token: 'tok', token_type: 'Bearer', expires_in: 900 }) };
      }
      return { ok: true, json: async () => ({ children: [] }) };
    });

    const client = createHalClient({ getToken: () => null });
    await client.fetchHref('http://127.0.0.1:8081/api/groups/1');
    expect(paths).toContain('/api/groups/1');
  });
});
