import { repositoryOnboarding, sshCloneUrl } from './repository-onboarding.js';
import { createRepositoryCodeOverview } from './repository-code-overview.js';
import { languageMeasurement } from './repository-languages.js';

// Pure V8 truth projection for BL-REQWEB-V8-PRODUCTION-COMPLETION-v1.
// The application layer supplies current representations in explicit state
// envelopes. This module performs no I/O, routing, rendering, or platform work.

const RECEIPT_ID = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';

const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

const ROOT_BOUNDARY = 'complete root level';
const HISTORY_BOUNDARY = 'complete bounded history';
const PULL_REQUEST_BOUNDARY = 'current collection';
const UNAVAILABLE_LOCAL_REF_LABEL = 'Current ref';

// The first five forms belong to the primary toolbar; the final four belong to
// the unboxed sidebar. Their sequence is the V8 rendering contract.
const PLANNED_WIDGETS = [
  {
    widgetId: 'planned-branch-selector',
    iconId: 'forge-branch-ref',
    reason: 'No selection',
  },
  {
    widgetId: 'planned-branches-destination',
    label: 'Branches',
    iconId: 'forge-branch-ref',
    reason: 'Absent',
  },
  {
    widgetId: 'planned-tags-destination',
    label: 'Tags',
    iconId: 'forge-branch-ref',
    reason: 'Absent',
  },
  {
    widgetId: 'planned-go-to-file',
    label: 'Go to file',
    iconId: 'forge-file',
    reason: 'No browser',
  },
  {
    widgetId: 'planned-add-file',
    label: 'Add file',
    iconId: 'forge-file',
    reason: 'No write',
  },
  {
    widgetId: 'planned-releases',
    label: 'Releases',
    iconId: 'forge-release',
    reason: 'Release relation unavailable',
  },
  {
    widgetId: 'planned-packages-artifacts',
    label: 'Packages / Artifacts',
    iconId: 'forge-package-artifact',
    reason: 'Package or artifact relation unavailable',
  },
  {
    widgetId: 'planned-contributors',
    label: 'Contributors',
    iconId: 'semantic-users',
    reason: 'Contributor relation unavailable',
  },
  {
    widgetId: 'planned-languages',
    label: 'Languages',
    iconId: 'semantic-codebase',
    reason: 'Language data unavailable',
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
  const itemIds = sourceValue.representation.state === 'closed' || typeof sourceValue.representation.q === 'string'
    ? pullRequests.map((review) => nonBlankString(review?.pullRequestId))
    : pullRequests.map(nonBlankString);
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

function widget(widgetId, label, status, iconId, interactive, data) {
  return { widgetId, label, status, iconId, interactive, data };
}

function plannedWidget(definition, currentRef) {
  const label = definition.label
    ?? nonBlankString(currentRef?.value?.shortName)
    ?? UNAVAILABLE_LOCAL_REF_LABEL;
  return widget(
    definition.widgetId,
    label,
    'planned',
    definition.iconId,
    false,
    {
      status: 'planned',
      reason: definition.reason,
    },
  );
}

/**
 * Builds the immutable V8 repository truth model.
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
    pullRequests.representation?.page?.truncated || pullRequests.representation?.page?.after != null
      ? 'current page' : PULL_REQUEST_BOUNDARY,
    { itemIds: pullRequests.state === 'live' ? [...pullRequests.itemIds] : [] },
  );

  const references = requireRepositoryIdentity(normalizeEnvelope(input?.refs), repositoryId);
  const discovered = references.state === 'live'
    ? repositoryOnboarding(repository, { representation: references.representation })
    : null;
  const discoveredRef = discovered?.ref == null ? null : {
    name: discovered.ref,
    shortName: discovered.branch,
    unborn: !Object.hasOwn(references.representation.defaultBranch, 'fullCommitOid'),
  };
  const pinnedCommit = input?.selectedCommitId;
  const pinnedRef = pinnedCommit != null && [treeSource, history].some(value =>
    value.state === 'live' && representationTip(value.representation) === pinnedCommit)
    ? discoveredRef != null && references.representation.defaultBranch.fullCommitOid === pinnedCommit
      ? discoveredRef
      : { name: pinnedCommit, shortName: `Commit ${pinnedCommit.slice(0, 12)}`, pinned: true }
    : null;
  const currentRef = scalarData(
    pinnedCommit != null ? pinnedRef : repositoryOverview.currentRef ?? discoveredRef,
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

  const cloneUrl = identityData.status === 'live' ? sshCloneUrl(repository) : null;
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
      'Captured commit',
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
      'file-workbench',
      'File workbench',
      'live',
      'forge-directory',
      treeHref != null && fileWorkbench.status === 'live',
      fileWorkbench,
    ),
    widget(
      'about-summary',
      'About',
      'live',
      'semantic-codebase',
      about.status === 'live' && treeHref != null,
      about,
    ),
    widget('code-clone', 'Code', 'live', 'forge-code', cloneUrl != null,
      cloneUrl == null ? unavailableData('ssh-unavailable') : liveData({ href: cloneUrl })),
    ...PLANNED_WIDGETS.map((definition) => {
      if (definition.widgetId !== 'planned-languages' || !advertisedHref(repository, 'urn:magrathea-git:rel:languages')) {
        return plannedWidget(definition, currentRef);
      }
      const source = normalizeEnvelope(input.languages);
      const report = source.state === 'live' ? languageMeasurement(source.representation, repositoryId) : null;
      const data = report ? liveData(detachedCopy(report)) : dataFromSourceState(source);
      return widget('repository-languages', 'Languages', 'live', definition.iconId, report != null, data);
    }),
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
