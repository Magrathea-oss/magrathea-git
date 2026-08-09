import { describe, it, expect, beforeEach } from 'vitest';
import { setToken, clearToken } from '../app/auth.js';
import { createHalClient } from '../app/hal-client.js';

// REQ-WEB-020 contract: protected requests send the memory-only token ONLY as
// an Authorization: Bearer header, and anonymous calls are refused.
describe('hal-client one-level navigation', () => {
  beforeEach(() => clearToken());

  it('refuses protected requests while signed out', async () => {
    const client = createHalClient(() => {
      throw new Error('must not be called');
    });
    await expect(client.fetchRootGroups()).rejects.toThrow('not signed in');
  });

  it('attaches the bearer token exclusively as an Authorization header', async () => {
    setToken('tok.123');
    const seen = [];
    const client = createHalClient(async (path, init) => {
      seen.push({ path, headers: init.headers });
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    });
    await client.fetchRootGroups();
    expect(seen).toHaveLength(1);
    expect(seen[0].headers.Authorization).toBe('Bearer tok.123');
    // No other credential carriers (cookie, query, body) are present.
    expect(Object.keys(seen[0].headers)).toEqual(['Authorization']);
  });
});
