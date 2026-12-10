import { commitReviewLink } from '../commit-pull-requests.js';
import { appendViewChildren, createErrorReference, createStatusPanel, createViewElement, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

const STATUS = { OPEN: 'Open', CLOSED: 'Closed', MERGED: 'Merged' };
const ASSOCIATION = { 'recorded-source': 'Recorded source', 'integrated-source': 'Integrated source', 'merge-result': 'Merge result' };

export function createCommitReviewPanel(detail, router) {
  if (!commitReviewLink(detail.representation) || typeof router.loadCommitReviews !== 'function') return null;
  const current = detail.reviews;
  const section = createViewElement('section', { className: 'commit-review-panel' });
  const toggle = createViewElement('button', { className: 'button', text: 'Related pull requests', attributes: {
    type: 'button', 'data-commit-reviews': '', 'aria-expanded': String(current != null),
    ...(current ? { 'aria-controls': 'commit-related-reviews' } : {}),
  } });
  toggle.addEventListener('click', () => { void router.loadCommitReviews(); });
  appendViewChildren(section, toggle);
  if (!current) return section;

  const panel = createViewElement('div', { attributes: { id: 'commit-related-reviews', 'data-commit-review-panel': '' } });
  if (current.retry) {
    const reference = current.failureReference;
    const alert = createStatusPanel({
      tone: 'danger', role: 'alert', title: 'Related pull requests unavailable',
      message: reference ? ERROR_REFERENCE_GUIDANCE : 'The review store is temporarily busy.', actionLabel: 'Try again',
      onAction: () => { void router.loadCommitReviews('retry'); },
    });
    alert.setAttribute('data-commit-review-retry', '');
    appendViewChildren(panel, alert, reference ? createErrorReference(reference, 'data-commit-review-reference') : null);
    return appendViewChildren(section, panel);
  }
  const page = current.page;
  const status = current.loading ? 'Loading related pull requests…' : !page ? 'Related pull requests unavailable.'
    : page.entries.length ? `Showing ${page.entries.length} related pull requests.` : 'No related pull requests.';
  appendViewChildren(panel, createViewElement('p', { text: status,
    attributes: { role: 'status', tabindex: '-1', 'data-commit-review-status': '' },
  }));
  if (page?.entries.length) {
    const list = createViewElement('ul');
    for (const review of page.entries) {
      const item = createViewElement('li');
      appendViewChildren(item, createViewElement('a', { text: review.title, attributes: { href: review.href, 'data-commit-review': review.id } }),
        createViewElement('small', { text: [STATUS[review.status], ...review.roles.map(role => ASSOCIATION[role])].join(' · ') }));
      appendViewChildren(list, item);
    }
    appendViewChildren(panel, list);
  }
  if (!current.loading) {
    for (const [direction, label] of [['first', 'First page'], ['next', 'Next page']]) {
      if (direction === 'first' ? current.after == null : !page?.next) continue;
      const button = createViewElement('button', { className: 'button', text: label,
        attributes: { type: 'button', [`data-commit-review-${direction}`]: '' },
      });
      button.addEventListener('click', () => { void router.loadCommitReviews(direction); });
      appendViewChildren(panel, button);
    }
  }
  appendViewChildren(section, panel);
  return section;
}
