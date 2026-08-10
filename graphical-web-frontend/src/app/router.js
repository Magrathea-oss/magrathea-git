// router.js — navigation for the Magrathea Git graphical-web preview.
//
// LIVE MODEL (backend):
//   GET /api/groups                        -> root listing { groups: [...], _links }
//   GET /api/groups/{groupId}              -> group detail { children: [...], _links }
//   GET /api/groups/{groupId}/repositories -> repositories listing { repositories: [...] }
//   GET /api/repositories/{repositoryId}   -> DENIED by the backend (403 READ_REPOSITORY),
//      so the preview renders repository info from the group listing instead.
function emptyRootRepresentation() {
  return { groups: [] };
}

function emptyGroupRepresentation(groupHref) {
  const representation = { children: [] };
  if (typeof groupHref === 'string' && groupHref.length > 0) {
    // Preserve the exact advertised relation for retry; never derive a route.
    representation._links = { self: { href: groupHref } };
  }
  return representation;
}

export function createRouter({ rootEl, halClient, render }) {
  let state = null;

  function navigate(nextState) {
    state = nextState;
    render(state);
  }

  async function fetchGroup(groupHref) {
    try {
      return { representation: await halClient.fetchHref(groupHref), offline: false };
    } catch {
      return { representation: emptyGroupRepresentation(groupHref), offline: true };
    }
  }

  async function fetchRoot() {
    try {
      return { representation: await halClient.fetchRoot(), offline: false };
    } catch {
      return { representation: emptyRootRepresentation(), offline: true };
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
      const retainedRoot = state?.kind === 'groups'
        && state.href == null
        && Array.isArray(state.representation?.groups)
        ? state.representation
        : emptyRootRepresentation();
      if (state !== null) {
        navigate({
          kind: 'groups',
          href: null,
          title: 'Groups',
          representation: retainedRoot,
          offline: false,
          loading: true,
          breadcrumbs: [],
        });
      }

      const { representation, offline } = await fetchRoot();
      navigate({
        kind: 'groups',
        href: null,
        title: 'Groups',
        representation,
        offline,
        loading: false,
        breadcrumbs: [],
      });
    },

    // Group: the live group detail carries subgroups inline (`children`);
    // repositories are a separate listing fetched alongside the group.
    async goGroup(groupHref, title, trail = []) {
      const sameGroup = state?.kind === 'groups' && state.href === groupHref;
      const pageTitle = title ?? (sameGroup ? state.title : null) ?? 'Group';
      const breadcrumbs = Array.isArray(trail) ? trail : [];
      const loadingState = {
        kind: 'groups',
        href: groupHref,
        title: pageTitle,
        representation: sameGroup
          ? state.representation
          : emptyGroupRepresentation(groupHref),
        offline: false,
        loading: true,
        breadcrumbs,
      };
      if (sameGroup && state.repositories != null) {
        loadingState.repositories = state.repositories;
      }
      if (state !== null) {
        navigate(loadingState);
      }

      const { representation: group, offline } = await fetchGroup(groupHref);
      const repos = await fetchReposOrNull(groupHref);
      navigate({
        kind: 'groups',
        href: groupHref,
        title: title ?? group?.slug ?? pageTitle,
        representation: group,
        repositories: repos,
        offline,
        loading: false,
        breadcrumbs,
      });
    },

    // Repository: the live backend denies repository detail (403), so the
    // preview renders the repository info already present in the listing.
    async goRepository(repository, title, trail = []) {
      navigate({
        kind: 'repositories',
        title: title ?? repository?.name ?? 'Repository',
        representation: repository,
        offline: false,
        loading: false,
        breadcrumbs: Array.isArray(trail) ? trail : [],
      });
    },
  };
}
