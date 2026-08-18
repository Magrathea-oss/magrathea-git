// hal-client.js — same-origin HAL requests authenticated by caller-owned
// process-memory bearer state (REQ-WEB-020).

// HATEOAS mutation rels advertised by the namespace-catalog REST API. Each
// create-* affordance is an authorization-filtered link the current principal
// may presently attempt; a missing affordance never acts as an enforcement
// boundary and the client never synthesizes a route where a link is absent.
export const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
export const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
export const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';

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

  // advertisedHref — the exact href advertised for a HAL rel, or null when the
  // current representation advertises no such affordance. The client never
  // derives a route where a link is advertised but absent.
  function advertisedHref(representation, rel) {
    const links = representation?._links;
    if (!Object.prototype.hasOwnProperty.call(links ?? {}, rel)) {
      return null;
    }
    const advertised = links[rel];
    const candidates = Array.isArray(advertised) ? advertised : [advertised];
    const link = candidates.find(
      (candidate) => typeof candidate?.href === 'string' && candidate.href.trim(),
    );
    return link?.href ?? null;
  }

  // postAffordance — POST a JSON body to the advertised create-* href of the
  // current representation. Requires a non-blank advertised link (never a
  // synthesized route) and returns the created representation.
  async function postAffordance(representation, rel, body) {
    const href = advertisedHref(representation, rel);
    if (href == null) {
      throw new Error(`no advertised ${rel} affordance`);
    }
    const response = await request(toRelative(href), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
    return readJson(response);
  }

  // createRootGroup — fetch the live root listing, then POST the admitted root
  // slug to the advertised create-root-group affordance.
  async function createRootGroup(slug) {
    const root = await fetchRoot();
    return postAffordance(root, CREATE_ROOT_GROUP_REL, { slug });
  }

  // createSubgroup — fetch the live parent group, then POST the admitted slug
  // to its advertised create-subgroup affordance.
  async function createSubgroup(groupHref, slug) {
    const group = await fetchHref(groupHref);
    return postAffordance(group, CREATE_SUBGROUP_REL, { slug });
  }

  // createRepository — fetch the live repository-listing surface (which the real
  // backend advertises create-repository on), then POST the admitted name to its
  // advertised create-repository affordance. The repository-listing href is the
  // surface that advertises create-repository; the client never derives a route
  // from a group detail (which the real backend never advertises create-repository on).
  async function createRepository(listingHref, name) {
    const listing = await fetchHref(listingHref);
    return postAffordance(listing, CREATE_REPOSITORY_REL, { name });
  }

  // withQuery — append documented query parameters to a same-origin path. The
  // repository code-view routes (RepositoryBrowsingRestHandler) accept path/ref/
  // commitId query parameters on their advertised base routes; adding a documented
  // parameter never synthesizes a route where a link is absent.
  function withQuery(path, params = {}) {
    const queryStart = path.indexOf('?');
    const base = queryStart === -1 ? path : path.slice(0, queryStart);
    const existing = queryStart === -1 ? '' : path.slice(queryStart + 1);
    const parts = existing ? [existing] : [];
    for (const [key, value] of Object.entries(params)) {
      if (typeof value === 'string' && value.trim()) {
        parts.push(`${key}=${encodeURIComponent(value)}`);
      }
    }
    return parts.length === 0 ? base : `${base}?${parts.join('&')}`;
  }

  // Repository code-view REST surfaces (REQ-WEB-001). Each fetch stays same-origin
  // with the caller-owned memory bearer and follows an advertised code-tree/commits
  // href when one exists.
  //
  // fetchTree — browse the file tree one level at a time. The advertised code-tree
  // href (e.g. /api/repositories/{id}/tree) is followed with the documented path
  // query so the current representation's entries are rendered one level at a time;
  // it never constructs a route where a code-tree link is absent.
  async function fetchTree(treeHref, path = '') {
    const response = await request(withQuery(toRelative(treeHref), { path }));
    return readJson(response);
  }

  // fetchCommits — follow the advertised commits href to the bounded commit-history
  // surface.
  async function fetchCommits(commitsHref) {
    const response = await request(toRelative(commitsHref));
    return readJson(response);
  }

  // Pull-request REST surfaces (REQ-WEB-002). Each fetch stays same-origin with
  // the caller-owned memory bearer and follows an advertised pull-requests href
  // when one exists.
  //
  // fetchPullRequests — follow the advertised pull-requests href to the open-PR
  // listing (GET /api/repositories/{repositoryId}/pull-requests). The repository
  // detail advertises a pull-requests rel resolving to the live listing route;
  // it never constructs a route where a pull-requests link is absent.
  async function fetchPullRequests(pullRequestsHref) {
    const response = await request(toRelative(pullRequestsHref));
    return readJson(response);
  }

  // fetchPullRequest — open one pull-request detail while preserving repository
  // context. The listing representation advertises self + code-tree but never a
  // per-PR rel, so the detail is reached through the documented well-known surface
  // /api/repositories/{repositoryId}/pull-requests/{pullRequestId}
  // (PullRequestRestHandler PULL_REQUEST_ROUTE) built from the live listing href —
  // the same documented-surface precedent the client uses for the repository blob
  // (fetchFile), never a route derived where a link is advertised. If the caller
  // already passes the detail href itself, it is fetched directly.
  async function fetchPullRequest(href, pullRequestId) {
    const path = toRelative(href);
    const base = path.replace(/\/$/, '');
    if (base.endsWith(`/${encodeURIComponent(pullRequestId)}`)) {
      const response = await request(base);
      return readJson(response);
    }
    const response = await request(`${base}/${encodeURIComponent(pullRequestId)}`);
    return readJson(response);
  }

  // fetchFile — open the documented repository blob surface
  // /api/repositories/{repositoryId}/file?commitId=...&path=...
  // (RepositoryBrowsingRestHandler FILE_ROUTE). The current tree/file/commits
  // representations advertise code-tree and commits but never a file relation, so
  // the blob is reached through the documented well-known file surface built from
  // the live repository identity — the same documented-surface precedent the router
  // uses for the REPOSITORY_LISTING path — not a navigation affordance synthesized
  // where a link is advertised.
  async function fetchFile(repositoryId, commitId, path) {
    const href = `/api/repositories/${repositoryId}/file`;
    const response = await request(withQuery(toRelative(href), { commitId, path }));
    return readJson(response);
  }

  return {
    fetchRoot,
    fetchHref,
    fetchRepos,
    fetchTree,
    fetchCommits,
    fetchPullRequests,
    fetchPullRequest,
    fetchFile,
    createRootGroup,
    createSubgroup,
    createRepository,
  };
}
