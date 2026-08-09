// One-level HAL navigation client for the graphical-web SPA (REQ-WEB-020).
//
// The namespace REST API exposes HAL `_links`; this client fetches ONE level
// at a time (immediate children only) and never walks a recursive group tree.
// Every protected request sends the memory-only bearer token exclusively as
// an `Authorization: Bearer <token>` credential.

import { getToken, isAuthenticated } from './auth.js';

export function createHalClient(fetchImpl = globalThis.fetch) {
  return {
    // TODO(core-coder): implement fetchGroup(path, { signal }) — GET a group
    // representation and return { id, slug, canonicalRoute, _links, children }.
    async fetchGroup(path, _opts) {
      return request(fetchImpl, path);
    },

    // TODO(core-coder): implement fetchRootGroups() — GET the root group
    // listing and return the immediate child groups of the installation root.
    async fetchRootGroups() {
      return request(fetchImpl, '/api/v1/groups');
    },

    // TODO(core-coder): implement fetchRepositories(groupId) — GET the
    // immediate repositories of a single group (REQ-WEB-021 style listing).
    async fetchRepositories(groupId) {
      return request(fetchImpl, `/api/v1/groups/${groupId}/repositories`);
    },
  };
}

// Structural contract: attach the memory-only bearer ONLY as an
// Authorization header; reject anonymous calls so nothing leaks a stale token.
async function request(fetchImpl, path, init = {}) {
  if (!isAuthenticated()) {
    throw new Error('graphical-web: not signed in; protected request refused');
  }
  const headers = {
    ...(init.headers ?? {}),
    Authorization: `Bearer ${getToken()}`,
  };
  const response = await fetchImpl(path, { ...init, headers });
  if (!response.ok) {
    const detail = await response.text().catch(() => '');
    throw new Error(`graphical-web: ${path} -> ${response.status} ${detail}`);
  }
  return response.json();
}
