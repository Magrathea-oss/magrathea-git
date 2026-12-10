import { ABSENT_OBJECT } from '../push-activity.js';
import { format } from '../route-codec.js';
import { appendActivityHeader } from './repository-activity-header.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

const VERBS = { CREATED: 'created', UPDATED: 'updated', DELETED: 'deleted' };

export function createPushActivityView(state, router) {
  const { route, pushActivity: read } = state;
  const { repositoryId } = route;
  const section = createViewElement('section', { className: 'repository-section activity-panel', attributes: {
    'data-push-activity': '', 'data-repository-read-panel': 'push-activity', tabindex: '-1', 'aria-labelledby': 'push-activity-title',
  } });
  appendActivityHeader(section, state, 'push-activity-title');
  appendViewChildren(section, createViewElement('p', { text: 'Recorded SSH pushes' }));
  if (!read || read.loading) return appendViewChildren(section,
    createViewElement('p', { text: 'Loading recorded pushes…', attributes: { role: 'status' } }));
  const page = read.representation;
  if (!page) {
    appendRepositoryPanelReadStatus(section, { read, target: 'push-activity', message: 'Recorded pushes unavailable',
      routeHref: state.routeHref, retryRead: router.retryRepositoryRead });
    return section;
  }
  if (page.status === 'EXPIRED' || page.entries.length === 0) {
    const message = page.status === 'EXPIRED' ? 'This activity page is no longer retained.'
      : route.before ? 'There are no older retained pushes.' : 'No pushes have been recorded for this repository.';
    appendViewChildren(section, createViewElement('p', { text: message, attributes: { role: 'status' } }));
  } else {
    const timeline = createViewElement('ol', { className: 'activity-timeline' });
    for (const push of page.entries) appendViewChildren(timeline, createPushRow(push, repositoryId));
    appendViewChildren(section, timeline);
  }
  if (route.before || page.nextBefore) {
    const navigation = createViewElement('nav', { className: 'activity-pages', attributes: { 'aria-label': 'Recorded push pages' } });
    if (route.before) appendViewChildren(navigation, createViewElement('a', {
      text: 'Recent activity', attributes: { href: format({ kind: route.kind, repositoryId }) },
    }));
    if (page.nextBefore) appendViewChildren(navigation, createViewElement('a', {
      text: 'Older pushes', attributes: { 'data-push-activity-next': '', href: format({ ...route, before: page.nextBefore }) },
    }));
    appendViewChildren(section, navigation);
  }
  return section;
}

function createPushRow(push, repositoryId) {
  const branch = push.ref.startsWith('refs/heads/');
  const title = `${branch ? 'Branch' : 'Tag'} ${VERBS[push.kind]}`;
  const row = createViewElement('li', { className: 'activity-timeline-row', attributes: { 'data-recorded-push': '' } });
  const header = createViewElement('header');
  appendViewChildren(header, appendViewChildren(createViewElement('h3', { text: title }),
    createViewElement('code', { text: push.ref.slice(branch ? 'refs/heads/'.length : 'refs/tags/'.length) })),
  createViewElement('time', { text: new Date(push.recordedAt).toLocaleString(), attributes: { datetime: push.recordedAt } }));
  const change = createViewElement('div', { className: 'activity-timeline-change' });
  for (const [label, objectId] of [['Previous', push.oldObjectId], ['New', push.newObjectId]]) {
    if (objectId === ABSENT_OBJECT) continue;
    const text = objectId.slice(0, 12);
    const object = branch ? createViewElement('a', { text, attributes: {
      href: format({ kind: 'repository-commit', repositoryId, objectId }), 'aria-label': `${label} commit ${objectId}`,
    } }) : createViewElement('code', { text, attributes: { title: objectId } });
    appendViewChildren(change, appendViewChildren(createViewElement('span', { text: `${label} ` }), object));
  }
  return appendViewChildren(row, header, change);
}
