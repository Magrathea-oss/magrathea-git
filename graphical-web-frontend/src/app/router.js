import { selectProjectDescriptionCandidate } from './repository-code-overview.js';

// router.js — race-safe navigation and create management for the Magrathea Git
// graphical-web preview. Every network destination comes from a live HAL
// affordance or an already documented repository/group endpoint owned by the HAL
// client. Repository state is accepted only for the page request and stable
// repository identity that initiated it.

const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

function nonBlankString(value) {
  if (typeof value !== 'string') return null;
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function emptyRootRepresentation() {
  return { groups: [] };
}

function emptyGroupRepresentation(groupHref) {
  const representation = { children: [] };
  if (nonBlankString(groupHref) != null) {
    representation._links = { self: { href: groupHref } };
  }
  return representation;
}

// advertisedHref — the exact href advertised for a HAL rel, or null when the
// current representation advertises no usable affordance.
function advertisedHref(representation, rel) {
  const links = representation?._links;
  if (!Object.prototype.hasOwnProperty.call(links ?? {}, rel)) return null;
  const advertised = links[rel];
  const candidates = Array.isArray(advertised) ? advertised : [advertised];
  const link = candidates.find((candidate) => nonBlankString(candidate?.href) != null);
  return link?.href ?? null;
}

function repositoryNavigation(representation) {
  const links = representation?._links;
  if (!Object.prototype.hasOwnProperty.call(links ?? {}, REPOSITORIES_NAVIGATION_REL)) {
    return null;
  }
  return {
    href: advertisedHref(representation, REPOSITORIES_NAVIGATION_REL),
  };
}

// The repository-listing representation advertises a canonical
// /groups/{id}/repositories surface. Its parent is the group context used only
// for returning to that live group after repository creation.
function groupContextHref(repository) {
  const href = repositoryNavigation(repository)?.href
    ?? advertisedHref(repository, CREATE_REPOSITORY_REL);
  if (nonBlankString(href) == null) return null;
  const group = href.replace(/\/repositories\/?$/, '');
  return group === href ? null : group;
}

function repositoryIdentity(repository) {
  const repositoryId = nonBlankString(repository?.repositoryId);
  const selfHref = advertisedHref(repository, 'self');
  if (repositoryId == null && selfHref == null) return null;
  return { repositoryId, selfHref };
}

function sameRepositoryIdentity(repository, expected) {
  if (expected == null) return true;
  const current = repositoryIdentity(repository);
  if (current == null) return false;
  if (expected.repositoryId != null) {
    return current.repositoryId === expected.repositoryId;
  }
  return expected.selfHref != null && current.selfHref === expected.selfHref;
}

function fetchedDetailMatchesSelection(selected, fetched) {
  const selectedIdentity = repositoryIdentity(selected);
  if (selectedIdentity == null) return false;
  const fetchedIdentity = repositoryIdentity(fetched);
  if (fetchedIdentity == null) return false;
  if (selectedIdentity.repositoryId != null) {
    return fetchedIdentity.repositoryId === selectedIdentity.repositoryId;
  }
  return selectedIdentity.selfHref === fetchedIdentity.selfHref;
}

function treeCommitId(tree) {
  return nonBlankString(tree?.commitId) ?? nonBlankString(tree?.capturedTip);
}

function resultFromFailure() {
  return { representation: null, offline: true };
}

function relationWithFallback(primary, fallback, rel) {
  return advertisedHref(primary, rel) ?? advertisedHref(fallback, rel);
}

export function createRouter({ rootEl, halClient, render }) {
  // rootEl remains part of the application composition contract even though the
  // router delegates all DOM writes to render.
  void rootEl;

  let state = null;
  let pageSequence = 0;
  let activePageToken = 0;
  let treeSequence = 0;
  let commitsSequence = 0;
  let descriptionSequence = 0;
  let blobSequence = 0;
  let pullRequestsSequence = 0;
  let pullRequestDetailSequence = 0;

  function navigate(nextState) {
    state = nextState;
    render(state);
  }

  function beginPageNavigation() {
    activePageToken = ++pageSequence;
    treeSequence += 1;
    commitsSequence += 1;
    descriptionSequence += 1;
    blobSequence += 1;
    pullRequestsSequence += 1;
    pullRequestDetailSequence += 1;
    return activePageToken;
  }

  function pageIsCurrent(pageToken) {
    return pageToken === activePageToken;
  }

  function repositoryPageIsCurrent(pageToken, identity) {
    return pageIsCurrent(pageToken)
      && state?.kind === 'repositories'
      && sameRepositoryIdentity(state.representation, identity);
  }

  function updateRepositoryState(pageToken, identity, update) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return false;
    navigate(update(state));
    return true;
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
        return advertised.href == null ? null : await halClient.fetchHref(advertised.href);
      }
      // The backend group detail intentionally omits repository navigation; the
      // HAL client owns the documented repository-listing fallback.
      return await halClient.fetchRepos(groupHref);
    } catch {
      return null;
    }
  }

  function repositoryState({ repository, fallback, title, trail, loading }) {
    const resolved = repository ?? fallback ?? {};
    return {
      kind: 'repositories',
      title: title ?? resolved?.name ?? fallback?.name ?? 'Repository',
      representation: resolved,
      offline: false,
      loading,
      breadcrumbs: Array.isArray(trail) ? trail : [],
      groupHref: groupContextHref(resolved) ?? groupContextHref(fallback),
      repositoriesNavigation: repositoryNavigation(resolved)
        ?? repositoryNavigation(fallback),
      create: {
        repository: relationWithFallback(resolved, fallback, CREATE_REPOSITORY_REL),
      },
      code: {
        tree: relationWithFallback(resolved, fallback, CODE_TREE_REL),
        commits: relationWithFallback(resolved, fallback, COMMITS_REL),
        pullRequests: relationWithFallback(resolved, fallback, PULL_REQUESTS_REL),
      },
      section: 'code',
    };
  }

  // Home: render retained context immediately, then accept only the response for
  // this navigation request.
  async function goHome() {
    const pageToken = beginPageNavigation();
    const retainedRoot = state?.kind === 'groups'
      && state.href == null
      && Array.isArray(state.representation?.groups)
      ? state.representation
      : emptyRootRepresentation();
    navigate({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation: retainedRoot,
      offline: false,
      loading: true,
      breadcrumbs: [],
      create: { rootGroup: advertisedHref(retainedRoot, CREATE_ROOT_GROUP_REL) },
    });

    const { representation, offline } = await fetchRoot();
    if (!pageIsCurrent(pageToken)) return;
    navigate({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation,
      offline,
      loading: false,
      breadcrumbs: [],
      create: { rootGroup: advertisedHref(representation, CREATE_ROOT_GROUP_REL) },
    });
  }

  // Group: load immediate child groups and the corresponding repository listing.
  async function goGroup(groupHref, title, trail = []) {
    const sameGroup = state?.kind === 'groups' && state.href === groupHref;
    const retained = sameGroup ? state : null;
    const pageToken = beginPageNavigation();
    const pageTitle = title ?? retained?.title ?? 'Group';
    const breadcrumbs = Array.isArray(trail) ? trail : [];
    const loadingState = {
      kind: 'groups',
      href: groupHref,
      title: pageTitle,
      representation: retained?.representation ?? emptyGroupRepresentation(groupHref),
      offline: false,
      loading: true,
      breadcrumbs,
    };
    if (retained?.repositories != null) loadingState.repositories = retained.repositories;
    navigate(loadingState);

    const { representation: group, offline } = await fetchGroup(groupHref);
    if (!pageIsCurrent(pageToken)) return;
    const repos = await fetchReposOrNull(group, groupHref);
    if (!pageIsCurrent(pageToken)) return;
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
        repository: advertisedHref(repos, CREATE_REPOSITORY_REL),
      },
      groupHref,
    });
  }

  async function fetchTreeResult(href, path) {
    if (nonBlankString(href) == null || typeof halClient?.fetchTree !== 'function') {
      return resultFromFailure();
    }
    try {
      return {
        representation: await halClient.fetchTree(href, path),
        offline: false,
      };
    } catch {
      return resultFromFailure();
    }
  }

  async function fetchCommitsResult(href) {
    if (nonBlankString(href) == null || typeof halClient?.fetchCommits !== 'function') {
      return resultFromFailure();
    }
    try {
      return {
        representation: await halClient.fetchCommits(href),
        offline: false,
      };
    } catch {
      return resultFromFailure();
    }
  }

  function descriptionRequestStillCurrent(pageToken, identity, requestId, request) {
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== descriptionSequence) return false;
    const currentRoot = state?.rootTree?.representation;
    const candidate = selectProjectDescriptionCandidate(currentRoot);
    return state?.representation?.repositoryId === request.repositoryId
      && treeCommitId(currentRoot) === request.commitId
      && candidate?.path === request.path;
  }

  async function loadProjectDescription(pageToken, identity, rootTree) {
    const candidate = selectProjectDescriptionCandidate(rootTree);
    if (candidate == null) {
      updateRepositoryState(pageToken, identity, (current) => ({
        ...current,
        projectDescription: null,
      }));
      return;
    }

    const repositoryId = nonBlankString(state?.representation?.repositoryId);
    const commitId = treeCommitId(rootTree);
    const request = {
      repositoryId,
      commitId,
      path: candidate.path,
    };
    const requestId = ++descriptionSequence;
    const canFetch = repositoryId != null
      && commitId != null
      && typeof halClient?.fetchFile === 'function';
    updateRepositoryState(pageToken, identity, (current) => ({
      ...current,
      projectDescription: {
        representation: undefined,
        offline: !canFetch,
        loading: canFetch,
        request,
      },
    }));
    if (!canFetch) return;

    let representation;
    let offline = false;
    try {
      representation = await halClient.fetchFile(repositoryId, commitId, candidate.path);
    } catch {
      representation = null;
      offline = true;
    }
    if (!descriptionRequestStillCurrent(pageToken, identity, requestId, request)) return;
    navigate({
      ...state,
      projectDescription: {
        representation,
        offline,
        loading: false,
        request,
      },
    });
  }

  // The default Code surface loads the root tree and bounded commit history in
  // parallel. Only after both requests settle is a deterministic root README or
  // project.md candidate fetched through the real file endpoint.
  async function loadDefaultRepositoryCode(pageToken, identity) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const treeHref = state?.code?.tree;
    const commitsHref = state?.code?.commits;
    const treeRequestId = ++treeSequence;
    const commitsRequestId = ++commitsSequence;
    descriptionSequence += 1;
    blobSequence += 1;

    navigate({
      ...state,
      tree: {
        representation: null,
        offline: false,
        loading: nonBlankString(treeHref) != null,
      },
      rootTree: {
        representation: null,
        offline: false,
        loading: nonBlankString(treeHref) != null,
      },
      commits: {
        representation: null,
        offline: false,
        loading: nonBlankString(commitsHref) != null,
      },
      projectDescription: null,
      blob: undefined,
    });

    const [treeResult, commitsResult] = await Promise.all([
      fetchTreeResult(treeHref, ''),
      fetchCommitsResult(commitsHref),
    ]);

    const treeCurrent = repositoryPageIsCurrent(pageToken, identity)
      && treeRequestId === treeSequence
      && state?.code?.tree === treeHref;
    if (treeCurrent) {
      navigate({
        ...state,
        tree: { ...treeResult, loading: false },
        rootTree: { ...treeResult, loading: false },
      });
    }

    const commitsCurrent = repositoryPageIsCurrent(pageToken, identity)
      && commitsRequestId === commitsSequence
      && state?.code?.commits === commitsHref;
    if (commitsCurrent) {
      navigate({
        ...state,
        commits: { ...commitsResult, loading: false },
      });
    }

    if (treeCurrent && treeResult.representation != null) {
      await loadProjectDescription(pageToken, identity, treeResult.representation);
    }
  }

  // Repository: resolve the selected summary through its advertised self link,
  // reject identity drift, then build the root Code overview.
  async function goRepository(repository, title, trail = []) {
    const pageToken = beginPageNavigation();
    const selectedIdentity = repositoryIdentity(repository);
    const selfHref = advertisedHref(repository, 'self');
    const summary = repositoryState({
      repository,
      fallback: repository,
      title,
      trail,
      loading: selfHref != null,
    });
    navigate(summary);

    if (selfHref == null) {
      navigate({ ...summary, loading: false });
      await loadDefaultRepositoryCode(pageToken, selectedIdentity);
      return;
    }

    let detail;
    try {
      detail = await halClient.fetchHref(selfHref);
    } catch {
      if (pageIsCurrent(pageToken)) {
        navigate({ ...summary, loading: false, offline: true });
      }
      return;
    }
    if (!pageIsCurrent(pageToken)) return;

    const resolved = detail && typeof detail === 'object' ? detail : repository;
    if (resolved !== repository && !fetchedDetailMatchesSelection(repository, resolved)) {
      navigate({ ...summary, loading: false, offline: true });
      return;
    }

    const resolvedState = repositoryState({
      repository: resolved,
      fallback: repository,
      title,
      trail,
      loading: false,
    });
    navigate(resolvedState);
    const resolvedIdentity = repositoryIdentity(resolved) ?? selectedIdentity;
    await loadDefaultRepositoryCode(pageToken, resolvedIdentity);
  }

  // Browse a tree level through the advertised code-tree affordance. Root tree
  // navigation refreshes the overview source; nested navigation preserves the
  // captured root tree so returning to Code restores repository context.
  async function openDirectory(path) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const treeHref = state?.code?.tree;
    const requestedPath = typeof path === 'string' ? path : '';
    const rootRequest = requestedPath === '';
    const requestId = ++treeSequence;
    if (rootRequest) descriptionSequence += 1;
    blobSequence += 1;
    const canFetch = nonBlankString(treeHref) != null
      && typeof halClient?.fetchTree === 'function';
    const retainedTree = state?.tree?.representation ?? null;
    navigate({
      ...state,
      section: 'code',
      tree: {
        representation: retainedTree,
        offline: false,
        loading: canFetch,
      },
      ...(rootRequest ? {
        rootTree: {
          representation: state?.rootTree?.representation ?? retainedTree,
          offline: false,
          loading: canFetch,
        },
      } : {}),
      blob: undefined,
    });

    const result = await fetchTreeResult(treeHref, requestedPath);
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== treeSequence
      || state?.code?.tree !== treeHref) return;
    navigate({
      ...state,
      tree: { ...result, loading: false },
      ...(rootRequest ? { rootTree: { ...result, loading: false } } : {}),
    });
    if (rootRequest && result.representation != null) {
      await loadProjectDescription(pageToken, identity, result.representation);
    }
  }

  // Open a blob with the exact current repository id, captured tree commit id,
  // and selected path. A response carrying a different explicit identity is not
  // admitted into the current page.
  async function openFile(path) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const repositoryId = nonBlankString(state?.representation?.repositoryId);
    const commitId = treeCommitId(state?.tree?.representation);
    const requestedPath = nonBlankString(path);
    const requestId = ++blobSequence;
    const hasIdentity = repositoryId != null && commitId != null && requestedPath != null;
    navigate({
      ...state,
      section: 'code',
      blob: { representation: null, offline: false, loading: hasIdentity },
    });
    if (!hasIdentity || typeof halClient?.fetchFile !== 'function') {
      if (repositoryPageIsCurrent(pageToken, identity) && requestId === blobSequence) {
        navigate({
          ...state,
          blob: { representation: null, offline: true, loading: false },
        });
      }
      return;
    }

    let representation;
    try {
      representation = await halClient.fetchFile(repositoryId, commitId, requestedPath);
    } catch {
      representation = null;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== blobSequence
      || state?.section !== 'code'
      || state?.representation?.repositoryId !== repositoryId
      || treeCommitId(state?.tree?.representation) !== commitId) return;

    const responsePath = nonBlankString(representation?.path);
    const responseCommitId = nonBlankString(representation?.commitId);
    const identityMismatch = representation == null
      || (responsePath != null && responsePath !== requestedPath)
      || (responseCommitId != null && responseCommitId !== commitId);
    navigate({
      ...state,
      blob: {
        representation: identityMismatch ? null : representation,
        offline: identityMismatch,
        loading: false,
      },
    });
  }

  async function goCode() {
    if (state?.kind !== 'repositories') return;
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    const rootTree = state?.rootTree;
    navigate({
      ...state,
      section: 'code',
      blob: undefined,
      ...(rootTree?.representation != null ? {
        tree: {
          representation: rootTree.representation,
          offline: rootTree.offline === true,
          loading: rootTree.loading === true,
        },
      } : {}),
    });
    if (rootTree?.representation == null && rootTree?.loading !== true) {
      await openDirectory('');
    }
  }

  async function goCommits() {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate({ ...state, section: 'commits' });
    if (state?.commits?.representation != null || state?.commits?.loading === true) return;

    const href = state?.code?.commits;
    const requestId = ++commitsSequence;
    const canFetch = nonBlankString(href) != null
      && typeof halClient?.fetchCommits === 'function';
    navigate({
      ...state,
      commits: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;
    const result = await fetchCommitsResult(href);
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== commitsSequence
      || state?.code?.commits !== href) return;
    navigate({ ...state, commits: { ...result, loading: false } });
  }

  async function goPullRequests() {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate({ ...state, section: 'pull-requests', pullRequestDetail: undefined });
    if (state?.pullRequests?.representation != null
      || state?.pullRequests?.loading === true) return;

    const href = state?.code?.pullRequests;
    const requestId = ++pullRequestsSequence;
    const canFetch = nonBlankString(href) != null
      && typeof halClient?.fetchPullRequests === 'function';
    navigate({
      ...state,
      pullRequests: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;

    let representation;
    let offline = false;
    try {
      representation = await halClient.fetchPullRequests(href);
    } catch {
      representation = null;
      offline = true;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== pullRequestsSequence
      || state?.code?.pullRequests !== href) return;
    navigate({
      ...state,
      pullRequests: { representation, offline, loading: false },
    });
  }

  async function openPullRequest(pullRequestId) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const href = state?.code?.pullRequests;
    const requestedId = nonBlankString(String(pullRequestId ?? ''));
    const requestId = ++pullRequestDetailSequence;
    const canFetch = nonBlankString(href) != null
      && requestedId != null
      && typeof halClient?.fetchPullRequest === 'function';
    navigate({
      ...state,
      section: 'pull-requests',
      pullRequestDetail: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;

    let representation;
    let offline = false;
    try {
      representation = await halClient.fetchPullRequest(href, requestedId);
    } catch {
      representation = null;
      offline = true;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== pullRequestDetailSequence
      || state?.code?.pullRequests !== href) return;

    const responseId = nonBlankString(String(representation?.pullRequestId ?? ''));
    const responseRepositoryId = nonBlankString(representation?.repositoryId);
    const identityMismatch = representation == null
      || (responseId != null && responseId !== requestedId)
      || (responseRepositoryId != null
        && responseRepositoryId !== state?.representation?.repositoryId);
    navigate({
      ...state,
      pullRequestDetail: {
        representation: identityMismatch ? null : representation,
        offline: offline || identityMismatch,
        loading: false,
      },
    });
  }

  // Create actions post through the advertised mutation affordance, then reload
  // the exact context captured when the action began.
  async function createRootGroup(slug) {
    await halClient.createRootGroup(slug);
    await goHome();
  }

  async function createSubgroup(groupHref, slug) {
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createSubgroup(groupHref, slug);
    await goGroup(groupHref, null, trail);
  }

  async function createRepository(listingHref, name) {
    const groupHref = state?.groupHref;
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createRepository(listingHref, name);
    if (nonBlankString(groupHref) != null) {
      await goGroup(groupHref, null, trail);
    }
  }

  return {
    goHome,
    goGroup,
    goRepository,
    openDirectory,
    openFile,
    goCode,
    goCommits,
    goPullRequests,
    openPullRequest,
    createRootGroup,
    createSubgroup,
    createRepository,
  };
}
