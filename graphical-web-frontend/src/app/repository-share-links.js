import { format, isRepositoryCodeOverview } from './route-codec.js';

const SHELL_REL = 'urn:magrathea-git:rel:repository-web-shell';
const REPOSITORY_ID = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/u;
const COMMIT_ID = /^[0-9a-f]{40}$/u;

export function repositoryShareLinks(state) {
  const { route, representation } = state;
  const repositoryId = route?.repositoryId;
  if (state.loading || state.offline || typeof repositoryId !== 'string'
    || !REPOSITORY_ID.test(repositoryId) || representation?.repositoryId !== repositoryId) {
    return null;
  }

  const self = absoluteHttpLink(representation._links?.self?.href);
  const shell = absoluteHttpLink(representation._links?.[SHELL_REL]?.href);
  if (!self || !shell || self.origin !== shell.origin || shell.pathname !== '/'
    || self.pathname !== '/api/repositories/' + repositoryId) return null;

  const repository = new URL(format({ kind: 'repository-code', repositoryId }), shell).href;
  const commitId = displayedCommit(state);
  return COMMIT_ID.test(commitId) ? {
    repository,
    snapshot: new URL(format({ kind: 'repository-revision-code', repositoryId, commitId }), shell).href,
  } : { repository };
}

function absoluteHttpLink(href) {
  if (typeof href !== 'string' || !/^https?:\/\//u.test(href)) return null;
  try {
    const url = new URL(href);
    return url.username || url.password || url.search || url.hash ? null : url;
  } catch {
    return null;
  }
}

function liveRepresentation(read, repositoryId) {
  return !read?.loading && !read?.offline && !read?.issue && read?.representation?.repositoryId === repositoryId
    ? read.representation : null;
}

function displayedCommit(state) {
  const { route } = state;
  const { repositoryId } = route;
  if (isRepositoryCodeOverview(route) || route.kind === 'repository-tree') {
    const tree = liveRepresentation(state.tree, repositoryId);
    const path = route.kind === 'repository-tree' ? route.pathSegments.join('/') : '';
    const selected = route.commitId ?? state.selectedCommitId;
    return tree?.treePath === path && (selected == null || tree.commitId === selected) ? tree.commitId : null;
  }
  if (route.kind === 'repository-blob') {
    const file = liveRepresentation(state.blob, repositoryId);
    return file?.commitId === route.commitId && file?.path === route.pathSegments.join('/') ? file.commitId : null;
  }
  if (route.kind === 'repository-commit') {
    const commit = liveRepresentation(state.commitDetail, repositoryId);
    return commit?.objectId === route.objectId ? commit.objectId : null;
  }
  return null;
}
