import { exactFileReadHref } from '../file-download.js';
import { supportsCommitChangedObject } from '../hal-client.js';
import { format } from '../route-codec.js';
import { createPinnedEntryView } from './pinned-entry.js';
import { createViewElement as el } from './shell-components.js';

export function createSubmoduleView(state, router) {
  const historyAvailable = supportsCommitChangedObject(state.code?.commitSearch);
  return createPinnedEntryView(state, router, 'submodule', 'Submodule', (entry, route) => submoduleDetail(entry, route, historyAvailable));
}

function submoduleDetail(entry, { repositoryId, commitId }, historyAvailable) {
  const detail = el('div', { attributes: { 'data-submodule-detail': '' } });
  const fields = el('dl');
  const fact = (label, value, attributes = {}) => {
    const description = el('dd');
    description.append(el('code', { text: value, attributes }));
    fields.append(el('dt', { text: label }), description);
  };
  fact('Superproject commit', commitId);
  fact('Recorded submodule commit', entry.objectId, { 'data-submodule-object-id': '' });
  if (entry.metadataStatus === 'CONFIGURED') {
    fact('Name in .gitmodules', entry.name);
    fact('URL in .gitmodules', entry.url, { 'data-submodule-url': '' });
  }
  detail.append(el('h2', { text: entry.path }), fields);
  if (entry.metadataStatus !== 'CONFIGURED') {
    detail.append(el('p', { text: entry.metadataStatus === 'UNCONFIGURED'
      ? 'No matching .gitmodules declaration at this commit.' : 'The tracked .gitmodules configuration is unavailable.' }));
  }
  const actions = el('nav', { className: 'file-actions', attributes: { 'aria-label': 'Submodule actions' } });
  if (historyAvailable) {
    actions.append(el('a', { text: 'Find this object in history', attributes: {
      href: format({ kind: 'repository-commit-search', repositoryId, commitId, changedObject: entry.objectId }),
      'data-submodule-object-history': '',
    } }));
  }
  const config = entry._links?.['urn:magrathea-git:rel:file'];
  if (entry.metadataStatus === 'CONFIGURED' && exactFileReadHref(config?.href, repositoryId, commitId, '.gitmodules')) {
    actions.append(el('a', { text: 'View .gitmodules', attributes: {
      href: format({ kind: 'repository-blob', repositoryId, commitId, pathSegments: ['.gitmodules'] }),
    } }));
  }
  if (actions.children.length) detail.append(actions);
  return detail;
}
