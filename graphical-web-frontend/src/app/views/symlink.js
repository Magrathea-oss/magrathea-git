import { exactEntryReadHref } from '../file-download.js';
import { format } from '../route-codec.js';
import { createPinnedEntryView } from './pinned-entry.js';
import { createViewElement as el } from './shell-components.js';

const destinations = {
  TREE: ['tree', 'repository-tree'],
  BLOB: ['file', 'repository-blob'],
  EXECUTABLE_BLOB: ['file', 'repository-blob'],
  GITLINK: ['submodule', 'repository-submodule'],
};
const messages = {
  EXTERNAL: 'The recorded target is outside this repository tree.',
  MISSING: 'The target is missing at this commit.',
  LIMIT_REACHED: 'The target could not be resolved within the symbolic link limit.',
  UNAVAILABLE: 'The recorded target is unavailable for navigation.',
};

export function createSymlinkView(state, router) {
  return createPinnedEntryView(state, router, 'symlink', 'Symbolic link', symlinkDetail);
}

function symlinkDetail(entry, { repositoryId, commitId }) {
  const detail = el('div', { attributes: { 'data-symlink-detail': '' } });
  detail.append(el('h2', { text: entry.path }));
  const revision = el('p', { text: 'Commit ' });
  revision.append(el('code', { text: commitId }));
  detail.append(revision);
  if (entry.target != null) {
    const recorded = el('p', { text: 'Recorded target ' });
    recorded.append(el('code', { text: entry.target, attributes: { 'data-symlink-target': '' } }));
    detail.append(recorded);
  }
  const href = destinationHref(entry, repositoryId, commitId);
  if (href) detail.append(el('a', { text: entry.destination.path ? 'Open ' + entry.destination.path : 'Open repository root',
    attributes: { href, 'data-symlink-destination': '' } }));
  else detail.append(el('p', { text: messages[entry.status] ?? messages.UNAVAILABLE }));
  return detail;
}

function destinationHref(entry, repositoryId, commitId) {
  if (entry.status !== 'RESOLVED') return null;
  const { path, kind } = entry.destination;
  const [resource, route] = destinations[kind];
  if (!exactEntryReadHref(resource, entry._links?.destination?.href, repositoryId, commitId, path)) return null;
  try {
    return format({ kind: route, repositoryId, commitId, pathSegments: path ? path.split('/') : [] });
  } catch { return null; }
}
