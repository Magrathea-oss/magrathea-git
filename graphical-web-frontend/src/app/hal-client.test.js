import { describe, it, expect, vi } from 'vitest';
import { createHalClient } from './hal-client.js';

describe('hal-client (REQ-WEB-020)', () => {
  it('sends the memory-only bearer as Authorization: Bearer', async () => {
    const calls = [];
    globalThis.fetch = vi.fn(async (href, init) => {
      calls.push({ href, auth: init?.headers?.['Authorization'] });
      return { ok: true, json: async () => ({ _links: {} }) };
    });
    const client = createHalClient({ getToken: () => 'mem-token' });
    await client.fetchHref('/api/v1/groups/1');
    expect(calls[0].auth).toBe('Bearer mem-token');
    expect(calls[0].href).toBe('/api/v1/groups/1');
  });
});
