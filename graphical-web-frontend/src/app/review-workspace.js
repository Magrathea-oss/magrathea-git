import { format } from './route-codec.js';
import { conversationResource } from './review-conversation.js';
import { reviewCommitsResource } from './review-commits.js';
import { reviewFilesResource } from './review-files.js';
import { recordedComparison } from './review-opening.js';
import { reviewChecksResource } from './review-evidence.js';

export function reviewWorkspaceLinks(route, detail, collection) {
  if (!['repository-pull-request', 'repository-review-conversation'].includes(route?.kind)
    || detail?.repositoryId !== route.repositoryId || detail?.pullRequestId !== route.pullRequestId) return [];

  const { repositoryId, pullRequestId } = route;
  const overview = { kind: 'repository-pull-request', repositoryId, pullRequestId };
  const selected = route.kind === 'repository-review-conversation' ? 'conversation'
    : route.commitPage ? 'commits' : route.checks ? 'checks' : route.filePage || route.fileComment ? 'files' : 'overview';
  const links = [];
  const add = (view, destination) => links.push({ view, href: format(destination), current: selected === view });
  add('overview', overview);
  if (conversationResource(detail, collection)) add('conversation', { ...overview, kind: 'repository-review-conversation' });
  if (reviewCommitsResource(detail, collection)) add('commits', { ...overview, commitPage: 1 });
  if (reviewChecksResource(detail, collection)) add('checks', { ...overview, checks: true });
  if (recordedComparison(detail) && reviewFilesResource(detail, collection)) add('files', { ...overview, filePage: 1, ...(route.layout === 'split' ? { layout: 'split' } : {}) });
  return links;
}
