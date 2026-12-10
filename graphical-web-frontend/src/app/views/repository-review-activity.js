import { format } from '../route-codec.js';
import { appendActivityHeader } from './repository-activity-header.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

const EVENT_LABEL = {
  OPENED: 'Pull request opened',
  COMMENTED: 'Comment posted',
  CLOSED: 'Pull request closed',
  MERGED: 'Pull request merge recorded',
};

export function createReviewActivityView(state, router) {
  const { route, reviewActivity: read } = state;
  const section = createViewElement('section', { className: 'repository-section activity-panel', attributes: {
    'data-review-activity': '', 'data-repository-read-panel': 'review-activity', tabindex: '-1',
    'aria-labelledby': 'review-activity-title',
  } });
  appendActivityHeader(section, state, 'review-activity-title');
  if (!read || read.loading) return appendViewChildren(section, status('Loading review activity…'));
  const page = read.representation;
  if (!page) {
    appendRepositoryPanelReadStatus(section, { read, target: 'review-activity', message: 'Review activity unavailable',
      routeHref: state.routeHref, retryRead: router.retryRepositoryRead });
    return section;
  }
  if (page.status === 'LIMIT_REACHED') appendViewChildren(section, status('Review activity exceeded its read limit.'));
  else if (page.status === 'EXPIRED') appendViewChildren(section, status('This review activity page is no longer available.'));
  else if (page.entries.length === 0) appendViewChildren(section, status(route.before ? 'There is no older review activity.'
    : 'There is no visible review activity.'));
  else {
    const timeline = createViewElement('ol', { className: 'activity-timeline' });
    for (const entry of page.entries) appendViewChildren(timeline, createReviewRow(entry));
    appendViewChildren(section, timeline);
  }
  if (route.before || page.nextBefore) {
    const navigation = createViewElement('nav', { className: 'activity-pages', attributes: { 'aria-label': 'Review activity pages' } });
    if (route.before) appendViewChildren(navigation, createViewElement('a', {
      text: 'Recent review activity', attributes: { href: format({ kind: route.kind, repositoryId: route.repositoryId }) },
    }));
    if (page.nextBefore) appendViewChildren(navigation, createViewElement('a', {
      text: 'Older activity', attributes: { 'data-review-activity-next': '', href: format({ ...route, before: page.nextBefore }) },
    }));
    appendViewChildren(section, navigation);
  }
  return section;
}

function status(text) {
  return createViewElement('p', { text, attributes: { role: 'status' } });
}

function createReviewRow(entry) {
  const row = createViewElement('li', { className: 'activity-timeline-row' });
  const header = appendViewChildren(createViewElement('header'),
    createViewElement('h3', { text: EVENT_LABEL[entry.kind] }),
    createViewElement('time', { text: new Date(entry.occurredAt).toLocaleString(), attributes: { datetime: entry.occurredAt } }));
  const title = entry.title.trim() ? entry.title : `PR ${entry.pullRequestId}`;
  return appendViewChildren(row, header, createViewElement('a', { text: title, attributes: { href: entry.href } }));
}
