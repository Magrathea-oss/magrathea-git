// router.js — navigation for the Magrathea Git graphical-web preview.
//
// LIVE MODEL (backend):
//   GET /api/groups                        -> root listing { groups: [...], _links }
//   GET /api/groups/{groupId}              -> group detail { children: [...], _links }
//   GET /api/groups/{groupId}/repositories -> repositories listing { repositories: [...] }
//   GET /api/repositories/{repositoryId}   -> DENIED by the backend (403 READ_REPOSITORY),
//      so the preview renders repository info from the group listing instead.
import { resolveSample } from './sample.js';

export function createRouter({ rootEl, halClient, render }) {
  let state = null;

  function navigate(nextState) {
    state = nextState;
    render(state);
  }

  async function fetchOrNull(href) {
    try {
      return { representation: await halClient.fetchHref(href), offline: false };
    } catch {
      return { representation: resolveSample(href), offline: true };
    }
  }

  async function fetchRootOrNull() {
    try {
      return { representation: await halClient.fetchRoot(), offline: false };
    } catch {
      return { representation: resolveSample('/sample/groups'), offline: true };
    }
  }

  async function fetchReposOrNull(groupHref) {
    try {
      return await halClient.fetchRepos(groupHref);
    } catch {
      return null;
    }
  }

  return {
    // Home: the live root listing carries the root groups inline (`groups`).
    async goHome() {
      const { representation, offline } = await fetchRootOrNull();
      navigate({
        kind: 'groups',
        title: 'Groups',
        representation,
        offline,
      });
    },

    // Group: the live group detail carries subgroups inline (`children`);
    // repositories are a separate listing fetched alongside the group.
    async goGroup(groupHref, title, trail = []) {
      const { representation: group, offline } = await fetchOrNull(groupHref);
      const repos = await fetchReposOrNull(groupHref);
      navigate({
        kind: 'groups',
        title: title ?? group?.slug ?? 'Group',
        representation: group,
        repositories: repos,
        offline,
        breadcrumbs: trail,
      });
    },

    // Repository: the live backend denies repository detail (403), so the
    // preview renders the repository info already present in the listing.
    async goRepository(repository, title, trail = []) {
      navigate({
        kind: 'repositories',
        title: title ?? repository?.name ?? 'Repository',
        representation: repository,
        breadcrumbs: trail,
      });
    },
  };
}
