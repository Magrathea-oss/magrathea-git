import { createRepositoryCodeOverview } from './repository-code-overview.js';

// Pure V3 widget projection for BL-REQWEB-FORGE-UX-V3-APPROVAL-v1.
// The application layer supplies current representations in explicit state
// envelopes. This module performs no I/O, routing, rendering, or platform work.

const RECEIPT_ID = 'BL-REQWEB-FORGE-UX-V3-APPROVAL-v1';

const SELF_REL = 'self';
const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

const ROOT_BOUNDARY = 'complete root level';
const HISTORY_BOUNDARY = 'complete bounded history';
const PULL_REQUEST_BOUNDARY = 'current collection';

const PLANNED_WIDGETS = [
  {
    widgetId: 'planned-clone-access',
    label: 'Clone / access',
    iconId: 'semantic-cli',
    reason: 'Planned until the repository advertises an authorized clone relation.',
  },
  {
    widgetId: 'planned-branches-tags',
    label: 'Branches & tags',
    iconId: 'forge-branch-ref',
    reason: 'Only the selected ref is present; the current repository representation advertises no branches or tags management relation.',
  },
  {
    widgetId: 'planned-contributors-membership',
    label: 'Contributors / membership',
    iconId: 'semantic-users',
    reason: 'The current repository representation advertises no contributor or membership source.',
  },
  {
    widgetId: 'planned-releases',
    label: 'Releases',
    iconId: 'forge-release',
    reason: 'The current repository representation advertises no release surface.',
  },
  {
    widgetId: 'planned-external-checks',
    label: 'External checks',
    iconId: 'forge-check-status',
    reason: 'External Jenkins-like checks are absent from the current repository HAL and Magrathea does not claim an internal runner.',
  },
  {
    widgetId: 'planned-external-artifacts',
    label: 'External artifacts',
    iconId: 'forge-package-artifact',
    reason: 'External Nexus-like artifacts are absent from the current repository HAL and Magrathea does not claim an internal registry.',
  },
  {
    widgetId: 'planned-governance-settings',
    label: 'Governance / settings',
    iconId: 'semantic-settings',
    reason: 'The current repository HAL advertises no repository governance or settings surface.',
  },
];

function nonBlankString(value) {
  if (typeof value !== 'string') {
    return null;
  }
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function isObject(value) {
  return value != null && typeof value === 'object' && !Array.isArray(value);
}

function detachedCopy(value) {
  if (Array.isArray(value)) {
    return value.map(detachedCopy);
  }
  if (isObject(value)) {
    return Object.fromEntries(
      Object.entries(value).map(([key, child]) => [key, detachedCopy(child)]),
    );
  }
  return value;
}

function deepFreeze(value, visited = new WeakSet()) {
  if (value == null || typeof value !== 'object' || visited.has(value)) {
    return value;
  }
  visited.add(value);
  for (const child of Object.values(value)) {
    deepFreeze(child, visited);
  }
  return Object.freeze(value);
}

function source(state, representation = null, reason = null, envelope = null) {
  return { state, representation, reason, envelope };
}

function normalizeEnvelope(envelope) {
  if (envelope?.status === 'loading') {
    return source('loading', null, null, envelope);
  }
  if (envelope?.status === 'forbidden') {
    return source('unavailable', null, 'forbidden', envelope);
  }
  if (envelope?.status === 'incomplete') {
    return source('unavailable', null, 'incomplete', envelope);
  }
  if (envelope?.status === 'unavailable') {
    return source(
      'unavailable',
      null,
      nonBlankString(envelope.reason) ?? 'unavailable',
      envelope,
    );
  }
  if (envelope?.status !== 'live' || !isObject(envelope.representation)) {
    return source('unavailable', null, 'unavailable', envelope);
  }
  return source('live', envelope.representation, null, envelope);
}

function requireRepositoryIdentity(sourceValue, repositoryId) {
  if (sourceValue.state !== 'live') {
    return sourceValue;
  }
  if (repositoryId == null) {
    return source('unavailable', null, 'identity-mismatch', sourceValue.envelope);
  }
  const responseRepositoryId = nonBlankString(
    sourceValue.representation.repositoryId,
  );
  if (responseRepositoryId != null && responseRepositoryId !== repositoryId) {
    return source('unavailable', null, 'identity-mismatch', sourceValue.envelope);
  }
  return sourceValue;
}

function unavailableData(reason = 'unavailable') {
  return { status: 'unavailable', value: null, reason };
}

function loadingData() {
  return { status: 'loading', value: null, reason: null };
}

function liveData(value) {
  return { status: 'live', value, reason: null };
}

function dataFromSourceState(sourceValue) {
  return sourceValue.state === 'loading'
    ? loadingData()
    : unavailableData(sourceValue.reason);
}

function derivedCountData(sourceValue, value, boundaryLabel, extra = {}) {
  if (sourceValue.state !== 'live') {
    return {
      status: sourceValue.state,
      value: null,
      ...extra,
      boundaryLabel,
      sourceState: sourceValue.state,
      reason: sourceValue.reason,
    };
  }
  return {
    status: 'derived-live',
    value,
    ...extra,
    boundaryLabel,
    sourceState: 'live',
    reason: null,
  };
}

function advertisedHref(repository, rel) {
  const advertised = repository?._links?.[rel];
  const candidates = Array.isArray(advertised) ? advertised : [advertised];
  for (const candidate of candidates) {
    const href = nonBlankString(candidate?.href);
    if (href != null) {
      return href;
    }
  }
  return null;
}

function repositoryIdentityData(repository) {
  const repositoryId = nonBlankString(repository?.repositoryId);
  const canonicalPath = nonBlankString(repository?.canonicalPath);
  if (repositoryId == null || canonicalPath == null) {
    return unavailableData('identity-unavailable');
  }
  return liveData({
    repositoryId,
    canonicalPath,
    name: nonBlankString(repository?.name),
  });
}

function relationData(identityData, href) {
  if (identityData.status !== 'live') {
    return unavailableData(identityData.reason);
  }
  return href == null
    ? unavailableData('relation-unavailable')
    : liveData({ href });
}

function validateRootTree(sourceValue) {
  if (sourceValue.state !== 'live') {
    return sourceValue;
  }
  const tree = sourceValue.representation;
  if (tree.treePath !== '') {
    return source('unavailable', null, 'non-root', sourceValue.envelope);
  }
  if (!Array.isArray(tree.entries)) {
    return source('unavailable', null, 'invalid-response', sourceValue.envelope);
  }
  if (tree.page?.complete !== true || tree.page?.truncated !== false) {
    return source('unavailable', null, 'incomplete', sourceValue.envelope);
  }
  return sourceValue;
}

function representationTip(representation) {
  return nonBlankString(representation?.commitId)
    ?? nonBlankString(representation?.capturedTip);
}

function validateHistory(sourceValue, treeSource) {
  if (sourceValue.state !== 'live') {
    return sourceValue;
  }
  const history = sourceValue.representation;
  if (!Array.isArray(history.commits)) {
    return source('unavailable', null, 'invalid-response', sourceValue.envelope);
  }
  if (history.page?.complete !== true || history.page?.truncated !== false) {
    return source('unavailable', null, 'incomplete', sourceValue.envelope);
  }

  const firstCommitId = history.commits.length === 0
    ? null
    : nonBlankString(history.commits[0]?.objectId);
  if (history.commits.length > 0 && firstCommitId == null) {
    return source('unavailable', null, 'invalid-response', sourceValue.envelope);
  }
  const capturedTip = nonBlankString(history.capturedTip);
  if (capturedTip != null
    && firstCommitId != null
    && capturedTip !== firstCommitId) {
    return source('unavailable', null, 'commit-mismatch', sourceValue.envelope);
  }

  if (treeSource.state === 'live') {
    const treeRef = nonBlankString(treeSource.representation.ref);
    const historyRef = nonBlankString(history.ref);
    if (treeRef != null && historyRef != null && treeRef !== historyRef) {
      return source('unavailable', null, 'ref-mismatch', sourceValue.envelope);
    }

    const treeTip = representationTip(treeSource.representation);
    const historyTip = capturedTip ?? firstCommitId;
    if (treeTip != null && historyTip != null && treeTip !== historyTip) {
      return source('unavailable', null, 'commit-mismatch', sourceValue.envelope);
    }
  }

  return sourceValue;
}

function validatePullRequests(sourceValue) {
  if (sourceValue.state !== 'live') {
    return sourceValue;
  }
  const pullRequests = sourceValue.representation.pullRequests;
  if (!Array.isArray(pullRequests)) {
    return source('unavailable', null, 'invalid-response', sourceValue.envelope);
  }
  const itemIds = pullRequests.map(nonBlankString);
  if (itemIds.some((itemId) => itemId == null)) {
    return source('unavailable', null, 'invalid-response', sourceValue.envelope);
  }
  return { ...sourceValue, itemIds };
}

function scalarData(value, dependencies) {
  if (value != null) {
    return liveData(detachedCopy(value));
  }
  if (dependencies.some((dependency) => dependency.state === 'loading')) {
    return loadingData();
  }
  const unavailable = dependencies.find(
    (dependency) => dependency.state === 'unavailable',
  );
  return unavailableData(unavailable?.reason ?? 'unavailable');
}

function fileWorkbenchData(rootTree, overview) {
  if (rootTree.state !== 'live') {
    const unavailable = dataFromSourceState(rootTree);
    return {
      ...unavailable,
      boundaryLabel: ROOT_BOUNDARY,
      sourceState: rootTree.state,
    };
  }
  const commitId = representationTip(rootTree.representation);
  if (commitId == null) {
    return {
      ...unavailableData('commit-unavailable'),
      boundaryLabel: ROOT_BOUNDARY,
      sourceState: 'unavailable',
    };
  }
  return {
    status: 'live',
    value: {
      treePath: '',
      commitId,
      entries: detachedCopy(overview.entries),
    },
    boundaryLabel: ROOT_BOUNDARY,
    sourceState: 'live',
    reason: null,
  };
}

function requestMatchesDescription(
  envelope,
  repositoryId,
  expectedRequest,
) {
  if (envelope?.request === undefined) {
    return true;
  }
  const request = envelope.request;
  if (!isObject(request)) {
    return false;
  }
  return nonBlankString(request.repositoryId) === repositoryId
    && nonBlankString(request.path) === expectedRequest.path
    && nonBlankString(request.commitId) === expectedRequest.commitId;
}

function projectDocumentData(rootTree, descriptionSource, repositoryId) {
  if (rootTree.state === 'loading') {
    return loadingData();
  }
  if (rootTree.state !== 'live') {
    return unavailableData(rootTree.reason);
  }
  if (descriptionSource.state === 'loading') {
    return loadingData();
  }
  if (descriptionSource.state !== 'live') {
    return unavailableData(descriptionSource.reason);
  }

  const pending = createRepositoryCodeOverview({
    tree: rootTree.representation,
  }).projectDescription;
  if (pending.status === 'absent') {
    return unavailableData('project-document-absent');
  }
  if (pending.request == null) {
    return unavailableData('commit-unavailable');
  }
  if (!requestMatchesDescription(
    descriptionSource.envelope,
    repositoryId,
    pending.request,
  )) {
    return unavailableData('identity-mismatch');
  }

  const overview = createRepositoryCodeOverview({
    tree: rootTree.representation,
    descriptionFile: descriptionSource.representation,
  });
  const description = overview.projectDescription;
  if (description.status !== 'available' && description.status !== 'empty') {
    return unavailableData('unavailable');
  }
  return liveData({
    path: description.source.path,
    commitId: description.source.commitId,
    content: description.content,
  });
}

function firstProjectParagraph(content) {
  if (content === '') {
    return '';
  }
  const blocks = content
    .replace(/\r\n?/g, '\n')
    .split(/\n[\t ]*\n/);
  for (const block of blocks) {
    const proseLines = block
      .split('\n')
      .map((line) => line.trim())
      .filter((line) => line !== '' && !/^#{1,6}(?:[\t ]|$)/.test(line));
    if (proseLines.length > 0) {
      return proseLines.join(' ');
    }
  }
  return '';
}

function aboutData(projectDocument) {
  if (projectDocument.status !== 'live') {
    return {
      status: projectDocument.status,
      value: null,
      reason: projectDocument.reason,
    };
  }
  return liveData({
    source: {
      path: projectDocument.value.path,
      commitId: projectDocument.value.commitId,
    },
    content: firstProjectParagraph(projectDocument.value.content),
  });
}

function metric(metricId, countData) {
  return {
    metricId,
    status: countData.status,
    value: countData.value,
    boundaryLabel: countData.boundaryLabel,
    sourceState: countData.sourceState,
    reason: countData.reason,
  };
}

function repositoryPulseData(commitsCount, pullRequestCount, rootCount) {
  const metrics = [
    metric('commits', commitsCount),
    metric('open-pull-requests', pullRequestCount),
    metric('root-entries', rootCount),
  ];
  const statuses = metrics.map((item) => item.status);
  const status = statuses.every((candidate) => candidate === 'derived-live')
    ? 'derived-live'
    : statuses.includes('loading')
      ? 'loading'
      : 'unavailable';
  const reason = status === 'unavailable'
    ? metrics.find((item) => item.reason != null)?.reason ?? 'unavailable'
    : null;
  return { status, metrics, reason };
}

function widget(widgetId, label, status, iconId, interactive, data) {
  return { widgetId, label, status, iconId, interactive, data };
}

function plannedWidget(definition) {
  return widget(
    definition.widgetId,
    definition.label,
    'planned',
    definition.iconId,
    false,
    {
      status: 'planned',
      value: null,
      reason: definition.reason,
    },
  );
}

/**
 * Builds the immutable V3 repository widget model.
 *
 * `repository` is the current authorization-filtered HAL detail. Each async
 * input is an explicit envelope:
 * - `{ status: 'live', representation, request? }`
 * - `{ status: 'loading' }`
 * - `{ status: 'unavailable', reason? }`
 * - `{ status: 'forbidden' }`
 * - `{ status: 'incomplete' }`
 *
 * A representation carried by any non-live envelope is deliberately ignored.
 * The output keeps widget classification in `widget.status`; availability is
 * disclosed separately in `widget.data.status` without fallback values.
 */
export function createRepositoryWidgetProjection(input = {}) {
  const repository = isObject(input?.repository) ? input.repository : null;
  const identityData = repositoryIdentityData(repository);
  const repositoryId = identityData.status === 'live'
    ? identityData.value.repositoryId
    : null;

  const treeSource = requireRepositoryIdentity(
    normalizeEnvelope(input?.rootTree),
    repositoryId,
  );
  const rootTree = validateRootTree(treeSource);
  const historySource = requireRepositoryIdentity(
    normalizeEnvelope(input?.commits),
    repositoryId,
  );
  const history = validateHistory(historySource, treeSource);
  const pullRequestSource = requireRepositoryIdentity(
    normalizeEnvelope(input?.pullRequests),
    repositoryId,
  );
  const pullRequests = validatePullRequests(pullRequestSource);
  const descriptionSource = requireRepositoryIdentity(
    normalizeEnvelope(input?.projectDescription),
    repositoryId,
  );

  const repositoryOverview = createRepositoryCodeOverview({
    tree: treeSource.state === 'live' ? treeSource.representation : null,
    commits: history.state === 'live' ? history.representation : null,
  });
  const rootOverview = createRepositoryCodeOverview({
    tree: rootTree.state === 'live' ? rootTree.representation : null,
  });

  const rootCount = derivedCountData(
    rootTree,
    rootTree.state === 'live' ? rootTree.representation.entries.length : null,
    ROOT_BOUNDARY,
  );
  const commitsCount = derivedCountData(
    history,
    history.state === 'live' ? history.representation.commits.length : null,
    HISTORY_BOUNDARY,
  );
  const pullRequestCount = derivedCountData(
    pullRequests,
    pullRequests.state === 'live' ? pullRequests.itemIds.length : null,
    PULL_REQUEST_BOUNDARY,
    { itemIds: pullRequests.state === 'live' ? [...pullRequests.itemIds] : [] },
  );

  const currentRef = scalarData(
    repositoryOverview.currentRef,
    [treeSource, history],
  );
  const latestCommit = scalarData(
    repositoryOverview.latestCommit,
    [history, treeSource],
  );
  const fileWorkbench = fileWorkbenchData(rootTree, rootOverview);
  const projectDocument = projectDocumentData(
    rootTree,
    descriptionSource,
    repositoryId,
  );
  const about = aboutData(projectDocument);

  const selfHref = identityData.status === 'live'
    ? advertisedHref(repository, SELF_REL)
    : null;
  const collectionHref = identityData.status === 'live'
    ? advertisedHref(repository, REPOSITORIES_NAVIGATION_REL)
    : null;
  const treeHref = identityData.status === 'live'
    ? advertisedHref(repository, CODE_TREE_REL)
    : null;
  const commitsHref = identityData.status === 'live'
    ? advertisedHref(repository, COMMITS_REL)
    : null;
  const pullRequestsHref = identityData.status === 'live'
    ? advertisedHref(repository, PULL_REQUESTS_REL)
    : null;
  const collection = relationData(identityData, collectionHref);
  const refresh = relationData(identityData, selfHref);

  const widgets = [
    widget(
      'repository-identity',
      'Repository identity',
      'live',
      'semantic-repository',
      false,
      identityData,
    ),
    widget(
      'code-navigation',
      'Code',
      'derived-live',
      'forge-code',
      treeHref != null,
      rootCount,
    ),
    widget(
      'commits-navigation',
      'Commits',
      'derived-live',
      'forge-commit',
      commitsHref != null,
      commitsCount,
    ),
    widget(
      'pull-requests-navigation',
      'Pull requests',
      'derived-live',
      'forge-pull-request',
      pullRequestsHref != null,
      pullRequestCount,
    ),
    widget(
      'current-ref',
      'Current ref',
      'live',
      'forge-branch-ref',
      false,
      currentRef,
    ),
    widget(
      'latest-commit',
      'Latest commit',
      'live',
      'forge-commit',
      commitsHref != null && latestCommit.status === 'live',
      latestCommit,
    ),
    widget(
      'repository-collection-action',
      'Repository collection',
      'live',
      'forge-collection',
      collection.status === 'live',
      collection,
    ),
    widget(
      'refresh-repository-action',
      'Refresh repository',
      'live',
      'forge-refresh',
      refresh.status === 'live',
      refresh,
    ),
    widget(
      'file-workbench',
      'File workbench',
      'live',
      'forge-directory',
      treeHref != null && fileWorkbench.status === 'live',
      fileWorkbench,
    ),
    widget(
      'project-document',
      'Project document',
      'live',
      'forge-file',
      false,
      projectDocument,
    ),
    widget(
      'about-summary',
      'About',
      'live',
      'semantic-codebase',
      false,
      about,
    ),
    widget(
      'repository-pulse',
      'Repository pulse',
      'derived-live',
      'forge-check-status',
      false,
      repositoryPulseData(commitsCount, pullRequestCount, rootCount),
    ),
    ...PLANNED_WIDGETS.map(plannedWidget),
  ];

  const counts = widgets.reduce((result, item) => {
    result[item.status] += 1;
    return result;
  }, { live: 0, 'derived-live': 0, planned: 0 });

  return deepFreeze({
    receiptId: RECEIPT_ID,
    inventory: { total: widgets.length, counts },
    widgets,
  });
}
