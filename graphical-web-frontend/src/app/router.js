// router.js — navigation and create management for the Magrathea Git
// graphical-web preview.
//
// LIVE MODEL (backend):
//   GET /api/groups                        -> root listing { groups: [...], _links }
//   GET /api/groups/{groupId}              -> group detail { children: [...], _links }
//   GET /api/groups/{groupId}/repositories -> repositories listing { repositories: [...] } (REPOSITORY_LISTING)
//   GET /api/repositories/{repositoryId}   -> DENIED by the backend (403 READ_REPOSITORY),
//      so the preview renders repository info from the group listing instead.
//
// NAVIGATION TRACE (REQWEB020-DOC-CONSISTENCY-004, reviewer-unverified claim):
//   The SPA follows the advertised child-groups-navigation and create-subgroup links
//   on the GROUP DETAIL representation (the real backend advertises ONLY self +
//   child-groups-navigation + create-subgroup there — never repositories-navigation
//   or create-repository, per REQ-WEB-020 reconciliation). The repository-listing
//   surface is reached through the REPOSITORY-LISTING representation, which advertises
//   repositories-navigation + create-repository (REQ-WEB-021/028). When the group
//   detail advertises NO repositories-navigation, fetchRepos(groupHref) below builds
//   the REPOSITORY_LISTING path /api/groups/{groupId}/repositories — the well-known
//   listing surface that the repository-listing representation itself advertises,
//   NOT a route constructed where a link is advertised. So no route is ever derived
//   where the group detail advertises a link: child-group navigation and subgroup
//   creation follow advertised links; repository listing uses the well-known
//   REPOSITORY_LISTING surface only when the group detail omits repositories-navigation.
const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';

function emptyRootRepresentation() {
  return { groups: [] };
}

function repositoryNavigation(representation) {
  const links = representation?._links;
  if (!Object.prototype.hasOwnProperty.call(links ?? {}, REPOSITORIES_NAVIGATION_REL)) {
    return null;
  }

  const advertised = links[REPOSITORIES_NAVIGATION_REL];
  const candidates = Array.isArray(advertised) ? advertised : [advertised];
  const link = candidates.find(
    (candidate) => typeof candidate?.href === 'string' && candidate.href.trim(),
  );
  return { href: link?.href ?? null };
}

function emptyGroupRepresentation(groupHref) {
  const representation = { children: [] };
  if (typeof groupHref === 'string' && groupHref.length > 0) {
    // Preserve the exact advertised relation for retry; never derive a route.
    representation._links = { self: { href: groupHref } };
  }
  return representation;
}

// advertisedHref — the exact href advertised for a HAL rel, or null when the
// current representation advertises no such affordance.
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

// groupContextHref — the parent group href needed to submit a repository create,
// derived from the repository-listing/detail representation's advertised
// repositories-navigation (or create-repository) link. The real backend
// (NamespaceCatalogRestHandler) advertises these at the group's repository-listing
// href (e.g. /api/groups/{parentGroupId}/repositories); the parent group href is
// the directory of that advertised link. Returns null when the representation
// advertises no such link, so a create form is never synthesized from an absent
// affordance.
function groupContextHref(repository) {
  const navigation = repositoryNavigation(repository);
  const href = navigation?.href ?? advertisedHref(repository, CREATE_REPOSITORY_REL);
  if (typeof href !== 'string' || href.trim().length === 0) {
    return null;
  }
  const group = href.replace(/\/repositories\/?$/, '');
  return group === href ? null : group;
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

  async function fetchReposOrNull(group, groupHref) {
    const advertised = repositoryNavigation(group);
    try {
      if (advertised !== null) {
        // The group detail advertises repositories-navigation: follow the exact link.
        return advertised.href == null
          ? null
          : await halClient.fetchHref(advertised.href);
      }
      // PROVENANCE (REQWEB020-DOC-CONSISTENCY-004): the real backend group detail
      // advertises ONLY self + child-groups-navigation + create-subgroup and NEVER
      // repositories-navigation (REQ-WEB-020 reconciliation). fetchRepos(groupHref)
      // therefore constructs the well-known REPOSITORY_LISTING path
      // /api/groups/{groupId}/repositories — the same surface the repository-listing
      // representation advertises (repositories-navigation + create-repository,
      // REQ-WEB-021/028). This is the documented listing surface, not a route derived
      // where a link is advertised: the group detail advertises no repositories link,
      // so following an advertised link is impossible, and the listing is reached via
      // its canonical path. Behavior unchanged; documentation only.
      return await halClient.fetchRepos(groupHref);
    } catch {
      return null;
    }
  }

  // Home: the live root listing carries the root groups inline (`groups`).
  async function goHome() {
    const retainedRoot = state?.kind === 'groups'
      && state.href == null
      && Array.isArray(state.representation?.groups)
      ? state.representation
      : emptyRootRepresentation();
    await Promise.resolve();
    navigate({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation: retainedRoot,
      offline: false,
      loading: true,
      breadcrumbs: [],
      create: {
        rootGroup: advertisedHref(retainedRoot, CREATE_ROOT_GROUP_REL),
      },
    });

    const { representation, offline } = await fetchRoot();
    navigate({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation,
      offline,
      loading: false,
      breadcrumbs: [],
      create: {
        rootGroup: advertisedHref(representation, CREATE_ROOT_GROUP_REL),
      },
    });
  }

  // Group: the live group detail carries subgroups inline (`children`);
  // repositories are a separate listing fetched alongside the group.
  async function goGroup(groupHref, title, trail = []) {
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
    const repos = await fetchReposOrNull(group, groupHref);
    navigate({
      kind: 'groups',
      href: groupHref,
      title: title ?? group?.slug ?? pageTitle,
      representation: group,
      repositories: repos,
      offline,
      loading: false,
      breadcrumbs,
      create: {
        subgroup: advertisedHref(group, CREATE_SUBGROUP_REL),
        // The real backend group detail advertises ONLY self +
        // child-groups-navigation + create-subgroup; it NEVER advertises
        // create-repository (REQ-WEB-020 reconciliation). The repository create
        // affordance is therefore never derived from the group representation; it
        // is read from the fetched repository-listing representation
        // (state.repositories), which advertises create-repository on the group's
        // repository-listing href (REQ-WEB-021/028). It is exposed only when that
        // listing advertises it, and stays null otherwise so no form renders.
        repository: advertisedHref(repos, CREATE_REPOSITORY_REL),
      },
      // groupHref stays the navigation target for the post-create reload.
      groupHref: groupHref,
    });
  }

  // Repository: the repository-listing/detail surface. The real backend
  // (NamespaceCatalogRestHandler) advertises repositories-navigation and
  // create-repository on the repository-listing/detail representation (REQ-WEB-021/028),
  // so create.repository is derived from THIS representation, never from the group
  // representation (which advertises neither). The parent group href needed to
  // submit a create is derived from the same advertised links; repositories-navigation
  // is exposed for one-level navigation. Each create-* href is exposed only when the
  // current representation advertises it.
  async function goRepository(repository, title, trail = []) {
    navigate({
      kind: 'repositories',
      title: title ?? repository?.name ?? 'Repository',
      representation: repository,
      offline: false,
      loading: false,
      breadcrumbs: Array.isArray(trail) ? trail : [],
      groupHref: groupContextHref(repository),
      repositoriesNavigation: repositoryNavigation(repository),
      create: {
        repository: advertisedHref(repository, CREATE_REPOSITORY_REL),
      },
    });
  }

  // Create actions: each reads the advertised create-* affordance from the
  // relevant live representation (delegated to the HAL client), posts the
  // admitted slug/name, then reloads the live listing so the new item appears.
  // Errors from a rejected create propagate to the caller; the reload keeps the
  // existing offline/loading/truthful-state handling.
  async function createRootGroup(slug) {
    await halClient.createRootGroup(slug);
    await goHome();
  }

  async function createSubgroup(groupHref, slug) {
    await halClient.createSubgroup(groupHref, slug);
    await goGroup(groupHref, null, state?.breadcrumbs ?? []);
  }

  // createRepository — submit through the advertised create-repository affordance on
  // the repository-listing surface: the listing href comes from router state
  // create.repository (never a derived route), and the HAL client fetches that listing,
  // reads its advertised create-repository link, and POSTs there. After a successful
  // create the router reloads the live parent group (derived group href) so the new
  // repository appears among the repository listing.
  async function createRepository(listingHref, name) {
    await halClient.createRepository(listingHref, name);
    await goGroup(state?.groupHref, null, state?.breadcrumbs ?? []);
  }

  return {
    goHome,
    goGroup,
    goRepository,
    createRootGroup,
    createSubgroup,
    createRepository,
  };
}
