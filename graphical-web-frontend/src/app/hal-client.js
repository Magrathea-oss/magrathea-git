// hal-client.js — same-origin HAL requests authenticated by caller-owned
// process-memory bearer state (REQ-WEB-020).

export function createHalClient({ getToken }) {
  async function request(path, init = {}) {
    const token = getToken();
    if (typeof token !== 'string' || token.trim().length === 0) {
      throw new Error('a non-blank bearer token is required');
    }

    const headers = new Headers(init.headers ?? {});
    headers.set('Authorization', `Bearer ${token}`);
    return fetch(path, { ...init, headers });
  }

  async function readJson(response) {
    if (!response.ok) {
      throw new Error(`backend request failed (${response.status})`);
    }
    return response.json();
  }

  function toRelative(href) {
    if (typeof href !== 'string' || href.trim().length === 0) {
      throw new TypeError('HAL href must be a non-blank string');
    }

    const browserOrigin = typeof window !== 'undefined' && window.location?.origin;
    const base = new URL(browserOrigin || 'http://localhost');
    const target = new URL(href, base);
    if (target.origin !== base.origin) {
      throw new Error('cross-origin HAL href is not allowed');
    }
    return `${target.pathname}${target.search}`;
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

  // fetchRepos preserves the application's group-href fallback. Exact
  // repository links are followed through fetchHref without route synthesis.
  async function fetchRepos(groupHref) {
    const groupPath = toRelative(groupHref);
    const queryStart = groupPath.indexOf('?');
    const pathname = queryStart === -1 ? groupPath : groupPath.slice(0, queryStart);
    const search = queryStart === -1 ? '' : groupPath.slice(queryStart);
    const response = await request(`${pathname.replace(/\/$/, '')}/repositories${search}`);
    return readJson(response);
  }

  return { fetchRoot, fetchHref, fetchRepos };
}
