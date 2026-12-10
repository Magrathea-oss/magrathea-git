import { fileReviewLink } from '../file-pull-requests.js';
import { appendViewChildren, createErrorReference, createViewElement } from './shell-components.js';

export function createFileReviewPanel(state, router) {
  if (!fileReviewLink(state.blob?.representation, state.route) || typeof router?.openFileReviews !== 'function') return null;
  const current = state.fileReviews;
  const panel = createViewElement('section', { className: 'commit-review-panel', attributes: { 'aria-label': 'Open pull requests' } });
  if (!current) {
    const open = createViewElement('button', { text: 'Open pull requests', attributes: { type: 'button', 'data-open-file-reviews': '' } });
    open.addEventListener('click', async () => {
      const document = open.ownerDocument;
      const ownedFocus = document.activeElement === open;
      await router.openFileReviews();
      if (ownedFocus && document.activeElement === document.body) document.getElementById('file-review-branch')?.focus();
    });
    return appendViewChildren(panel, open);
  }
  if (current.targetsLoading) {
    return appendViewChildren(panel, createViewElement('p', { text: 'Loading target branches…', attributes: { role: 'status' } }));
  }
  const refs = current.targets;
  const defaultBranch = refs?.defaultBranch?.fullRefName ?? '';
  const items = Array.isArray(refs?.branches?.items) ? refs.branches.items : [];
  const branches = [...new Set([defaultBranch, ...items.map(branch => branch.fullRefName)])];
  const options = createViewElement('datalist', { attributes: { id: 'file-review-targets', 'data-file-review-target': '' } });
  for (const ref of branches.filter(branch => typeof branch === 'string' && branch.startsWith('refs/heads/'))) {
    options.append(createViewElement('option', { attributes: { value: ref } }));
  }
  const form = createViewElement('form', { className: 'file-actions' });
  const field = createViewElement('input', { attributes: { id: 'file-review-branch', list: options.id,
    value: current?.target ?? defaultBranch, required: '', autocomplete: 'off', placeholder: 'Branch name' } });
  const load = createViewElement('button', { text: 'Find pull requests', attributes: { type: 'submit', 'data-load-file-reviews': '' } });
  appendViewChildren(form, createViewElement('label', { text: 'Target branch', attributes: { for: field.id } }), field, load);
  const request = async (target, direction, control) => {
    const document = control.ownerDocument;
    const ownedFocus = document.activeElement === control;
    const settled = await router.loadFileReviews(target, direction);
    if (settled && ownedFocus && document.activeElement === document.body) document.querySelector('[data-file-review-status]')?.focus();
  };
  form.addEventListener('submit', event => {
    event.preventDefault();
    const value = field.value.trim();
    if (!value) return;
    const target = value.startsWith('refs/heads/') ? value : `refs/heads/${value}`;
    void request(target, 'first', load);
  });
  appendViewChildren(panel, options, form);
  if (current.target == null) return panel;

  const page = current.page;
  const message = current.loading ? 'Checking recorded pull request changes…' : !page ? 'Open pull requests unavailable.'
    : page.entries.length ? 'Matching recorded changes' : 'No matching pull requests in this window.';
  appendViewChildren(panel, createViewElement('p', { text: message, attributes: {
    role: 'status', tabindex: '-1', 'data-file-review-status': '',
  } }));
  if (page?.partial) panel.append(createViewElement('p', { text: 'Some recorded comparisons could not be checked.' }));
  if (page?.entries.length) {
    const list = createViewElement('ul');
    for (const entry of page.entries) {
      const item = createViewElement('li');
      item.append(createViewElement('a', { text: entry.title, attributes: { href: entry.href, 'data-file-review': entry.id } }));
      list.append(item);
    }
    panel.append(list);
  }
  if (page?.next) {
    const next = createViewElement('button', { text: 'Next window', attributes: { type: 'button', 'data-next-file-reviews': '' } });
    next.addEventListener('click', () => { void request(current.target, 'next', next); });
    panel.append(next);
  }
  if (current.retry) {
    const retry = createViewElement('button', { text: 'Try again', attributes: { type: 'button', 'data-retry-file-reviews': '' } });
    retry.addEventListener('click', () => { void request(current.target, 'retry', retry); });
    appendViewChildren(panel, retry, current.failureReference ? createErrorReference(current.failureReference) : null);
  }
  return panel;
}
