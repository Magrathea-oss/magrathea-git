import { selectProjectDescriptionCandidate } from './repository-code-overview.js';
import {
  projectBreadcrumbLabels,
  projectGroupLocalLabel,
  projectRepositoryLocalName,
} from './local-label-projection.js';
import { format, parse } from './route-codec.js';

// router.js — canonical browser-location orchestration over live HAL resources.
// Browser-facing hashes contain stable identity only. Network requests continue
// to use HAL relations and the existing HAL client boundary.

const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/u;
const MAX_GROUP_ANCESTORS = 32;

function nonBlankString(value) {
  if (typeof value !== 'string') return null;
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function canonicalUuid(value) {
  const candidate = nonBlankString(value);
  return candidate != null && UUID_PATTERN.test(candidate) ? candidate : null;
}

function emptyRootRepresentation() {
  return { groups: [] };
}

function emptyGroupRepresentation(groupHref, groupId = null) {
  const representation = { children: [] };
  if (groupId != null) representation.groupId = groupId;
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

function hrefPath(href) {
  const candidate = nonBlankString(href);
  if (candidate == null) return null;
  try {
    return new URL(candidate, 'http://forge.invalid').pathname.replace(/\/$/u, '') || '/';
  } catch {
    return candidate.split(/[?#]/u)[0]?.replace(/\/$/u, '') ?? null;
  }
}

function isGroupsRootHref(href) {
  return hrefPath(href) === '/api/groups';
}

function identityFromApiHref(href, resource) {
  const path = hrefPath(href);
  if (path == null) return null;
  const match = path.match(new RegExp(`^/api/${resource}/([0-9a-f-]+)(?:/.*)?$`, 'u'));
  return canonicalUuid(match?.[1]);
}

function groupIdOf(group) {
  return canonicalUuid(group?.groupId)
    ?? identityFromApiHref(advertisedHref(group, 'self'), 'groups');
}

function repositoryIdOf(repository) {
  return canonicalUuid(repository?.repositoryId)
    ?? identityFromApiHref(advertisedHref(repository, 'self'), 'repositories');
}

function groupApiHref(groupId) {
  return `/api/groups/${groupId}`;
}

function repositoryApiHref(repositoryId) {
  return `/api/repositories/${repositoryId}`;
}

function selectedGroupCanonicalPath(group) {
  return nonBlankString(group?.route) ?? nonBlankString(group?.canonicalRoute);
}

function groupLabelIssue(group, projection = projectGroupLocalLabel(group)) {
  if (projection.status !== 'available') {
    return `Group display label is unavailable (${projection.reason}).`;
  }
  const canonicalPath = selectedGroupCanonicalPath(group);
  if (canonicalPath == null) return null;
  const breadcrumbs = projectBreadcrumbLabels(canonicalPath);
  if (breadcrumbs.status !== 'available'
    || breadcrumbs.labels.at(-1) !== projection.localLabel) {
    return 'Group display label does not match its canonical path.';
  }
  return null;
}

function repositoryLabelIssue(repository, projection = projectRepositoryLocalName(repository)) {
  return projection.status === 'available'
    ? null
    : `Repository display name is unavailable (${projection.reason}).`;
}

function localGroupTitle(group) {
  const projection = projectGroupLocalLabel(group);
  return groupLabelIssue(group, projection) == null
    ? projection.localLabel
    : 'Group label unavailable';
}

function localRepositoryTitle(repository) {
  const projection = projectRepositoryLocalName(repository);
  return projection.status === 'available'
    ? projection.localName
    : 'Repository name unavailable';
}

function combineContextErrors(...messages) {
  const unique = [...new Set(messages.filter((message) => nonBlankString(message) != null))];
  return unique.length === 0 ? null : unique.join(' ');
}

function groupPathLabels(group) {
  const canonicalPath = selectedGroupCanonicalPath(group);
  if (canonicalPath == null) return null;
  const projection = projectBreadcrumbLabels(canonicalPath);
  return projection.status === 'available' ? projection.labels : null;
}

function groupChainIssue(chain) {
  for (let index = 0; index < chain.length; index += 1) {
    const group = chain[index];
    const labelIssue = groupLabelIssue(group);
    if (labelIssue != null) return labelIssue;
    if (index === 0) continue;
    const parentLabels = groupPathLabels(chain[index - 1]);
    const childLabels = groupPathLabels(group);
    if (parentLabels != null && childLabels != null
      && (childLabels.length !== parentLabels.length + 1
        || !parentLabels.every((label, position) => childLabels[position] === label))) {
      return 'Group canonical path does not match its resolved parent context.';
    }
  }
  return null;
}

function repositoryNamespaceIssue(repository, parentGroup) {
  const repositoryProjection = projectRepositoryLocalName(repository);
  if (repositoryProjection.status !== 'available' || parentGroup == null) return null;
  const namespace = repositoryProjection.canonicalContext.owningNamespace;
  if (namespace == null) return null;
  const namespaceProjection = projectBreadcrumbLabels(namespace);
  const parentLabels = groupPathLabels(parentGroup);
  if (namespaceProjection.status !== 'available' || parentLabels == null) return null;
  return namespaceProjection.labels.length === parentLabels.length
    && parentLabels.every((label, index) => namespaceProjection.labels[index] === label)
    ? null
    : 'Repository canonical namespace does not match its resolved parent context.';
}

function descriptorHref(descriptor) {
  if (descriptor == null) return null;
  try {
    return format(descriptor);
  } catch {
    return null;
  }
}

function repositoryRoute(repositoryId, kind = 'repository-code', extra = {}) {
  if (canonicalUuid(repositoryId) == null) return null;
  const descriptor = { kind, repositoryId, ...extra };
  return descriptorHref(descriptor) == null ? null : descriptor;
}

function groupRoute(groupId) {
  if (canonicalUuid(groupId) == null) return null;
  return { kind: 'group', groupId };
}

function routeSection(descriptor) {
  switch (descriptor?.kind) {
    case 'repository-commits':
    case 'repository-commit':
      return 'commits';
    case 'repository-pull-requests':
    case 'repository-pull-request':
      return 'pull-requests';
    default:
      return 'code';
  }
}

function withRoute(state, descriptor) {
  return {
    ...state,
    route: descriptor ?? null,
    routeHref: descriptorHref(descriptor),
  };
}

function rootCrumb() {
  return {
    title: 'Groups',
    kind: 'groups',
    href: '#/groups',
    resourceHref: '/api/groups',
  };
}

function groupCrumb(group) {
  const groupId = groupIdOf(group);
  const descriptor = groupRoute(groupId);
  return {
    title: localGroupTitle(group),
    kind: 'group',
    groupId,
    href: descriptorHref(descriptor),
    resourceHref: advertisedHref(group, 'self') ?? (groupId == null ? null : groupApiHref(groupId)),
    representation: group,
  };
}

function repositoryCrumb(repository, descriptor) {
  const repositoryId = repositoryIdOf(repository);
  const resolvedDescriptor = descriptor
    ?? repositoryRoute(repositoryId, 'repository-code');
  return {
    title: localRepositoryTitle(repository),
    kind: 'repository',
    repositoryId,
    href: descriptorHref(resolvedDescriptor),
    resourceHref: advertisedHref(repository, 'self')
      ?? (repositoryId == null ? null : repositoryApiHref(repositoryId)),
    representation: repository,
  };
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
// /groups/{id}/repositories surface. Its parent group remains a separate API
// resource and a separate canonical browser destination.
function groupContextHref(repository) {
  const href = repositoryNavigation(repository)?.href
    ?? advertisedHref(repository, CREATE_REPOSITORY_REL);
  if (nonBlankString(href) == null) return null;
  const group = href.replace(/\/repositories\/?(?:\?.*)?$/u, '');
  return group === href ? null : group;
}

function parentGroupIdOf(repository) {
  return canonicalUuid(repository?.parentGroupId)
    ?? identityFromApiHref(
      repositoryNavigation(repository)?.href
        ?? advertisedHref(repository, CREATE_REPOSITORY_REL),
      'groups',
    );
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

function emptyResultEnvelope() {
  return { representation: null, offline: false, loading: false };
}

function resultFromFailure() {
  return { representation: null, offline: true };
}

function relationWithFallback(primary, fallback, rel) {
  return advertisedHref(primary, rel) ?? advertisedHref(fallback, rel);
}

function groupDestination(destination) {
  if (typeof destination === 'string') {
    if (isGroupsRootHref(destination)) return { root: true };
    const groupId = identityFromApiHref(destination, 'groups');
    return {
      root: false,
      groupId,
      href: destination,
      representation: null,
    };
  }
  const representation = destination && typeof destination === 'object' ? destination : null;
  const groupId = groupIdOf(representation);
  return {
    root: false,
    groupId,
    href: advertisedHref(representation, 'self')
      ?? (groupId == null ? null : groupApiHref(groupId)),
    representation,
  };
}

export function createRouter({ rootEl, halClient, render, routeHistory = null }) {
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
  let stopHistory = () => {};
  let started = false;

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

  function publishRoute(descriptor, mode) {
    if (descriptor == null || mode === 'none') return descriptorHref(descriptor);
    if (mode === 'replace') return routeHistory?.replace?.(descriptor) ?? descriptorHref(descriptor);
    return routeHistory?.push?.(descriptor) ?? descriptorHref(descriptor);
  }

  async function fetchGroup(groupHref, groupId = null) {
    try {
      return { representation: await halClient.fetchHref(groupHref), offline: false };
    } catch {
      return {
        representation: emptyGroupRepresentation(groupHref, groupId),
        offline: true,
      };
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
    if (isGroupsRootHref(groupHref)) return null;
    const advertised = repositoryNavigation(group);
    try {
      if (advertised !== null) {
        return advertised.href == null ? null : await halClient.fetchHref(advertised.href);
      }
      // The backend group detail can omit repository navigation; the HAL client
      // owns the documented group repository-listing fallback.
      return await halClient.fetchRepos(groupHref);
    } catch {
      return null;
    }
  }

  async function resolveGroupContext(target, pageToken) {
    const chain = [target];
    const seen = new Set();
    const targetId = groupIdOf(target);
    if (targetId != null) seen.add(targetId);
    let current = target;
    let contextError = null;

    for (let depth = 0; ; depth += 1) {
      const parentId = canonicalUuid(current?.parentGroupId);
      if (nonBlankString(current?.parentGroupId) != null && parentId == null) {
        contextError = 'Namespace parent identity is invalid.';
        break;
      }
      if (parentId == null) break;
      if (seen.has(parentId)) {
        contextError = 'Namespace parent cycle detected.';
        break;
      }
      if (depth >= MAX_GROUP_ANCESTORS) {
        contextError = `Namespace ancestry exceeds ${MAX_GROUP_ANCESTORS} groups.`;
        break;
      }
      seen.add(parentId);

      let parent;
      try {
        parent = await halClient.fetchHref(groupApiHref(parentId));
      } catch {
        contextError = 'Namespace parent context could not be loaded.';
        break;
      }
      if (!pageIsCurrent(pageToken)) return { stale: true };
      if (groupIdOf(parent) !== parentId) {
        contextError = 'Namespace parent response did not match the requested identity.';
        break;
      }
      chain.unshift(parent);
      current = parent;
    }

    return {
      stale: false,
      chain,
      breadcrumbs: [rootCrumb(), ...chain.map(groupCrumb)],
      contextError: combineContextErrors(contextError, groupChainIssue(chain)),
    };
  }

  async function resolveRepositoryContext(repository, descriptor, pageToken) {
    const parentGroupId = parentGroupIdOf(repository);
    if (parentGroupId == null) {
      return {
        stale: false,
        parentGroup: null,
        breadcrumbs: [rootCrumb(), repositoryCrumb(repository, descriptor)],
        contextError: combineContextErrors(
          nonBlankString(repository?.parentGroupId) != null
            ? 'Repository parent identity is invalid.'
            : 'Repository parent context is unavailable.',
          repositoryLabelIssue(repository),
        ),
      };
    }

    let parentGroup;
    try {
      parentGroup = await halClient.fetchHref(groupApiHref(parentGroupId));
    } catch {
      return {
        stale: false,
        parentGroup: null,
        breadcrumbs: [rootCrumb(), repositoryCrumb(repository, descriptor)],
        contextError: combineContextErrors(
          'Repository parent group could not be loaded.',
          repositoryLabelIssue(repository),
        ),
      };
    }
    if (!pageIsCurrent(pageToken)) return { stale: true };
    if (groupIdOf(parentGroup) !== parentGroupId) {
      return {
        stale: false,
        parentGroup: null,
        breadcrumbs: [rootCrumb(), repositoryCrumb(repository, descriptor)],
        contextError: combineContextErrors(
          'Repository parent response did not match the requested identity.',
          repositoryLabelIssue(repository),
        ),
      };
    }

    const groupContext = await resolveGroupContext(parentGroup, pageToken);
    if (groupContext.stale) return groupContext;
    return {
      stale: false,
      parentGroup,
      breadcrumbs: [
        ...groupContext.breadcrumbs,
        repositoryCrumb(repository, descriptor),
      ],
      contextError: combineContextErrors(
        groupContext.contextError,
        repositoryLabelIssue(repository),
        repositoryNamespaceIssue(repository, parentGroup),
      ),
    };
  }

  function repositoryState({
    repository,
    fallback,
    title,
    trail,
    loading,
    descriptor,
    parentGroup = null,
    contextError = null,
  }) {
    const resolved = repository ?? fallback ?? {};
    const parentHref = advertisedHref(parentGroup, 'self');
    return withRoute({
      kind: 'repositories',
      title: localRepositoryTitle(resolved),
      representation: resolved,
      offline: false,
      loading,
      breadcrumbs: Array.isArray(trail) ? trail : [],
      parentGroup,
      contextError,
      groupHref: parentHref
        ?? groupContextHref(resolved)
        ?? groupContextHref(fallback),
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
      tree: emptyResultEnvelope(),
      rootTree: emptyResultEnvelope(),
      commits: emptyResultEnvelope(),
      pullRequests: emptyResultEnvelope(),
      projectDescription: emptyResultEnvelope(),
      section: routeSection(descriptor),
    }, descriptor);
  }

  // Home: render retained context immediately, then accept only the response for
  // this navigation request. /api/groups is always the root collection and never
  // participates in group repository fallback construction.
  async function goHomeInternal(mode = 'push', navigationError = null) {
    const descriptor = { kind: 'groups' };
    publishRoute(descriptor, mode);
    const pageToken = beginPageNavigation();
    const retainedRoot = state?.kind === 'groups'
      && state?.route?.kind === 'groups'
      && Array.isArray(state.representation?.groups)
      ? state.representation
      : emptyRootRepresentation();
    navigate(withRoute({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation: retainedRoot,
      offline: false,
      loading: true,
      navigationError,
      breadcrumbs: [rootCrumb()],
      create: { rootGroup: advertisedHref(retainedRoot, CREATE_ROOT_GROUP_REL) },
    }, descriptor));

    const { representation, offline } = await fetchRoot();
    if (!pageIsCurrent(pageToken)) return;
    navigate(withRoute({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation,
      offline,
      loading: false,
      navigationError,
      breadcrumbs: [rootCrumb()],
      create: { rootGroup: advertisedHref(representation, CREATE_ROOT_GROUP_REL) },
    }, descriptor));
  }

  async function goHome() {
    return goHomeInternal('push');
  }

  // Group: load the selected stable identity, then reconstruct its canonical
  // parent trail from bounded, cycle-protected group representations.
  async function goGroupInternal(destination, title, trail = [], mode = 'push') {
    const target = groupDestination(destination);
    if (target.root) return goHomeInternal(mode);

    const descriptor = groupRoute(target.groupId);
    publishRoute(descriptor, mode);
    const sameGroup = state?.kind === 'groups'
      && target.groupId != null
      && groupIdOf(state.representation) === target.groupId;
    const retained = sameGroup ? state : null;
    const pageToken = beginPageNavigation();
    const pageTitle = localGroupTitle(target.representation ?? retained?.representation);
    const suppliedBreadcrumbs = Array.isArray(trail) && trail.length > 0
      ? trail
      : [rootCrumb()];
    const loadingRepresentation = retained?.representation
      ?? target.representation
      ?? emptyGroupRepresentation(target.href, target.groupId);
    const loadingState = withRoute({
      kind: 'groups',
      href: target.href,
      title: pageTitle,
      representation: loadingRepresentation,
      offline: false,
      loading: true,
      breadcrumbs: suppliedBreadcrumbs,
      groupHref: target.href,
    }, descriptor);
    if (retained?.repositories != null) loadingState.repositories = retained.repositories;
    navigate(loadingState);

    if (nonBlankString(target.href) == null) {
      if (pageIsCurrent(pageToken)) {
        navigate({
          ...loadingState,
          loading: false,
          offline: true,
          contextError: 'Group resource relation is unavailable.',
        });
      }
      return;
    }

    const { representation: group, offline } = await fetchGroup(target.href, target.groupId);
    if (!pageIsCurrent(pageToken)) return;
    if (target.groupId != null
      && groupIdOf(group) != null
      && groupIdOf(group) !== target.groupId) {
      navigate({
        ...loadingState,
        loading: false,
        offline: true,
        contextError: 'Group response did not match the requested identity.',
      });
      return;
    }
    if (offline) {
      navigate({
        ...loadingState,
        title: localGroupTitle(group),
        representation: group,
        loading: false,
        offline: true,
      });
      return;
    }

    const context = await resolveGroupContext(group, pageToken);
    if (context.stale || !pageIsCurrent(pageToken)) return;
    const repos = await fetchReposOrNull(group, target.href);
    if (!pageIsCurrent(pageToken)) return;
    navigate(withRoute({
      kind: 'groups',
      href: target.href,
      title: localGroupTitle(group),
      representation: group,
      repositories: repos,
      offline: false,
      loading: false,
      breadcrumbs: context.breadcrumbs,
      contextError: context.contextError,
      create: {
        subgroup: advertisedHref(group, CREATE_SUBGROUP_REL),
        repository: advertisedHref(repos, CREATE_REPOSITORY_REL),
      },
      groupHref: advertisedHref(group, 'self') ?? target.href,
    }, descriptor));
  }

  async function goGroup(destination, title, trail = []) {
    return goGroupInternal(destination, title, trail, 'push');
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
        projectDescription: emptyResultEnvelope(),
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

  async function fetchPullRequestsResult(href) {
    if (nonBlankString(href) == null
      || typeof halClient?.fetchPullRequests !== 'function') {
      return resultFromFailure();
    }
    try {
      return {
        representation: await halClient.fetchPullRequests(href),
        offline: false,
      };
    } catch {
      return resultFromFailure();
    }
  }

  function pullRequestsRequestIsCurrent(pageToken, identity, requestId, href) {
    return repositoryPageIsCurrent(pageToken, identity)
      && requestId === pullRequestsSequence
      && state?.code?.pullRequests === href;
  }

  async function settlePullRequests(pageToken, identity, requestId, href) {
    const result = await fetchPullRequestsResult(href);
    if (!pullRequestsRequestIsCurrent(
      pageToken,
      identity,
      requestId,
      href,
    )) return;
    navigate({
      ...state,
      pullRequests: { ...result, loading: false },
    });
  }

  // The repository work surface starts its root tree, bounded commit history,
  // and current pull-request collection independently. Each result is published
  // as soon as it settles, and the exact project document follows only its root
  // tree dependency.
  async function loadDefaultRepositoryCode(pageToken, identity) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const treeHref = state?.code?.tree;
    const commitsHref = state?.code?.commits;
    const pullRequestsHref = state?.code?.pullRequests;
    const treeRequestId = ++treeSequence;
    const commitsRequestId = ++commitsSequence;
    const pullRequestsRequestId = ++pullRequestsSequence;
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
      pullRequests: {
        representation: null,
        offline: false,
        loading: nonBlankString(pullRequestsHref) != null,
      },
      projectDescription: emptyResultEnvelope(),
      blob: undefined,
      commitDetail: undefined,
    });

    const settleTree = async () => {
      const treeResult = await fetchTreeResult(treeHref, '');
      const treeCurrent = repositoryPageIsCurrent(pageToken, identity)
        && treeRequestId === treeSequence
        && state?.code?.tree === treeHref;
      if (!treeCurrent) return;
      navigate({
        ...state,
        tree: { ...treeResult, loading: false },
        rootTree: { ...treeResult, loading: false },
      });
      if (treeResult.representation != null) {
        await loadProjectDescription(pageToken, identity, treeResult.representation);
      }
    };

    const settleCommits = async () => {
      const commitsResult = await fetchCommitsResult(commitsHref);
      const commitsCurrent = repositoryPageIsCurrent(pageToken, identity)
        && commitsRequestId === commitsSequence
        && state?.code?.commits === commitsHref;
      if (!commitsCurrent) return;
      navigate({
        ...state,
        commits: { ...commitsResult, loading: false },
      });
    };

    await Promise.all([
      settleTree(),
      settleCommits(),
      settlePullRequests(
        pageToken,
        identity,
        pullRequestsRequestId,
        pullRequestsHref,
      ),
    ]);
  }

  function selectCommitDetail(pageToken, identity, objectId) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const commits = state?.commits;
    const representation = Array.isArray(commits?.representation?.commits)
      ? commits.representation.commits.find((commit) => commit?.objectId === objectId) ?? null
      : null;
    navigate({
      ...state,
      commitDetail: {
        objectId,
        representation,
        offline: commits?.offline === true || representation == null,
        loading: false,
      },
    });
  }

  async function loadBlobDestination(pageToken, identity, descriptor) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const repositoryId = descriptor.repositoryId;
    const commitId = descriptor.commitId;
    const requestedPath = descriptor.pathSegments.join('/');
    const requestId = ++blobSequence;
    const canFetch = typeof halClient?.fetchFile === 'function';
    navigate({
      ...state,
      section: 'code',
      blob: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;

    let representation;
    let offline = false;
    try {
      representation = await halClient.fetchFile(repositoryId, commitId, requestedPath);
    } catch {
      representation = null;
      offline = true;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== blobSequence
      || state?.routeHref !== descriptorHref(descriptor)) return;

    const responsePath = nonBlankString(representation?.path);
    const responseCommitId = nonBlankString(representation?.commitId);
    const responseRepositoryId = nonBlankString(representation?.repositoryId);
    const identityMismatch = representation == null
      || (responsePath != null && responsePath !== requestedPath)
      || (responseCommitId != null && responseCommitId !== commitId)
      || (responseRepositoryId != null && responseRepositoryId !== repositoryId);
    navigate({
      ...state,
      blob: {
        representation: identityMismatch ? null : representation,
        offline: offline || identityMismatch,
        loading: false,
      },
    });
  }

  async function loadPullRequests(pageToken, identity) {
    if (!repositoryPageIsCurrent(pageToken, identity)
      || state?.pullRequests?.representation != null
      || state?.pullRequests?.loading === true) return;
    const href = state?.code?.pullRequests;
    const requestId = ++pullRequestsSequence;
    const canFetch = nonBlankString(href) != null
      && typeof halClient?.fetchPullRequests === 'function';
    navigate({
      ...state,
      section: 'pull-requests',
      pullRequests: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;
    await settlePullRequests(pageToken, identity, requestId, href);
  }

  async function loadPullRequestDetail(pageToken, identity, pullRequestId) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const href = state?.code?.pullRequests;
    const requestId = ++pullRequestDetailSequence;
    const canFetch = nonBlankString(href) != null
      && nonBlankString(pullRequestId) != null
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
      representation = await halClient.fetchPullRequest(href, pullRequestId);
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
      || (responseId != null && responseId !== pullRequestId)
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

  async function loadRepositoryDestination(pageToken, identity, descriptor) {
    await loadDefaultRepositoryCode(pageToken, identity);
    if (!repositoryPageIsCurrent(pageToken, identity)) return;

    switch (descriptor?.kind) {
      case 'repository-commit':
        selectCommitDetail(pageToken, identity, descriptor.objectId);
        break;
      case 'repository-blob':
        await loadBlobDestination(pageToken, identity, descriptor);
        break;
      case 'repository-pull-requests':
        break;
      case 'repository-pull-request':
        if (repositoryPageIsCurrent(pageToken, identity)) {
          await loadPullRequestDetail(pageToken, identity, descriptor.pullRequestId);
        }
        break;
      default:
        break;
    }
  }

  // Repository: resolve the selected summary through its advertised self link,
  // reconstruct canonical namespace context, then restore the exact route-owned
  // section/detail without accepting identity drift.
  async function goRepositoryInternal(
    selected,
    title,
    trail = [],
    descriptor = null,
    mode = 'push',
  ) {
    const selectedRepositoryId = repositoryIdOf(selected);
    const resolvedDescriptor = descriptor
      ?? repositoryRoute(selectedRepositoryId, 'repository-code');
    publishRoute(resolvedDescriptor, mode);
    const pageToken = beginPageNavigation();
    const selectedIdentity = repositoryIdentity(selected);
    const selfHref = advertisedHref(selected, 'self')
      ?? (selectedRepositoryId == null ? null : repositoryApiHref(selectedRepositoryId));
    const loadingTrail = Array.isArray(trail) && trail.length > 0
      ? trail
      : [rootCrumb(), repositoryCrumb(selected, resolvedDescriptor)];
    const summary = repositoryState({
      repository: selected,
      fallback: selected,
      title,
      trail: loadingTrail,
      loading: selfHref != null,
      descriptor: resolvedDescriptor,
    });
    navigate(summary);

    if (selfHref == null) {
      navigate({
        ...summary,
        loading: false,
        offline: true,
        contextError: 'Repository resource relation is unavailable.',
      });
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

    const resolved = detail && typeof detail === 'object' ? detail : selected;
    if (resolved !== selected && !fetchedDetailMatchesSelection(selected, resolved)) {
      navigate({ ...summary, loading: false, offline: true });
      return;
    }

    const detailLoading = repositoryState({
      repository: resolved,
      fallback: selected,
      title,
      trail: loadingTrail,
      loading: true,
      descriptor: resolvedDescriptor,
    });
    navigate(detailLoading);

    const context = await resolveRepositoryContext(resolved, resolvedDescriptor, pageToken);
    if (context.stale || !pageIsCurrent(pageToken)) return;
    const resolvedState = repositoryState({
      repository: resolved,
      fallback: selected,
      title,
      trail: context.breadcrumbs,
      loading: false,
      descriptor: resolvedDescriptor,
      parentGroup: context.parentGroup,
      contextError: context.contextError,
    });
    navigate(resolvedState);
    const resolvedIdentity = repositoryIdentity(resolved) ?? selectedIdentity;
    await loadRepositoryDestination(pageToken, resolvedIdentity, resolvedDescriptor);
  }

  async function goRepository(repository, title, trail = []) {
    return goRepositoryInternal(repository, title, trail, null, 'push');
  }

  // Browse a tree level through the advertised code-tree affordance. Directory
  // browsing stays within the repository Code destination because the canonical
  // codec intentionally defines blob identity, not mutable directory UI state.
  async function openDirectory(path) {
    if (state?.kind !== 'repositories') return;
    const repositoryId = repositoryIdOf(state.representation);
    const descriptor = repositoryRoute(repositoryId, 'repository-code');
    publishRoute(descriptor, 'push');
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
    navigate(withRoute({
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
      commitDetail: undefined,
    }, descriptor));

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

  // Open a blob with exact repository, commit, and path identity. A canonical
  // route is pushed when the identity satisfies the route codec; legacy callers
  // with incomplete object IDs still receive the existing truthful API result.
  async function openFile(path) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const repositoryId = nonBlankString(state?.representation?.repositoryId);
    const commitId = treeCommitId(state?.tree?.representation);
    const requestedPath = nonBlankString(path);
    const descriptor = repositoryId != null && commitId != null && requestedPath != null
      ? repositoryRoute(repositoryId, 'repository-blob', {
        commitId,
        pathSegments: requestedPath.split('/'),
      })
      : null;
    publishRoute(descriptor, 'push');
    if (descriptor != null) {
      navigate(withRoute(state, descriptor));
      await loadBlobDestination(pageToken, identity, descriptor);
      return;
    }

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
    const descriptor = repositoryRoute(repositoryIdOf(state.representation), 'repository-code');
    publishRoute(descriptor, 'push');
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    const rootTree = state?.rootTree;
    navigate(withRoute({
      ...state,
      section: 'code',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
      ...(rootTree?.representation != null ? {
        tree: {
          representation: rootTree.representation,
          offline: rootTree.offline === true,
          loading: rootTree.loading === true,
        },
      } : {}),
    }, descriptor));
    if (rootTree?.representation == null && rootTree?.loading !== true) {
      await openDirectory('');
    }
  }

  async function ensureCommits(pageToken, identity) {
    if (state?.commits?.representation != null) return;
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

  async function goCommits() {
    if (state?.kind !== 'repositories') return;
    const descriptor = repositoryRoute(repositoryIdOf(state.representation), 'repository-commits');
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'commits',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
    }, descriptor));
    await ensureCommits(pageToken, identity);
  }

  async function goCommit(objectId) {
    if (state?.kind !== 'repositories') return;
    const repositoryId = repositoryIdOf(state.representation);
    const descriptor = repositoryRoute(repositoryId, 'repository-commit', { objectId });
    if (descriptor == null) return;
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'commits',
      blob: undefined,
      pullRequestDetail: undefined,
      commitDetail: { objectId, representation: null, offline: false, loading: true },
    }, descriptor));
    await ensureCommits(pageToken, identity);
    selectCommitDetail(pageToken, identity, objectId);
  }

  async function goPullRequests() {
    if (state?.kind !== 'repositories') return;
    const descriptor = repositoryRoute(
      repositoryIdOf(state.representation),
      'repository-pull-requests',
    );
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'pull-requests',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
    }, descriptor));
    if (state?.pullRequests?.representation != null
      || state?.pullRequests?.loading === true) return;
    await loadPullRequests(pageToken, identity);
  }

  async function openPullRequest(pullRequestId) {
    if (state?.kind !== 'repositories') return;
    const requestedId = nonBlankString(String(pullRequestId ?? ''));
    const descriptor = requestedId == null ? null : repositoryRoute(
      repositoryIdOf(state.representation),
      'repository-pull-request',
      { pullRequestId: requestedId },
    );
    if (descriptor == null) return;
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'pull-requests',
      blob: undefined,
      commitDetail: undefined,
    }, descriptor));
    await loadPullRequestDetail(pageToken, identity, requestedId);
  }

  async function restoreRoute(descriptor) {
    switch (descriptor.kind) {
      case 'groups':
        return goHomeInternal('none');
      case 'group':
        return goGroupInternal(
          {
            groupId: descriptor.groupId,
            _links: { self: { href: groupApiHref(descriptor.groupId) } },
          },
          null,
          [],
          'none',
        );
      default: {
        const selected = {
          repositoryId: descriptor.repositoryId,
          _links: { self: { href: repositoryApiHref(descriptor.repositoryId) } },
        };
        return goRepositoryInternal(selected, null, [], descriptor, 'none');
      }
    }
  }

  async function restoreHash(hash) {
    let descriptor;
    try {
      descriptor = parse(hash);
    } catch {
      routeHistory?.replace?.({ kind: 'groups' });
      return goHomeInternal(
        'none',
        'The requested browser location is invalid. The Groups collection was restored.',
      );
    }
    return restoreRoute(descriptor);
  }

  async function start() {
    if (!started) {
      stopHistory = routeHistory?.subscribe?.((hash) => {
        void restoreHash(hash);
      }) ?? (() => {});
      started = true;
    }
    const hash = routeHistory?.currentHash?.() ?? '';
    if (nonBlankString(hash) == null) {
      routeHistory?.replace?.({ kind: 'groups' });
      return goHomeInternal('none');
    }
    return restoreHash(hash);
  }

  function dispose() {
    stopHistory();
    stopHistory = () => {};
    started = false;
  }

  async function refreshCurrent() {
    if (state?.route != null) return restoreRoute(state.route);
    if (state?.kind === 'groups' && state?.href != null) {
      return goGroupInternal(state.href, state.title, state.breadcrumbs, 'none');
    }
    return goHomeInternal('none');
  }

  // Create actions post through the advertised mutation affordance, then reload
  // the exact context captured when the action began without creating a duplicate
  // browser-history entry.
  async function createRootGroup(slug) {
    await halClient.createRootGroup(slug);
    await goHomeInternal('none');
  }

  async function createSubgroup(groupHref, slug) {
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createSubgroup(groupHref, slug);
    await goGroupInternal(groupHref, null, trail, 'none');
  }

  async function createRepository(listingHref, name) {
    const parentGroup = state?.parentGroup;
    const groupHref = state?.groupHref;
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createRepository(listingHref, name);
    if (parentGroup != null) {
      await goGroupInternal(parentGroup, null, trail.slice(0, -1), 'none');
    } else if (nonBlankString(groupHref) != null) {
      await goGroupInternal(groupHref, null, trail, 'none');
    }
  }

  return {
    start,
    dispose,
    refreshCurrent,
    goHome,
    goGroup,
    goRepository,
    openDirectory,
    openFile,
    goCode,
    goCommits,
    goCommit,
    goPullRequests,
    openPullRequest,
    createRootGroup,
    createSubgroup,
    createRepository,
  };
}
