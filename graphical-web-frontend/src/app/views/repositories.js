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

const PLANNED_RELATION_REASONS = Object.freeze({
  'planned-clone-access': 'No authorized clone relation is advertised.',
  'planned-branches-tags': 'No branches or tags management relation is advertised.',
  'planned-contributors-membership': 'No contributor or membership relation is advertised.',
  'planned-releases': 'No release collection relation is advertised.',
  'planned-external-checks': 'No external check-provider or build-status relation is advertised.',
  'planned-external-artifacts': 'No external artifact repository relation is advertised.',
  'planned-governance-settings': 'No repository governance or settings relation is advertised.',
});

const PULSE_METRIC_PRESENTATION = Object.freeze({
  commits: Object.freeze({ label: 'Commits', iconId: 'forge-commit' }),
  'open-pull-requests': Object.freeze({
    label: 'Open pull requests',
    iconId: 'forge-pull-request',
  }),
  'root-entries': Object.freeze({ label: 'Root entries', iconId: 'forge-directory' }),
});

function repositoryDisplay(repository) {
  const projection = projectRepositoryLocalName(repository);
  const canonicalPath = projection.canonicalContext.canonicalPath
    ?? projection.canonicalContext.canonicalRoute;
  if (projection.status !== 'available') {
    return {
      available: false,
      title: 'Repository name unavailable',
      canonicalPath,
      accessibleLabel: `Repository name unavailable (${readableReason(projection.reason)})`,
      reason: projection.reason,
    };
  }
  const namespace = projection.canonicalContext.owningNamespace;
  const namespaceProjection = namespace == null
    ? null
    : projectBreadcrumbLabels(namespace);
  const parentLabels = namespaceProjection?.status === 'available'
    ? namespaceProjection.labels
    : [];
  return {
    available: true,
    title: projection.localName,
    canonicalPath,
    accessibleLabel: `Repository ${projection.localName}${parentLabels.length > 0
      ? ` in ${parentLabels.join(' / ')}`
      : ''}`,
    reason: null,
  };
}

function repositoryTitle(_state, repository) {
  return repositoryDisplay(repository).title;
}

function treeCommitId(tree) {
  const candidate = tree?.commitId ?? tree?.capturedTip;
  return typeof candidate === 'string' && candidate.trim() ? candidate : null;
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

function repositoryNavigationAction(relation, repository, { state, router }) {
  switch (relation) {
    case 'self':
      return typeof router?.refreshCurrent === 'function'
        ? () => { void router.refreshCurrent(); }
        : (typeof router?.goRepository === 'function'
          ? () => { void router.goRepository(repository, null, state?.breadcrumbs ?? []); }
          : null);
    case REPOSITORIES_NAVIGATION_REL:
      if (typeof router?.goGroup === 'function'
        && (state?.parentGroup != null
          || (typeof state?.groupHref === 'string' && state.groupHref.trim()))) {
        const trail = Array.isArray(state?.breadcrumbs)
          ? state.breadcrumbs.slice(0, -1)
          : [];
        const destination = state.parentGroup ?? state.groupHref;
        return () => { void router.goGroup(destination, null, trail); };
      }
      return null;
    default:
      return null;
  }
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

// Router state predates the V3 core projection and uses
// { representation, loading, offline } result envelopes. Translate that
// transport-facing shape once at this view boundary. Loading and failure flags
// deliberately win over any retained representation so stale values never enter
// the pure projection.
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

  const explicitStatus = explicitEnvelopeStatus(envelope);
  if (explicitStatus != null && explicitStatus !== 'live') {
    return {
      status: explicitStatus,
      ...(envelope?.reason == null ? {} : { reason: envelope.reason }),
      ...request,
    };
  }
  if (envelope?.representation != null) {
    return {
      status: 'live',
      representation: envelope.representation,
      ...request,
    };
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
  width = 20,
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

function createRepositoryIdentity({ state, widgets }) {
  const identity = widgets['repository-identity'];
  const currentRef = widgets['current-ref'];
  const latestCommit = widgets['latest-commit'];
  const repository = state?.representation ?? {};
  const display = repositoryDisplay(repository);
  const canonicalPath = display.canonicalPath
    ?? (identity.data.status === 'live' ? identity.data.value.canonicalPath : null);
  const title = display.title;
  const header = createViewElement('header', {
    className: 'page-heading repository-header repository-identity',
    attributes: widgetAttributes(identity, {
      'data-repository-id': repository.repositoryId,
      'data-repository-path': canonicalPath,
      'aria-labelledby': 'repository-page-title',
    }),
  });

  appendViewChildren(header, createWidgetIcon(identity, {
    label: title,
    width: 52,
    height: 52,
    className: 'repository-identity__icon glossy-asset',
  }));

  const copy = createViewElement('div', {
    className: 'page-heading-copy repository-identity__copy',
  });
  const eyebrow = createViewElement('p', { className: 'page-eyebrow identity-eyebrow' });
  appendViewChildren(
    eyebrow,
    createViewElement('span', {
      className: 'page-eyebrow-signal',
      attributes: { 'aria-hidden': 'true' },
    }),
  );
  eyebrow.append('Repository');
  appendViewChildren(copy, eyebrow, createViewElement('h1', {
    text: title,
    attributes: {
      id: 'repository-page-title',
      'aria-label': display.accessibleLabel,
    },
  }));
  if (!display.available || identity.data.status !== 'live') {
    appendViewChildren(copy, createAvailabilityDisclosure(
      display.available
        ? identity.data
        : { status: 'unavailable', reason: display.reason },
      display.available ? 'Repository identity' : 'Repository display name',
      'identity-availability',
    ));
  }
  appendViewChildren(header, copy);

  const snapshot = createViewElement('div', {
    className: 'snapshot-identity',
  });
  appendViewChildren(snapshot, createViewElement('span', { text: 'Exact snapshot' }));
  if (currentRef.data.status === 'live' && latestCommit.data.status === 'live') {
    const value = createViewElement('span', {
      className: 'snapshot-identity__value',
      attributes: {
        'aria-label': `Exact snapshot ${currentRef.data.value.shortName} at commit ${latestCommit.data.value.objectId}`,
      },
    });
    appendViewChildren(
      value,
      createViewElement('code', { text: currentRef.data.value.shortName }),
      createViewElement('span', { text: ' @ ' }),
      createViewElement('code', { text: latestCommit.data.value.objectId }),
    );
    appendViewChildren(snapshot, value);
  } else {
    const snapshotData = currentRef.data.status === 'loading'
      || latestCommit.data.status === 'loading'
      ? { status: 'loading', reason: null }
      : {
        status: 'unavailable',
        reason: currentRef.data.reason ?? latestCommit.data.reason,
      };
    appendViewChildren(snapshot, createAvailabilityDisclosure(
      snapshotData,
      'Exact snapshot',
      'snapshot-availability',
    ));
  }
  appendViewChildren(header, snapshot);
  return header;
}

function tabMetricPresentation(widget) {
  switch (widget.widgetId) {
    case 'code-navigation':
      return { qualifier: 'root · complete', accessibleQualifier: 'complete root entries' };
    case 'commits-navigation':
      return {
        qualifier: 'complete bounded history',
        accessibleQualifier: 'commits in complete bounded history',
      };
    case 'pull-requests-navigation':
      return {
        qualifier: 'open · current collection',
        accessibleQualifier: 'open pull requests in the current collection',
      };
    default:
      return { qualifier: widget.data?.boundaryLabel ?? '', accessibleQualifier: '' };
  }
}

function appendTabMetric(tab, widget) {
  const data = widget.data;
  if (data.status === 'derived-live' && Number.isInteger(data.value)) {
    const presentation = tabMetricPresentation(widget);
    const metric = createViewElement('span', {
      className: 'repository-tab-metric section-tab__metric',
      attributes: {
        'aria-label': `${data.value} ${presentation.accessibleQualifier}`,
      },
    });
    appendViewChildren(
      metric,
      createViewElement('span', {
        className: 'repository-tab-metric-value',
        text: `${data.value} `,
      }),
      createViewElement('span', {
        className: 'repository-tab-metric-boundary',
        text: presentation.qualifier,
      }),
    );
    appendViewChildren(tab, metric);
    return;
  }
  appendViewChildren(tab, createAvailabilityDisclosure(
    data,
    `${widget.label} count`,
    'repository-tab-availability',
  ));
}

function createRepositoryTab({ widget, rel, href, halHref, active, onActivate }) {
  const item = createViewElement('li', { className: 'repository-tab-item' });
  const className = [
    'repository-tab',
    'section-tab',
    active ? 'repository-tab--active section-tab--active' : '',
  ].filter(Boolean).join(' ');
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
    className: `${className}${linkAvailable || active ? '' : ' repository-tab--inert'}`,
    attributes: linkAvailable ? { ...attributes, href } : attributes,
  });
  appendViewChildren(
    tab,
    createWidgetIcon(widget, {
      label: widget.label,
      actionable: linkAvailable,
      width: 20,
      height: 20,
    }),
    createViewElement('span', {
      className: 'repository-tab-label section-tab__label',
      text: `${widget.label} `,
    }),
  );
  appendTabMetric(tab, widget);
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
  const tabNav = createViewElement('nav', {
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
      onActivate: typeof router?.goCode === 'function' ? () => { void router.goCode(); } : null,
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
  appendViewChildren(tabNav, tabs);
  return tabNav;
}

function appendFactValue(fact, widget, valueNode) {
  appendViewChildren(
    fact,
    createWidgetIcon(widget, {
      label: widget.label,
      actionable: fact.tagName === 'A',
      width: 20,
      height: 20,
    }),
  );
  const copy = createViewElement('span', { className: 'context-fact__copy' });
  appendViewChildren(copy, createViewElement('span', { text: `${widget.label} ` }));
  if (valueNode != null) {
    appendViewChildren(copy, valueNode);
  } else {
    appendViewChildren(copy, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'context-fact-availability',
    ));
  }
  appendViewChildren(fact, copy);
  return fact;
}

function createCurrentRefWidget(widget) {
  const live = widget.data.status === 'live';
  const fact = createViewElement('div', {
    className: 'context-fact repository-ref',
    attributes: widgetAttributes(widget, live
      ? {
        'data-repository-ref': widget.data.value.name,
        title: widget.data.value.name,
      }
      : {}),
  });
  return appendFactValue(
    fact,
    widget,
    live ? createViewElement('code', { text: widget.data.value.shortName }) : null,
  );
}

function createLatestCommitWidget({ widget, state, router }) {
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
  const attributes = widgetAttributes(widget, live
    ? {
      'data-latest-commit': objectId,
      'aria-label': `Latest commit ${objectId}`,
      ...(actionable ? {
        href,
        'data-hal-relation': COMMITS_REL,
        'data-hal-href': state.code.commits,
      } : {}),
    }
    : {});
  const fact = createViewElement(actionable ? 'a' : 'div', {
    className: `context-fact latest-commit-summary${actionable ? ' context-fact--link' : ''}`,
    attributes,
  });
  appendFactValue(
    fact,
    widget,
    live ? createViewElement('code', { text: widget.data.value.shortId }) : null,
  );
  if (actionable) {
    fact.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      void router.goCommit(objectId);
    });
  }
  return fact;
}

function appendContextActionContent(action, widget) {
  appendViewChildren(
    action,
    createWidgetIcon(widget, {
      label: widget.label,
      actionable: action.tagName === 'A' || action.tagName === 'BUTTON',
      width: 18,
      height: 18,
    }),
    createViewElement('span', { text: widget.label }),
  );
  if (widget.data.status !== 'live') {
    appendViewChildren(action, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'context-action-availability',
    ));
  }
  return action;
}

function createCollectionAction({ widget, state, router }) {
  const repository = state?.representation ?? {};
  const action = repositoryNavigationAction(
    REPOSITORIES_NAVIGATION_REL,
    repository,
    { state, router },
  );
  const href = groupRouteHref(state, repository);
  const halHref = widget.data.status === 'live' ? widget.data.value.href : null;
  const actionable = widget.interactive
    && href != null
    && halHref != null
    && typeof action === 'function';
  const node = createViewElement(actionable ? 'a' : 'div', {
    className: `context-action repository-context-action${actionable ? ' advertised-link' : ' advertised-link-inert'}`,
    attributes: widgetAttributes(widget, actionable
      ? {
        href,
        'data-hal-relation': REPOSITORIES_NAVIGATION_REL,
        'data-hal-href': halHref,
      }
      : { 'aria-disabled': 'true' }),
  });
  appendContextActionContent(node, widget);
  if (actionable) {
    node.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      action();
    });
  }
  return node;
}

function createRefreshAction({ widget, state, router }) {
  const repository = state?.representation ?? {};
  const action = repositoryNavigationAction('self', repository, { state, router });
  const halHref = widget.data.status === 'live' ? widget.data.value.href : null;
  const actionable = widget.interactive
    && halHref != null
    && typeof action === 'function';
  const node = createViewElement(actionable ? 'button' : 'div', {
    className: `context-action repository-context-action${actionable ? '' : ' advertised-link-inert'}`,
    attributes: widgetAttributes(widget, actionable
      ? {
        type: 'button',
        'data-hal-relation': 'self',
        'data-hal-href': halHref,
      }
      : { 'aria-disabled': 'true' }),
  });
  appendContextActionContent(node, widget);
  if (actionable) node.addEventListener('click', action);
  return node;
}

function createRepositoryContextToolbar({ state, router, widgets }) {
  const toolbar = createViewElement('header', {
    className: 'repository-context-toolbar workbench-toolbar',
    attributes: { 'aria-label': 'Repository context and actions' },
  });
  const facts = createViewElement('div', { className: 'source-context' });
  appendViewChildren(
    facts,
    createCurrentRefWidget(widgets['current-ref']),
    createLatestCommitWidget({
      widget: widgets['latest-commit'],
      state,
      router,
    }),
  );
  const actions = createViewElement('nav', {
    className: 'repository-context-actions context-actions',
    attributes: { 'aria-label': 'Repository context actions' },
  });
  appendViewChildren(
    actions,
    createCollectionAction({
      widget: widgets['repository-collection-action'],
      state,
      router,
    }),
    createRefreshAction({
      widget: widgets['refresh-repository-action'],
      state,
      router,
    }),
  );
  appendViewChildren(toolbar, facts, actions);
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
        'file-entry',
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
  const iconId = directory ? 'forge-directory' : 'forge-file';
  appendViewChildren(
    action,
    createIconImage(iconId, {
      visibleLabel: path || (directory ? 'Directory' : 'File'),
      actionable,
      width: 20,
      height: 20,
    }),
    createViewElement('span', {
      text: path,
      attributes: { 'data-entry-name': path },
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

function createFileTableRow({ entry, position, commitId, state, router, interactive }) {
  const directory = isDirectoryEntry(entry);
  const row = createViewElement('tr', {
    attributes: { 'data-source-position': position },
  });
  const name = createViewElement('td');
  appendViewChildren(name, createFileEntryAction({
    entry,
    commitId,
    state,
    router,
    interactive,
  }));
  const kind = createViewElement('td');
  appendViewChildren(kind, createViewElement('span', {
    className: 'entry-kind',
    text: directory ? 'Directory' : 'File',
  }));
  const snapshot = createViewElement('td', { className: 'snapshot-column' });
  appendViewChildren(snapshot, createViewElement('span', {
    className: 'snapshot-kind',
    text: 'Exact tip',
  }));
  appendViewChildren(row, name, kind, snapshot);
  return row;
}

function createFileWorkbench({ widget, codeMetric, state, router }) {
  const section = createViewElement('section', {
    className: 'file-browser repository-file-workbench',
    attributes: widgetAttributes(widget, {
      'aria-labelledby': 'repository-root-heading',
    }),
  });
  const heading = createViewElement('header', { className: 'file-browser__heading' });
  const identity = createViewElement('div', { className: 'root-identity' });
  appendViewChildren(
    identity,
    createWidgetIcon(widget, {
      label: widget.label,
      width: 22,
      height: 22,
    }),
    createViewElement('span', { text: 'Path' }),
    createViewElement('h2', {
      text: 'Repository root',
      attributes: { id: 'repository-root-heading' },
    }),
  );
  appendViewChildren(heading, identity);
  if (widget.data.status === 'live'
    && codeMetric.data.status === 'derived-live') {
    appendViewChildren(heading, createViewElement('span', {
      className: 'source-boundary-badge',
      text: `${codeMetric.data.value} entries · ${widget.data.boundaryLabel}`,
    }));
  }
  appendViewChildren(section, heading);

  if (widget.data.status !== 'live') {
    appendViewChildren(section, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'file-workbench-availability',
    ));
    return section;
  }

  const table = createViewElement('table', {
    className: 'file-table file-browser-table',
  });
  appendViewChildren(table, createViewElement('caption', {
    className: 'visually-hidden',
    text: `Complete root entries for the exact repository snapshot in source order`,
  }));
  const head = createViewElement('thead');
  const headingRow = createViewElement('tr');
  for (const label of ['Name', 'Kind', 'Snapshot']) {
    appendViewChildren(headingRow, createViewElement('th', {
      text: label,
      attributes: { scope: 'col' },
    }));
  }
  appendViewChildren(head, headingRow);
  const body = createViewElement('tbody');
  widget.data.value.entries.forEach((entry, index) => {
    appendViewChildren(body, createFileTableRow({
      entry,
      position: index + 1,
      commitId: widget.data.value.commitId,
      state,
      router,
      interactive: widget.interactive,
    }));
  });
  appendViewChildren(table, head, body);
  appendViewChildren(section, table);
  return section;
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
      createViewElement('h3', {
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

function createProjectDocument(widget) {
  const live = widget.data.status === 'live';
  const path = live ? widget.data.value.path : 'Project document';
  const article = createViewElement('article', {
    className: 'repository-readme project-readme project-document',
    attributes: widgetAttributes(widget, {
      'aria-labelledby': 'project-document-title',
      ...(live ? {
        'data-readme': path,
        'data-project-description': path,
      } : {}),
    }),
  });
  const header = createViewElement('header', { className: 'project-document__header' });
  appendViewChildren(
    header,
    createWidgetIcon(widget, {
      label: widget.label,
      width: 20,
      height: 20,
    }),
    createViewElement('h2', {
      text: live ? path : widget.label,
      attributes: { id: 'project-document-title' },
    }),
  );
  if (live) {
    appendViewChildren(header, createViewElement('span', {
      className: 'project-document__meta',
      text: 'Full file · exact commit',
    }));
  }
  appendViewChildren(article, header);
  if (live) {
    appendViewChildren(article, createViewElement('pre', {
      className: 'repository-readme-content project-document__content',
      text: widget.data.value.content,
    }));
  } else {
    appendViewChildren(article, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'project-document-availability',
    ));
  }
  return article;
}

function createAboutWidget(widget) {
  const section = createViewElement('section', {
    className: 'rail-widget about-widget repository-about',
    attributes: widgetAttributes(widget, {
      'aria-labelledby': 'repository-about-heading',
    }),
  });
  const header = createViewElement('header', { className: 'rail-widget__header' });
  appendViewChildren(
    header,
    createWidgetIcon(widget, {
      label: widget.label,
      width: 40,
      height: 40,
      className: 'glossy-asset',
    }),
    createViewElement('h2', {
      text: widget.label,
      attributes: { id: 'repository-about-heading' },
    }),
  );
  appendViewChildren(section, header);
  if (widget.data.status === 'live') {
    appendViewChildren(
      section,
      createViewElement('p', { text: widget.data.value.content }),
      createViewElement('p', {
        className: 'widget-source',
        text: `Source: ${widget.data.value.source.path} at the captured tip.`,
      }),
    );
  } else {
    appendViewChildren(section, createAvailabilityDisclosure(
      widget.data,
      widget.label,
      'about-availability',
    ));
  }
  return section;
}

function createPulseMetric(metric) {
  const presentation = PULSE_METRIC_PRESENTATION[metric.metricId] ?? {
    label: metric.metricId,
    iconId: 'forge-check-status',
  };
  const row = createViewElement('div', {
    className: `pulse-metric pulse-metric--${metric.status}`,
    attributes: {
      'data-metric-id': metric.metricId,
      'data-metric-status': metric.status,
    },
  });
  const term = createViewElement('dt');
  appendViewChildren(
    term,
    createIconImage(presentation.iconId, {
      visibleLabel: presentation.label,
      width: 24,
      height: 24,
    }),
    createViewElement('span', { text: `${presentation.label} ` }),
  );
  const description = createViewElement('dd');
  if (metric.status === 'derived-live' && Number.isInteger(metric.value)) {
    appendViewChildren(
      description,
      createViewElement('span', {
        className: 'pulse-metric__value',
        text: `${metric.value} `,
      }),
      createViewElement('span', {
        className: 'pulse-metric__boundary',
        text: metric.boundaryLabel,
      }),
    );
  } else {
    appendViewChildren(description, createAvailabilityDisclosure(
      metric,
      presentation.label,
      'pulse-metric-availability',
    ));
  }
  appendViewChildren(row, term, description);
  return row;
}

function createRepositoryPulse(widget, pullRequestsNavigation) {
  const section = createViewElement('section', {
    className: 'rail-widget pulse-widget repository-pulse',
    attributes: widgetAttributes(widget, {
      'aria-labelledby': 'repository-pulse-heading',
    }),
  });
  const header = createViewElement('header', {
    className: 'rail-widget__header rail-widget__header--status',
  });
  appendViewChildren(
    header,
    createWidgetIcon(widget, {
      label: widget.label,
      width: 32,
      height: 32,
    }),
    createViewElement('h2', {
      text: widget.label,
      attributes: { id: 'repository-pulse-heading' },
    }),
  );
  const metrics = createViewElement('dl', { className: 'pulse-metrics' });
  for (const metric of widget.data.metrics) {
    appendViewChildren(metrics, createPulseMetric(metric));
  }
  appendViewChildren(section, header, metrics);

  const itemIds = pullRequestsNavigation.data.status === 'derived-live'
    ? pullRequestsNavigation.data.itemIds
    : [];
  if (itemIds.length > 0) {
    appendViewChildren(section, createViewElement('p', {
      className: 'open-pr-line',
      text: `Current open review${itemIds.length === 1 ? '' : 's'}: ${itemIds.map((id) => `Pull request ${id}`).join(', ')}.`,
    }));
  }
  return section;
}

function createPlannedWidget(widget) {
  const row = createViewElement('div', {
    className: 'planned-item repository-planned-widget',
    attributes: widgetAttributes(widget, { 'data-interaction': 'none' }),
  });
  appendViewChildren(row, createWidgetIcon(widget, {
    label: widget.label,
    width: 32,
    height: 32,
    className: widget.iconId.startsWith('semantic-') ? 'glossy-asset' : null,
  }));
  const copy = createViewElement('div', { className: 'planned-item__copy' });
  appendViewChildren(
    copy,
    createViewElement('span', {
      className: 'planned-item__label',
      text: `${widget.label} `,
    }),
    createViewElement('span', {
      className: 'planned-item__reason',
      text: `${PLANNED_RELATION_REASONS[widget.widgetId]
        ?? 'No supporting relation is advertised.'} `,
    }),
  );
  appendViewChildren(
    row,
    copy,
    createViewElement('span', {
      className: 'planned-badge',
      text: 'Planned',
    }),
  );
  return row;
}

function createPlannedRunway(projection) {
  const section = createViewElement('section', {
    className: 'rail-widget planned-shelf repository-runway',
    attributes: { 'aria-labelledby': 'repository-runway-heading' },
  });
  const header = createViewElement('header', { className: 'planned-shelf__header' });
  appendViewChildren(header, createViewElement('h2', {
    text: 'Forge runway',
    attributes: { id: 'repository-runway-heading' },
  }));
  appendViewChildren(
    section,
    header,
    createViewElement('p', {
      className: 'planned-intro',
      text: 'Missing relations stay visible for review, inert, and number-free.',
    }),
  );
  const rows = createViewElement('div', { className: 'planned-list' });
  for (const widget of projection.widgets.filter((item) => item.status === 'planned')) {
    appendViewChildren(rows, createPlannedWidget(widget));
  }
  appendViewChildren(section, rows);
  return section;
}

function createRepositorySupportingColumn({ projection, widgets }) {
  const aside = createViewElement('aside', {
    className: 'repository-sidebar',
    attributes: { 'aria-label': 'Repository summary and forge status' },
  });
  appendViewChildren(
    aside,
    createAboutWidget(widgets['about-summary']),
    createRepositoryPulse(
      widgets['repository-pulse'],
      widgets['pull-requests-navigation'],
    ),
    createPlannedRunway(projection),
  );
  return aside;
}

function createCodeSection({ state, router, widgets }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--code primary-work',
    attributes: { 'aria-label': 'Repository code workspace' },
  });
  appendViewChildren(
    section,
    createRepositoryContextToolbar({ state, router, widgets }),
    createFileWorkbench({
      widget: widgets['file-workbench'],
      codeMetric: widgets['code-navigation'],
      state,
      router,
    }),
    createBlobDetail(state),
    createProjectDocument(widgets['project-document']),
  );
  return section;
}

function currentEnvelopeRepresentation(envelope) {
  if (envelope?.loading === true || envelope?.offline === true) return null;
  return envelope?.representation ?? null;
}

function createCommitsSection({ state, router, widgets }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--commits primary-work',
    attributes: { 'aria-labelledby': 'repository-commits-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-commits-title',
    title: 'Commits',
    description: 'Bounded commit history from the live repository representation.',
  }));
  appendViewChildren(section, createRepositoryContextToolbar({ state, router, widgets }));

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
        if (href != null
          && state?.code?.commits
          && typeof router?.goCommit === 'function') {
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
            text: parents.length === 0 ? 'root commit' : `${parents.length} parent(s)`,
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
      createViewElement('h3', {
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

function createPullRequestsSection({ state, router, widgets }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--pull-requests primary-work',
    attributes: { 'aria-labelledby': 'repository-pull-requests-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-pull-requests-title',
    title: 'Pull requests',
    description: 'Open pull requests from the live repository representation.',
  }));
  appendViewChildren(section, createRepositoryContextToolbar({ state, router, widgets }));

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
    appendViewChildren(section, createViewElement('h3', {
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

function createRepositoryPage({ state, router, projection, widgets }) {
  const section = createViewElement('section', {
    className: 'repository-page',
    attributes: { 'aria-label': 'Repository collaboration' },
  });
  appendViewChildren(section, createRepositoryTabs({ state, router, widgets }));

  const activeSection = state?.section ?? 'code';
  const layout = createViewElement('div', { className: 'workspace-layout' });
  if (activeSection === 'commits') {
    appendViewChildren(layout, createCommitsSection({ state, router, widgets }));
  } else if (activeSection === 'pull-requests') {
    appendViewChildren(layout, createPullRequestsSection({ state, router, widgets }));
  } else {
    appendViewChildren(layout, createCodeSection({ state, router, widgets }));
  }
  appendViewChildren(
    layout,
    createRepositorySupportingColumn({ projection, widgets }),
  );
  appendViewChildren(section, layout);
  return section;
}

export function renderRepositoriesView({ state, region, router = {} }) {
  clearView(region);
  const projection = projectionFromState(state);
  const widgets = indexWidgets(projection);
  const view = createViewElement('div', {
    className: 'view-stack view-stack--repository',
  });
  setViewAttribute(region, 'aria-busy', state?.loading === true ? 'true' : 'false');
  appendViewChildren(view, createRepositoryIdentity({ state, widgets }));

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
  appendViewChildren(view, createRepositoryPage({
    state,
    router,
    projection,
    widgets,
  }));
  appendViewChildren(region, view);
}
