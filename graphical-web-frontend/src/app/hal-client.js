// hal-client.js — fetch HAL representations from the live Magrathea Git
// backend through the Vite dev proxy.
//
// PREVIEW CREDENTIAL (dev-only): the login UI is excluded from this preview
// (REQ-WEB-020), so the SPA auto-authenticates with the preview admin
// credential created for the local backend. Never use this in production.
const PREVIEW_USERNAME = 'admin';
const PREVIEW_SECRET = 'preview-admin-secret';
const CREDENTIAL_EXCHANGE_PATH = '/_internal/local-credential-exchange';

export function createHalClient({ getToken }) {
  let bearerToken = null;
  let tokenPromise = null;

  // exchangeCredentials — POST the credential-exchange route, keep the bearer.
  async function exchangeCredentials() {
    const response = await fetch(CREDENTIAL_EXCHANGE_PATH, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        username: PREVIEW_USERNAME,
        secret: PREVIEW_SECRET,
      }),
    });
    if (!response.ok) {
      throw new Error(`credential exchange failed (${response.status})`);
    }
    const body = await response.json();
    if (!body?.access_token || typeof body.access_token !== 'string') {
      throw new Error('credential exchange did not return an access token');
    }
    return body.access_token;
  }

  async function ensureToken() {
    if (bearerToken) {
      return bearerToken;
    }
    if (!tokenPromise) {
      tokenPromise = exchangeCredentials().then((token) => {
        bearerToken = token;
        return token;
      }).finally(() => {
        tokenPromise = null;
      });
    }
    return tokenPromise;
  }

  // request — same-origin fetch with the preview bearer; on 401 the client
  // re-authenticates once and retries (tokens expire after 900s).
  async function request(path, init = {}) {
    const token = await ensureToken();
    const headers = { ...(init.headers ?? {}), Authorization: `Bearer ${token}` };
    const response = await fetch(path, { ...init, headers });
    if (response.status === 401) {
      bearerToken = null;
      const fresh = await ensureToken();
      const retry = await fetch(path, {
        ...init,
        headers: { ...headers, Authorization: `Bearer ${fresh}` },
      });
      return retry;
    }
    return response;
  }

  async function readJson(response) {
    if (!response.ok) {
      throw new Error(`backend request failed (${response.status})`);
    }
    return response.json();
  }

  // toRelative — the live backend emits absolute hrefs
  // (http://127.0.0.1:8081/api/...); the preview fetches them through the Vite
  // proxy, so the origin is stripped and the path is requested same-origin.
  function toRelative(href) {
    if (typeof href !== 'string') {
      return href;
    }
    try {
      const base = (typeof window !== 'undefined' && window.location?.origin) || 'http://localhost';
      return new URL(href, base).pathname;
    } catch {
      return href;
    }
  }

  // fetchRoot — the root group listing (GET /api/groups).
  async function fetchRoot() {
    const response = await request('/api/groups');
    return readJson(response);
  }

  // fetchHref — a HAL href (group detail, child-groups listing, ...).
  async function fetchHref(href) {
    const response = await request(toRelative(href));
    return readJson(response);
  }

  // fetchRepos — the repositories listing for a group
  // (GET /api/groups/{groupId}/repositories).
  async function fetchRepos(groupHref) {
    const response = await request(`${toRelative(groupHref)}/repositories`);
    return readJson(response);
  }

  return { fetchRoot, fetchHref, fetchRepos };
}
