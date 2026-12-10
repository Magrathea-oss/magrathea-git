import { format } from '../route-codec.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

export function appendActivityHeader(section, state, headingId) {
  const { repositoryId } = state.route;
  const sources = createViewElement('nav', { className: 'activity-source-navigation', attributes: {
    'aria-label': 'Activity sources',
  } });
  for (const [label, kind, attribute] of [
    ['Pushes', 'repository-activity', 'data-push-activity-tab'],
    ['Reviews', 'repository-review-activity', 'data-review-activity-tab'],
  ]) {
    const current = state.route.kind === kind;
    const advertised = kind === 'repository-activity' ? state.code?.pushActivity : state.code?.reviewActivity;
    if (!current && !advertised) continue;
    const attributes = { [attribute]: '', href: format({ kind, repositoryId }) };
    if (current) attributes['aria-current'] = 'page';
    appendViewChildren(sources, createViewElement('a', { text: label, attributes }));
  }
  return appendViewChildren(section,
    createViewElement('a', { text: 'Back to Code', attributes: { href: format({ kind: 'repository-code', repositoryId }) } }),
    createViewElement('h2', { text: 'Activity', attributes: { id: headingId } }), sources);
}
