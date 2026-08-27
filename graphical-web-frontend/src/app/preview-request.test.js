import { afterEach, describe, expect, it, vi } from 'vitest';

const IDEMPOTENCY_KEY = '123e4567-e89b-42d3-a456-426614174000';

function response(body = {}) {
  return {
    ok: true,
    status: 200,
    json: async () => body,
  };
}

async function newPreviewRequest(fetchImpl) {
  const { createPreviewRequest } = await import('./preview-request.js');
  return createPreviewRequest({ fetch: fetchImpl });
}

describe('test-only no-login preview request boundary', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('removes an injected Authorization and preserves the HAL mutation request', async () => {
    const fetchImpl = vi.fn(async () => response({ name: 'road-runner' }));
    const request = await newPreviewRequest(fetchImpl);
    const body = '{"name":"road-runner"}';

    await request('/api/groups/1/repositories/create', {
      method: 'POST',
      headers: {
        Authorization: 'Bearer must-not-escape',
        'Content-Type': 'application/json',
        'Idempotency-Key': IDEMPOTENCY_KEY,
      },
      body,
      credentials: 'include',
    });

    expect(fetchImpl).toHaveBeenCalledTimes(1);
    const [path, init] = fetchImpl.mock.calls[0];
    const headers = new Headers(init.headers);
    expect({
      path,
      method: init.method,
      body: init.body,
      contentType: headers.get('content-type'),
      idempotencyKey: headers.get('idempotency-key'),
      authorization: headers.get('authorization'),
      credentials: init.credentials,
    }).toEqual({
      path: '/api/groups/1/repositories/create',
      method: 'POST',
      body,
      contentType: 'application/json',
      idempotencyKey: IDEMPOTENCY_KEY,
      authorization: null,
      credentials: 'omit',
    });
  });

  it.each([
    ['the internal adapter surface', '/_internal/local-credential-exchange'],
    ['a cross-origin API URL', 'https://untrusted.example/api/groups'],
    ['an absolute same-origin API URL', 'https://preview.magrathea.test/api/groups'],
    ['a non-API path', '/health'],
    ['a non-root-relative API path', 'api/groups'],
  ])('rejects %s before fetch', async (_label, path) => {
    const fetchImpl = vi.fn(async () => response());
    const request = await newPreviewRequest(fetchImpl);

    await expect(request(path)).rejects.toThrow();

    expect(fetchImpl).not.toHaveBeenCalled();
  });
});
