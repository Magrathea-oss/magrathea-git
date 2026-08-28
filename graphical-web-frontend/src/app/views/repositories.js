import {
  appendViewChildren,
  clearView,
  createLoadingStatus,
  createSectionHeading,
  createStatusPanel,
  createViewElement,
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';
import { decodeBase64Utf8 } from '../repository-code-overview.js';
import {
  projectBreadcrumbLabels,
  projectRepositoryLocalName,
} from '../local-label-projection.js';
import { createRepositoryWidgetProjection } from '../repository-widget-projection.js';
import { format } from '../route-codec.js';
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
  'planned-code',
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
    text: 'Current ref',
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
  appendViewChildren(
    header,
    copy,
    createNamespaceContext({
      widget: widgets['repository-collection-action'],
      state,
      router,
      display,
    }),
    createCurrentRefContext(widgets['current-ref']),
  );
  return header;
}

function createRepositoryTab({ widget, rel, href, halHref, active, onActivate }) {
  const item = createViewElement('li', { className: 'repository-tab-item' });
  const linkAvailable = !active
    && widget.interactive
    && href != null
    && halHref != null
    && typeof onActivate === 'function';
  const attributes = widgetAttributes(widget, {
    ...(active ? { 'aria-current': 'page' } : {}),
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
  if (widget.data.status !== 'derived-live') {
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
  const activeSection = state?.section ?? 'code';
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
      onActivate: typeof router?.goCode === 'function'
        ? () => { void router.goCode(); }
        : null,
    }),
    createRepositoryTab({
      widget: widgets['commits-navigation'],
      rel: COMMITS_REL,
      href: repositoryRouteHref(state, 'repository-commits'),
      halHref: code.commits,
      active: activeSection === 'commits',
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
    case 'planned-code':
      return 'control-shape--primary';
    default:
      return '';
  }
}

function plannedControlClass(widgetId) {
  return widgetId.replace('planned-', 'planned-control--');
}

function createPlannedToolbarControl(widget) {
  const reasonId = `${widget.widgetId}-reason`;
  const root = createViewElement('div', {
    className: `planned-control ${plannedControlClass(widget.widgetId)}`,
    attributes: widgetAttributes(widget, {
      'data-control-id': widget.widgetId,
      'data-control-class': 'planned-inert',
      'data-planned-location': 'toolbar',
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
    || widget.widgetId === 'planned-code') {
    appendViewChildren(surface, createChevronIcon(widget.label));
  }

  const meta = createViewElement('small', { className: 'control-meta' });
  appendViewChildren(
    meta,
    createViewElement('strong', { text: 'Planned' }),
    createViewElement('span', {
      className: 'planned-reason',
      text: widget.data.reason,
      attributes: { id: reasonId },
    }),
  );
  appendViewChildren(root, surface, meta);
  return root;
}

function createRepositoryToolbar(widgets) {
  const toolbar = createViewElement('div', {
    className: 'repository-toolbar',
    attributes: { 'aria-label': 'Repository content toolbar' },
  });
  const branch = createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[0]]);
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
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[1]]),
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[2]]),
  );
  const actions = createViewElement('div', {
    className: 'toolbar-action-group',
    attributes: { 'data-geometry-group': 'file-actions' },
  });
  appendViewChildren(
    actions,
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[3]]),
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[4]]),
    createPlannedToolbarControl(widgets[TOOLBAR_WIDGET_IDS[5]]),
  );
  appendViewChildren(layout, destinations, actions);
  appendViewChildren(scroll, layout);
  appendViewChildren(region, label, scroll);
  appendViewChildren(toolbar, branch, region);
  return toolbar;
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
  const halHref = directory ? treeEntryHref(state?.code?.tree, path) : null;
  const fileHref = directory ? null : canonicalRouteHref({
    kind: 'repository-blob',
    repositoryId: state?.representation?.repositoryId,
    commitId,
    pathSegments: path.split('/'),
  });
  const directoryAction = directory
    && interactive
    && halHref != null
    && typeof router?.openDirectory === 'function';
  const fileAction = !directory
    && interactive
    && fileHref != null
    && typeof router?.openFile === 'function';
  const actionable = directoryAction || fileAction;
  const action = createViewElement(
    directoryAction ? 'button' : (fileAction ? 'a' : 'span'),
    {
      className: [
        'file-browser-entry',
        directory ? 'file-browser-entry--directory' : 'file-browser-entry--file',
        actionable ? '' : 'file-browser-entry--inert',
      ].filter(Boolean).join(' '),
      attributes: directoryAction
        ? {
          type: 'button',
          'data-hal-relation': CODE_TREE_REL,
          'data-hal-href': halHref,
        }
        : (fileAction
          ? {
            href: fileHref,
            'data-hal-relation': 'urn:magrathea-git:rel:file',
          }
          : {}),
    },
  );
  appendViewChildren(
    action,
    createIconImage(directory ? 'forge-directory' : 'forge-file', {
      visibleLabel: path || (directory ? 'Directory' : 'File'),
      actionable,
      width: 16,
      height: 16,
    }),
    createViewElement('span', {
      text: path,
      attributes: { 'data-entry-name': path, 'data-primary-label': '' },
    }),
  );
  if (directoryAction) {
    action.addEventListener('click', () => { void router.openDirectory(path); });
  } else if (fileAction) {
    action.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      void router.openFile(path);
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

function createCodeBrowser({ state, router, widgets }) {
  const widget = widgets['file-workbench'];
  const browser = createViewElement('section', {
    className: 'code-browser repository-file-workbench file-browser',
    attributes: widgetAttributes(widget, {
      id: 'repository-files',
      'aria-label': 'Repository root entries',
    }),
  });
  appendViewChildren(browser, createCommitRow({
    widget: widgets['latest-commit'],
    state,
    router,
  }));
  if (widget.data.status !== 'live') {
    appendViewChildren(browser, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'file-workbench-availability',
    ));
    return browser;
  }

  const table = createViewElement('table', { className: 'file-table file-browser-table' });
  appendViewChildren(table, createViewElement('caption', {
    className: 'visually-hidden',
    text: 'Complete repository root entries in current source order',
  }));
  const body = createViewElement('tbody');
  widget.data.value.entries.forEach((entry, index) => {
    const row = createViewElement('tr', {
      className: 'file-row',
      attributes: {
        'data-root-entry': entry.path,
        'data-source-position': index + 1,
      },
    });
    const cell = createViewElement('td');
    appendViewChildren(cell, createFileEntryAction({
      entry,
      commitId: widget.data.value.commitId,
      state,
      router,
      interactive: widget.interactive,
    }));
    appendViewChildren(row, cell);
    appendViewChildren(body, row);
  });
  appendViewChildren(table, body);
  appendViewChildren(
    browser,
    table,
    createRepositoryActivity({ state, router, widgets }),
  );
  return browser;
}

function decodeBlob(content) {
  if (typeof content !== 'string' || content === '') return '';
  return decodeBase64Utf8(content) ?? content;
}

function createBlobDetail(state) {
  const blob = state?.blob;
  const container = createViewElement('div', { className: 'repository-blob-detail' });
  if (blob?.loading === true) {
    appendViewChildren(container, createLoadingStatus('File'));
  } else if (blob?.offline === true) {
    appendViewChildren(container, createStatusPanel({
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
    appendViewChildren(article, createViewElement('pre', {
      className: 'repository-readme-content project-document__content',
      text: document.content,
    }));
  } else {
    appendViewChildren(article, createAvailabilityDisclosure(
      widget.data,
      'Project document',
      'project-document-availability',
    ));
  }
  return article;
}

function createAboutSection({ widget, identity, currentRef }) {
  const section = createViewElement('section', {
    className: 'sidebar-section about-section repository-about',
    attributes: widgetAttributes(widget, {
      'data-control-id': 'about-repository-summary',
      'aria-labelledby': 'repository-about-heading',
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
  if (widget.data.status === 'live'
    && identity.data.status === 'live'
    && currentRef.data.status === 'live') {
    appendViewChildren(section, createViewElement('p', {
      className: 'about-copy',
      text: widget.data.value.content,
    }));
    const facts = createViewElement('dl', { className: 'about-facts' });
    for (const [label, value] of [
      ['Route', identity.data.value.canonicalPath],
      ['Ref', currentRef.data.value.name],
      ['Source', widget.data.value.source.path],
    ]) {
      const fact = createViewElement('div');
      appendViewChildren(
        fact,
        createViewElement('dt', { text: label }),
        createViewElement('dd', { text: value }),
      );
      appendViewChildren(facts, fact);
    }
    appendViewChildren(section, facts);
  } else {
    appendViewChildren(section, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'about-availability',
    ));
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

function createRepositorySidebar(widgets) {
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
  }));
  for (const widgetId of SIDEBAR_WIDGET_IDS) {
    appendViewChildren(sidebar, createPlannedSidebarSection(widgets[widgetId]));
  }
  return sidebar;
}

function currentEnvelopeRepresentation(envelope) {
  if (envelope?.loading === true || envelope?.offline === true) return null;
  return envelope?.representation ?? null;
}

function createCommitsSection({ state, router, widgets }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--commits',
    attributes: { 'aria-labelledby': 'repository-commits-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-commits-title',
    title: 'Commits',
    description: 'Complete bounded history from the current repository response.',
  }));
  const commits = state?.commits ?? { representation: null, offline: false, loading: false };
  if (commits.loading === true) {
    appendViewChildren(section, createLoadingStatus('Commits'));
  } else if (commits.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Commits unavailable',
      message: 'The commit history could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  }
  const representation = currentEnvelopeRepresentation(commits);
  if (representation != null) {
    const list = Array.isArray(representation.commits) ? representation.commits : [];
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'No commits',
        message: 'The current branch history contains no commit records.',
      }));
    } else {
      const commitList = createViewElement('ul', { className: 'commit-list' });
      for (const commit of list) {
        const item = createViewElement('li', { className: 'commit-item' });
        const objectId = commit?.objectId ?? '';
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
          identity,
          createViewElement('span', {
            className: 'commit-parents',
            text: parents.length === 0 ? 'Root commit' : `${parents.length} parent(s)`,
          }),
        );
        appendViewChildren(commitList, item);
      }
      appendViewChildren(section, commitList);
    }
    if (representation.page?.truncated === true) {
      appendViewChildren(section, createStatusPanel({
        tone: 'notice',
        title: 'Commit history truncated',
        message: 'Additional commits remain beyond this bounded page.',
      }));
    }
  } else if (!commits.loading && !commits.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No commit history',
      message: 'The current representation advertises no commits affordance to load.',
    }));
  }
  const detail = state?.commitDetail;
  if (detail?.loading === true) {
    appendViewChildren(section, createLoadingStatus('Commit'));
  } else if (detail?.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Commit unavailable',
      message: `Commit ${detail.objectId ?? ''} is not available in the bounded live history.`,
      role: 'alert',
      live: 'assertive',
    }));
  } else if (detail?.representation != null) {
    const commit = detail.representation;
    const parents = Array.isArray(commit.parents) ? commit.parents : [];
    appendViewChildren(
      section,
      createViewElement('h2', {
        className: 'commit-detail-heading',
        text: `Commit ${commit.objectId}`,
      }),
      createViewElement('p', {
        className: 'commit-detail-context',
        text: parents.length === 0 ? 'Root commit' : `${parents.length} parent(s)`,
      }),
    );
  }
  return section;
}

function createPullRequestsSection({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--pull-requests',
    attributes: { 'aria-labelledby': 'repository-pull-requests-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-pull-requests-title',
    title: 'Pull requests',
    description: 'Open pull requests from the complete current collection.',
  }));
  const pullRequests = state?.pullRequests ?? {
    representation: null,
    offline: false,
    loading: false,
  };
  if (pullRequests.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull requests'));
  } else if (pullRequests.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Pull requests unavailable',
      message: 'The open pull-request listing could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  }
  const listing = currentEnvelopeRepresentation(pullRequests);
  if (listing != null) {
    const list = Array.isArray(listing.pullRequests) ? listing.pullRequests : [];
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'No open pull requests',
        message: 'The current repository has no open pull requests.',
      }));
    } else {
      const prList = createViewElement('ul', { className: 'pull-request-list' });
      for (const id of list) {
        const item = createViewElement('li', { className: 'pull-request-item' });
        const label = `PR ${id}`;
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
        appendViewChildren(prList, item);
      }
      appendViewChildren(section, prList);
    }
    if (listing.page?.truncated === true) {
      appendViewChildren(section, createStatusPanel({
        tone: 'notice',
        title: 'Pull requests truncated',
        message: 'Additional open pull requests remain beyond this bounded page.',
      }));
    }
  } else if (!pullRequests.loading && !pullRequests.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No pull-request listing',
      message: 'The current representation advertises no pull-requests affordance to load.',
    }));
  }
  const detail = state?.pullRequestDetail;
  if (detail?.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull request'));
  } else if (detail?.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Pull request unavailable',
      message: 'The requested pull request could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  } else if (detail?.representation != null) {
    const pr = detail.representation;
    const repository = state?.representation ?? {};
    const canonicalPath = repository.canonicalPath ?? repository.canonicalRoute ?? '';
    const prLabel = `PR ${pr.pullRequestId ?? ''}`;
    appendViewChildren(section, createViewElement('h2', {
      className: 'pull-request-detail-heading',
      text: prLabel,
    }));
    if (pr.title) {
      appendViewChildren(section, createViewElement('p', {
        className: 'pull-request-title',
        text: pr.title,
      }));
    }
    appendViewChildren(section, createViewElement('p', {
      className: 'pull-request-context',
      text: canonicalPath ? `${canonicalPath} · ${prLabel}` : prLabel,
    }));
    if (pr.status) {
      appendViewChildren(section, createViewElement('p', {
        className: 'pull-request-status',
        text: `Status: ${pr.status}`,
      }));
    }
  }
  return section;
}

function createRepositoryPage({ state, router, widgets }) {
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
    attributes: { 'data-primary-column': '' },
  });
  const activeSection = state?.section ?? 'code';
  if (activeSection === 'commits') {
    appendViewChildren(primary, createCommitsSection({ state, router, widgets }));
  } else if (activeSection === 'pull-requests') {
    appendViewChildren(primary, createPullRequestsSection({ state, router }));
  } else {
    appendViewChildren(
      primary,
      createRepositoryToolbar(widgets),
      createCodeBrowser({ state, router, widgets }),
      createBlobDetail(state),
      createProjectDocument({ widget: widgets['about-summary'], state }),
    );
  }
  appendViewChildren(grid, primary, createRepositorySidebar(widgets));
  appendViewChildren(page, grid);
  return page;
}

export function renderRepositoriesView({ state, region, router = {} }) {
  clearView(region);
  const projection = projectionFromState(state);
  const widgets = indexWidgets(projection);
  const view = createViewElement('div', {
    className: 'view-stack view-stack--repository',
  });
  setViewAttribute(region, 'aria-busy', state?.loading === true ? 'true' : 'false');
  appendViewChildren(view, createRepositoryIdentity({ state, router, widgets }));

  if (state?.offline === true) {
    appendViewChildren(view, createStatusPanel({
      tone: 'danger',
      title: 'Repository unavailable',
      message: 'The current repository information could not load. Return to the namespace catalog and retry.',
      role: 'alert',
      live: 'assertive',
    }));
    appendViewChildren(region, view);
    return;
  }
  if (state?.loading === true) {
    appendViewChildren(view, createLoadingStatus(
      repositoryTitle(state, state?.representation ?? {}),
    ));
  }
  if (state?.contextError) {
    appendViewChildren(view, createStatusPanel({
      tone: 'danger',
      title: 'Repository context incomplete',
      message: state.contextError,
      role: 'alert',
      live: 'assertive',
    }));
  }
  appendViewChildren(view, createRepositoryPage({ state, router, widgets }));
  appendViewChildren(region, view);
}
