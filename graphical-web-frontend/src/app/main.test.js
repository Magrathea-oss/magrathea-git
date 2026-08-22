import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const TEST_MEMORY_TOKEN = 'test-only-main-memory-token';
const LEGACY_EXCHANGE_PATH = '/_internal/local-credential-exchange';

function makeEl(tag) {
  return {
    tag,
    textContent: '',
    className: '',
    href: null,
    dataset: {},
    children: [],
    innerHTML: '',
    append(child) {
      if (typeof child === 'object') {
        this.children.push(child);
      } else if (typeof child === 'string') {
        this.textContent += child;
      }
    },
    setAttribute(name, value) {
      this[name] = String(value);
    },
    addEventListener() {},
  };
}

function stubDocument() {
  const regions = {
    '#app': makeEl('section'),
    '#breadcrumbs': makeEl('nav'),
    '#view-region': makeEl('section'),
    '.brand': makeEl('a'),
    '.global-navigation-link[href]': makeEl('a'),
  };
  vi.stubGlobal('document', {
    querySelector: (selector) => regions[selector] ?? null,
    createElement: (tag) => makeEl(tag),
  });
  return regions;
}

function stubWindow() {
  const handlers = {};
  vi.stubGlobal('window', {
    location: { origin: 'https://preview.magrathea.test' },
    addEventListener: (event, callback) => {
      handlers[event] = callback;
    },
  });
  return handlers;
}

function stubFetch() {
  const calls = [];
  vi.stubGlobal('fetch', vi.fn(async (path, init = {}) => {
    calls.push({ path, init });
    if (path === LEGACY_EXCHANGE_PATH) {
      return {
        ok: true,
        status: 200,
        json: async () => ({ access_token: 'legacy-exchanged-token', token_type: 'Bearer', expires_in: 900 }),
      };
    }
    if (path === '/api/groups') {
      return {
        ok: true,
        status: 200,
        json: async () => ({
          groups: [
            {
              slug: 'engineering',
              route: 'engineering',
              _links: { self: { href: '/api/groups/35d1e0ca-23bb-4add-aea8-3b5e62e2a35b' } },
            },
          ],
          _links: { self: { href: '/api/groups' } },
        }),
      };
    }
    throw new Error(`unexpected fetch: ${path}`);
  }));
  return calls;
}

function collectText(element) {
  let text = element.textContent || '';
  for (const child of element.children || []) {
    text += collectText(child);
  }
  return text;
}

describe('main.js live boot (REQ-WEB-020)', () => {
  beforeEach(() => {
    vi.resetModules();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('boots with a test-only memory token and sends it on the API request without credential exchange', async () => {
    const regions = stubDocument();
    const handlers = stubWindow();
    const calls = stubFetch();
    const { setToken } = await import('./auth.js');
    setToken(TEST_MEMORY_TOKEN);

    await import('./main.js');
    expect(handlers.DOMContentLoaded).toBeTypeOf('function');
    handlers.DOMContentLoaded();

    await vi.waitFor(() => {
      expect(collectText(regions['#view-region'])).toContain('engineering');
    });

    expect(regions['.brand'].href).toBe('#/groups');
    expect(regions['.global-navigation-link[href]'].href).toBe('#/groups');
    expect(calls.map(({ path, init }) => ({
      path,
      method: init.method ?? 'GET',
      authorization: new Headers(init.headers ?? {}).get('authorization'),
    }))).toEqual([
      {
        path: '/api/groups',
        method: 'GET',
        authorization: `Bearer ${TEST_MEMORY_TOKEN}`,
      },
    ]);
  });
});
