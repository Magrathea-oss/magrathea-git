import { format } from '../route-codec.js';
import { supportsFileHistoryTraversal } from '../hal-client.js';
import { createFileInspectionFailure } from './file-inspection-failure.js';
import { appendViewChildren, createLoadingStatus, createViewElement } from './shell-components.js';

function dayFilter(route, router) {
  const form = createViewElement('form', { className: 'history-date-filter' });
  const dates = {};
  for (const [name, label] of [['since', 'From (UTC)'], ['until', 'Through (UTC)']]) {
    const id = `history-${name}`;
    dates[name] = createViewElement('input', { attributes: { id, type: 'date', value: route[name] ?? '' } });
    appendViewChildren(form, createViewElement('label', { text: label, attributes: { for: id } }), dates[name]);
  }
  const clearError = () => dates.until.setCustomValidity('');
  dates.since.addEventListener('input', clearError);
  dates.until.addEventListener('input', clearError);
  form.addEventListener('submit', event => {
    event.preventDefault();
    const since = dates.since.value;
    const until = dates.until.value;
    if (since && until && until < since) {
      dates.until.setCustomValidity('Choose an end date on or after the start date.');
      dates.until.reportValidity();
      return;
    }
    const { kind, repositoryId, commitId, pathSegments, traversal } = route;
    void router.goFileHistory({ kind, repositoryId, commitId, pathSegments, ...(since ? { since } : {}),
      ...(until ? { until } : {}), ...(traversal ? { traversal } : {}) });
  });
  appendViewChildren(form, createViewElement('button', { text: 'Apply dates', attributes: { id: 'history-filter', type: 'submit' } }));
  return form;
}

function historyEntry(entry, repositoryId) {
  const { commit, path, previousPath, blobId } = entry;
  const id = commit.objectId;
  const li = createViewElement('li', { className: 'file-history-entry', attributes: { 'data-history-entry': id } });
  const heading = createViewElement('a', { text: commit.metadata?.title || id, attributes: {
    href: format({ kind: 'repository-commit', repositoryId, objectId: id }),
  } });
  appendViewChildren(li, heading);
  if (commit.metadata) appendViewChildren(li, createViewElement('span', { text: `${commit.metadata.author} · ${commit.metadata.committedAt}` }));
  if (entry.signaturePresent) appendViewChildren(li, createViewElement('span', { text: 'Signature present',
    attributes: { title: 'Git records a signature on this commit. Trust has not been verified.' } }));
  const labels = { ADD: 'Added', MODIFY: 'Modified', DELETE: 'Deleted', RENAME: 'Renamed', MERGE: 'Merged' };
  appendViewChildren(li, createViewElement('span', { text: previousPath
    ? `${labels[entry.change]} · ${previousPath} → ${path}` : `${labels[entry.change]} · ${path}` }));
  if (blobId) appendViewChildren(li, createViewElement('a', { text: 'View file', attributes: {
    'aria-label': `View ${path} at ${id.slice(0, 12)}`, 'data-history-file': id,
    href: format({ kind: 'repository-blob', repositoryId, commitId: id, pathSegments: path.split('/') }),
  } }));
  return li;
}

export function createFileHistoryView(state, router) {
  const route = state.route;
  const section = createViewElement('section', { className: 'repository-section file-history',
    attributes: { 'aria-labelledby': 'file-history-title', 'data-file-inspection': '', tabindex: '-1' } });
  const path = route.pathSegments.join('/');
  appendViewChildren(section, createViewElement('h2', { text: 'File history', attributes: { id: 'file-history-title' } }),
    createViewElement('a', { text: `${path} at ${route.commitId.slice(0, 12)}`, attributes: {
      href: format({ kind: 'repository-blob', repositoryId: route.repositoryId, commitId: route.commitId, pathSegments: route.pathSegments }),
    } }));
  if (!state.fileHistory || state.fileHistory.loading) {
    appendViewChildren(section, createLoadingStatus('File history'));
    return section;
  }
  if (state.code?.fileHistory) appendViewChildren(section, dayFilter(route, router));
  const result = state.fileHistory.representation;
  if (!result) {
    appendViewChildren(section, createFileInspectionFailure(state, router));
    return section;
  }
  if (supportsFileHistoryTraversal(state.code?.fileHistory)) {
    const { traversal, cursor, ...selection } = route;
    const destination = traversal ? selection : { ...selection, traversal: 'first-parent' };
    const actions = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'File history traversal' } });
    appendViewChildren(actions, createViewElement('a', { text: traversal ? 'All parents' : 'First parent',
      attributes: { 'data-file-history-traversal': '', href: format(destination) } }));
    appendViewChildren(section, actions);
  }
  const list = createViewElement('ol', { className: 'file-history-list' });
  for (const entry of result.entries) appendViewChildren(list, historyEntry(entry, route.repositoryId));
  appendViewChildren(section, list);
  if (result.status === 'LIMIT_REACHED') appendViewChildren(section, createViewElement('p', {
    text: 'History limit reached. Earlier changes may be missing.',
  }));
  else if (!result.entries.length) appendViewChildren(section, createViewElement('p', {
    text: result.status === 'MORE' ? 'No matching changes in this window.' : 'No further matching changes.',
  }));
  if (result.nextCursor) appendViewChildren(section, createViewElement('a', { text: 'Older changes', attributes: {
    'data-history-next': '', href: format({ ...route, cursor: result.nextCursor }),
  } }));
  return section;
}
