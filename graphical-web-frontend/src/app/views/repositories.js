import { createRepositoryShareMenu, restoreRepositoryShareMenu } from './repository-share.js';
import { supportsCommitChangedObject, supportsCommitDetailContext, supportsCommitDetailCopies, supportsCommitDetailFileFilter,
  supportsCommitDetailWhitespace, supportsCommitPath, supportsComparisonAncestor, supportsComparisonCommitSide, supportsComparisonContext,
  supportsComparisonPatchEquivalence, supportsComparisonRenameMode, supportsSearchPath } from '../hal-client.js';
import { fileSource } from './source-lines.js';
import { createBranchInventory } from './repository-branches.js';
import { createRepositorySettings } from './repository-settings.js';
import { createTagInventory } from './repository-tags.js';
import { createCommitReferences, createCommitContainment, createHistoryTagLabels, historyTagWindow } from './commit-references.js';
import { createMergeCombinedDiff } from './commit-merge-diff.js';
import { createCommitReviewPanel } from './commit-review-panel.js';
import { createCommitGraph } from './commit-graph.js';
import { createCommitDiffLayout, createSplitDiff } from './commit-split-diff.js';
import { createAttachmentDownloadAction, createSourceArchiveActions } from './source-archive-actions.js';
import { fileLineHref } from '../source-lines.js';
import { reviewersResource } from '../reviewers.js';
import { createReviewersPanel } from './reviewers.js';
import { evidenceResource } from '../review-evidence.js';
import { createReviewChecksView, createReviewEvidenceView } from './review-evidence.js';
import { closeReviewResource } from '../review-closing.js';
import { createReviewClosingView } from './review-closing.js';
import { isRecordedCommit, recordedComparison, reviewOpeningHref } from '../review-opening.js';
import { createReviewOpeningForm } from './review-opening.js';
import { createReviewFilesView } from './review-files.js';
import { createDiffFileVersionActions } from './diff-file-versions.js';
import { createReviewCommitsView } from './review-commits.js';
import { reviewWorkspaceLinks } from '../review-workspace.js';
import { commentSubmissionResource } from '../review-conversation.js';
import { createReviewConversationView } from './review-conversation.js';
import {
  appendViewChildren,
  clearView,
  createErrorReference,
  createLoadingStatus,
  createSectionHeading,
  createStatusPanel,
  createViewElement,
  copyButton,
  ERROR_REFERENCE_GUIDANCE,
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';
import { sshCloneUrl, repositoryOnboarding, firstPushCommands, shellQuote } from '../repository-onboarding.js';
import { decodeBase64Utf8 } from '../repository-code-overview.js';
import { projectDocumentHeadings } from '../project-document-headings.js';
import { fileChangeSelection } from '../repository-file-edit.js';
import { createFileEditor } from './file-editor.js';
import {
  projectBreadcrumbLabels,
  projectRepositoryLocalName,
} from '../local-label-projection.js';
import { createRepositoryWidgetProjection } from '../repository-widget-projection.js';
import { repositoryRevisions } from '../repository-revisions.js';
import { format, isCommitFileFilter, isRepositoryActivityRoute, isRepositoryAnalyticsRoute, isRepositoryCodeOverview } from '../route-codec.js';
import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { createBranchFeedControl, createCommitSearchView } from './commit-search.js';
import { createBlameView } from './file-blame.js';
import { createLanguageSection } from './repository-languages.js';
import { createCommitAuthorsView } from './repository-commit-authors.js';
import { createRepositoryAnalyticsView, refreshRepositoryAnalyticsPanels } from './repository-analytics.js';
import { createPushActivityView } from './repository-push-activity.js';
import { createReviewActivityView } from './repository-review-activity.js';
import { addStatisticsDisclosure } from './repository-statistics.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';
import { isReviewTitleQuery, nextReviewPage, reviewCollectionHref } from '../pull-request-page.js';
import { diffFileVersionHrefs, entryFileReadHref, linkedEntryReadHref, linkedEntryResource, rawFileHref, selectedCommitMailboxPatch, selectedCommitPatch, selectedSourceArchive } from '../file-download.js';
import { createFileTreeView } from './file-tree.js';
import { createSubmoduleView } from './submodule.js';
import { createSymlinkView } from './symlink.js';
import { createFileFinderView } from './file-finder.js';
import { createFileHistoryView } from './file-history.js';
import { createFileReviewPanel } from './file-review-panel.js';
import { createIconImage } from '../../ui/icon-registry.js';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const TOOLBAR_WIDGET_IDS = Object.freeze([
  'planned-branch-selector',
  'planned-branches-destination',
  'planned-tags-destination',
  'planned-go-to-file',
  'planned-add-file',
  'code-clone',
]);
const SIDEBAR_WIDGET_IDS = Object.freeze([
  'planned-releases',
  'planned-packages-artifacts',
  'planned-contributors',
  'planned-languages',
]);

function relationHref(resource, relation) {
  const value = resource?._links?.[relation];
  const link = Array.isArray(value) ? value[0] : value;
  return typeof link?.href === 'string' && link.href.trim() ? link.href : null;
}

function repositoryDisplay(repository) {
  const projection = projectRepositoryLocalName(repository);
  const canonicalPath = projection.canonicalContext.canonicalPath
    ?? projection.canonicalContext.canonicalRoute;
  const namespace = projection.canonicalContext.owningNamespace;
  const namespaceProjection = namespace == null
    ? null
    : projectBreadcrumbLabels(namespace);
  const namespaceLabels = namespaceProjection?.status === 'available'
    ? namespaceProjection.labels
    : [];
  const owningNamespace = namespaceLabels.length > 0
    ? namespaceLabels.join('/')
    : namespace;

  if (projection.status !== 'available') {
    return {
      available: false,
      title: 'Repository name unavailable',
      canonicalPath,
      owningNamespace,
      accessibleLabel: `Repository name unavailable (${readableReason(projection.reason)})`,
      reason: projection.reason,
    };
  }
  return {
    available: true,
    title: projection.localName,
    canonicalPath,
    owningNamespace,
    accessibleLabel: `Repository ${projection.localName}${namespaceLabels.length > 0
      ? ` in ${namespaceLabels.join(' / ')}`
      : ''}`,
    reason: null,
  };
}

function repositoryTitle(_state, repository) {
  return repositoryDisplay(repository).title;
}

function canonicalRouteHref(descriptor) {
  try {
    return format(descriptor);
  } catch {
    return null;
  }
}

function repositoryRouteHref(state, kind, extra = {}) {
  if (state?.selectionPinned && state?.selectedCommitId != null && ['repository-code', 'repository-commits'].includes(kind)) {
    kind = kind.replace('repository-', 'repository-revision-');
    extra = { ...extra, commitId: state.selectedCommitId };
  }
  return canonicalRouteHref({
    kind,
    repositoryId: state?.representation?.repositoryId,
    ...extra,
  });
}

function groupRouteHref(state, repository) {
  const groupId = state?.parentGroup?.groupId ?? repository?.parentGroupId;
  return canonicalRouteHref({ kind: 'group', groupId });
}

function explicitEnvelopeStatus(envelope) {
  return [
    'live',
    'loading',
    'unavailable',
    'forbidden',
    'incomplete',
  ].includes(envelope?.status)
    ? envelope.status
    : null;
}

// Router state is transport-facing. Translate it once before it reaches the
// pure V8 projection so loading and failure flags always suppress retained data.
function projectionEnvelope(envelope) {
  const request = envelope?.request === undefined
    ? {}
    : { request: envelope.request };
  if (envelope?.loading === true) {
    return { status: 'loading', ...request };
  }
  if (envelope?.offline === true) {
    return {
      status: 'unavailable',
      reason: envelope?.reason ?? 'unavailable',
      ...request,
    };
  }
  const status = explicitEnvelopeStatus(envelope);
  if (status != null && status !== 'live') {
    return {
      status,
      ...(envelope?.reason == null ? {} : { reason: envelope.reason }),
      ...request,
    };
  }
  if (envelope?.representation != null) {
    return { status: 'live', representation: envelope.representation, ...request };
  }
  return {
    status: 'unavailable',
    reason: envelope?.reason ?? 'unavailable',
    ...request,
  };
}

function projectionFromState(state) {
  return createRepositoryWidgetProjection({
    repository: state?.representation,
    selectedCommitId: state?.selectedCommitId,
    refs: projectionEnvelope(state?.refs),
    languages: projectionEnvelope(state?.languages),
    rootTree: projectionEnvelope(state?.rootTree),
    commits: projectionEnvelope(state?.commits),
    pullRequests: projectionEnvelope(state?.pullRequests),
    projectDescription: projectionEnvelope(state?.projectDescription),
  });
}

function indexWidgets(projection) {
  return Object.fromEntries(
    projection.widgets.map((widget) => [widget.widgetId, widget]),
  );
}

function widgetAttributes(widget, attributes = {}) {
  return {
    ...attributes,
    'data-widget-id': widget.widgetId,
    'data-widget-status': widget.status,
    'data-widget-data-status': widget.data?.status ?? widget.status,
  };
}

function createWidgetIcon(widget, {
  label = widget.label,
  actionable = false,
  width = 16,
  height = width,
  className = null,
} = {}) {
  const image = createIconImage(widget.iconId, {
    visibleLabel: label,
    actionable,
    width,
    height,
  });
  if (className != null) image.className = className;
  return image;
}

function readableReason(reason) {
  if (typeof reason !== 'string' || !reason.trim()) return null;
  return reason.replaceAll('-', ' ');
}

function availabilityMessage(data, label) {
  if (data?.status === 'loading') return `${label} updating.`;
  const reason = readableReason(data?.reason);
  return `${label} unavailable${reason == null ? '' : `: ${reason}`}.`;
}

function createAvailabilityDisclosure(data, label, className = 'widget-availability') {
  return createViewElement('p', {
    className: `${className} ${className}--${data?.status ?? 'unavailable'}`,
    text: availabilityMessage(data, label),
    attributes: { role: 'status', 'aria-live': 'polite' },
  });
}

function createRepositoryReadIssue(target, read, state, router) {
  const { issue, failureReference } = read ?? {};
  const commitRoot = target === 'tree' && state.route?.kind === 'repository-revision-code';
  const item = target === 'file' ? 'file' : commitRoot ? 'commit' : 'directory';
  const message = failureReference ? ERROR_REFERENCE_GUIDANCE : commitRoot && issue === 'missing'
    ? 'This commit is unavailable in this repository.' : repositoryReadMessage(issue, item);
  if (!message) return null;
  const supportsRetry = target === 'file'
    || state.route?.kind === 'repository-tree' || isRepositoryCodeOverview(state.route);
  const retryable = canRetryRepositoryRead(issue, failureReference) && supportsRetry && typeof router?.retryRepositoryRead === 'function';
  const title = failureReference && target === 'tree' && isRepositoryCodeOverview(state.route)
    ? 'Repository files unavailable' : `${item[0].toUpperCase()}${item.slice(1)} unavailable`;
  const panel = createStatusPanel({
    tone: 'danger',
    title,
    message,
    ...(failureReference ? { role: 'alert', live: 'assertive' } : {}),
    ...(retryable ? {
      actionLabel: 'Try again',
      onAction: async () => {
        const current = await router.retryRepositoryRead(target, state.routeHref);
        const document = globalThis.document;
        if (current && document && document.activeElement === document.body) {
          document.querySelector(`[data-repository-read="${target}"]`)?.focus();
        }
      },
    } : {}),
  });
  panel.setAttribute('data-read-issue', failureReference ? 'internal-error' : issue);
  return [panel, failureReference ? createErrorReference(failureReference, `data-${target}-error-reference`) : null];
}

function collectionNavigationAction(state, repository, router) {
  if (typeof router?.goGroup !== 'function'
    || (state?.parentGroup == null
      && !(typeof state?.groupHref === 'string' && state.groupHref.trim()))) {
    return null;
  }
  const trail = Array.isArray(state?.breadcrumbs)
    ? state.breadcrumbs.slice(0, -1)
    : [];
  const destination = state.parentGroup ?? state.groupHref;
  return () => { void router.goGroup(destination, null, trail); };
}

function createNamespaceContext({ widget, state, router, display }) {
  const repository = state?.representation ?? {};
  const action = collectionNavigationAction(state, repository, router);
  const href = groupRouteHref(state, repository);
  const halHref = widget.data.status === 'live' ? widget.data.value.href : null;
  const actionable = widget.interactive
    && href != null
    && halHref != null
    && typeof action === 'function';
  const namespaceLabel = display.owningNamespace ?? 'Owning namespace unavailable';
  const node = createViewElement(actionable ? 'a' : 'div', {
    className: `repository-namespace-context${actionable ? ' advertised-link' : ' advertised-link-inert'}`,
    attributes: widgetAttributes(widget, actionable
      ? {
        href,
        'aria-label': `Owning namespace ${namespaceLabel}`,
        'data-hal-relation': REPOSITORIES_NAVIGATION_REL,
        'data-hal-href': halHref,
      }
      : { 'aria-disabled': 'true' }),
  });
  appendViewChildren(
    node,
    createWidgetIcon(widget, {
      label: namespaceLabel,
      actionable,
      width: 16,
      height: 16,
    }),
  );
  const copy = createViewElement('span', { className: 'repository-context-copy' });
  appendViewChildren(
    copy,
    createViewElement('span', {
      className: 'repository-context-kicker',
      text: 'Owning namespace',
    }),
    createViewElement('span', {
      className: 'repository-namespace-label',
      text: namespaceLabel,
      attributes: { 'data-primary-label': '' },
    }),
  );
  appendViewChildren(node, copy);
  if (actionable) {
    node.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      action();
    });
  }
  return node;
}

function createCurrentRefContext(widget) {
  const live = widget.data.status === 'live';
  const node = createViewElement('div', {
    className: 'repository-ref repository-current-ref',
    attributes: widgetAttributes(widget, live
      ? {
        'data-repository-ref': widget.data.value.name,
        title: widget.data.value.name,
      }
      : {}),
  });
  appendViewChildren(
    node,
    createWidgetIcon(widget, { label: widget.label, width: 16, height: 16 }),
  );
  const copy = createViewElement('span', { className: 'repository-context-copy' });
  appendViewChildren(copy, createViewElement('span', {
    className: 'repository-context-kicker',
    text: live && widget.data.value.unborn ? 'Unborn default branch'
      : live && widget.data.value.pinned ? 'Selected commit' : 'Current ref',
  }));
  if (live) {
    appendViewChildren(copy, createViewElement('code', {
      className: 'repository-canonical-ref',
      text: widget.data.value.name,
    }));
  } else {
    appendViewChildren(copy, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'repository-ref-availability',
    ));
  }
  appendViewChildren(node, copy);
  return node;
}

function createRepositoryIdentity({ state, router, widgets }) {
  const identity = widgets['repository-identity'];
  const repository = state?.representation ?? {};
  const display = repositoryDisplay(repository);
  const canonicalPath = display.canonicalPath
    ?? (identity.data.status === 'live' ? identity.data.value.canonicalPath : null);
  const selfHref = relationHref(repository, 'self');
  const header = createViewElement('header', {
    className: 'repository-header repository-identity',
    attributes: widgetAttributes(identity, {
      'data-repository-id': repository.repositoryId,
      'data-repository-path': canonicalPath,
      ...(selfHref == null ? {} : { 'data-hal-href': selfHref }),
      'aria-labelledby': 'repository-page-title',
    }),
  });
  appendViewChildren(header, createWidgetIcon(identity, {
    label: display.title,
    width: 20,
    height: 20,
    className: 'repository-identity__icon',
  }));
  const copy = createViewElement('div', { className: 'repository-identity__copy' });
  appendViewChildren(
    copy,
    createViewElement('span', {
      className: 'repository-kind',
      text: 'Repository',
    }),
    createViewElement('h1', {
      text: display.title,
      attributes: {
        id: 'repository-page-title',
        tabindex: '-1',
        'aria-label': display.accessibleLabel,
      },
    }),
    canonicalPath == null ? null : createViewElement('span', {
      className: 'repository-canonical-path',
      text: canonicalPath,
      attributes: { 'aria-label': `Canonical repository path ${canonicalPath}` },
    }),
  );
  if (!display.available || identity.data.status !== 'live') {
    appendViewChildren(copy, createAvailabilityDisclosure(
      display.available
        ? identity.data
        : { status: 'unavailable', reason: display.reason },
      display.available ? 'Repository identity' : 'Repository display name',
      'identity-availability',
    ));
  }
  const share = createRepositoryShareMenu(state);
  const hasDedicatedContext = isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route)
    || [
      'repository-branches', 'repository-settings', 'repository-tags', 'repository-tree', 'repository-commit', 'repository-compare',
      'repository-blob', 'repository-submodule', 'repository-symlink', 'repository-file-history', 'repository-blame',
      'repository-commit-search', 'repository-revision-graph', 'repository-revision-authors', 'repository-file-search',
      'repository-code-search', 'repository-file-tree', 'repository-raw-file', 'repository-review-conversation',
    ].includes(state.route?.kind);
  const currentRef = hasDedicatedContext ? null : createCurrentRefContext(widgets['current-ref']);
  appendViewChildren(
    header,
    copy,
    createNamespaceContext({
      widget: widgets['repository-collection-action'],
      state,
      router,
      display,
    }),
    share ? appendViewChildren(createViewElement('div', { className: 'repository-header-actions' }), currentRef, share)
      : currentRef,
  );
  return header;
}

function createRepositoryTab({ widget, rel, href, halHref, active, parentOfCurrent = false, localParent = false, onActivate, showDataState = true }) {
  const item = createViewElement('li', { className: 'repository-tab-item' });
  const mayNavigateToParent = parentOfCurrent && localParent;
  const linkAvailable = (!active || parentOfCurrent)
    && (widget.interactive || mayNavigateToParent)
    && href != null
    && (halHref != null || mayNavigateToParent)
    && typeof onActivate === 'function';
  const attributes = widgetAttributes(widget, {
    ...(active ? { 'aria-current': parentOfCurrent ? 'location' : 'page' } : {}),
    ...(halHref == null ? {} : {
      'data-hal-relation': rel,
      'data-hal-href': halHref,
    }),
    ...(!active && !linkAvailable ? { 'aria-disabled': 'true' } : {}),
  });
  const tab = createViewElement(linkAvailable ? 'a' : 'span', {
    className: [
      'repository-tab',
      'section-tab',
      active ? 'repository-tab--active section-tab--active' : '',
      linkAvailable || active ? '' : 'repository-tab--inert',
    ].filter(Boolean).join(' '),
    attributes: linkAvailable ? { ...attributes, href } : attributes,
  });
  appendViewChildren(
    tab,
    createWidgetIcon(widget, {
      label: widget.label,
      actionable: linkAvailable,
      width: 16,
      height: 16,
    }),
    createViewElement('span', {
      className: 'repository-tab-label section-tab__label',
      text: widget.label,
      attributes: { 'data-primary-label': '' },
    }),
  );
  if (showDataState && widget.data.status !== 'derived-live') {
    appendViewChildren(tab, createViewElement('span', {
      className: 'repository-tab-state',
      text: widget.data.status === 'loading' ? 'Updating' : 'Unavailable',
    }));
  }
  if (linkAvailable) {
    tab.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      onActivate();
    });
  }
  appendViewChildren(item, tab);
  return item;
}

function createRepositoryTabs({ state, router, widgets }) {
  const activeSection = ['repository-branches', 'repository-settings', 'repository-tags', 'repository-compare', 'repository-file-history', 'repository-blame', 'repository-commit-search'].includes(state?.route?.kind) ? 'detail' : (state?.section ?? 'code');
  const individualReview = state?.route?.kind === 'repository-pull-request';
  const selectedFile = ['repository-blob', 'repository-submodule', 'repository-symlink'].includes(state.route?.kind);
  const reportDetail = state.route?.kind === 'repository-revision-authors' || isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route);
  const showDataState = activeSection !== 'detail' && !individualReview && !selectedFile && !reportDetail
    && !['repository-tree', 'repository-file-search', 'repository-code-search', 'repository-file-tree', 'repository-raw-file',
      'repository-review-conversation'].includes(state.route?.kind);
  const history = currentEnvelopeRepresentation(state.commits);
  const hasHistoryWindow = history?.repositoryId === state.representation?.repositoryId
    && history?.capturedTip != null && (state.selectedCommitId == null || history.capturedTip === state.selectedCommitId)
    && Array.isArray(history.commits) && history.commits.length > 0
    && (history.page?.cursor != null || history.page?.nextCursor != null || history.page?.limitReached === true);
  const code = state?.code ?? { tree: null, commits: null, pullRequests: null };
  const nav = createViewElement('nav', {
    className: 'repository-tab-nav section-tabs',
    attributes: { 'aria-label': 'Repository sections' },
  });
  const tabs = createViewElement('ul', {
    className: 'repository-tabs section-tabs__inner',
  });
  appendViewChildren(
    tabs,
    createRepositoryTab({
      widget: widgets['code-navigation'],
      rel: CODE_TREE_REL,
      href: repositoryRouteHref(state, 'repository-code'),
      halHref: code.tree,
      active: activeSection === 'code',
      parentOfCurrent: selectedFile || reportDetail,
      showDataState,
      onActivate: typeof router?.goCode === 'function'
        ? () => { void router.goCode(); }
        : null,
    }),
    createRepositoryTab({
      widget: widgets['commits-navigation'],
      rel: COMMITS_REL,
      href: repositoryRouteHref(state, 'repository-commits'),
      halHref: code.commits,
      active: activeSection === 'commits' || state.route?.kind === 'repository-commit-search',
      showDataState: showDataState && !hasHistoryWindow,
      onActivate: typeof router?.goCommits === 'function'
        ? () => { void router.goCommits(); }
        : null,
    }),
    createRepositoryTab({
      widget: widgets['pull-requests-navigation'],
      rel: PULL_REQUESTS_REL,
      href: repositoryRouteHref(state, 'repository-pull-requests'),
      halHref: code.pullRequests,
      active: activeSection === 'pull-requests',
      parentOfCurrent: individualReview,
      localParent: code.reviewDetailBase != null,
      showDataState: showDataState && !(activeSection === 'pull-requests' && state.pullRequests?.retryRequest != null),
      onActivate: typeof router?.goPullRequests === 'function'
        ? () => { void router.goPullRequests(); }
        : null,
    }),
  );
  appendViewChildren(nav, tabs);
  return nav;
}

function createChevronIcon(label) {
  const image = createIconImage('forge-chevron', {
    visibleLabel: label,
    actionable: false,
    width: 16,
    height: 16,
  });
  image.className = 'control-chevron';
  return image;
}

function controlSurfaceClass(widgetId) {
  switch (widgetId) {
    case 'planned-branch-selector':
      return 'control-shape--selector';
    case 'planned-branches-destination':
    case 'planned-tags-destination':
      return 'control-shape--destination';
    case 'planned-go-to-file':
      return 'control-shape--input';
    case 'planned-add-file':
      return 'control-shape--button';
    case 'code-clone':
      return 'control-shape--primary';
    default:
      return '';
  }
}

function plannedControlClass(widgetId) {
  return widgetId === 'code-clone' ? 'planned-control--code' : widgetId.replace('planned-', 'planned-control--');
}

function createPlannedToolbarControl(widget) {
  const reasonId = `${widget.widgetId}-reason`;
  const root = createViewElement('div', {
    className: `planned-control ${plannedControlClass(widget.widgetId)}`,
    attributes: widgetAttributes(widget, {
      'data-control-id': widget.widgetId,
      'data-control-class': widget.status === 'planned' ? 'planned-inert' : 'unavailable',
      ...(widget.status === 'planned' ? { 'data-planned-location': 'toolbar' } : { 'aria-label': 'SSH clone unavailable' }),
      'data-interaction': 'none',
      'aria-disabled': 'true',
      'aria-describedby': reasonId,
    }),
  });
  const surface = createViewElement('span', {
    className: `control-shape ${controlSurfaceClass(widget.widgetId)}`,
    attributes: { 'data-control-surface': '' },
  });
  appendViewChildren(surface, createWidgetIcon(widget, {
    label: widget.label,
    width: 16,
    height: 16,
  }));
  appendViewChildren(surface, createViewElement('span', {
    text: widget.label,
    attributes: { 'data-primary-label': '' },
  }));

  if (widget.widgetId === 'planned-add-file') {
    const split = createViewElement('span', {
      className: 'split-boundary',
      attributes: { 'data-split-boundary': '' },
    });
    appendViewChildren(split, createChevronIcon(widget.label));
    appendViewChildren(surface, split);
  } else if (widget.widgetId === 'planned-branch-selector'
    || widget.widgetId === 'code-clone') {
    appendViewChildren(surface, createChevronIcon(widget.label));
  }

  const meta = createViewElement('small', { className: 'control-meta' });
  appendViewChildren(
    meta,
    createViewElement('strong', { text: widget.status === 'planned' ? 'Planned' : 'Unavailable' }),
    createViewElement('span', {
      className: 'planned-reason',
      text: widget.data.reason,
      attributes: { id: reasonId },
    }),
  );
  appendViewChildren(root, surface, meta);
  return root;
}

function createCloneControl(widget, panels) {
  if (!widget.interactive) {
    return createPlannedToolbarControl({ ...widget, data: { ...widget.data, reason: 'SSH' } });
  }
  const url = widget.data.value.href;
  const root = createViewElement('details', {
    className: 'repository-clone planned-control--code',
    attributes: widgetAttributes(widget, { 'data-control-id': 'code-clone' }),
  });
  const summary = createViewElement('summary', {
    className: 'control-shape control-shape--primary',
    attributes: { 'aria-label': 'Code: clone with SSH', 'data-control-surface': '' },
  });
  appendViewChildren(summary,
    createWidgetIcon(widget, { label: 'Code', width: 16, height: 16 }),
    createViewElement('span', { text: 'Code', attributes: { 'data-primary-label': '' } }),
    createChevronIcon('Code'));
  const panel = createViewElement('div', { className: 'clone-panel', attributes: { hidden: '', id: 'repository-clone-panel', 'aria-label': 'Clone with SSH' } });
  summary.setAttribute('aria-controls', 'repository-clone-panel');
  const input = createViewElement('input', {
    className: 'clone-url', attributes: { type: 'text', readonly: '', value: url, 'aria-label': 'SSH clone URL' },
  });
  input.addEventListener('click', () => input.select());
  appendViewChildren(panel,
    createViewElement('h3', { text: 'Clone with SSH' }),
    createViewElement('p', {
      text: 'On the first SSH connection, compare the server’s SHA256 fingerprint with “SSH Git host key” in the installation’s startup log. '
        + 'Continue only when the fingerprints match. Check with the installation operator if the fingerprint changes.',
    }),
    input,
    ...copyButton(url, 'clone-url', 'Copy URL'),
    createViewElement('pre', { className: 'clone-command', text: `git clone ${shellQuote(url)}` }),
    ...copyButton(`git clone ${shellQuote(url)}`, 'clone-command', 'Copy clone command'),
    createViewElement('p', { text: 'Use an SSH key registered for this repository.' }));
  root.addEventListener('toggle', () => {
    panel.hidden = !root.open;
    if (!root.open) return;
    const box = summary.getBoundingClientRect();
    // Anchor the fixed panel to the control within the visible viewport.
    panel.style.left = `${Math.max(12, Math.min(box.right - panel.offsetWidth, window.innerWidth - panel.offsetWidth - 12))}px`;
    const below = window.innerHeight - box.bottom - 18;
    const above = box.top - 18;
    const openBelow = below >= 260 || below >= above;
    panel.style.maxHeight = `${Math.max(100, openBelow ? below : above)}px`;
    panel.style.top = `${openBelow ? box.bottom + 6 : Math.max(12, box.top - panel.offsetHeight - 6)}px`;
  });
  const closeOnEscape = event => {
    if (event.key === 'Escape') { root.open = false; summary.focus(); }
  };
  root.addEventListener('keydown', closeOnEscape);
  panel.addEventListener('keydown', closeOnEscape);
  appendViewChildren(root, summary);
  panels.push(panel);
  return root;
}

function createRepositorySetup(state, router) {
  if (state?.refs == null) return null;
  const repository = state.representation;
  const onboarding = repositoryOnboarding(repository, state.refs);
  const marker = createViewElement('div', {
    attributes: { 'data-onboarding-state': onboarding.status },
  });
  if (onboarding.status === 'loading' || onboarding.status === 'populated') return null;
  if (onboarding.status === 'unavailable') {
    if (state?.tree?.offline && !hasRevisionLoadStatus(state.refs)) appendViewChildren(marker, createStatusPanel({
      tone: 'notice', title: 'Repository state unavailable',
      message: 'The Git references could not be read. Reload to try again.',
    }));
    return marker;
  }
  if (state.selectionPinned) return null;
  marker.className = 'repository-setup';
  appendViewChildren(marker,
    createViewElement('h2', { text: 'This repository is empty' }),
    createFileEditor(fileChangeSelection(state, 'initialize'), router),
    createFileEditor(fileChangeSelection(state, 'initialize-upload'), router),
    createViewElement('p', { text: `Push your first commit to ${onboarding.branch} to see your files here.` }));
  const commands = firstPushCommands(repository, onboarding, sshCloneUrl(repository));
  if (commands == null) {
    appendViewChildren(marker, createViewElement('p', {
      text: 'SSH clone unavailable. Enable the SSH listener to get clone and push instructions.',
    }));
    return marker;
  }
  appendViewChildren(marker, createViewElement('p', {
    text: 'Use a registered SSH key and configure your Git user.name and user.email before committing. Commands below use a POSIX shell.',
  }));
  for (const [kind, title, hint] of [
    ['new', 'Create a new repository', 'Run in a directory where a new project folder can be created.'],
    ['existing', 'Push an existing repository', 'Run inside a local repository with at least one commit. The commands preserve an existing origin and its upstream settings.'],
  ]) {
    appendViewChildren(marker,
      createViewElement('h3', { text: title }),
      createViewElement('p', { text: hint }),
      createViewElement('pre', { text: commands[kind], attributes: { 'data-setup': kind } }),
      ...copyButton(commands[kind], `setup-${kind}`, 'Copy commands'));
  }
  return marker;
}

function hasRevisionLoadStatus(refs) {
  return Boolean(refs?.loading || refs?.issue || refs?.failureReference);
}

function createRevisionLoadStatus(state, router) {
  const refs = state.refs;
  if (!hasRevisionLoadStatus(refs)) return null;
  const region = createViewElement('div', {
    className: 'repository-revision-status', attributes: { 'data-revision-load-status': '', tabindex: '-1' },
  });
  if (refs.loading) return appendViewChildren(region, createViewElement('p', {
    text: 'Loading revisions…', attributes: { role: 'status' },
  }));
  const { issue, failureReference, retryHref } = refs;
  const concealed = issue === 'access-denied' || issue === 'missing';
  const message = failureReference ? ERROR_REFERENCE_GUIDANCE : concealed ? undefined : repositoryReadMessage(issue);
  const codeUnavailable = isRepositoryCodeOverview(state.route) && state.tree?.offline;
  const title = concealed ? 'Repository references unavailable.' : codeUnavailable ? 'Repository state unavailable' : 'Revisions unavailable';
  const retry = Boolean(retryHref) && typeof router.retryRepositoryRead === 'function';
  if (retry) setViewAttribute(region, 'data-revision-load-retry', '');
  return appendViewChildren(region, createStatusPanel({
    tone: 'danger', role: 'alert', live: 'assertive', title, message,
    ...(retry ? { actionLabel: 'Try again', onAction: () => { void router.retryRepositoryRead('revisions', state.routeHref); } } : {}),
  }), failureReference && createErrorReference(failureReference, 'data-revision-load-reference'));
}

function createRevisionSelector(state, router, fallback) {
  const groups = repositoryRevisions(state?.representation, state?.refs);
  const canJump = canOpenCommit(state, router);
  if (groups == null || !state?.code?.tree || !state?.code?.commits
    || typeof router?.selectRevision !== 'function') {
    let base = null;
    if (!state?.code?.refs) base = createPlannedToolbarControl(fallback);
    else if (!hasRevisionLoadStatus(state.refs)) base = createViewElement('p', {
      text: 'Revisions unavailable', attributes: { role: 'status' },
    });
    if (!canJump) return base;
    const region = createViewElement('div', { className: 'revision-selector revision-selector--fallback' });
    const trigger = createViewElement('button', {
      text: 'Go to commit', attributes: { type: 'button', 'data-open-commit-jump': '' },
    });
    trigger.addEventListener('click', () => openCommitJump(trigger));
    appendViewChildren(region, base, trigger);
    return region;
  }
  const container = createViewElement('div', {
    className: 'revision-selector', attributes: { 'data-control-id': 'revision-selector' },
  });
  const label = createViewElement('label', {
    className: 'visually-hidden', text: 'Revision', attributes: { for: 'repository-revision' },
  });
  const select = createViewElement('select', {
    attributes: { id: 'repository-revision', 'aria-label': 'Select revision', 'aria-describedby': 'revision-window',
      'data-control-surface': '', 'data-primary-label': '' },
  });
  const defaultBranch = state.refs?.representation?.defaultBranch;
  const tree = state.tree?.representation;
  const captured = tree?.repositoryId === state.representation?.repositoryId ? tree?.commitId : undefined;
  const selectedCommit = state.selectedCommitId ?? (isRecordedCommit(captured) ? captured : null);
  const selectedLabel = selectedCommit && selectedCommit === defaultBranch?.fullCommitOid
    ? defaultBranch.shortName : selectedCommit ? `Commit ${selectedCommit.slice(0, 12)}` : 'Select revision';
  appendViewChildren(select, createViewElement('option', {
    text: selectedLabel,
    attributes: { value: '', selected: '', disabled: '' },
  }));
  for (const group of groups) {
    const optgroup = createViewElement('optgroup', { attributes: { label: group.name === 'branches' ? 'Branches' : 'Tags' } });
    for (const option of group.options) {
      appendViewChildren(optgroup, createViewElement('option', {
        text: option.label,
        attributes: { value: option.ref, 'data-commit-id': option.commitId, ...(option.selectable ? {} : { disabled: '' }) },
      }));
    }
    appendViewChildren(select, optgroup);
  }
  if (canJump) appendViewChildren(select, createViewElement('option', {
    text: 'Go to commit…', attributes: { value: 'go-to-commit' },
  }));
  select.addEventListener('change', () => {
    const option = select.selectedOptions[0];
    if (option?.value === 'go-to-commit') {
      select.selectedIndex = 0;
      openCommitJump(select);
    } else if (option && !option.disabled && option.dataset.commitId) {
      void router.selectRevision(option.dataset.commitId);
    }
  });
  const windowText = groups.some(group => group.truncated)
    ? `First ${groups[0].limit} branches; first ${groups[1].limit} tags. More refs are available outside this window.`
    : 'Branches and tags select a fixed commit.';
  const meta = createViewElement('small', { className: 'control-meta', attributes: { id: 'revision-window' } });
  appendViewChildren(meta, createViewElement('strong', { text: 'Ready' }),
    createViewElement('span', { className: 'revision-reason', text: 'Fixed commit' }));
  appendViewChildren(container, label, select, meta);
  if (groups.some(group => group.truncated)) appendViewChildren(container, createViewElement('small', { text: windowText }));
  return container;
}

function canOpenCommit(state, router) {
  return !state.loading && Boolean(state.code?.tree) && typeof router.selectRevision === 'function';
}

function openCommitJump(trigger) {
  const form = trigger.closest('.repository-primary')?.querySelector('[data-commit-jump]');
  if (!form) return;
  form.hidden = false;
  form.querySelector('input')?.focus();
}

function createCommitJump(state, router) {
  if (!canOpenCommit(state, router)) return null;
  const lookupAvailable = Boolean(state.code?.commitLookup) && typeof router.lookupCommit === 'function';
  const form = createViewElement('form', {
    className: 'repository-commit-jump', attributes: { 'data-commit-jump': '', hidden: '' },
  });
  const label = createViewElement('label', {
    text: lookupAvailable ? 'Commit hash' : 'Full commit hash', attributes: { for: 'revision-commit-id' },
  });
  const length = lookupAvailable ? '4 to 40 hexadecimal characters' : '40 hexadecimal characters';
  const input = createViewElement('input', {
    attributes: { id: 'revision-commit-id', type: 'text', required: '', pattern: lookupAvailable ? '[0-9A-Fa-f]{4,40}' : '[0-9A-Fa-f]{40}',
      placeholder: length, title: `Enter ${length}`,
      autocomplete: 'off', autocapitalize: 'off', spellcheck: 'false' },
  });
  const submit = createViewElement('button', { text: 'Open commit', attributes: { type: 'submit' } });
  const status = lookupAvailable ? createViewElement('p', {
    attributes: { role: 'status', hidden: '', 'data-commit-lookup-status': '' },
  }) : null;
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (submit.disabled) return;
    const hash = input.value.toLowerCase();
    if (!lookupAvailable || hash.length === 40) {
      void router.selectRevision(hash, { root: true });
      return;
    }
    submit.disabled = true;
    input.readOnly = true;
    status.hidden = false;
    status.textContent = 'Resolving commit hash…';
    const issue = await router.lookupCommit(hash);
    submit.disabled = false;
    input.readOnly = false;
    if (!form.isConnected || issue == null) {
      status.hidden = true;
      return;
    }
    status.textContent = issue === 'ambiguous-object-prefix' ? 'Several Git objects match. Enter a longer commit hash.'
      : issue === 'missing' ? 'No commit matches this hash.'
        : repositoryReadMessage(issue, 'commit') ?? 'Commit lookup unavailable. Submit the hash to retry.';
    input.focus();
  });
  appendViewChildren(form, label, input, submit, status);
  return form;
}

function createRefSearch(state, router) {
  const search = state.refSearch;
  const windows = repositoryRevisions(state.representation, state.refs);
  if ((!search && !windows?.some(window => window.truncated)) || typeof router.searchRefs !== 'function'
    || typeof router.selectRevision !== 'function') return null;

  const section = createViewElement('section', {
    className: 'repository-ref-search', attributes: { 'data-ref-search': '' },
  });
  const form = createViewElement('form', { attributes: { role: 'search', 'aria-label': 'Repository references' } });
  const label = createViewElement('label', { text: 'Find a branch or tag', attributes: { for: 'ref-search-term' } });
  const input = createViewElement('input', {
    attributes: { id: 'ref-search-term', type: 'search', value: search?.query ?? '', maxlength: '256', required: '' },
  });
  const submit = createViewElement('button', { text: 'Search', attributes: { type: 'submit' } });
  form.addEventListener('submit', event => {
    event.preventDefault();
    void router.searchRefs(input.value);
  });
  appendViewChildren(form, label, input, submit);
  appendViewChildren(section, form);
  if (!search) return section;

  const groups = repositoryRevisions(state.representation, search, search.query);
  const count = groups?.reduce((total, group) => total + group.options.length, 0) ?? 0;
  const page = search.representation?.page;
  const { issue, failureReference, retryRequest } = search;
  const concealed = issue === 'access-denied' || issue === 'missing';
  const storageUnavailable = issue === 'storage-unavailable';
  let message = 'Search unavailable. Submit the search to retry.';
  if (search.loading) message = 'Searching branches and tags…';
  else if (concealed) message = 'Repository references unavailable.';
  else if (issue === 'concurrent-change') message = 'References changed. Submit the search again to start at page 1.';
  else if (storageUnavailable) message = repositoryReadMessage(issue);
  else if (failureReference) message = `Search unavailable. ${ERROR_REFERENCE_GUIDANCE}`;
  else if (groups) message = count === 0 ? 'No matching branches or tags.' : `Page ${page}`;
  appendViewChildren(section, createViewElement('p', {
    className: 'ref-search-status', text: message,
    attributes: { role: concealed || storageUnavailable || failureReference ? 'alert' : 'status',
      tabindex: '-1', 'data-ref-page-status': '' },
  }), failureReference && createErrorReference(failureReference, 'data-ref-search-error-reference'));
  if (retryRequest && typeof router.retryRefSearch === 'function') {
    const actions = createViewElement('div', { attributes: { 'data-ref-search-retry': '' } });
    const retry = createViewElement('button', { text: 'Try again', attributes: { type: 'button' } });
    retry.addEventListener('click', () => { void router.retryRefSearch(); });
    appendViewChildren(section, appendViewChildren(actions, retry));
  }
  if (!count) return section;

  const links = search.representation?._links;
  const navigation = createViewElement('nav', { attributes: { 'aria-label': 'Reference search pages' } });
  for (const [direction, label] of [['prev', 'Previous'], ['next', 'Next']]) {
    if (typeof links?.[direction]?.href !== 'string') continue;
    const button = createViewElement('button', {
      text: label, attributes: { type: 'button', 'data-ref-page': direction },
    });
    button.addEventListener('click', () => { void router.searchRefs(search.query, direction); });
    appendViewChildren(navigation, button);
  }
  if (navigation.childElementCount) appendViewChildren(section, navigation);

  for (const group of groups) {
    if (!group.options.length) continue;
    const label = group.name === 'branches' ? 'Branches' : 'Tags';
    const list = createViewElement('ul', { attributes: { 'aria-label': label } });
    for (const option of group.options) {
      const item = createViewElement('li');
      const result = createViewElement('button', {
        text: option.label,
        attributes: { type: 'button', 'data-ref-result': '', 'data-ref-kind': group.name,
          ...(option.selectable ? {} : { disabled: '' }) },
      });
      if (option.selectable) result.addEventListener('click', () => { void router.selectRevision(option.commitId); });
      appendViewChildren(item, result);
      appendViewChildren(list, item);
    }
    appendViewChildren(section, createViewElement('h3', { text: label }), list);
  }
  return section;
}

function fileFinderLink(state, widget) {
  if (!state.code?.fileSearch) return null;
  const scope = state.route?.kind === 'repository-tree' && supportsSearchPath(state.code.fileSearch)
    ? state.route.pathSegments.join('/') : undefined;
  const href = repositoryRouteHref(state, 'repository-file-search', { commitId: state.selectedCommitId, ...(scope ? { path: scope } : {}) });
  if (!href) return null;
  const link = createViewElement('a', { className: 'file-finder-action', attributes: { href, 'data-go-to-file': '' } });
  appendViewChildren(link, widget && createWidgetIcon(widget, { label: 'Go to file', actionable: true, width: 16, height: 16 }),
    createViewElement('span', { text: 'Go to file', attributes: { 'data-primary-label': '' } }));
  return link;
}

function desktopFileFinder(link) {
  link.className = 'control-shape';
  link.setAttribute('data-control-surface', '');
  const root = createViewElement('div', { className: 'file-finder-desktop', attributes: { 'data-control-id': 'go-to-file' } });
  const meta = createViewElement('small', { className: 'control-meta' });
  appendViewChildren(meta, createViewElement('strong', { text: 'Ready' }),
    createViewElement('span', { className: 'planned-reason', text: 'Selected commit' }));
  appendViewChildren(root, link, meta);
  return root;
}

function createRefDestinationControl(widget, state, destination) {
  const href = state.code?.[destination] && repositoryRouteHref(state, `repository-${destination}`);
  if (!href) return createPlannedToolbarControl(widget);
  const root = createViewElement('div', {
    className: `planned-control--${destination}-destination`, attributes: { 'data-control-id': widget.widgetId },
  });
  const link = createViewElement('a', {
    className: 'control-shape control-shape--destination',
    attributes: { href, [`data-${destination}-link`]: '', 'data-control-surface': '' },
  });
  appendViewChildren(link, createWidgetIcon(widget, { label: widget.label, actionable: true, width: 16, height: 16 }),
    createViewElement('span', { text: widget.label, attributes: { 'data-primary-label': '' } }));
  const meta = createViewElement('small', { className: 'control-meta' });
  appendViewChildren(meta, createViewElement('strong', { text: 'Ready' }),
    createViewElement('span', { className: 'planned-reason', text: 'Browse' }));
  appendViewChildren(root, link, meta);
  return root;
}

function createRepositoryToolbar(widgets, state, router) {
  const panels = [];
  const toolbar = createViewElement('div', {
    className: 'repository-toolbar',
    attributes: { 'aria-label': 'Repository content toolbar' },
  });
  const branch = createRevisionSelector(state, router, widgets[TOOLBAR_WIDGET_IDS[0]]);
  const region = createViewElement('section', {
    className: 'planned-toolbar-region',
    attributes: { 'aria-labelledby': 'planned-toolbar-title' },
  });
  const label = createViewElement('p', {
    className: 'planned-overflow-label',
    text: 'Planned controls · swipe horizontally',
    attributes: { id: 'planned-toolbar-title' },
  });
  const scroll = createViewElement('div', { className: 'planned-toolbar-scroll' });
  const layout = createViewElement('div', { className: 'planned-toolbar-layout' });
  const destinations = createViewElement('div', {
    className: 'destination-group',
    attributes: { 'data-geometry-group': 'branch-tag-destinations' },
  });
  appendViewChildren(
    destinations,
    createRefDestinationControl(widgets[TOOLBAR_WIDGET_IDS[1]], state, 'branches'),
    createRefDestinationControl(widgets[TOOLBAR_WIDGET_IDS[2]], state, 'tags'),
  );
  const actions = createViewElement('div', {
    className: 'toolbar-action-group',
    attributes: { 'data-geometry-group': 'file-actions' },
  });
  const finder = fileFinderLink(state, widgets[TOOLBAR_WIDGET_IDS[3]]);
  const compactFinder = finder && fileFinderLink(state);
  if (compactFinder) compactFinder.classList.add('file-finder-compact');
  const cloneWidget = widgets[TOOLBAR_WIDGET_IDS[5]];
  const cloneControl = createCloneControl(cloneWidget, panels);
  appendViewChildren(
    actions,
    finder ? desktopFileFinder(finder) : createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[3]]),
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[4]]),
    cloneWidget.interactive ? null : cloneControl,
  );
  appendViewChildren(layout, destinations, actions);
  appendViewChildren(scroll, layout);
  appendViewChildren(region, label, scroll, cloneWidget.interactive ? cloneControl : null);
  appendViewChildren(toolbar, branch, region, compactFinder, createCommitJump(state, router),
    createRevisionLoadStatus(state, router), createRefSearch(state, router));
  return [toolbar, ...panels];
}

function treeEntryHref(treeHref, path) {
  if (typeof treeHref !== 'string' || !treeHref.trim()) return null;
  const queryStart = treeHref.indexOf('?');
  const base = queryStart === -1 ? treeHref : treeHref.slice(0, queryStart);
  const existing = queryStart === -1 ? '' : treeHref.slice(queryStart + 1);
  const parts = existing ? [existing] : [];
  if (typeof path === 'string' && path.trim()) {
    parts.push(`path=${encodeURIComponent(path)}`);
  }
  return parts.length === 0 ? base : `${base}?${parts.join('&')}`;
}

function isDirectoryEntry(entry) {
  const kind = String(entry?.kind ?? '').toUpperCase();
  return kind === 'DIRECTORY' || kind === 'TREE';
}

function createFileEntryAction({ entry, commitId, state, router, interactive }) {
  const path = typeof entry?.path === 'string' ? entry.path : '';
  const directory = isDirectoryEntry(entry);
  const linkedResource = linkedEntryResource(entry?.kind);
  const repositoryId = state?.representation?.repositoryId;
  const halHref = directory ? treeEntryHref(state?.code?.tree, path)
    : linkedResource ? linkedEntryReadHref(entry, repositoryId, commitId) : entryFileReadHref(entry, repositoryId, commitId);
  const href = canonicalRouteHref({
    kind: directory ? 'repository-tree' : linkedResource ? 'repository-' + linkedResource : 'repository-blob',
    repositoryId: state?.representation?.repositoryId,
    commitId,
    pathSegments: path.split('/'),
  });
  const actionable = interactive && href != null && (directory
    ? halHref != null && typeof router?.openDirectory === 'function'
    : halHref != null && (linkedResource != null || typeof router?.openFile === 'function'));
  const action = createViewElement(actionable ? 'a' : 'span', {
      className: [
        'file-browser-entry',
        directory ? 'file-browser-entry--directory' : 'file-browser-entry--file',
        actionable ? '' : 'file-browser-entry--inert',
      ].filter(Boolean).join(' '),
      attributes: actionable ? {
        href, 'data-hal-relation': directory ? CODE_TREE_REL : 'urn:magrathea-git:rel:' + (linkedResource ?? 'file'),
        'data-hal-href': halHref,
      } : {},
    });
  appendViewChildren(
    action,
    createIconImage(directory ? 'forge-directory' : 'forge-file', {
      visibleLabel: path || (directory ? 'Directory' : 'File'),
      actionable,
      width: 16,
      height: 16,
    }),
    createViewElement('span', {
      text: state.directoryPath ? path.slice(state.directoryPath.length + 1) : path,
      attributes: { 'data-entry-name': path, 'data-primary-label': '' },
    }),
  );
  if (actionable && !linkedResource) {
    action.addEventListener('click', event => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      if (directory) void router.openDirectory(path);
      else void router.openFile(path, halHref);
    });
  }
  return action;
}

function createCommitRow({ widget, state, router }) {
  const live = widget.data.status === 'live';
  const objectId = live ? widget.data.value.objectId : null;
  const href = objectId == null
    ? null
    : repositoryRouteHref(state, 'repository-commit', { objectId });
  const actionable = live
    && widget.interactive
    && href != null
    && typeof state?.code?.commits === 'string'
    && state.code.commits.trim()
    && typeof router?.goCommit === 'function';
  const row = createViewElement(actionable ? 'a' : 'div', {
    className: `commit-row latest-commit-summary${actionable ? '' : ' commit-row--inert'}`,
    attributes: widgetAttributes(widget, live
      ? {
        'data-control-id': 'captured-commit-summary',
        'data-latest-commit': objectId,
        'aria-label': `Captured commit ${objectId}`,
        ...(actionable ? {
          href,
          'data-hal-relation': COMMITS_REL,
          'data-hal-href': state.code.commits,
        } : {}),
      }
      : { 'data-control-id': 'captured-commit-summary' }),
  });
  appendViewChildren(
    row,
    createWidgetIcon(widget, {
      label: widget.label,
      actionable,
      width: 16,
      height: 16,
    }),
    createViewElement('span', {
      className: 'commit-row__label',
      text: widget.label,
      attributes: { 'data-primary-label': '' },
    }),
  );
  if (live) {
    const history = currentEnvelopeRepresentation(state?.commits);
    const latest = history?.commits?.[0];
    if (latest?.objectId === objectId) {
      const tag = historyTagWindow(history, state.representation?.repositoryId, latest)?.items[0];
      const signature = history.repositoryId === state.representation?.repositoryId && history.capturedTip === objectId
        ? commitSignature(latest.metadata) : null;
      const label = latest.metadata ? `${latest.metadata.title} · ${latest.metadata.author} · ${latest.metadata.authoredAt}` : '';
      if (signature || tag || label) {
        const summary = createViewElement('span', { className: 'commit-row-summary' });
        appendViewChildren(summary, signature);
        if (tag) {
          appendViewChildren(summary, createViewElement('span', { className: 'latest-commit-tag', text: tag.shortName,
            attributes: { title: tag.shortName, 'data-latest-commit-tag': tag.fullRefName } }));
        }
        if (tag || signature) {
          const descriptions = [`Captured commit ${objectId}`, tag ? `tag ${tag.shortName}` : null, signature?.textContent];
          setViewAttribute(row, 'aria-label', descriptions.filter(Boolean).join(', '));
        }
        if (label) appendViewChildren(summary, createViewElement('span', { text: label }));
        appendViewChildren(row, summary);
      }
    }
    appendViewChildren(row, createViewElement('code', { text: objectId }));
  } else {
    appendViewChildren(row, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'commit-row-availability',
    ));
  }
  if (actionable) {
    row.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      void router.goCommit(objectId);
    });
  }
  return row;
}

function createActivityLink({
  className = '',
  href,
  halHref,
  relation,
  iconId,
  label,
  attributes = {},
  onActivate,
}) {
  const link = createViewElement('a', {
    className: `activity-link ${className}`.trim(),
    attributes: {
      href,
      'data-hal-relation': relation,
      'data-hal-href': halHref,
      ...attributes,
    },
  });
  appendViewChildren(
    link,
    createIconImage(iconId, {
      visibleLabel: label,
      actionable: true,
      width: 16,
      height: 16,
    }),
    createViewElement('span', { text: label, attributes: { 'data-primary-label': '' } }),
  );
  link.addEventListener('click', (event) => {
    if (!isUnmodifiedPrimaryActivation(event)) return;
    event?.preventDefault?.();
    onActivate();
  });
  return link;
}

function createRepositoryActivity({ state, router, widgets }) {
  const strip = createViewElement('div', {
    className: 'repository-activity',
    attributes: { 'aria-label': 'Current repository activity' },
  });
  const commits = widgets['commits-navigation'];
  const commitsHref = repositoryRouteHref(state, 'repository-commits');
  if (commits.data.status === 'derived-live'
    && commitsHref != null
    && state?.code?.commits
    && typeof router?.goCommits === 'function') {
    const value = commits.data.value;
    appendViewChildren(strip, createActivityLink({
      href: commitsHref,
      halHref: state.code.commits,
      relation: COMMITS_REL,
      iconId: 'forge-commit',
      label: `${value} commit${value === 1 ? '' : 's'} · ${commits.data.boundaryLabel}`,
      attributes: {
        'data-fact-key': 'commit-count',
        'data-fact-value': value,
        'data-response-scope': commits.data.boundaryLabel,
      },
      onActivate: () => { void router.goCommits(); },
    }));
  }

  const pullRequests = widgets['pull-requests-navigation'];
  const pullRequestIds = pullRequests.data.status === 'derived-live'
    ? pullRequests.data.itemIds
    : [];
  for (const pullRequestId of pullRequestIds) {
    const href = repositoryRouteHref(state, 'repository-pull-request', {
      pullRequestId: String(pullRequestId),
    });
    if (href == null
      || !state?.code?.pullRequests
      || typeof router?.openPullRequest !== 'function') continue;
    appendViewChildren(strip, createActivityLink({
      className: 'activity-link--review',
      href,
      halHref: state.code.pullRequests,
      relation: PULL_REQUESTS_REL,
      iconId: 'forge-pull-request',
      label: `Pull request #${pullRequestId} · ${pullRequests.data.boundaryLabel}`,
      attributes: {
        'data-fact-key': 'pull-request-number',
        'data-fact-value': String(pullRequestId),
        'data-response-scope': pullRequests.data.boundaryLabel,
      },
      onActivate: () => { void router.openPullRequest(String(pullRequestId)); },
    }));
  }
  return strip.children.length > 0 ? strip : null;
}

function directoryBreadcrumb(state) {
  const route = state.route;
  if (!route?.pathSegments?.length) return null;
  const nav = createViewElement('nav', { className: 'directory-breadcrumb', attributes: { 'aria-label': 'Directory path' } });
  const root = { kind: 'repository-revision-code', repositoryId: route.repositoryId, commitId: route.commitId };
  nav.append(createViewElement('a', { text: repositoryDisplay(state.representation).title, attributes: { href: format(root) } }));
  route.pathSegments.forEach((segment, index) => {
    nav.append(createViewElement('span', { text: '/', attributes: { 'aria-hidden': 'true' } }));
    const last = index === route.pathSegments.length - 1;
    const attributes = last ? { 'aria-current': 'page' } : { href: format({
      ...root, kind: 'repository-tree', pathSegments: route.pathSegments.slice(0, index + 1),
    }) };
    nav.append(createViewElement(last ? 'span' : 'a', { text: segment, attributes }));
  });
  return nav;
}

function directoryPages(route, page) {
  if (!page.cursor && !page.nextCursor) return null;
  const nav = createViewElement('nav', { className: 'directory-pagination', attributes: { 'aria-label': 'Directory pages' } });
  if (page.cursor) {
    const previous = { ...route };
    delete previous.cursor;
    if (page.previousCursor) previous.cursor = page.previousCursor;
    const href = canonicalRouteHref(previous);
    if (href) nav.append(createViewElement('a', { text: 'Previous', attributes: { href, 'data-directory-previous': '' } }));
  }
  if (page.nextCursor) {
    const href = canonicalRouteHref({ ...route, cursor: page.nextCursor });
    if (href) nav.append(createViewElement('a', { text: 'Next', attributes: { href, 'data-directory-next': '' } }));
  }
  return nav;
}

function fileTreeLink(state) {
  if (!state.code?.tree) return null;
  const href = repositoryRouteHref(state, 'repository-file-tree', { commitId: state.selectedCommitId });
  if (!href) return null;
  return createViewElement('a', { className: 'file-tree-action', text: 'File tree', attributes: {
    href, 'data-open-file-tree': '', 'data-hal-href': state.code.tree,
  } });
}

function codeSearchLink(state, { commitId = state.selectedCommitId, path, label = 'Search code' } = {}) {
  if (!state.code?.codeSearch || !state.code.fileBrowse || !state.code.fileRaw) return null;
  if (path && !supportsSearchPath(state.code.codeSearch)) return null;
  const href = repositoryRouteHref(state, 'repository-code-search', { commitId, ...(path ? { path } : {}) });
  return href ? createViewElement('a', { className: 'file-tree-action', text: label,
    attributes: { href, 'data-open-code-search': '' } }) : null;
}

function rootFileActions(state, router) {
  const tree = fileTreeLink(state);
  const search = codeSearchLink(state);
  const archive = createSourceArchiveAction(state, router);
  if (!archive && !search) return tree;
  const actions = createViewElement('div', { className: 'file-tree-actions' });
  appendViewChildren(actions, tree, search, archive);
  return actions;
}

function directoryChangeCell(entry, state, entryAction) {
  const cell = createViewElement('td', { className: 'file-last-change' });
  const change = entry.lastChange;
  if (!entryAction.hasAttribute('href') || !isRecordedCommit(change?.objectId)) return cell;
  const title = change.metadata?.title || change.objectId.slice(0, 12);
  const href = repositoryRouteHref(state, 'repository-commit', { objectId: change.objectId });
  if (!href) return cell;
  const line = createViewElement('div', { className: 'file-last-change-line' });
  const link = createViewElement('a', { text: title, attributes: {
    'data-entry-last-change': '', href, title, 'aria-label': `Last change for ${entry.path}: ${title}`,
  } });
  const committedAt = change.metadata?.committedAt;
  const day = typeof committedAt === 'string' && /^\d{4}-\d{2}-\d{2}T/u.test(committedAt) ? committedAt.slice(0, 10) : null;
  appendViewChildren(line, link, day ? createViewElement('time', { text: day, attributes: { datetime: committedAt } }) : null);
  return appendViewChildren(cell, line);
}

function createCodeBrowser({ state, router, widgets }) {
  let widget = widgets['file-workbench'];
  const directoryPath = state?.directoryPath ?? '';
  const browsingDirectory = state.route?.kind === 'repository-tree';
  const directoryView = browsingDirectory || directoryPath !== '';
  const page = state.tree?.representation?.page;
  let truncated = false;
  if (directoryView) {
    const envelope = state.tree;
    const tree = envelope?.representation;
    const live = !envelope?.loading && !envelope?.offline && tree?.treePath === directoryPath
      && tree?.repositoryId === state?.representation?.repositoryId
      && tree?.commitId === state?.selectedCommitId
      && Array.isArray(tree?.entries) && Number.isSafeInteger(tree.page?.limit) && tree.page.limit > 0
      && tree.entries.length <= tree.page.limit
      && ((tree.page.complete === true && tree.page.truncated === false)
        || (tree.page.complete === false && tree.page.truncated === true && tree.entries.length === tree.page.limit));
    truncated = live && tree.page.truncated;
    widget = { ...widget, label: 'Directory entries', interactive: live, data: live
      ? { status: 'live', value: { entries: tree.entries, commitId: tree.commitId } }
      : { status: envelope?.loading ? 'loading' : 'unavailable', reason: 'Directory snapshot unavailable' } };
  }
  const browser = createViewElement('section', {
    className: 'code-browser repository-file-workbench file-browser',
    attributes: widgetAttributes(widget, {
      id: 'repository-files',
      'aria-label': directoryPath ? `Directory ${directoryPath}` : 'Repository root entries',
      'data-repository-read': 'tree',
      tabindex: '-1',
    }),
  });
  if (directoryView) {
    if (browsingDirectory) appendViewChildren(browser, directoryBreadcrumb(state));
    if (widget.data.status !== 'live') {
      const issue = createRepositoryReadIssue('tree', state.tree, state, router);
      appendViewChildren(browser, issue ?? createViewElement('p', { text: widget.data.status === 'loading'
        ? 'Loading directory…' : 'Directory unavailable.', attributes: { role: 'status' } }));
      return browser;
    }
    const history = directoryPath && supportsCommitPath(state.code?.commitSearch)
      ? repositoryRouteHref(state, 'repository-commit-search', { commitId: widget.data.value.commitId, path: directoryPath })
      : null;
    const search = directoryPath ? codeSearchLink(state, {
      commitId: widget.data.value.commitId, path: directoryPath, label: 'Search this folder',
    }) : null;
    const actions = createViewElement('div', { className: 'file-actions' });
    appendViewChildren(actions, history ? createViewElement('a', {
      text: 'History', attributes: { href: history, 'data-directory-history': '' },
    }) : null, search);
    appendViewChildren(browser, actions.children.length ? actions : null, createSourceArchiveAction(state, router),
      createFileEditor(fileChangeSelection(state, 'create'), router),
      createFileEditor(fileChangeSelection(state, 'upload'), router));
    const { entries } = widget.data.value;
    if (entries.length === 0) {
      browser.append(createViewElement('p', { text: 'This directory is empty.', attributes: { role: 'status' } }));
      return browser;
    }
    const offset = page.offset ?? 0;
    if (offset > 0 || truncated) {
      const text = offset > 0 ? `Entries ${offset + 1}–${offset + entries.length}`
        : `Showing the first ${entries.length} entries in Git order.`;
      browser.append(createViewElement('p', { text, attributes: { role: 'status' } }));
    }
  } else {
    appendViewChildren(browser, createCommitRow({ widget: widgets['latest-commit'], state, router }),
      createFileEditor(fileChangeSelection(state, 'create'), router),
      createFileEditor(fileChangeSelection(state, 'upload'), router));
  }
  if (widget.data.status !== 'live') {
    const root = state.rootTree?.representation;
    const rootLink = !state.rootTree?.loading && !state.rootTree?.offline
      && root?.repositoryId === state.representation?.repositoryId && root?.treePath === '' && root?.page?.nextCursor
      ? repositoryRouteHref(state, 'repository-tree', { commitId: root.commitId, pathSegments: [] }) : null;
    if (rootLink) {
      appendViewChildren(browser, createViewElement('a', { text: 'Browse root directory', attributes: { href: rootLink, 'data-browse-root-tree': '' } }),
        rootFileActions(state, router));
      return browser;
    }
    appendViewChildren(browser, createRepositoryReadIssue('tree', state.tree, state, router) ?? createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'file-workbench-availability',
    ));
    return browser;
  }

  const showLastChanges = page?.lastChangesStatus === 'complete' || page?.lastChangesStatus === 'limited';
  const table = createViewElement('table', {
    className: 'file-table file-browser-table', attributes: showLastChanges ? { 'data-entry-change-list': '' } : {},
  });
  appendViewChildren(table, createViewElement('caption', {
    className: 'visually-hidden',
    text: directoryPath ? `Entries in ${directoryPath}` : 'Complete repository root entries in current source order',
  }));
  if (showLastChanges) {
    const header = createViewElement('thead');
    const headings = createViewElement('tr');
    for (const label of ['Name', 'Last change']) {
      const cell = createViewElement('th', { attributes: { scope: 'col' } });
      appendViewChildren(cell, createViewElement('span', { text: label, className: 'visually-hidden' }));
      appendViewChildren(headings, cell);
    }
    appendViewChildren(table, appendViewChildren(header, headings));
  }
  const body = createViewElement('tbody');
  widget.data.value.entries.forEach((entry, index) => {
    const row = createViewElement('tr', {
      className: 'file-row',
      attributes: {
        'data-root-entry': entry.path,
        'data-source-position': (directoryView ? (page?.offset ?? 0) : 0) + index + 1,
      },
    });
    const cell = createViewElement('td');
    const entryAction = createFileEntryAction({
      entry,
      commitId: widget.data.value.commitId,
      state,
      router,
      interactive: widget.interactive,
    });
    appendViewChildren(cell, entryAction);
    appendViewChildren(row, cell, showLastChanges ? directoryChangeCell(entry, state, entryAction) : null);
    appendViewChildren(body, row);
  });
  appendViewChildren(table, body);
  appendViewChildren(
    browser,
    browsingDirectory ? directoryPages(state.route, page) : null,
    table,
    page?.lastChangesStatus === 'limited' ? createViewElement('p', {
      className: 'directory-change-coverage', text: 'Some last changes are unavailable.',
    }) : null,
    directoryView ? null : rootFileActions(state, router),
    directoryView ? null : createRepositoryActivity({ state, router, widgets }),
  );
  return browser;
}

function decodeBlob(content) {
  if (typeof content !== 'string' || content === '') return '';
  return decodeBase64Utf8(content) ?? content;
}

function createFileHistoryLink(state, commitId, pathSegments) {
  return createViewElement('a', { text: 'History', attributes: { 'data-file-history': '',
    href: repositoryRouteHref(state, 'repository-file-history', { commitId, pathSegments }) } });
}

function createSourceArchiveAction(state, router) {
  if (typeof router?.downloadSourceArchive !== 'function') return null;
  return createSourceArchiveActions({
    available: format => selectedSourceArchive(state, format) != null,
    download: format => router.downloadSourceArchive(format),
    directory: state?.route?.kind === 'repository-tree',
  });
}

function createFileActions(state, commitId, pathSegments, router) {
  const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'File actions' } });
  let downloadStatus;
  if (state.code?.fileDownload && state.route?.kind === 'repository-blob'
      && state.route.commitId === commitId && state.route.pathSegments.join('/') === pathSegments.join('/')) {
    const [button, status] = createAttachmentDownloadAction({
      target: 'file-download', item: 'file', text: 'Download file', attributes: { 'data-download-file': '' },
      download: () => router.downloadFile(), unavailable: 'File download unavailable',
      limits: { 413: 'File exceeds the download limit of 32 MiB.' },
    });
    nav.append(button);
    downloadStatus = status;
  }
  if (state.code?.fileRaw && (state.blob?.source != null || (state.blob?.tooLarge && !state.blob?.lineLimit))) {
    const href = repositoryRouteHref(state, 'repository-raw-file', { commitId, pathSegments });
    if (href) appendViewChildren(nav, createViewElement('a', { text: 'Raw', attributes: { href, 'data-open-raw-file': '' } }));
  }
  if (state.code?.fileHistory) appendViewChildren(nav, createFileHistoryLink(state, commitId, pathSegments));
  if (state.code?.blame) appendViewChildren(nav, createViewElement('a', { text: 'Blame', attributes: {
    'data-file-blame': '', href: repositoryRouteHref(state, 'repository-blame', { commitId, pathSegments, start: 1, mode: 'repository' }),
  } }));
  if (state.blob?.blobId && supportsCommitChangedObject(state.code?.commitSearch)) {
    const href = repositoryRouteHref(state, 'repository-commit-search', { commitId, changedObject: state.blob.blobId });
    if (href) appendViewChildren(nav, createViewElement('a', { text: 'Find this object in history', attributes: {
      href, 'data-file-blob-history': '',
    } }));
  }
  appendViewChildren(nav, codeSearchLink(state, { commitId, path: pathSegments.join('/'), label: 'Search this file' }), downloadStatus);
  return nav.children.length ? nav : null;
}

function createRawFileView(state, router) {
  const { repositoryId, commitId, pathSegments } = state.route;
  const path = pathSegments.join('/');
  const section = createViewElement('section', { className: 'repository-section raw-file', attributes: {
    'aria-labelledby': 'raw-file-title', 'data-repository-read-panel': 'raw-file', tabindex: '-1',
  } });
  const actions = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Raw file actions' } });
  appendViewChildren(actions, createViewElement('a', { text: 'Back to file', attributes: {
    href: format({ kind: 'repository-blob', repositoryId, commitId, pathSegments }),
  } }));
  appendViewChildren(section, actions, createViewElement('h2', { text: path, attributes: { id: 'raw-file-title' } }));
  const raw = state.rawFile;
  if (typeof raw?.text === 'string') {
    const open = globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open';
    const href = open ? rawFileHref(state.code?.fileRaw, commitId, path) : null;
    if (href) appendViewChildren(actions, createViewElement('a', { text: 'Open plain text', attributes: { href, 'data-open-raw-text': '' } }));
    section.append(createViewElement('pre', { className: 'file-blob', text: raw.text }));
  } else {
    const denied = raw?.issue === 'access-denied' || raw?.issue === 'missing';
    const message = state.loading || raw?.loading ? 'Loading raw text…'
      : raw?.status === 415 ? 'The raw view requires UTF-8 text.'
      : raw?.status === 413 ? 'The file exceeds the 1 MiB raw text limit.'
      : denied ? repositoryReadMessage(raw.issue, 'file') : 'Raw text unavailable';
    appendRepositoryPanelReadStatus(section, { read: raw, target: 'raw-file', message, routeHref: state.routeHref,
      retryRead: router.retryRepositoryRead });
  }
  return section;
}

function createFileBrowsingLinks(state) {
  const finder = fileFinderLink(state);
  const tree = fileTreeLink(state);
  if (!finder && !tree) return null;
  const nav = createViewElement('nav', {
    className: 'file-actions', attributes: { 'aria-label': 'Browse this revision' },
  });
  appendViewChildren(nav, finder, tree);
  return nav;
}

function createBlobDetail(state, router) {
  const blob = state?.blob;
  const route = state.route;
  const selectedFile = route?.kind === 'repository-blob';
  const snapshot = blob?.representation;
  const container = createViewElement('div', { className: 'repository-blob-detail', attributes: {
    'data-repository-read': 'file', tabindex: '-1', role: 'region', 'aria-label': 'Selected file',
  } });
  if (selectedFile && route.pathSegments.length > 1 && (blob?.source !== undefined || blob?.tooLarge)) {
    appendViewChildren(container, directoryBreadcrumb(state));
  }
  if (blob?.loading === true || (selectedFile && blob == null)) {
    appendViewChildren(container, createLoadingStatus('File'));
  } else if (!blob?.offline && selectedFile && blob?.source !== undefined) {
    const { repositoryId, commitId, pathSegments } = route;
    const path = pathSegments.join('/');
    const confirmed = snapshot?.repositoryId === repositoryId
      && snapshot.commitId === commitId && snapshot.path === path;
    const revision = confirmed ? createViewElement('p', {
      className: 'file-revision',
      attributes: { 'data-selected-file-commit': commitId },
    }) : null;
    if (revision) {
      appendViewChildren(revision, createViewElement('span', { text: 'Commit ' }), createViewElement('code', {
        text: commitId.slice(0, 12), attributes: { title: commitId, 'aria-label': commitId },
      }));
    }
    appendViewChildren(container,
      createViewElement('h2', { className: 'file-blob-heading', text: path }),
      revision,
      createFileActions(state, commitId, pathSegments, router),
      createFileEditor(fileChangeSelection(state, 'edit'), router),
      createFileEditor(fileChangeSelection(state, 'replace'), router),
      createFileEditor(fileChangeSelection(state, 'move'), router),
      createFileEditor(fileChangeSelection(state, 'copy'), router),
      createFileEditor(fileChangeSelection(state, 'delete'), router),
      createFileReviewPanel(state, router),
      fileSource(route, blob.source, router.selectFileLines),
      createFileBrowsingLinks(state));
  } else if (blob?.tooLarge && state.route?.kind === 'repository-blob') {
    appendViewChildren(container, createStatusPanel({ tone: 'empty', title: 'File exceeds preview limit',
      message: state.route.pathSegments.join('/'), role: 'status' }));
    appendViewChildren(container, createFileActions(state, state.route.commitId, state.route.pathSegments, router),
      createFileEditor(fileChangeSelection(state, 'replace'), router),
      createFileEditor(fileChangeSelection(state, 'move'), router),
      createFileEditor(fileChangeSelection(state, 'copy'), router));
    if (blob.lineLimit) appendViewChildren(container, createViewElement('p', { text: 'Source lines exceed the 1 MiB limit.' }));
    else if (state.code?.fileRaw) appendViewChildren(container, createViewElement('a', { text: 'View source lines', attributes: {
      'data-open-lines': '', href: fileLineHref(state.route, 1),
    } }));
    appendViewChildren(container, createFileBrowsingLinks(state));
  } else if (blob?.offline === true) {
    appendViewChildren(container, createRepositoryReadIssue('file', blob, state, router) ?? createStatusPanel({
      tone: 'danger',
      title: 'File unavailable',
      message: 'The requested file could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  } else if (blob?.representation != null) {
    const file = blob.representation;
    appendViewChildren(
      container,
      createViewElement('h2', {
        className: 'file-blob-heading',
        text: file.path ?? 'File',
      }),
      createFileActions(state, file.commitId, file.path.split('/'), router),
      createFileEditor(fileChangeSelection(state, 'replace'), router),
      createFileEditor(fileChangeSelection(state, 'move'), router),
      createFileEditor(fileChangeSelection(state, 'copy'), router),
      createFileEditor(fileChangeSelection(state, 'delete'), router),
      createFileReviewPanel(state, router),
      createViewElement('pre', {
        className: 'file-blob',
        text: decodeBlob(file.content ?? ''),
      }),
    );
  }
  return container.children.length > 0 ? container : null;
}

function currentProjectDocument(widget, state) {
  if (widget.data.status !== 'live') return null;
  const source = widget.data.value.source;
  const envelope = state?.projectDescription;
  if (envelope?.loading === true || envelope?.offline === true) return null;
  const file = envelope?.representation;
  const request = envelope?.request;
  const responseMatches = file?.path === source.path
    && file?.commitId === source.commitId
    && (request == null
      || (request.path === source.path && request.commitId === source.commitId));
  if (!responseMatches) return null;
  const content = decodeBase64Utf8(file.content);
  return content == null ? null : { source, content };
}

function appendProjectDocument(article, { content, source }, state) {
  const preview = createViewElement('pre', { className: 'repository-readme-content project-document__content' });
  const headings = projectDocumentHeadings(source.path, content);
  const selectedLine = state.route?.headingLine;
  let offset = 0;
  for (const { line, start, end, level, label } of headings) {
    const href = repositoryRouteHref(state, 'repository-revision-code', { commitId: source.commitId, headingLine: line });
    const anchor = createViewElement('a', {
      text: content.slice(start, end),
      attributes: {
        href, 'data-project-heading': line,
        'aria-label': label ? `Link to ${label}, line ${line}` : `Link to heading on line ${line}`,
        'aria-current': selectedLine === line ? 'location' : undefined,
      },
    });
    const heading = createViewElement('span', { attributes: { role: 'heading', 'aria-level': level } });
    appendViewChildren(preview, content.slice(offset, start), appendViewChildren(heading, anchor));
    offset = end;
  }
  appendViewChildren(preview, content.slice(offset));
  if (selectedLine != null && !headings.some(heading => heading.line === selectedLine)) {
    appendViewChildren(article, createViewElement('p', {
      text: 'This heading is unavailable in the captured document.',
      attributes: { role: 'status', 'data-project-heading-unavailable': '' },
    }));
  }
  appendViewChildren(article, preview);
}

// The fetched project document remains a real-data compatibility surface for
// direct-open readiness. About is the compact V8 summary; this article never
// substitutes fallback copy or bypasses the projection's exact-source match.
function createProjectDocument({ widget, state }) {
  const document = currentProjectDocument(widget, state);
  const status = document == null ? widget.data.status : 'live';
  const article = createViewElement('article', {
    className: 'project-document repository-readme',
    attributes: {
      'data-widget-id': 'project-document',
      'data-widget-status': status,
      'data-widget-data-status': status,
      ...(document == null ? {} : {
        'data-readme': document.source.path,
        'data-project-description': document.source.path,
      }),
      'aria-labelledby': 'project-document-title',
    },
  });
  const header = createViewElement('header', { className: 'project-document__header' });
  appendViewChildren(
    header,
    createIconImage('forge-file', {
      visibleLabel: 'Project document',
      actionable: false,
      width: 16,
      height: 16,
    }),
    createViewElement('h2', {
      text: document?.source.path ?? 'Project document',
      attributes: { id: 'project-document-title' },
    }),
    createViewElement('span', {
      className: 'project-document__meta',
      text: document == null ? 'Unavailable' : 'Current captured content',
    }),
  );
  appendViewChildren(article, header);
  if (document != null) {
    appendProjectDocument(article, document, state);
  } else {
    appendViewChildren(article, createAvailabilityDisclosure(
      widget.data,
      'Project document',
      'project-document-availability',
    ));
  }
  return article;
}

function createAboutSection({ widget, identity, currentRef, state, router }) {
  const section = createViewElement('section', {
    className: 'sidebar-section about-section repository-about',
    attributes: widgetAttributes(widget, {
      'data-control-id': 'about-repository-summary',
      'aria-labelledby': 'repository-about-heading',
      'data-repository-read-panel': 'about',
      tabindex: '-1',
    }),
  });
  const heading = createViewElement('div', { className: 'sidebar-heading' });
  appendViewChildren(
    heading,
    createWidgetIcon(widget, { label: widget.label, width: 16, height: 16 }),
    createViewElement('h2', {
      text: widget.label,
      attributes: { id: 'repository-about-heading', 'data-primary-label': '' },
    }),
  );
  appendViewChildren(section, heading);
  if (isRepositoryCodeOverview(state.route) && state.code?.statistics && !state.loading && !state.offline) {
    addStatisticsDisclosure(heading, section, state, router);
  }
  if (widget.data.status === 'live' && identity.data.status === 'live') {
    const { source, content } = widget.data.value;
    if (content) {
      appendViewChildren(section, createViewElement('p', { className: 'about-copy', text: content }));
    }
    const facts = createViewElement('dl', { className: 'about-facts' });
    const context = [['Route', identity.data.value.canonicalPath]];
    if (state.route?.kind !== 'repository-commit' && currentRef.data.status === 'live' && !currentRef.data.value.pinned) {
      context.push(['Ref', currentRef.data.value.name]);
    }
    for (const [label, value] of context) {
      const fact = createViewElement('div');
      appendViewChildren(
        fact,
        createViewElement('dt', { text: label }),
        createViewElement('dd', { text: value }),
      );
      appendViewChildren(facts, fact);
    }
    const href = widget.interactive && canonicalRouteHref({
      kind: 'repository-blob',
      repositoryId: identity.data.value.repositoryId,
      commitId: source.commitId,
      pathSegments: [source.path],
    });
    const provenance = createViewElement('div');
    const document = createViewElement('dd');
    appendViewChildren(document, href
      ? createViewElement('a', {
        text: `${source.path} · ${source.commitId.slice(0, 12)}`,
        attributes: { href, 'aria-label': `Open ${source.path} at commit ${source.commitId}` },
      })
      : createViewElement('span', { text: source.path }));
    appendViewChildren(provenance, createViewElement('dt', { text: content ? 'Excerpt from' : 'Source document' }), document);
    appendViewChildren(facts, provenance);
    appendViewChildren(section, facts);
  } else if (state.projectDescription?.offline && state.projectDescription.request) {
    const read = state.projectDescription;
    const terminal = read.issue === 'access-denied' || read.issue === 'missing';
    const message = terminal ? repositoryReadMessage(read.issue, 'project document') : 'About excerpt unavailable';
    appendRepositoryPanelReadStatus(section, { read, target: 'about', routeHref: state.routeHref,
      retryRead: router.retryRepositoryRead,
      message: read.tooLarge ? 'The project document exceeds the preview size limit.' : message });
    const { request } = read;
    const raw = read.tooLarge && !terminal && state.code?.fileRaw && identity.data.status === 'live'
      && request.repositoryId === identity.data.value.repositoryId && request.commitId === state.selectedCommitId
      && repositoryRouteHref(state, 'repository-raw-file', { commitId: request.commitId, pathSegments: [request.path] });
    if (raw) appendViewChildren(section, createViewElement('a', { text: 'Open Raw', attributes: {
      href: raw, 'data-open-project-document-raw': '', 'aria-label': `Open ${request.path} as raw text`,
    } }));
  } else {
    appendViewChildren(section, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'about-availability',
    ));
  }
  if (isRepositoryCodeOverview(state.route) && !state.loading && !state.offline
    && (state.code?.languages || state.code?.commitAuthors || state.code?.pushActivity)) {
    const { selectedCommitId } = state;
    const analyticsHref = (state.code.languages || state.code.commitAuthors) && (selectedCommitId == null
      ? repositoryRouteHref(state, 'repository-analytics')
      : repositoryRouteHref(state, 'repository-revision-analytics', { commitId: selectedCommitId }));
    const authorsHref = state.code.commitAuthors && repositoryRouteHref(state, 'repository-revision-authors', { commitId: selectedCommitId });
    const activityHref = state.code.pushActivity && repositoryRouteHref(state, 'repository-activity');
    const links = createViewElement('nav', { className: 'about-analytics-links', attributes: { 'aria-label': 'Repository reports' } });
    appendViewChildren(links, analyticsHref && createViewElement('a', {
      text: 'Analytics', attributes: { href: analyticsHref, 'data-open-repository-analytics': '' },
    }), authorsHref && createViewElement('a', {
      text: 'Commit authors', attributes: { href: authorsHref, 'data-open-commit-authors': '' },
    }), activityHref && createViewElement('a', {
      text: 'Activity', attributes: { href: activityHref, 'data-open-push-activity': '' },
    }));
    if (analyticsHref || authorsHref || activityHref) appendViewChildren(section, links);
  }
  return section;
}

function createPlannedSidebarSection(widget) {
  const reasonId = `${widget.widgetId}-reason`;
  const section = createViewElement('section', {
    className: 'sidebar-section planned-summary repository-planned-widget',
    attributes: widgetAttributes(widget, {
      'data-control-id': widget.widgetId,
      'data-planned-location': 'sidebar',
      'data-interaction': 'none',
      'aria-disabled': 'true',
      'aria-describedby': reasonId,
    }),
  });
  const heading = createViewElement('div', { className: 'sidebar-summary-heading' });
  appendViewChildren(
    heading,
    createWidgetIcon(widget, { label: widget.label, width: 16, height: 16 }),
    createViewElement('h3', {
      text: widget.label,
      attributes: { 'data-primary-label': '' },
    }),
    createViewElement('span', { className: 'planned-status', text: 'Planned' }),
  );
  appendViewChildren(
    section,
    heading,
    createViewElement('p', {
      className: 'planned-reason',
      text: widget.data.reason,
      attributes: { id: reasonId },
    }),
  );
  return section;
}

function createRepositorySidebar(widgets, state, router) {
  const sidebar = createViewElement('aside', {
    className: 'repository-sidebar',
    attributes: {
      'aria-label': 'Repository summary and planned capacity',
      'data-secondary-column': '',
    },
  });
  appendViewChildren(sidebar, createAboutSection({
    widget: widgets['about-summary'],
    identity: widgets['repository-identity'],
    currentRef: widgets['current-ref'],
    state, router,
  }));
  for (const widgetId of SIDEBAR_WIDGET_IDS) {
    const section = widgetId === 'planned-languages' && widgets['repository-languages']
      ? isRepositoryCodeOverview(state.route) && createLanguageSection(widgets['repository-languages'], state, router)
      : createPlannedSidebarSection(widgets[widgetId]);
    if (section) appendViewChildren(sidebar, section);
  }
  return sidebar;
}

function currentEnvelopeRepresentation(envelope) {
  if (envelope?.loading === true || envelope?.offline === true) return null;
  return envelope?.representation ?? null;
}

function commitByline(metadata) {
  if (!metadata) return null;
  return createViewElement('span', { className: 'commit-byline', text: `${metadata.author} · ${metadata.authoredAt}` });
}

function commitSignature(metadata) {
  return metadata?.signaturePresent === true ? createViewElement('small', {
    className: 'commit-signature-status', text: 'Signature present · Unverified',
    attributes: { 'data-commit-signature': '' },
  }) : null;
}

function createCommitInspection(commit, state, router) {
  const panel = createViewElement('article', {
    className: 'commit-inspection', attributes: { tabindex: '-1', 'aria-label': 'Commit changes' },
  });
  appendViewChildren(panel, createViewElement('pre', { className: 'commit-message', text: commit.message }),
    commitByline(commit.metadata));
  if (commit.metadata) appendViewChildren(panel, createViewElement('p', {
    text: `Committed by ${commit.metadata.committer} · ${commit.metadata.committedAt}`,
  }));
  appendViewChildren(panel, commitSignature(commit.metadata));
  appendViewChildren(panel, createCommitReferences(commit));
  appendViewChildren(panel, createCommitContainment(state.commitDetail, router, 'branches'),
    createCommitContainment(state.commitDetail, router, 'tags'));
  appendViewChildren(panel, createCommitReviewPanel(state.commitDetail, router));
  const whitespace = commit.whitespace;
  const fileFilter = commit.fileFilter;
  const copies = commit.copies;
  const context = commit.context;
  const parents = createViewElement('nav', { attributes: { 'aria-label': 'Compare against parent' } });
  for (const [index, parentId] of commit.parents.entries()) {
    const link = createViewElement('a', { text: `Parent ${index + 1} · ${parentId.slice(0, 12)}`,
      attributes: { href: repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId, parentId,
        ...(whitespace ? { whitespace } : {}), ...(fileFilter ? { fileFilter } : {}), ...(copies ? { copies } : {}),
        ...(context ? { context } : {}) }),
        'data-diff-parent': parentId, ...(parentId === commit.base ? { 'aria-current': 'true' } : {}) } });
    link.addEventListener('click', event => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event.preventDefault();
      void router.goCommit(commit.objectId, parentId, whitespace, undefined, fileFilter, copies, context);
    });
    appendViewChildren(parents, link);
  }
  if (commit.parents.length) appendViewChildren(panel, parents);
  appendViewChildren(panel, createMergeCombinedDiff(state.commitDetail, router));
  appendViewChildren(panel, createCommitPatchAction(state, router));
  appendViewChildren(panel, createCommitMailboxPatchAction(state, router));
  const hasTextPatch = commit.changes.some(file => file.status === 'TEXT' && file.patch);
  appendViewChildren(panel, createCommitDisplayActions(state, commit, router, hasTextPatch));
  const layout = state.commitDiffLayout ?? 'unified';
  if (typeof router.setCommitDiffLayout === 'function' && hasTextPatch) {
    appendViewChildren(panel, createCommitDiffLayout(layout, router.setCommitDiffLayout));
  }
  appendChangedFiles(panel, { ...commit, truncated: commit.fileTraversalLimited ?? commit.truncated },
    { repositoryId: commit.repositoryId, base: commit.base, head: commit.objectId }, layout,
    { introduction: commitFileIntroduction(state, commit, router), ignoreWhitespace: whitespace === 'ignore-all',
      emptyMessage: fileFilter ? 'No changed files match this filter.' : undefined });
  return panel;
}

function createCommitDisplayActions(state, commit, router, hasTextPatch) {
  const template = state.code?.commitDetail;
  const allowWhitespace = commit.changes.length && supportsCommitDetailWhitespace(template);
  const allowContext = (commit.context || hasTextPatch) && supportsCommitDetailContext(template);
  if (!allowWhitespace && !allowContext) return null;
  const { parentId, filePage, fileFilter, copies } = state.route;
  const controls = createViewElement('div', { className: 'file-actions' });

  function appendAction(text, attribute, whitespace, context) {
    const href = repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId,
      ...(parentId ? { parentId } : {}), ...(whitespace ? { whitespace } : {}), ...(filePage ? { filePage } : {}),
      ...(fileFilter ? { fileFilter } : {}), ...(copies ? { copies } : {}), ...(context ? { context } : {}) });
    const link = createViewElement('a', { text, attributes: { href, [attribute]: '' } });
    link.addEventListener('click', async event => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event.preventDefault();
      const document = link.ownerDocument;
      const ownedFocus = document.activeElement === link;
      await router.goCommit(commit.objectId, parentId, whitespace, filePage, fileFilter, copies, context);
      if (ownedFocus && document.activeElement === document.body && document.defaultView?.location.hash === href) {
        document.querySelector(`[${attribute}], [data-patch-read-retry] button`)?.focus({ preventScroll: true });
      }
    });
    appendViewChildren(controls, link);
  }

  if (allowWhitespace) {
    const nextWhitespace = commit.whitespace === 'ignore-all' ? undefined : 'ignore-all';
    appendAction(nextWhitespace ? 'Ignore whitespace' : 'Include whitespace changes',
      'data-commit-whitespace', nextWhitespace, commit.context);
  }
  if (allowContext) {
    const nextContext = commit.context ? undefined : 10;
    appendAction(nextContext ? 'Show more context' : 'Show less context', 'data-commit-context', commit.whitespace, nextContext);
  }
  return controls;
}

function commitFileIntroduction(state, commit, router) {
  const paged = commit.previousFilePage != null || commit.nextFilePage != null;
  const heading = createViewElement('h3', { text: 'Changed files', attributes: { id: 'commit-files-title', tabindex: '-1',
    ...(paged ? { 'aria-describedby': 'commit-file-range' } : {}) } });
  const introduction = [heading];
  if (supportsCommitDetailFileFilter(state.code?.commitDetail)) introduction.push(commitFileFilterForm(state, commit, router));
  if (commit.parents.length && supportsCommitDetailCopies(state.code?.commitDetail)) {
    introduction.push(commitCopyOptions(state, commit, router));
  }
  if (paged) {
    const first = (commit.filePage - 1) * 32 + 1;
    const total = commit.changedFilesTotal == null ? '' : ` of ${commit.changedFilesTotal}`;
    introduction.push(createViewElement('p', { text: `Files ${first}–${first + commit.changes.length - 1}${total}`,
      attributes: { id: 'commit-file-range' } }));
    const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Commit file pages' } });
    if (commit.previousFilePage) appendViewChildren(nav, commitFilePageLink(state, commit, router, 'previous', 'Previous files'));
    if (commit.nextFilePage) appendViewChildren(nav, commitFilePageLink(state, commit, router, 'next', 'Next files'));
    introduction.push(nav);
  }
  if (commit.renameDetectionLimited) introduction.push(createViewElement('p', { text: 'Showing individual paths because rename detection is limited.' }));
  if (commit.copyDetectionLimited) introduction.push(createViewElement('p', {
    text: 'Copy detection was limited. Showing the regular comparison.',
  }));
  return introduction;
}

function commitCopyOptions(state, commit, router) {
  const controls = createViewElement('div', { className: 'file-actions' });
  const { parentId, whitespace, fileFilter, context } = state.route;
  async function apply(copies, control, attribute) {
    const document = control.ownerDocument;
    const ownedFocus = document.activeElement === control;
    const href = repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId,
      ...(parentId ? { parentId } : {}), ...(whitespace ? { whitespace } : {}), ...(fileFilter ? { fileFilter } : {}),
      ...(copies ? { copies } : {}), ...(context ? { context } : {}) });
    await router.goCommit(commit.objectId, parentId, whitespace, undefined, fileFilter, copies, context);
    if (ownedFocus && document.activeElement === document.body && document.defaultView?.location.hash === href) {
      document.querySelector(`[${attribute}], [data-patch-read-retry] button`)?.focus({ preventScroll: true });
    }
  }

  function choice(attribute, label, checked, selectedMode, clearedMode) {
    const field = createViewElement('input', { attributes: { type: 'checkbox', [attribute]: '',
      ...(checked ? { checked: '' } : {}) } });
    field.addEventListener('change', () => { void apply(field.checked ? selectedMode : clearedMode, field, attribute); });
    return appendViewChildren(createViewElement('label', { className: 'compare-option' }), field, createViewElement('span', { text: label }));
  }

  appendViewChildren(controls, choice('data-commit-copies', 'Detect copies', Boolean(commit.copies), 'detect'));
  if (commit.copies) {
    appendViewChildren(controls, choice('data-commit-copy-all', 'Include unchanged copy sources', commit.copies === 'all', 'all', 'detect'));
  }
  return controls;
}

function commitFilePageLink(state, commit, router, direction, label) {
  const { parentId, whitespace, fileFilter, copies, context } = state.route;
  const destination = commit[direction + 'FilePage'];
  const filePage = destination > 1 ? destination : undefined;
  const href = repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId,
    ...(parentId ? { parentId } : {}), ...(whitespace ? { whitespace } : {}), ...(filePage ? { filePage } : {}),
    ...(fileFilter ? { fileFilter } : {}), ...(copies ? { copies } : {}), ...(context ? { context } : {}) });
  const link = createViewElement('a', { text: label, attributes: { href, 'data-commit-file-page': direction } });
  link.addEventListener('click', async event => {
    if (!isUnmodifiedPrimaryActivation(event)) return;
    event.preventDefault();
    const document = link.ownerDocument;
    const ownedFocus = document.activeElement === link;
    await router.goCommit(commit.objectId, parentId, whitespace, filePage, fileFilter, copies, context);
    if (ownedFocus && document.activeElement === document.body && document.defaultView?.location.hash === href) {
      document.querySelector('[data-patch-read-retry] button, #commit-files-title')?.focus({ preventScroll: true });
    }
  });
  return link;
}

function commitFileFilterForm(state, commit, router) {
  const form = createViewElement('form', { className: 'commit-search-form', attributes: { 'aria-label': 'Filter changed files' } });
  const field = createViewElement('div');
  const input = createViewElement('input', { attributes: { type: 'search', id: 'commit-file-filter',
    'data-commit-file-filter': '', placeholder: 'Name, path, or extension', value: commit.fileFilter ?? '' } });
  appendViewChildren(field, createViewElement('label', { text: 'Filter changed files', attributes: { for: 'commit-file-filter' } }), input);
  const submit = createViewElement('button', { text: 'Filter', attributes: { type: 'submit', 'data-apply-commit-file-filter': '' } });
  const { parentId, whitespace, copies, context } = state.route;
  async function apply(fileFilter) {
    const document = form.ownerDocument;
    const ownedFocus = form.contains(document.activeElement);
    const href = repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId,
      ...(parentId ? { parentId } : {}), ...(whitespace ? { whitespace } : {}), ...(fileFilter ? { fileFilter } : {}),
      ...(copies ? { copies } : {}), ...(context ? { context } : {}) });
    await router.goCommit(commit.objectId, parentId, whitespace, undefined, fileFilter, copies, context);
    if (ownedFocus && document.activeElement === document.body && document.defaultView?.location.hash === href) {
      document.querySelector('[data-commit-file-filter], [data-patch-read-retry] button')?.focus({ preventScroll: true });
    }
  }
  input.addEventListener('input', () => input.setCustomValidity(''));
  form.addEventListener('submit', event => {
    event.preventDefault();
    const value = input.value;
    if (value && !isCommitFileFilter(value)) {
      input.setCustomValidity('Enter a name, path, or extension of up to 128 characters.');
      input.reportValidity();
      return;
    }
    void apply(value || undefined);
  });
  appendViewChildren(form, field, submit);
  if (commit.fileFilter) {
    const clear = createViewElement('button', { text: 'Clear filter', attributes: { type: 'button', 'data-clear-commit-file-filter': '' } });
    clear.addEventListener('click', () => { void apply(undefined); });
    appendViewChildren(form, clear);
  }
  return form;
}

function createCommitPatchAction(state, router) {
  const href = selectedCommitPatch(state);
  if (typeof router?.downloadCommitPatch !== 'function' || !href) return null;
  const actions = createViewElement('div', { className: 'file-actions' });
  const partialDisplay = state.route?.fileFilter || state.commitDetail?.representation?.truncated;
  const [button, status] = createAttachmentDownloadAction({
    target: 'commit-patch', item: 'diff', text: partialDisplay ? 'Download full diff' : 'Download diff',
    attributes: { 'data-download-commit-patch': '' },
    download: () => router.downloadCommitPatch(href), unavailable: 'Diff download unavailable',
    limits: { 413: 'Diff exceeds the download limit.', 422: 'A complete diff is unavailable for this comparison.' },
  });
  status.setAttribute('data-commit-patch-status', '');
  return appendViewChildren(actions, button, status);
}

function createCommitMailboxPatchAction(state, router) {
  const href = selectedCommitMailboxPatch(state);
  if (!href || typeof router?.downloadCommitMailboxPatch !== 'function') return null;
  const actions = createViewElement('div', { className: 'file-actions' });
  return appendViewChildren(actions, ...createAttachmentDownloadAction({
    target: 'commit-mailbox-patch', item: 'patch', text: 'Download patch for git am',
    attributes: { 'data-download-commit-mailbox-patch': '' },
    download: () => router.downloadCommitMailboxPatch(href), unavailable: 'Mailbox patch download unavailable',
    limits: { 413: 'Patch exceeds the download limit.', 422: 'A mailbox patch is unavailable for this commit.' },
  }));
}

function appendChangedFiles(panel, delta, selection, layout, {
  introduction = [createViewElement('h3', { text: 'Changed files' })], labels = ['Parent', 'Commit'], ignoreWhitespace = false,
  emptyMessage = 'No changed files',
} = {}) {
  appendViewChildren(panel, ...introduction);
  if (delta.truncated) appendViewChildren(panel, createViewElement('p', { text: 'Comparison limit reached. Showing available changes.' }));
  if (!delta.changes.length && !delta.truncated) appendViewChildren(panel, createViewElement('p', { text: emptyMessage }));
  const summary = delta.lineSummary;
  if (summary && (delta.changes.length || delta.truncated)) {
    let label = 'Line counts unavailable.';
    if (summary.countedPaths > 0) {
      label = lineCountText(summary);
      if (!summary.complete) label += ` · Line counts for ${summary.countedPaths} of ${delta.changes.length} shown files`;
    }
    appendViewChildren(panel, createViewElement('p', { text: label, attributes: { 'data-commit-line-summary': '' } }));
  }
  const statuses = { BINARY: 'Binary content', TOO_LARGE: 'Patch exceeds the display limit',
    MODE_ONLY: 'File mode changed', RENAME_ONLY: 'Renamed without content changes', COPY_ONLY: 'Copied without content changes' };
  const pathChanges = { RENAME: 'Renamed', COPY: 'Copied' };
  for (const file of delta.changes) {
    const title = pathChanges[file.change] ? `${pathChanges[file.change]} · ${file.oldPath} → ${file.path}`
      : `${file.change} · ${file.path}`;
    appendViewChildren(panel, createViewElement('h4', { text: title }));
    const versions = diffFileVersionHrefs(file, selection);
    appendViewChildren(panel, createDiffFileVersionActions({ ...file, ...versions }));
    if (file.lineStats) appendViewChildren(panel, createViewElement('small', { text: lineCountText(file.lineStats),
      attributes: { 'data-commit-line-counts': '', 'data-change-path': file.path } }));
    const target = file.generated === true ? generatedDiffDisclosure(panel, file.path) : panel;
    const oldMode = treeModeLabel(file.oldMode);
    const newMode = treeModeLabel(file.newMode);
    if (oldMode && newMode && file.oldMode !== file.newMode) {
      appendViewChildren(target, createViewElement('p', { text: `${oldMode} → ${newMode}`,
        attributes: { 'data-git-mode-change': file.path } }));
      if (file.status === 'MODE_ONLY') continue;
    }
    if (file.status === 'GITLINK') {
      const before = submoduleSide(file.oldMode, file.oldObjectId);
      const after = submoduleSide(file.newMode, file.newObjectId);
      const lines = before === after ? [before] : [
        before && `− ${before}`,
        after && `+ ${after}`,
      ].filter(Boolean);
      appendViewChildren(target, createViewElement('pre', { className: 'commit-patch', text: lines.join('\n'),
        attributes: { 'data-submodule-change': '' } }));
      continue;
    }
    if (layout === 'split' && file.status === 'TEXT' && file.patch) {
      if (file.hunks?.length) {
        appendViewChildren(target, createSplitDiff(file, versions, labels));
        continue;
      }
      appendViewChildren(target, createViewElement('p', { text: 'Split view line limit reached. Showing the unified diff.' }));
    }
    appendViewChildren(target, createViewElement('pre', { className: 'commit-patch', text: file.status === 'TEXT'
      ? file.patch || (ignoreWhitespace && file.change === 'MODIFY' ? 'Only whitespace changed' : 'Empty file change')
      : statuses[file.status] ?? 'Patch unavailable' }));
  }
}

function treeModeLabel(mode) {
  const labels = { [0o100644]: 'Regular file', [0o100755]: 'Executable file', [0o120000]: 'Symbolic link' };
  return Number.isInteger(mode) && Object.hasOwn(labels, mode) ? `${labels[mode]} (${mode.toString(8)})` : null;
}

function submoduleSide(mode, objectId) {
  if (mode === 0) return null;
  return mode === 0o160000 ? `Submodule commit ${objectId}` : 'File content';
}

function generatedDiffDisclosure(panel, path) {
  const disclosure = createViewElement('details', { className: 'generated-commit-diff', attributes: { 'data-generated-diff': path } });
  appendViewChildren(disclosure, createViewElement('summary', { text: 'Generated file · Show diff' }));
  appendViewChildren(panel, disclosure);
  return disclosure;
}

function lineCountText({ additions, deletions }) {
  return `${additions} addition${additions === 1 ? '' : 's'} · ${deletions} deletion${deletions === 1 ? '' : 's'}`;
}

function createPatchReadFailure(target, { issue, failureReference }, state, router) {
  const compare = target === 'comparison';
  const title = compare ? 'Comparison unavailable' : 'Commit unavailable';
  const fallback = compare ? 'The selected comparison could not be loaded.' : 'The requested commit or comparison is unavailable.';
  const retryable = canRetryRepositoryRead(issue, failureReference) && typeof router?.retryRepositoryRead === 'function';
  let message = failureReference ? ERROR_REFERENCE_GUIDANCE : repositoryReadMessage(issue, 'repository') ?? fallback;
  if (issue === 'missing') message = compare ? 'One of the selected commits is unavailable.' : 'The selected commit or parent is unavailable.';
  if (issue === 'comparison-page-unavailable') message = 'This comparison does not have the requested commit page.';
  if (issue === 'comparison-file-page-unavailable') message = 'This comparison does not have the requested file page.';
  if (issue === 'comparison-ancestor-unavailable') message = 'The selected ancestor is unavailable for this comparison.';
  const panel = createStatusPanel({
    tone: 'danger', title, message, role: 'alert', live: 'assertive',
    actionLabel: retryable ? 'Try again' : undefined,
    onAction: async () => {
      const document = panel.ownerDocument;
      const ownedFocus = panel.contains(document.activeElement);
      const current = await router.retryRepositoryRead(target, state.routeHref);
      if (current && ownedFocus && document.activeElement === document.body) {
        const section = document.querySelector('[data-patch-read]');
        const fileWindow = compare && state.route.filePage > 1 && section?.querySelector('[data-comparison-file-status]');
        if (fileWindow) {
          fileWindow.focus({ preventScroll: true });
          fileWindow.scrollIntoView({ block: 'center', behavior: 'instant' });
        } else {
          (section?.querySelector('[data-patch-read-retry] button, .commit-inspection') ?? section)?.focus();
        }
      }
    },
  });
  if (retryable) panel.setAttribute('data-patch-read-retry', '');
  const firstPage = compare && issue === 'comparison-page-unavailable'
    ? comparisonPageLink(state, router, 1, 'first', 'First commit page')
    : compare && issue === 'comparison-file-page-unavailable'
      ? comparisonPageLink(state, router, 1, 'first', 'First file page', 'filePage') : null;
  let chooseAncestor;
  if (compare && issue === 'comparison-ancestor-unavailable') {
    const { kind, repositoryId, ancestor, filePage, ...selection } = state.route;
    chooseAncestor = createViewElement('a', { text: 'Choose a common ancestor',
      attributes: { href: repositoryRouteHref(state, 'repository-compare', selection), 'data-reset-comparison-ancestor': '' } });
  }
  return [panel, firstPage, chooseAncestor, failureReference ? createErrorReference(failureReference, 'data-patch-error-reference') : null];
}

function renderCommitDetail(section, state, router) {
  const detail = state?.commitDetail;
  if (detail?.loading === true) {
    appendViewChildren(section, createLoadingStatus('Commit'));
  } else if (detail?.offline === true) {
    if (state.route?.kind === 'repository-commit') {
      const { objectId, parentId } = state.route;
      const selection = `Commit ${objectId.slice(0, 12)}${parentId ? ` · Parent ${parentId.slice(0, 12)}` : ''}`;
      appendViewChildren(section, createViewElement('p', { text: selection, attributes: { 'data-patch-selection': '' } }));
    }
    appendViewChildren(section, createPatchReadFailure('commit-detail', detail, state, router));
  } else if (detail?.representation != null) {
    const commit = detail.representation;
    const parents = Array.isArray(commit.parents) ? commit.parents : [];
    appendViewChildren(
      section,
      createViewElement('h2', {
        className: 'commit-detail-heading', attributes: { id: 'repository-commits-title' },
        text: `Commit ${commit.objectId}`,
      }),
      createViewElement('p', {
        className: 'commit-detail-context',
        text: parents.length === 0 ? 'Root commit' : `${parents.length} parent(s)`,
      }),
    );
    if (Array.isArray(commit.changes)) appendViewChildren(section, createCommitInspection(commit, state, router));
  }
}

function createComparisonSection(state, router) {
  const section = createViewElement('section', { className: 'repository-section compare-section',
    attributes: { 'aria-labelledby': 'compare-title', 'data-patch-read': '', tabindex: '-1' } });
  appendViewChildren(section, createViewElement('h2', { text: 'Compare revisions', attributes: { id: 'compare-title' } }));
  const comparison = state.comparison;
  if (!comparison || comparison.loading) {
    appendViewChildren(section, createLoadingStatus('Comparison'));
    return section;
  }
  if (!state.code?.compare) {
    appendViewChildren(section, createViewElement('p', { text: 'Comparison unavailable', attributes: { role: 'alert' } }));
    return section;
  }
  appendViewChildren(section, createComparisonForm(state, router));
  if (comparison.offline) {
    appendViewChildren(section, createPatchReadFailure('comparison', comparison, state, router));
    return section;
  }
  const result = comparison.representation;
  if (!result) return section;
  appendViewChildren(section, createComparisonResult(result, state, router));
  return section;
}

function createComparisonForm(state, router) {
  const groups = repositoryRevisions(state.representation, state.refs) ?? [];
  const choices = new Map(groups.flatMap(group => group.options.filter(option => option.selectable)
    .map(option => [option.ref, option.commitId])));
  const list = createViewElement('datalist', { attributes: { id: 'compare-refs' } });
  for (const [ref, commitId] of choices) {
    appendViewChildren(list, createViewElement('option', { attributes: { value: ref }, text: commitId.slice(0, 12) }));
  }
  const form = createViewElement('form', { className: 'compare-form' });
  const input = (name, label) => {
    const field = createViewElement('input', { attributes: { id: `compare-${name}`, list: 'compare-refs',
      required: '', autocomplete: 'off', placeholder: 'Branch, tag or full commit ID', value: state.route[name] ?? '' } });
    field.addEventListener('input', () => field.setCustomValidity(''));
    appendViewChildren(form, createViewElement('label', { text: label, attributes: { for: field.id } }), field);
    return field;
  };
  const base = input('base', 'Base');
  const head = input('head', 'Head');
  const method = createViewElement('select', { attributes: { id: 'compare-method' } });
  for (const [value, label] of [['merge-base', 'Since common ancestor (three-dot)'], ['direct', 'Between tips (two-dot)']]) {
    appendViewChildren(method, createViewElement('option', { text: label,
      attributes: { value, ...(value === (state.route.method ?? 'merge-base') ? { selected: '' } : {}) } }));
  }
  const renames = supportsComparisonRenameMode(state.code?.compare)
    ? createViewElement('input', { attributes: { id: 'compare-renames', type: 'checkbox',
      ...(state.route.renames === 'off' ? {} : { checked: '' }) } }) : null;
  const renameChoice = renames ? appendViewChildren(createViewElement('label', { className: 'compare-option' }),
    renames, createViewElement('span', { text: 'Detect renames' })) : null;
  const copyDetection = ['detect', 'all'].includes(state.route.copies);
  const copies = createViewElement('input', { attributes: { id: 'compare-copies', type: 'checkbox',
    ...(copyDetection ? { checked: '' } : {}) } });
  const copyChoice = createViewElement('label', { className: 'compare-option' });
  appendViewChildren(copyChoice, copies, createViewElement('span', { text: 'Detect copies' }));
  const allSources = createViewElement('input', { attributes: { id: 'compare-copy-all', type: 'checkbox',
    ...(state.route.copies === 'all' ? { checked: '' } : {}), ...(copyDetection ? {} : { disabled: '' }) } });
  const sourceChoice = createViewElement('label', { className: 'compare-option',
    attributes: copyDetection ? {} : { hidden: '' } });
  appendViewChildren(sourceChoice, allSources, createViewElement('span', { text: 'Include unchanged copy sources' }));
  const updateCopies = () => {
    copies.disabled = renames?.checked === false;
    if (copies.disabled) copies.checked = false;
    sourceChoice.hidden = !copies.checked;
    allSources.disabled = !copies.checked;
    if (!copies.checked) allSources.checked = false;
  };
  renames?.addEventListener('change', updateCopies);
  copies.addEventListener('change', updateCopies);
  updateCopies();
  const whitespace = createViewElement('input', { attributes: { id: 'compare-whitespace', type: 'checkbox',
    ...(state.route.whitespace === 'ignore-all' ? { checked: '' } : {}) } });
  const whitespaceChoice = createViewElement('label', { className: 'compare-option' });
  appendViewChildren(whitespaceChoice, whitespace, createViewElement('span', { text: 'Ignore whitespace' }));
  const path = createViewElement('input', { attributes: { id: 'compare-path', autocomplete: 'off',
    maxlength: '1024', placeholder: 'For example, src/main', value: state.route.path ?? '' } });
  path.addEventListener('input', () => path.setCustomValidity(''));
  appendViewChildren(form, createViewElement('label', { text: 'Path (optional)', attributes: { for: path.id } }), path,
    createViewElement('label', { text: 'Comparison method', attributes: { for: 'compare-method' } }), method,
    renameChoice, copyChoice, sourceChoice, whitespaceChoice,
    createViewElement('button', { text: 'Compare', attributes: { id: 'compare-submit', type: 'submit' } }));
  form.addEventListener('submit', event => {
    event.preventDefault();
    function resolve(field) {
      const value = field.value.trim();
      if (choices.has(value)) return choices.get(value);
      if (/^[0-9a-f]{40}$/u.test(value)) return value;
      field.setCustomValidity('Select a listed ref or enter a full lowercase commit ID.');
      field.reportValidity();
      return null;
    }
    const baseId = resolve(base);
    if (!baseId) return;
    const headId = resolve(head);
    if (!headId) return;
    const ancestor = method.value === 'merge-base' && baseId === state.route.base && headId === state.route.head && state.route.ancestor;
    const selection = { base: baseId, head: headId, method: method.value,
      ...(ancestor ? { ancestor } : {}),
      ...(copies.checked ? { copies: allSources.checked ? 'all' : 'detect' } : {}),
      ...(renames?.checked === false ? { renames: 'off' } : {}),
      ...(whitespace.checked ? { whitespace: 'ignore-all' } : {}),
      ...(state.route.context ? { context: state.route.context } : {}),
      ...(state.route.patchEquivalence ? { patchEquivalence: state.route.patchEquivalence } : {}),
      ...(state.route.layout ? { layout: state.route.layout } : {}),
      ...(path.value ? { path: path.value } : {}) };
    if (!repositoryRouteHref(state, 'repository-compare', selection)) {
      path.setCustomValidity('Enter a literal repository-relative file or directory path.');
      path.reportValidity();
      return;
    }
    void router.goCompare(selection);
  });
  const controls = createViewElement('div');
  appendViewChildren(controls, list, form);
  if (groups.some(group => group.truncated)) appendViewChildren(controls,
    createViewElement('p', { text: 'Ref suggestions are limited. You can also enter a full commit ID.' }));
  return controls;
}

function comparisonPageLink(state, router, page, direction, text, field = 'commitPage') {
  const { kind, repositoryId, ...selection } = state.route;
  if (page === 1) delete selection[field];
  else selection[field] = page;
  const files = field === 'filePage';
  const attribute = files ? 'data-comparison-file-page' : 'data-comparison-page';
  return comparisonNavigationLink(state, router, selection, text, { [attribute]: direction }, files);
}

function comparisonNavigationLink(state, router, selection, text, attributes, files = false) {
  const href = repositoryRouteHref(state, 'repository-compare', selection);
  const link = createViewElement('a', { text, attributes: { href, ...attributes } });
  link.addEventListener('click', async event => {
    if (event.defaultPrevented || event.button !== 0 || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
    event.preventDefault();
    const document = link.ownerDocument;
    const ownedFocus = document.activeElement === link;
    const current = await router.goCompare(selection);
    if (current && ownedFocus && document.activeElement === document.body) {
      const status = document.querySelector(files ? '[data-comparison-file-status]' : '[data-comparison-page-status]');
      if (status) {
        status.focus({ preventScroll: true });
        status.scrollIntoView({ block: 'center', behavior: 'instant' });
      } else {
        (document.querySelector('[data-patch-read-retry] button') ?? document.querySelector('[data-patch-read]'))?.focus();
      }
    }
  });
  return link;
}

function createComparisonFiles(result, state, router) {
  const section = createViewElement('section', {
    attributes: { 'data-comparison-files': '', 'aria-labelledby': 'comparison-files-title' },
  });
  const paged = result.previousFilePage != null || result.nextFilePage != null;
  const heading = createViewElement('h3', { text: 'Changed files', attributes: {
    id: 'comparison-files-title', 'data-comparison-file-status': '', tabindex: '-1',
    ...(paged ? { 'aria-describedby': 'comparison-file-range' } : {}),
  } });
  const introduction = [heading];
  if (paged) {
    const first = (result.filePage - 1) * 32 + 1;
    const total = result.changedFilesTotal == null ? '' : ` of ${result.changedFilesTotal}`;
    introduction.push(createViewElement('p', { text: `Files ${first}–${first + result.changes.length - 1}${total}`,
      attributes: { id: 'comparison-file-range' } }));
    const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Comparison file pages' } });
    if (result.previousFilePage) appendViewChildren(nav,
      comparisonPageLink(state, router, result.previousFilePage, 'previous', 'Previous files', 'filePage'));
    if (result.nextFilePage) appendViewChildren(nav,
      comparisonPageLink(state, router, result.nextFilePage, 'next', 'Next files', 'filePage'));
    introduction.push(nav);
  }
  if (result.patchLineStats) introduction.push(createViewElement('p', {
    text: `Complete patch · ${lineCountText(result.patchLineStats)}`,
    attributes: { 'data-comparison-patch-line-stats': '' },
  }));
  if (supportsComparisonContext(state.code?.compare) && (result.context || result.changes.some(file => file.status === 'TEXT' && file.patch))) {
    introduction.push(createComparisonContextAction(state, router));
  }
  if (result.renameDetectionLimited) introduction.push(createViewElement('p', {
    text: 'Showing individual paths because rename detection is limited.',
  }));
  if (result.copyDetectionLimited) introduction.push(createViewElement('p', {
    text: 'Copy detection was limited. Showing the regular comparison.',
  }));
  const layout = state.route.layout ?? 'unified';
  if (result.changes.length) introduction.push(createCommitDiffLayout(layout, async (selected, button) => {
    if (selected === layout) return;
    const { kind, repositoryId, layout: currentLayout, ...selection } = state.route;
    if (selected === 'split') selection.layout = selected;
    const document = button.ownerDocument;
    const ownedFocus = document.activeElement === button;
    const current = await router.goCompare(selection);
    if (current && ownedFocus && document.activeElement === document.body) {
      (document.querySelector(`[data-comparison-files] [data-commit-diff-layout="${selected}"]`)
        ?? document.querySelector('[data-patch-read-retry] button, [data-patch-read]'))?.focus({ preventScroll: true });
    }
  }));
  appendChangedFiles(section, { ...result, truncated: result.fileTraversalLimited },
    { repositoryId: result.repositoryId, base: result.diffBase, head: result.head }, layout,
    { introduction, labels: [result.method === 'merge-base' ? 'Merge base' : 'Base', 'Head'],
      ignoreWhitespace: result.whitespace === 'ignore-all' });
  return section;
}

function createComparisonContextAction(state, router) {
  const { kind, repositoryId, context, ...selection } = state.route;
  if (!context) selection.context = 10;
  const href = repositoryRouteHref(state, 'repository-compare', selection);
  const link = createViewElement('a', { text: context ? 'Show less context' : 'Show more context',
    attributes: { href, 'data-comparison-context': '' } });
  link.addEventListener('click', async event => {
    if (!isUnmodifiedPrimaryActivation(event)) return;
    event.preventDefault();
    const document = link.ownerDocument;
    const ownedFocus = document.activeElement === link;
    const current = await router.goCompare(selection);
    if (current && ownedFocus && document.activeElement === document.body) {
      document.querySelector('[data-comparison-context], [data-patch-read-retry] button')?.focus({ preventScroll: true });
    }
  });
  return appendViewChildren(createViewElement('div', { className: 'file-actions' }), link);
}

function createComparisonCommitSides(side, state, router) {
  const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Comparison commit side' } });
  const { kind, repositoryId, commitPage, commitSide, ...firstPage } = state.route;
  for (const target of ['head', 'base']) {
    const text = target === 'head' ? 'Head commits' : 'Base commits';
    const attributes = { 'data-comparison-commit-side': target };
    appendViewChildren(nav, side === target
      ? createViewElement('span', { text, attributes: { ...attributes, 'aria-current': 'true' } })
      : comparisonNavigationLink(state, router, target === 'base' ? { ...firstPage, commitSide: 'base' } : firstPage,
        text, attributes));
  }
  return nav;
}

function createComparisonCommits(result, state, router) {
  const side = result.commitSide ?? 'head';
  const total = side === 'base' ? result.behind : result.ahead;
  const section = createViewElement('section', {
    attributes: { 'data-comparison-commits': '', 'aria-labelledby': 'comparison-commits-title' },
  });
  const paged = result.previousCommitPage != null || result.nextCommitPage != null;
  appendViewChildren(section, createViewElement('h3', { text: 'Commits only in ' + side, attributes: {
    id: 'comparison-commits-title', 'data-comparison-page-status': '', tabindex: '-1',
    ...(paged ? { 'aria-describedby': 'comparison-commit-range' } : {}),
  } }));
  if (!result.commits.length) {
    return appendViewChildren(section, createViewElement('p', { text: 'No commits exclusive to ' + side + '.' }));
  }
  if (paged) {
    const first = (result.commitPage - 1) * 32 + 1;
    appendViewChildren(section, createViewElement('p', { text: `Commits ${first}–${first + result.commits.length - 1} of ${total}`,
      attributes: { id: 'comparison-commit-range' } }));
    const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Comparison commit pages' } });
    if (result.previousCommitPage) appendViewChildren(nav,
      comparisonPageLink(state, router, result.previousCommitPage, 'previous', 'Previous commits'));
    if (result.nextCommitPage) appendViewChildren(nav,
      comparisonPageLink(state, router, result.nextCommitPage, 'next', 'Next commits'));
    appendViewChildren(section, nav);
  }
  const commits = createViewElement('ul');
  const marked = new Set(result.patchEquivalence?.commits ?? []);
  for (const commit of result.commits) {
    const item = createViewElement('li');
    const link = createViewElement('a', { text: commit.metadata?.title || commit.objectId,
      attributes: { href: repositoryRouteHref(state, 'repository-commit', { objectId: commit.objectId }) } });
    appendViewChildren(item, link);
    if (marked.has(commit.objectId)) {
      appendViewChildren(item, createViewElement('span', { text: side === 'head' ? ' · Equivalent patch in base' : ' · Equivalent patch in head',
        attributes: { 'data-equivalent-patch': '' } }));
    }
    appendViewChildren(commits, item);
  }
  return appendViewChildren(section, commits);
}

function createComparisonPatchEquivalence(result, state, router) {
  const { kind, repositoryId, patchEquivalence, ...selection } = state.route;
  if (!patchEquivalence) selection.patchEquivalence = 'mark';
  const action = comparisonNavigationLink(state, router, selection,
    patchEquivalence ? 'Hide equivalent patch marks' : 'Mark equivalent patches', { 'data-comparison-patch-equivalence': '' });
  const message = { LIMIT_EXCEEDED: 'Patch equivalence exceeds the comparison limit.',
    UNAVAILABLE: 'Patch equivalence is unavailable.' }[result.patchEquivalence?.status];
  return appendViewChildren(createViewElement('div', { className: 'file-actions' }), action,
    message ? createViewElement('p', { text: message, attributes: { role: 'status' } }) : null);
}

function createComparisonAncestorForm(result, state, router) {
  const form = createViewElement('form', { className: 'compare-form', attributes: { 'data-comparison-ancestor': '' } });
  const select = createViewElement('select', { attributes: { id: 'compare-ancestor' } });
  appendViewChildren(select, createViewElement('option', { text: 'Choose a common ancestor', attributes: { value: '' } }));
  for (const oid of result.mergeBases) {
    appendViewChildren(select, createViewElement('option', { text: oid,
      attributes: { value: oid, ...(result.ancestor === oid ? { selected: '' } : {}) } }));
  }
  appendViewChildren(form, createViewElement('label', { text: 'Common ancestor', attributes: { for: select.id } }),
    select, createViewElement('button', { text: 'Compare from ancestor', attributes: { type: 'submit' } }));
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const document = form.ownerDocument;
    const ownedFocus = form.contains(document.activeElement);
    const selected = select.value;
    if (selected === (result.ancestor ?? '') || (selected && !result.mergeBases.includes(selected))) return;
    const { kind, repositoryId, filePage, ancestor, ...selection } = state.route;
    if (selected) selection.ancestor = selected;
    const current = await router.goCompare(selection);
    if (current && ownedFocus && document.activeElement === document.body) {
      (document.querySelector('#comparison-files-title') ?? document.querySelector('#compare-ancestor')
        ?? document.querySelector('[data-patch-read-retry] button, [data-patch-read]'))?.focus();
    }
  });
  return form;
}

function createComparisonResult(result, state, router) {
  const panel = createViewElement('article', {
    className: 'commit-inspection comparison-result', attributes: { tabindex: '-1', 'aria-label': 'Comparison result' },
  });
  if (Number.isInteger(result.ahead) && Number.isInteger(result.behind)) {
    appendViewChildren(panel, createViewElement('p', { text: `Head is ${result.ahead} ahead and ${result.behind} behind base.` }));
  }
  const messages = { UNRELATED: 'These histories have no common ancestor.',
    MULTIPLE_BASES: 'These histories have multiple best common ancestors.',
    LIMIT_EXCEEDED: 'The commit graph exceeds the comparison limit.' };
  if (messages[result.graphStatus]) appendViewChildren(panel, createViewElement('p', { text: messages[result.graphStatus] }));
  const ancestor = result.ancestor ?? result.mergeBase;
  if (ancestor) appendViewChildren(panel, createViewElement('p', { text: `Common ancestor · ${ancestor}` }));
  if (result.method === 'merge-base' && Array.isArray(result.mergeBases) && supportsComparisonAncestor(state.code?.compare)) {
    appendViewChildren(panel, createComparisonAncestorForm(result, state, router));
  }
  const canSelectSide = supportsComparisonCommitSide(state.code?.compare)
    && Number.isInteger(result.ahead) && Number.isInteger(result.behind) && result.ahead + result.behind > 0;
  if (supportsComparisonPatchEquivalence(state.code?.compare) && (canSelectSide || state.route.patchEquivalence)) {
    appendViewChildren(panel, createComparisonPatchEquivalence(result, state, router));
  }
  if (canSelectSide) appendViewChildren(panel, createComparisonCommitSides(result.commitSide ?? 'head', state, router));
  if (result.commits.length || canSelectSide || result.commitSide === 'base' && result.behind === 0) {
    appendViewChildren(panel, createComparisonCommits(result, state, router));
  }
  if (result.diffBase) {
    appendViewChildren(panel, createComparisonFiles(result, state, router));
    if (result.changes.length && typeof result.downloadPatch === 'string') {
      const download = createViewElement('button', { text: 'Download diff', attributes: { type: 'button' } });
      download.addEventListener('click', () => {
        const url = URL.createObjectURL(new Blob([result.downloadPatch], { type: 'text/x-diff' }));
        const link = createViewElement('a', { attributes: { href: url, download: `${result.base.slice(0, 12)}-${result.head.slice(0, 12)}.diff` } });
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      });
      appendViewChildren(panel, download);
    }
  }
  return panel;
}

function createCommitHistoryFailure({ issue, failureReference }, state, router) {
  const retryable = canRetryRepositoryRead(issue, failureReference) && typeof router?.retryRepositoryRead === 'function';
  const message = failureReference ? ERROR_REFERENCE_GUIDANCE : issue === 'missing' ? 'The selected history is unavailable in this repository.'
    : repositoryReadMessage(issue, 'repository') ?? 'The commit history could not be loaded.';
  const panel = createStatusPanel({
    tone: 'danger', title: 'Commits unavailable', message, role: 'alert', live: 'assertive',
    actionLabel: retryable ? 'Try again' : undefined,
    onAction: async () => {
      const document = panel.ownerDocument;
      const ownedFocus = panel.contains(document.activeElement);
      const current = await router.retryRepositoryRead('commit-history', state.routeHref);
      if (current && ownedFocus && document.activeElement === document.body) {
        const history = document.querySelector('[data-commit-history]');
        (history?.querySelector('[data-commit-history-retry] button, .commit-object-link') ?? history)?.focus();
      }
    },
  });
  if (retryable) panel.setAttribute('data-commit-history-retry', '');
  return [panel, failureReference ? createErrorReference(failureReference, 'data-commit-history-error-reference') : null];
}

function createCommitHistoryPages(history, state, kind = 'repository-revision-commits') {
  const repositoryId = state.representation?.repositoryId;
  if (repositoryId !== history.repositoryId) return null;
  const route = { kind, repositoryId, commitId: history.capturedTip };
  const { cursor, previousCursor, nextCursor } = history.page ?? {};
  const previous = cursor ? canonicalRouteHref(previousCursor ? { ...route, cursor: previousCursor } : route) : null;
  const next = nextCursor ? canonicalRouteHref({ ...route, cursor: nextCursor }) : null;
  if (!previous && !next) return null;
  const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Commit history pages' } });
  if (previous) appendViewChildren(nav, createViewElement('a', {
    text: 'Newer commits', attributes: { href: previous },
  }));
  if (next) appendViewChildren(nav, createViewElement('a', {
    text: 'Older commits', attributes: { href: next, 'data-history-next': '' },
  }));
  return nav;
}

function historyViewHref(state, kind, capturedTip, cursor) {
  if (!isRecordedCommit(capturedTip)) return null;
  return repositoryRouteHref(state, kind, { commitId: capturedTip, ...(cursor ? { cursor } : {}) });
}

function createCommitGraphSection(state, router) {
  const section = createViewElement('section', { className: 'repository-section', attributes: {
    'aria-labelledby': 'commit-graph-title', 'data-commit-history': '', tabindex: '-1',
  } });
  const heading = createViewElement('h2', { text: 'Commit graph', attributes: { id: 'commit-graph-title', tabindex: '-1' } });
  const listHref = historyViewHref(state, 'repository-revision-commits', state.route.commitId, state.route.cursor);
  appendViewChildren(section, heading, createViewElement('a', { text: 'View commit list', attributes: {
    href: listHref, 'data-graph-commit-list': '',
  } }));
  const commits = state.commits;
  if (commits?.loading) return appendViewChildren(section, createLoadingStatus('Commit graph'));
  if (commits?.offline) return appendViewChildren(section, createCommitHistoryFailure(commits, state, router));
  const history = currentEnvelopeRepresentation(commits);
  if (!history) return section;
  appendViewChildren(section,
    createViewElement('p', { text: `Captured tip ${history.capturedTip.slice(0, 12)}`, attributes: { 'data-graph-tip': '' } }),
    createCommitGraph(history.commits, objectId => repositoryRouteHref(state, 'repository-commit', { objectId })),
    createCommitHistoryPages(history, state, 'repository-revision-graph'));
  if (history.page?.limitReached && !history.page.nextCursor) appendViewChildren(section,
    createViewElement('p', { text: 'The history reached the Git work limit. Older commits may remain.', attributes: { role: 'status' } }));
  return section;
}

function createCommitsSection({ state, router, widgets, selectedFeedBranch }) {
  if (state.route?.kind === 'repository-compare') return createComparisonSection(state, router);
  if (state.route?.kind === 'repository-revision-graph') return createCommitGraphSection(state, router);
  const section = createViewElement('section', {
    className: 'repository-section repository-section--commits',
    attributes: { 'aria-labelledby': 'repository-commits-title' },
  });
  if (state?.commitDetail) {
    setViewAttribute(section, 'aria-label', 'Commit details');
    setViewAttribute(section, 'data-patch-read', '');
    setViewAttribute(section, 'tabindex', '-1');
    section.removeAttribute('aria-labelledby');
    const back = createViewElement('a', { text: 'Back to commits',
      attributes: { href: repositoryRouteHref(state, 'repository-commits') } });
    back.addEventListener('click', event => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event.preventDefault();
      void router.goCommits();
    });
    appendViewChildren(section, back);
    renderCommitDetail(section, state, router);
    return section;
  }
  setViewAttribute(section, 'data-commit-history', '');
  setViewAttribute(section, 'tabindex', '-1');
  appendViewChildren(section, createSectionHeading({
    id: 'repository-commits-title',
    title: 'Commits',
    description: 'History of the selected revision.',
  }));
  if (state.code?.branchFeed) {
    const refs = repositoryRevisions(state.representation, state.refs);
    const branches = refs?.find(group => group.name === 'branches')?.options ?? [];
    appendViewChildren(section, createBranchFeedControl(state.code.branchFeed, branches, selectedFeedBranch));
  }
  const searchTip = currentEnvelopeRepresentation(state.commits)?.capturedTip;
  if (state.code?.commitSearch && searchTip) appendViewChildren(section, createViewElement('a', {
    text: 'Search history', attributes: { 'data-commit-search': '', class: 'commit-search-action',
      href: repositoryRouteHref(state, 'repository-commit-search', { commitId: searchTip }) },
  }));
  const graphHref = state.code?.commits && historyViewHref(state, 'repository-revision-graph', searchTip, state.route?.cursor);
  if (graphHref) appendViewChildren(section, createViewElement('a', { text: 'Commit graph', attributes: {
    href: graphHref, class: 'commit-search-action', 'data-open-commit-graph': '',
  } }));
  if (state.code?.compare) {
    const compare = createViewElement('a', { text: 'Compare revisions',
      attributes: { 'data-open-compare': '', href: repositoryRouteHref(state, 'repository-compare') } });
    compare.addEventListener('click', event => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event.preventDefault();
      void router.goCompare();
    });
    appendViewChildren(section, compare);
  }
  const commits = state?.commits ?? { representation: null, offline: false, loading: false };
  if (commits.loading === true) {
    appendViewChildren(section, createLoadingStatus('Commits'));
  } else if (commits.offline === true) {
    appendViewChildren(section, createCommitHistoryFailure(commits, state, router));
  }
  const representation = currentEnvelopeRepresentation(commits);
  if (representation != null) {
    const list = Array.isArray(representation.commits) ? representation.commits : [];
    if (representation.tagLabels?.status === 'unavailable') appendViewChildren(section, createViewElement('p', {
      text: 'Tag labels unavailable.', attributes: { 'data-history-tag-status': '' },
    }));
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'No commits',
        message: 'The current branch history contains no commit records.',
      }));
    } else {
      const commitList = createViewElement('ul', { className: 'commit-list' });
      for (const commit of list) {
        const objectId = commit?.objectId ?? '';
        const item = createViewElement('li', { className: 'commit-item', attributes: { 'data-history-commit': objectId } });
        const parents = Array.isArray(commit?.parents) ? commit.parents : [];
        const href = repositoryRouteHref(state, 'repository-commit', { objectId });
        let identity = createViewElement('code', {
          className: 'commit-object-id',
          text: objectId ? objectId.slice(0, 12) : '—',
        });
        if (href != null && state?.code?.commits && typeof router?.goCommit === 'function') {
          const link = createViewElement('a', {
            className: 'commit-object-link',
            attributes: {
              href,
              'data-hal-relation': COMMITS_REL,
              'data-hal-href': state.code.commits,
            },
          });
          link.addEventListener('click', (event) => {
            if (!isUnmodifiedPrimaryActivation(event)) return;
            event?.preventDefault?.();
            void router.goCommit(objectId);
          });
          appendViewChildren(link, identity);
          identity = link;
        }
        appendViewChildren(
          item,
          commit.metadata ? createViewElement('strong', { text: commit.metadata.title }) : null,
          commitByline(commit.metadata),
          identity,
          createViewElement('span', {
            className: 'commit-parents',
            text: parents.length === 0 ? 'Root commit' : `${parents.length} parent(s)`,
          }),
          commitSignature(commit.metadata),
          createHistoryTagLabels(historyTagWindow(representation, state.representation?.repositoryId, commit)),
        );
        appendViewChildren(commitList, item);
      }
      appendViewChildren(section, commitList);
    }
    appendViewChildren(section, createCommitHistoryPages(representation, state));
    if (representation.page?.truncated === true && !representation.page.nextCursor) {
      appendViewChildren(section, createStatusPanel({
        tone: 'notice',
        title: 'Commit history truncated',
        message: representation.page.limitReached
          ? 'The history reached the Git work limit. Older commits may remain.'
          : 'Additional commits remain beyond this bounded page.',
      }));
    }
  } else if (!commits.loading && !commits.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No commit history',
      message: 'The current representation advertises no commits affordance to load.',
    }));
  }
  return section;
}

function createReviewTitleSearch(state, router, reviewState) {
  const form = createViewElement('form', { className: 'review-title-search', attributes: { 'aria-label': 'Search pull requests by title' } });
  const label = createViewElement('label', { text: 'Search titles' });
  const input = createViewElement('input', { attributes: { type: 'search', required: '', 'data-review-search-query': '' } });
  input.value = state.route?.reviewQuery ?? '';
  appendViewChildren(label, input);
  appendViewChildren(form, label, createViewElement('button', { text: 'Search',
    attributes: { type: 'submit', 'data-review-search-submit': '' } }));
  if (state.route?.reviewQuery != null) {
    appendViewChildren(form, createViewElement('a', { text: 'Clear search',
      attributes: { href: repositoryRouteHref(state, 'repository-pull-requests', reviewState) } }));
  }
  input.addEventListener('input', () => input.setCustomValidity(''));
  form.addEventListener('submit', event => {
    event.preventDefault();
    const term = input.value.trim();
    if (!isReviewTitleQuery(term)) {
      input.setCustomValidity('Enter a title search of up to 128 characters.');
      input.reportValidity();
      return;
    }
    void router.searchReviewTitles(term);
  });
  return form;
}

function createPullRequestsSection({ state, router }) {
  const statusLabel = state.route?.reviewState ?? 'open';
  const terminal = statusLabel !== 'open';
  const reviewState = terminal ? { reviewState: statusLabel } : {};
  const searched = state.route?.reviewQuery != null;
  const search = searched ? { reviewQuery: state.route.reviewQuery } : {};
  const selection = { ...reviewState, ...search };
  const collection = reviewCollectionHref(state.code, state.route);
  const section = createViewElement('section', {
    className: 'repository-section repository-section--pull-requests',
    attributes: { 'aria-labelledby': 'repository-pull-requests-title', 'data-repository-read': 'pull-requests', tabindex: '-1' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-pull-requests-title',
    title: 'Pull requests',
  }));
  if (state.code?.pullRequests && (state.code.closedPullRequests || state.code.mergedPullRequests)) {
    const nav = createViewElement('nav', { className: 'review-list-filters', attributes: { 'aria-label': 'Pull request state' } });
    const options = [
      ['open', 'Open', state.code.pullRequests],
      ['closed', 'Closed', state.code.closedPullRequests],
      ['merged', 'Merged', state.code.mergedPullRequests],
    ];
    for (const [value, label, href] of options) {
      if (!href) continue;
      const filter = value === 'open' ? search : { reviewState: value, ...search };
      nav.append(createViewElement('a', { text: label, attributes: {
        [`data-${value}-reviews`]: '', href: repositoryRouteHref(state, 'repository-pull-requests', filter),
        ...(statusLabel === value ? { 'aria-current': 'page' } : {}),
      } }));
    }
    appendViewChildren(section, nav);
  }
  const pullRequests = state?.pullRequests ?? {
    representation: null,
    offline: false,
    loading: false,
  };
  const listing = currentEnvelopeRepresentation(pullRequests);
  if (state.code?.reviewSearch && (listing != null || searched) && typeof router?.searchReviewTitles === 'function') {
    appendViewChildren(section, createReviewTitleSearch(state, router, reviewState));
  }
  if (pullRequests.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull requests'));
  } else if (pullRequests.offline === true) {
    const setupId = globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open'
      ? pullRequests.setupRepositoryId : null;
    const temporary = pullRequests.issue === 'review-collection-unavailable';
    const reference = pullRequests.failureReference;
    const retryable = pullRequests.retryRequest != null && typeof router?.retryRepositoryRead === 'function';
    const panel = createStatusPanel({
      tone: 'danger',
      title: 'Pull requests unavailable',
      message: temporary ? 'The review store is temporarily busy.' : setupId
        ? 'To enable Code Review, stop the development server, run this command from the project directory, then reload this page.'
        : reference ? ERROR_REFERENCE_GUIDANCE : `The ${statusLabel} pull-request listing could not be loaded.`,
      role: 'alert',
      live: 'assertive',
      actionLabel: retryable ? 'Try again' : undefined,
      onAction: async () => {
        const document = panel.ownerDocument;
        const ownedFocus = panel.contains(document.activeElement);
        const current = await router.retryRepositoryRead('pull-requests', state.routeHref);
        if (current && ownedFocus && document.activeElement === document.body) {
          const collection = document.querySelector('[data-repository-read="pull-requests"]');
          (collection?.querySelector('[data-review-page-retry] button, .pull-request-entry') ?? collection)?.focus();
        }
      },
    });
    if (retryable) panel.setAttribute('data-review-page-retry', '');
    appendViewChildren(section, panel);
    if (reference) appendViewChildren(section, createErrorReference(reference, 'data-review-collection-reference'));
    if (setupId) {
      appendViewChildren(section, createViewElement('pre', {
        className: 'clone-command', attributes: { 'data-review-setup': '' },
        text: `bash scripts/dev-web.sh --acknowledge-single-operator --enable-code-review ${setupId}`,
      }));
    }
  }
  if (listing != null) {
    if (!terminal && reviewOpeningHref(listing, state.code?.pullRequests, state.representation?.repositoryId)) {
      appendViewChildren(section, createReviewOpeningForm(state, router));
    }
    const list = Array.isArray(listing.pullRequests) ? listing.pullRequests : [];
    const continued = listing.page?.after != null;
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel(searched ? {
        tone: 'empty',
        title: 'No matching pull requests',
      } : {
        tone: 'empty',
        title: continued ? `No more ${statusLabel} pull requests` : `No ${statusLabel} pull requests`,
        message: continued ? `There are no ${statusLabel} pull requests after this review.`
          : {
            open: 'The current repository has no open pull requests.',
            closed: 'No closed or merged pull requests are visible here.',
            merged: 'No merged pull requests are visible here.',
          }[statusLabel],
      }));
    } else {
      const prList = createViewElement('ul', { className: 'pull-request-list' });
      for (const row of list) {
        const id = terminal || searched ? row.pullRequestId : row;
        const item = createViewElement('li', { className: terminal ? 'pull-request-item pull-request-item--closed' : 'pull-request-item' });
        const label = (terminal || searched) && row.title ? row.title : `PR ${id}`;
        const href = repositoryRouteHref(state, 'repository-pull-request', {
          pullRequestId: String(id),
        });
        if (href != null && typeof router?.openPullRequest === 'function') {
          const link = createViewElement('a', {
            className: 'pull-request-entry',
            text: label,
            attributes: {
              href,
              'data-pull-request-id': String(id),
              'data-hal-relation': PULL_REQUESTS_REL,
              'data-hal-href': state?.code?.pullRequests,
            },
          });
          link.addEventListener('click', (event) => {
            if (!isUnmodifiedPrimaryActivation(event)) return;
            event?.preventDefault?.();
            void router.openPullRequest(String(id));
          });
          appendViewChildren(item, link);
        } else {
          appendViewChildren(item, createViewElement('span', {
            className: 'pull-request-entry pull-request-entry--inert',
            text: label,
          }));
        }
        if (terminal) appendViewChildren(item, createViewElement('span', {
          className: 'pull-request-terminal-status', text: row.status === 'MERGED' ? 'Merged' : 'Closed',
        }));
        appendViewChildren(prList, item);
      }
      appendViewChildren(section, prList);
    }
    if (continued) {
      const href = repositoryRouteHref(state, 'repository-pull-requests', selection);
      if (href) {
        const link = createViewElement('a', { text: 'First page', attributes: { href, 'data-review-first': '' } });
        link.addEventListener('click', event => {
          if (terminal || searched || !isUnmodifiedPrimaryActivation(event)) return;
          event.preventDefault();
          void router.goPullRequests();
        });
        appendViewChildren(section, link);
      }
    }
    if (listing.page?.truncated === true) {
      const next = nextReviewPage(listing, collection, state?.representation?.repositoryId);
      const href = next && repositoryRouteHref(state, 'repository-pull-requests', { ...selection, after: next.after });
      if (href) {
        const link = createViewElement('a', { text: 'Next page', attributes: { href, 'data-review-next': '' } });
        link.addEventListener('click', event => {
          if (!isUnmodifiedPrimaryActivation(event)) return;
          event.preventDefault();
          void router.nextPullRequests();
        });
        appendViewChildren(section, link);
      } else {
        appendViewChildren(section, createStatusPanel({ tone: 'notice', title: 'Pull requests truncated',
          message: `Additional ${statusLabel} pull requests remain beyond this bounded page.` }));
      }
    }
  } else if (!pullRequests.loading && !pullRequests.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No pull-request listing',
      message: 'The current representation advertises no pull-requests affordance to load.',
    }));
  }
  return section;
}

function createReviewNavigation(links) {
  const nav = createViewElement('nav', { className: 'review-view-navigation', attributes: {
    'aria-label': 'Pull request views', 'data-review-navigation': '',
  } });
  const labels = { overview: 'Overview', conversation: 'Conversation', commits: 'Commits', checks: 'Checks', files: 'Files changed' };
  const attributes = { overview: 'data-review-detail-link', conversation: 'data-review-conversation', commits: 'data-review-commits-link' };
  for (const { view, href, current } of links) {
    appendViewChildren(nav, createViewElement('a', { text: labels[view], attributes: {
      href, 'data-review-view': view, ...(attributes[view] ? { [attributes[view]]: '' } : {}),
      ...(current ? { 'aria-current': 'page' } : {}),
    } }));
  }
  return nav;
}

function createPullRequestWorkspace({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-section review-workspace',
    attributes: { 'aria-label': 'Pull request', 'data-review-workspace': '', tabindex: '-1' },
  });
  const detail = state?.pullRequestDetail;
  const conversation = state.route?.kind === 'repository-review-conversation';
  if (conversation && detail?.representation == null) {
    appendViewChildren(section, createReviewConversationView(state, router));
    return section;
  }
  if (detail?.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull request'));
  } else if (detail?.offline === true) {
    const temporary = detail.issue === 'review-read-unavailable';
    const denied = detail.issue === 'access-denied';
    const reference = detail.failureReference;
    const retryable = (temporary || reference) && typeof router?.retryRepositoryRead === 'function';
    const panel = createStatusPanel({
      tone: 'danger',
      title: 'Pull request unavailable',
      message: temporary ? 'The review store is temporarily busy.' : denied
        ? 'You do not have access to this pull request.' : reference
          ? ERROR_REFERENCE_GUIDANCE : 'The requested pull request could not be loaded.',
      role: 'alert',
      live: 'assertive',
      actionLabel: retryable ? 'Try again' : undefined,
      onAction: async () => {
        const document = section.ownerDocument;
        const ownedFocus = panel.contains(document.activeElement);
        const current = await router.retryRepositoryRead('review-detail', state.routeHref);
        if (current && ownedFocus && document.activeElement === document.body) {
          const workspace = document.querySelector('[data-review-workspace]');
          (workspace?.querySelector('[data-review-detail-retry] button') ?? workspace)?.focus();
        }
      },
    });
    if (retryable) panel.setAttribute('data-review-detail-retry', '');
    appendViewChildren(section, panel);
    if (reference) appendViewChildren(section, createErrorReference(reference, 'data-review-detail-reference'));
  } else if (detail?.representation != null) {
    const pr = detail.representation;
    const repository = state?.representation ?? {};
    const canonicalPath = repository.canonicalPath ?? repository.canonicalRoute ?? '';
    const prLabel = `PR ${pr.pullRequestId ?? ''}`;
    appendViewChildren(section, createViewElement('h2', { className: 'pull-request-title', text: pr.title || prLabel }));
    if ([pr.sourceRef, pr.targetRef].every(ref => typeof ref === 'string' && ref.length > 0)) {
      const branches = createViewElement('p', {
        className: 'pull-request-branches', attributes: { 'data-review-branches': '' }, text: 'From ',
      });
      appendViewChildren(branches, createViewElement('code', { text: pr.sourceRef.replace(/^refs\/heads\//, '') }),
        ' into ', createViewElement('code', { text: pr.targetRef.replace(/^refs\/heads\//, '') }));
      appendViewChildren(section, branches);
    }
    if (pr.status) {
      appendViewChildren(section, createViewElement('p', {
        className: 'pull-request-status',
        text: `Status: ${pr.status}`,
      }));
    }
    const reviewHref = (position = {}) => repositoryRouteHref(state, 'repository-pull-request', {
      pullRequestId: pr.pullRequestId, ...position,
    });
    const links = reviewWorkspaceLinks(state.route, pr, (state.code?.reviewDetailBase ?? state.code?.pullRequests));
    if (links.length > 1 || (links.length === 1 && !links[0].current)) appendViewChildren(section, createReviewNavigation(links));
    if (conversation) {
      appendViewChildren(section, createReviewConversationView(state, router));
      return section;
    }
    if (state.route?.checks) {
      const checkPage = name => reviewHref(name === undefined ? { checks: true } : { checks: true, checkAfter: name });
      appendViewChildren(section, links.some(link => link.view === 'checks')
        ? createReviewChecksView(router, checkPage, state.route.checkAfter)
        : createViewElement('p', { text: 'Checks unavailable.' }));
      return section;
    }
    if (state.route?.commitPage) {
      if (links.some(link => link.view === 'commits')) {
        appendViewChildren(section, createReviewCommitsView(router, commitPage => reviewHref({ commitPage }),
          objectId => state.code?.commitDetail && repositoryRouteHref(state, 'repository-commit', { objectId })));
      } else {
        appendViewChildren(section, createViewElement('p', { text: 'Recorded commits unavailable.' }));
      }
      return section;
    }
    const { filePage, fileComment, layout } = state.route ?? {};
    const changedFiles = () => createReviewFilesView(router, Boolean(commentSubmissionResource(pr, (state.code.reviewDetailBase ?? state.code.pullRequests))), {
      filePage, fileComment, layout,
      hrefForPage: page => reviewHref({ filePage: page, ...(layout ? { layout } : {}) }),
      hrefForLayout: selected => reviewHref({
        ...(fileComment ? { fileComment } : { filePage: filePage ?? 1 }),
        ...(selected === 'split' ? { layout: selected } : {}),
      }),
    });
    const hasFiles = links.some(link => link.view === 'files');
    if (state.route?.filePage || state.route?.fileComment) {
      appendViewChildren(section, hasFiles ? changedFiles() : createViewElement('p', { text: 'Changed files unavailable.' }));
      return section;
    }
    const closedNotice = state.reviewCloseFeedback;
    if (closedNotice && closedNotice.routeHref === state.routeHref) {
      const messages = {
        closed: 'Pull request closed.',
        denied: 'Current permissions do not allow closing this pull request.',
        changed: 'The review changed. Check the current merge status before closing it.',
      };
      appendViewChildren(section, createViewElement('p', {
        text: messages[closedNotice.result], attributes: { role: 'status', tabindex: '-1', 'data-review-close-result': '' },
      }));
    }
    const close = closeReviewResource(pr, (state.code?.reviewDetailBase ?? state.code?.pullRequests));
    if (close && typeof router?.closeReview === 'function') appendViewChildren(section, createReviewClosingView(router, close.href));
    let content = section;
    const reviewers = reviewersResource(pr, (state.code?.reviewDetailBase ?? state.code?.pullRequests));
    if (reviewers) {
      const columns = createViewElement('div', { className: 'review-columns' });
      content = createViewElement('div', { className: 'review-content' });
      appendViewChildren(columns, createReviewersPanel(router, reviewers.href), content);
      appendViewChildren(section, columns);
    }
    if (evidenceResource(pr, (state.code?.reviewDetailBase ?? state.code?.pullRequests))) {
      appendViewChildren(content, createReviewEvidenceView(router, comparison => state.code?.compare &&
        repositoryRouteHref(state, 'repository-compare', comparison)));
    }
    const pair = recordedComparison(pr);
    if (pair && state.code?.compare) {
      const href = repositoryRouteHref(state, 'repository-compare', pair);
      if (href) appendViewChildren(content, createViewElement('a', { text: 'Compare recorded commits',
        attributes: { href, 'data-review-compare': '' } }));
    }
    if (hasFiles) appendViewChildren(content, changedFiles());
    const context = createViewElement('p', {
      className: 'pull-request-context', text: canonicalPath ? canonicalPath + ' · ' : '',
    });
    appendViewChildren(context, createViewElement('span', { className: 'pull-request-detail-heading', text: prLabel }));
    appendViewChildren(content, context);
    const revisions = [
      ['Source', pr.sourceRef, pr.sourceTip],
      ['Target', pr.targetRef, pr.targetTip],
    ].filter(([, ref]) => typeof ref === 'string' && ref.length > 0);
    if (revisions.length) {
      const facts = createViewElement('dl', { className: 'pull-request-revisions' });
      for (const [label, ref, tip] of revisions) {
        const row = createViewElement('div');
        const value = createViewElement('dd');
        appendViewChildren(value, createViewElement('code', { text: ref }));
        if (isRecordedCommit(tip)) {
          const commit = createViewElement('span', { text: 'Recorded commit ' });
          appendViewChildren(commit, createViewElement('code', { text: tip }));
          appendViewChildren(value, commit);
        } else {
          appendViewChildren(value, createViewElement('span', { text: 'Commit not recorded' }));
        }
        appendViewChildren(row, createViewElement('dt', { text: label }), value);
        appendViewChildren(facts, row);
      }
      appendViewChildren(content, facts);
    }
  }
  return section;
}

function createRepositoryPage({ state, router, widgets, selectedFeedBranch }) {
  const page = createViewElement('section', {
    className: 'repository-page',
    attributes: { 'aria-label': 'Repository collaboration' },
  });
  appendViewChildren(page, createRepositoryTabs({ state, router, widgets }));
  const grid = createViewElement('div', {
    className: 'workspace-grid workspace-layout',
  });
  const primary = createViewElement('div', {
    className: 'repository-primary primary-work',
    attributes: { 'data-primary-column': '', 'data-onboarding-state': repositoryOnboarding(state?.representation, state?.refs).status },
  });
  const saved = state.savedFileBranch;
  if (saved && saved.routeHref === state.routeHref) {
    const receipt = createViewElement('div', { className: 'file-branch-result' });
    appendViewChildren(receipt, createViewElement('p', { text: 'Committed to ' + saved.source,
      attributes: { role: 'status' } }));
    if (saved.mayOpen) {
      const action = createViewElement('button', { text: 'Open a pull request',
        attributes: { type: 'button', 'data-start-file-review': '' } });
      action.addEventListener('click', () => { void router.startFileReview(); });
      appendViewChildren(receipt, action);
    }
    appendViewChildren(primary, receipt);
  }

  const activeSection = state?.section ?? 'code';
  const selectedFile = state.route?.kind === 'repository-blob';
  if (state.route?.kind === 'repository-branches') {
    appendViewChildren(primary, createBranchInventory(state, router));
  } else if (state.route?.kind === 'repository-settings') {
    appendViewChildren(primary, createRepositorySettings(state, router));
  } else if (state.route?.kind === 'repository-tags') {
    appendViewChildren(primary, createTagInventory(state, router));
  } else if (state.route?.kind === 'repository-revision-authors') {
    appendViewChildren(primary, createCommitAuthorsView(state, router));
  } else if (state.route?.kind === 'repository-activity') {
    appendViewChildren(primary, createPushActivityView(state, router));
  } else if (state.route?.kind === 'repository-review-activity') {
    appendViewChildren(primary, createReviewActivityView(state, router));
  } else if (isRepositoryAnalyticsRoute(state.route)) {
    appendViewChildren(primary, createRepositoryAnalyticsView(state, router, widgets['repository-languages']));
  } else if (['repository-pull-request', 'repository-review-conversation'].includes(state.route?.kind)) {
    appendViewChildren(primary, createPullRequestWorkspace({ state, router }));
  } else if (selectedFile) {
    appendViewChildren(primary, createBlobDetail(state, router));
  } else if (state.route?.kind === 'repository-submodule') {
    appendViewChildren(primary, createSubmoduleView(state, router));
  } else if (state.route?.kind === 'repository-symlink') {
    appendViewChildren(primary, createSymlinkView(state, router));
  } else if (state.route?.kind === 'repository-raw-file') {
    appendViewChildren(primary, createRawFileView(state, router));
  } else if (state.route?.kind === 'repository-file-tree') {
    appendViewChildren(primary, createFileTreeView(state, router));
  } else if (['repository-file-search', 'repository-code-search'].includes(state.route?.kind)) {
    appendViewChildren(primary, createFileFinderView(state, router));
  } else if (state.route?.kind === 'repository-commit-search') {
    appendViewChildren(primary, createCommitSearchView(state, router));
  } else if (state.route?.kind === 'repository-blame') {
    appendViewChildren(primary, createBlameView(state, router));
  } else if (state.route?.kind === 'repository-file-history') {
    appendViewChildren(primary, createFileHistoryView(state, router));
  } else if (state.route?.kind === 'repository-tree') {
    const controls = createViewElement('div', { className: 'directory-actions' });
    appendViewChildren(controls, createRevisionSelector(state, router, widgets[TOOLBAR_WIDGET_IDS[0]]),
      fileFinderLink(state, widgets[TOOLBAR_WIDGET_IDS[3]]), fileTreeLink(state), codeSearchLink(state));
    appendViewChildren(primary, controls, createCommitJump(state, router), createRevisionLoadStatus(state, router), createRefSearch(state, router),
      createCodeBrowser({ state, router, widgets }));
  } else if (activeSection === 'commits') {
    appendViewChildren(primary, createCommitsSection({ state, router, widgets, selectedFeedBranch }));
  } else if (activeSection === 'pull-requests') {
    appendViewChildren(primary, createPullRequestsSection({ state, router }));
  } else {
    appendViewChildren(
      primary,
      createRepositoryToolbar(widgets, state, router),
      createRepositorySetup(state, router),
      createBlobDetail(state, router),
      state.selectionPinned || repositoryOnboarding(state?.representation, state?.refs).status !== 'empty'
        ? createCodeBrowser({ state, router, widgets }) : null,
      createProjectDocument({ widget: widgets['about-summary'], state }),
    );
  }
  if (selectedFile || isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route) || ['repository-submodule', 'repository-symlink', 'repository-branches', 'repository-settings', 'repository-tags', 'repository-revision-authors', 'repository-tree', 'repository-compare', 'repository-file-history', 'repository-blame', 'repository-commit-search', 'repository-file-search', 'repository-code-search', 'repository-file-tree', 'repository-raw-file', 'repository-review-conversation', 'repository-pull-request'].includes(state.route?.kind)) {
    grid.classList.add('workspace-grid--comparison');
    appendViewChildren(grid, primary);
  } else {
    const sidebar = createRepositorySidebar(widgets, state, router);
    const about = sidebar.querySelector?.('.repository-about');
    if (isRepositoryCodeOverview(state.route) && about?.querySelector?.('[data-open-project-document-raw]')) {
      const skip = createViewElement('button', { className: 'skip-link', text: 'Skip files to About',
        attributes: { type: 'button', 'data-skip-files-to-about': '' } });
      skip.addEventListener('click', () => about.focus());
      appendViewChildren(page, skip);
    }
    appendViewChildren(grid, primary, sidebar);
  }
  appendViewChildren(page, grid);
  return page;
}

function createRepositoryDetailStatus(state, router) {
  const status = createViewElement('div', { attributes: { 'data-repository-detail-status': '', tabindex: '-1' } });
  if (!state.offline) return appendViewChildren(status, createLoadingStatus('repository'));
  const { failureReference, repositoryDetailRetry } = state;
  const retry = repositoryDetailRetry != null && typeof router.retryRepositoryRead === 'function';
  if (retry) setViewAttribute(status, 'data-repository-detail-retry', '');
  return appendViewChildren(status, createStatusPanel({
    tone: 'danger', title: 'Repository unavailable', role: 'alert', live: 'assertive',
    message: failureReference ? ERROR_REFERENCE_GUIDANCE
      : 'The current repository information could not load. Return to the namespace catalog and retry.',
    ...(retry ? { actionLabel: 'Try again', onAction: () => { void router.retryRepositoryRead('repository-detail', state.routeHref); } } : {}),
  }), failureReference && createErrorReference(failureReference, 'data-repository-detail-reference'));
}

function createRepositoryContextStatus(state, router) {
  const read = state.contextRead;
  if (!read) {
    return createStatusPanel({
      tone: 'danger', title: 'Repository context incomplete', message: state.contextError,
      role: 'alert', live: 'assertive',
    });
  }
  const panel = createViewElement('section', {
    className: `status-panel status-panel--${read.loading ? 'neutral' : 'danger'}`,
    attributes: { 'aria-label': 'Repository namespace context', 'data-repository-read-panel': 'namespace-context', tabindex: '-1' },
  });
  const copy = createViewElement('div', { className: 'status-copy' });
  const message = read.loading ? 'Reading namespace context…'
    : read.failureReference ? 'The repository namespace could not be fully loaded' : state.contextError;
  appendRepositoryPanelReadStatus(copy, { read, target: 'namespace-context', routeHref: state.routeHref,
    retryRead: router.retryRepositoryRead, message });
  return appendViewChildren(panel, copy);
}

export function renderRepositoriesView({ state, previousState, region, router = {} }) {
  const focused = region.ownerDocument?.activeElement;
  const focusedRoute = focused?.getAttribute?.('data-repository-statistics');
  const sameLocation = state.routeHref === previousState?.routeHref;
  const currentHeading = '[data-project-heading][aria-current="location"]';
  const hadHeadingTarget = sameLocation && region.querySelector?.(currentHeading) != null;
  const focusedHeading = sameLocation && focused?.getAttribute?.('data-project-heading');
  const share = sameLocation ? region.querySelector?.('[data-repository-share]') : null;
  const shareFocus = share?.contains(focused) ? focused : null;
  const aboutLink = sameLocation && ['data-open-commit-authors', 'data-open-repository-analytics', 'data-open-push-activity']
    .find(attribute => focused?.hasAttribute?.(attribute));
  const focusedAboutHref = aboutLink ? focused.getAttribute('href') : null;
  const deniedReviewFocused = sameLocation && state.route?.kind === 'repository-pull-request'
    && state.pullRequestDetail?.issue === 'access-denied' && previousState?.pullRequestDetail?.representation != null
    && focused?.closest?.('[data-review-workspace]');
  const focusedPanel = sameLocation && focused?.matches?.('[data-panel-read-retry], [data-repository-read-panel]')
    ? focused.closest('[data-repository-read-panel]')?.getAttribute('data-repository-read-panel') : null;
  const detailFocused = sameLocation && focused?.matches?.('#repository-page-title, [data-repository-detail-status], [data-repository-detail-retry] .status-panel button');
  const commitJump = sameLocation ? region.querySelector?.('[data-commit-jump]') : null;
  const jumpFocus = commitJump?.contains(focused) ? focused : null;
  const jumpTriggerFocused = sameLocation && focused?.hasAttribute?.('data-open-commit-jump');
  const refSearchInput = sameLocation ? region.querySelector?.('#ref-search-term') : null;
  const refSearchValue = refSearchInput?.value;
  const refSearchFocused = refSearchInput != null && region.ownerDocument?.activeElement === refSearchInput;
  const codeSearchTerm = sameLocation ? region.querySelector?.('#code-search-term') : null;
  const codeSearchMode = sameLocation ? region.querySelector?.('#code-search-whole-word') : null;
  const fileFilterField = sameLocation ? region.querySelector?.('[data-commit-file-filter]') : null;
  const fileFilterDraft = fileFilterField?.value;
  const fileFilterFocused = fileFilterField != null && focused === fileFilterField;
  const refPageFocused = sameLocation && focused?.matches?.('[data-ref-page], [data-ref-page-status], [data-ref-search-retry] button');
  const revisionLoadFocused = sameLocation && focused?.matches?.('#repository-revision, [data-revision-load-status], [data-revision-load-retry] .status-panel button');
  const inventory = state.route?.kind === 'repository-tags' ? 'tag' : 'branch';
  const inventoryInputId = `${inventory}-inventory-term`;
  const inventoryStatus = `[data-${inventory}-page-status]`;
  const inventoryFocus = sameLocation && focused?.matches?.(
    `#${inventoryInputId}, [data-${inventory}-page], ${inventoryStatus}, [data-settings-branch-search], [data-ref-inventory-retry] button`);
  const activityFocus = sameLocation && focused?.hasAttribute?.('data-branch-activity-filter');
  const branchDeletionFocus = sameLocation && focused?.closest?.('[data-branch-delete-confirmation], [data-branch-deletion-status]');
  const branchCreationFocus = sameLocation && focused?.closest?.('[data-create-branch], [data-branch-creation-status]');
  const defaultChangeFocus = sameLocation && focused?.closest?.('[data-default-branch-settings], [data-default-change-status]');
  const tagCreationFocus = sameLocation && focused?.closest?.('[data-create-lightweight-tag], [data-tag-creation-status]');
  const tagDeletionFocus = sameLocation && focused?.closest?.('[data-tag-delete-confirmation], [data-tag-deletion-status]');
  const commitReviewFocus = sameLocation && focused?.matches?.(
    '[data-commit-reviews], [data-commit-review-next], [data-commit-review-first], [data-commit-review-status], [data-commit-review-retry] button');
  const containmentKind = sameLocation && focused?.getAttribute?.('data-containment-kind');
  const containmentControl = containmentKind && focused.getAttribute('data-containment-control');
  const combinedDiffFocus = sameLocation && focused?.hasAttribute?.('data-load-merge-combined-diff');
  const commitLayoutFocus = sameLocation && focused?.getAttribute?.('data-commit-diff-layout');
  const inventoryTerm = sameLocation ? region.querySelector?.(`#${inventoryInputId}`)?.value : undefined;
  const reviewFocus = sameLocation && focused?.matches?.(
    '[data-branch-reviews], [data-branch-review-next], [data-branch-review-status], [data-branch-review-retry] button');
  const focusedReviewRef = reviewFocus && focused.closest('[data-branch-row]')?.getAttribute('data-branch-row');
  const selectedFeedBranch = state.section === 'commits' && state.routeHref && state.routeHref === previousState?.routeHref
    ? region.querySelector?.('[data-feed-branch]')?.value : undefined;
  const projection = projectionFromState(state);
  const widgets = indexWidgets(projection);
  if (sameLocation && isRepositoryAnalyticsRoute(state.route) && !state.offline && !state.loading
    && state.representation === previousState.representation && state.parentGroup === previousState.parentGroup
    && state.contextRead === previousState.contextRead && state.contextError === previousState.contextError) {
    const analytics = region.querySelector('[data-repository-analytics]');
    if (analytics) {
      refreshRepositoryAnalyticsPanels(analytics, state, previousState, router, widgets['repository-languages']);
      return;
    }
  }
  // Repository metadata can settle after the operator has started working in the review.
  if (state.route?.kind === 'repository-pull-request' && state.routeHref === previousState?.routeHref
      && state.pullRequestDetail === previousState?.pullRequestDetail
      && state.reviewCloseFeedback === previousState?.reviewCloseFeedback
      && (state.pullRequestDetail?.representation || state.pullRequestDetail?.failureReference
        || state.pullRequestDetail?.issue === 'review-read-unavailable')) {
    const currentRef = region.querySelector?.('.repository-current-ref');
    if (currentRef) {
      currentRef.replaceWith(createCurrentRefContext(widgets['current-ref']));
      return;
    }
  }
  clearView(region);
  const view = createViewElement('div', {
    className: 'view-stack view-stack--repository',
  });
  setViewAttribute(region, 'aria-busy', state?.loading === true ? 'true' : 'false');
  if (state?.offline === true || state?.openingRepository) {
    const status = createRepositoryDetailStatus(state, router);
    appendViewChildren(view, status);
    appendViewChildren(region, view);
    if (detailFocused) status.focus({ preventScroll: true });
    return;
  }
  appendViewChildren(view, createRepositoryIdentity({ state, router, widgets }));
  if (state?.loading === true) {
    appendViewChildren(view, createLoadingStatus(
      repositoryTitle(state, state?.representation ?? {}),
    ));
  }
  if (state?.contextError) {
    appendViewChildren(view, createRepositoryContextStatus(state, router));
  }
  appendViewChildren(view, createRepositoryPage({ state, router, widgets, selectedFeedBranch }));
  appendViewChildren(region, view);
  if (state.route?.headingLine != null && !hadHeadingTarget) region.querySelector?.(currentHeading)?.focus();
  else if (focusedHeading) region.querySelector?.(`[data-project-heading="${focusedHeading}"]`)?.focus({ preventScroll: true });
  restoreRepositoryShareMenu(view, share, shareFocus);
  if (detailFocused) region.querySelector('#repository-page-title')?.focus({ preventScroll: true });
  if (deniedReviewFocused) region.querySelector('[data-review-workspace]')?.focus();
  if (commitJump) {
    const replacement = region.querySelector('[data-commit-jump]');
    if (replacement) {
      replacement.replaceWith(commitJump);
      jumpFocus?.focus({ preventScroll: true });
    }
  }
  if (jumpTriggerFocused) {
    region.querySelector('[data-open-commit-jump], #repository-revision')?.focus({ preventScroll: true });
  }
  const newRefSearchInput = region.querySelector?.('#ref-search-term');
  if (newRefSearchInput && refSearchValue != null && state.refSearch?.query === previousState?.refSearch?.query) {
    newRefSearchInput.value = refSearchValue;
  }
  if (refSearchFocused) newRefSearchInput?.focus({ preventScroll: true });
  const newFileFilterField = region.querySelector?.('[data-commit-file-filter]');
  if (newFileFilterField && fileFilterDraft != null) newFileFilterField.value = fileFilterDraft;
  if (fileFilterFocused) newFileFilterField?.focus({ preventScroll: true });
  if (refPageFocused) region.querySelector('[data-ref-page-status]')?.focus();
  if (revisionLoadFocused) region.querySelector('#repository-revision, [data-revision-load-status]')?.focus({ preventScroll: true });
  const inventoryInput = region.querySelector?.(`#${inventoryInputId}`);
  const inventoryField = `${inventory}Inventory`;
  if (inventoryInput && inventoryTerm != null && state[inventoryField]?.query === previousState?.[inventoryField]?.query) {
    inventoryInput.value = inventoryTerm;
  }
  if (inventoryFocus) {
    if (focused.id === inventoryInputId) inventoryInput?.focus({ preventScroll: true });
    else region.querySelector(inventoryStatus)?.focus();
  }
  if (activityFocus) region.querySelector('[data-branch-activity-filter]')?.focus({ preventScroll: true });
  if (branchDeletionFocus) region.querySelector('[data-branch-deletion-status]')?.focus({ preventScroll: true });
  if (branchCreationFocus) region.querySelector('[data-branch-creation-status]')?.focus({ preventScroll: true });
  if (defaultChangeFocus) region.querySelector('[data-default-change-status]')?.focus({ preventScroll: true });
  if (tagCreationFocus) region.querySelector('[data-tag-creation-status]')?.focus({ preventScroll: true });
  if (tagDeletionFocus) region.querySelector('[data-tag-deletion-status]')?.focus({ preventScroll: true });
  if (commitReviewFocus) (region.querySelector('[data-commit-review-retry] button')
    ?? region.querySelector('[data-commit-review-status]') ?? region.querySelector('[data-commit-reviews]'))?.focus();
  if (containmentKind) {
    const control = region.querySelector(`[data-containment-kind="${containmentKind}"][data-containment-control="${containmentControl}"]`)
      ?? region.querySelector(`[data-containing-${containmentKind}-${containmentControl === 'prev' ? 'next' : 'prev'}]`)
      ?? region.querySelector(`[data-load-containing-${containmentKind}]`);
    control?.focus({ preventScroll: true });
  }
  if (combinedDiffFocus) region.querySelector('[data-load-merge-combined-diff]')?.focus({ preventScroll: true });
  if (commitLayoutFocus) region.querySelector(`[data-commit-diff-layout="${commitLayoutFocus}"]`)?.focus({ preventScroll: true });
  if (focusedReviewRef) {
    const row = Array.from(region.querySelectorAll('[data-branch-row]'))
      .find(candidate => candidate.getAttribute('data-branch-row') === focusedReviewRef);
    const status = state.branchReviews !== previousState?.branchReviews
      || focused.hasAttribute('data-branch-review-status');
    (row?.querySelector('[data-branch-review-retry] button')
      ?? row?.querySelector(status ? '[data-branch-review-status]' : '[data-branch-reviews]')
      ?? row?.querySelector('[data-branch-review-next], [data-branch-reviews]'))?.focus({ preventScroll: true });
  }
  if (state.route?.kind === 'repository-file-tree' && previousState?.fileTree?.loading && state.fileTree?.representation) {
    region.querySelector?.('[role="treeitem"][tabindex="0"]')?.focus({ preventScroll: true });
  }
  if (state.route?.kind === 'repository-revision-graph' && previousState?.commits?.loading
    && state.commits?.representation && region.ownerDocument.activeElement === region.ownerDocument.body) {
    region.querySelector('#commit-graph-title')?.focus();
  }
  const activeSearch = state.route?.kind === 'repository-code-search' ? 'codeSearch'
    : state.route?.kind === 'repository-file-search' ? 'fileSearch' : null;
  if (activeSearch) {
    const term = region.querySelector?.(activeSearch === 'codeSearch' ? '#code-search-term' : '#file-search-term');
    const mode = region.querySelector?.('#code-search-whole-word');
    if (codeSearchTerm && term) term.value = codeSearchTerm.value;
    if (codeSearchMode && mode) mode.checked = codeSearchMode.checked;
    if (codeSearchTerm && term && focused === codeSearchTerm) {
      term.focus({ preventScroll: true });
      term.setSelectionRange(codeSearchTerm.selectionStart, codeSearchTerm.selectionEnd, codeSearchTerm.selectionDirection);
    } else if (codeSearchMode && mode && focused === codeSearchMode) {
      mode.focus({ preventScroll: true });
    } else if (state.code?.[activeSearch] && !state.loading
      && (state.routeHref !== previousState?.routeHref || previousState?.loading
        || (previousState?.[activeSearch]?.loading && !state[activeSearch]?.loading))) {
      term?.focus();
    }
  }
  if (state.route?.lineStart && state.blob?.source &&
      (state.blob !== previousState?.blob || state.routeHref !== previousState?.routeHref)) {
    region.querySelector?.('[data-source-line][aria-current="location"]')?.focus();
  }
  if (focusedRoute && focusedRoute === state.routeHref) {
    region.querySelector('[data-repository-statistics]')?.focus({ preventScroll: true });
  }
  if (focusedAboutHref) {
    const link = region.querySelector(`[${aboutLink}]`);
    if (link?.getAttribute('href') === focusedAboutHref) link.focus({ preventScroll: true });
  }
  if (focusedPanel) {
    const panel = region.querySelector(`[data-repository-read-panel="${focusedPanel}"]`);
    (panel ?? (focusedPanel === 'namespace-context' ? region.querySelector('#repository-page-title') : null))
      ?.focus({ preventScroll: true });
  }
}
