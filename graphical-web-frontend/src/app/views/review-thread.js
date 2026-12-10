import { createErrorReference, createStatusPanel, createViewElement as el, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';
import { repositoryReadIssue } from '../repository-read-problem.js';

function action(label, run, attributes = {}) {
  const button = el('button', { text: label, attributes: { type: 'button', ...attributes } });
  button.addEventListener('click', run);
  return button;
}

export function createThreadView(comment, router) {
  if (!router.reviewThreadResource?.(comment)) return null;
  const details = el('details', { className: 'review-thread', attributes: { 'data-thread': '' } });
  const summary = el('summary', { text: comment.discussionStatus === 'RESOLVED' ? 'Discussion · Resolved' : 'Discussion' });
  const panel = el('div', { attributes: { 'data-thread-results': '', tabindex: '-1' } });
  details.append(summary, panel);
  let requested = false;
  let sequence = 0;

  async function load(after, draft = '') {
    requested = true;
    const request = ++sequence;
    const document = panel.ownerDocument;
    const ownedFocus = panel.contains(document.activeElement);
    const restoreFocus = target => {
      if (ownedFocus && details.open && document.activeElement === document.body) target?.focus();
    };
    summary.textContent = 'Discussion';
    panel.replaceChildren(el('p', { text: 'Loading discussion…', attributes: { role: 'status' } }));
    try {
      const page = await router.readReviewThread(comment, after);
      if (request !== sequence || !details.isConnected) return;
      const resolved = page.status === 'RESOLVED';
      summary.textContent = resolved ? 'Discussion · Resolved' : 'Discussion · Open';
      const content = [];
      if (comment.threadRootId) {
        const opening = page.opening;
        content.push(el('p', { text: opening.anchor.path + ' · ' + (opening.anchor.side === 'LEFT' ? 'removed' : 'added')
          + ' line ' + opening.anchor.line }), el('blockquote', { text: opening.authorId + ' · ' + opening.body }));
      }
      if (page.comments.length) {
        const list = el('ol', { className: 'review-thread-replies', attributes: { 'aria-label': 'Replies' } });
        for (const reply of page.comments) {
          const item = el('li', { attributes: { 'data-reply': reply.id } });
          item.append(el('strong', { text: reply.authorId }), el('time', { text: new Date(reply.createdAt).toLocaleString(),
            attributes: { datetime: reply.createdAt } }), el('p', { text: reply.body }));
          list.append(item);
        }
        content.push(list);
      }
      if (after) content.push(action('First replies', () => load()));
      if (page.nextAfter) content.push(action('Next replies', () => load(page.nextAfter)));
      if (page.writable) content.push(controls(page, after, draft));
      panel.replaceChildren(...content);
      restoreFocus(panel);
    } catch (error) {
      if (request !== sequence || !details.isConnected) return;
      const reference = error?.problemInstance;
      if (reference || repositoryReadIssue(error) === 'review-read-unavailable') {
        const status = createStatusPanel({
          tone: 'danger', role: 'alert', title: 'Discussion unavailable',
          message: reference ? ERROR_REFERENCE_GUIDANCE : 'The review store is temporarily busy.',
          actionLabel: 'Try again', onAction: () => load(after, draft),
        });
        status.setAttribute('data-thread-retry', '');
        panel.replaceChildren(status);
        if (reference) panel.append(createErrorReference(reference, 'data-thread-error-reference'));
        restoreFocus(status.querySelector('button'));
      } else {
        requested = false;
        panel.replaceChildren(el('p', { text: 'Discussion unavailable.', attributes: { role: 'alert' } }),
          action('Reload discussion', () => load(after, draft)));
      }
    }
  }

  function controls(page, after, draft) {
    const group = el('div', { className: 'review-thread-controls' });
    const message = el('p', { attributes: { role: 'status' } });
    const resolved = page.status === 'RESOLVED';
    const field = el('textarea', { attributes: { rows: '3', maxlength: '4096', required: '' } });
    field.value = draft;
    const submit = el('button', { text: 'Reply', attributes: { type: 'submit' } });
    const transition = action(resolved ? 'Reopen discussion' : 'Resolve discussion',
      () => change(resolved ? 'REOPEN' : 'RESOLVE'), { [resolved ? 'data-reopen-thread' : 'data-resolve-thread']: '' });
    let busy = false;
    async function change(operation) {
      if (busy) return;
      busy = true;
      field.readOnly = true;
      submit.disabled = true;
      transition.disabled = true;
      const command = { operation, expectedVersion: page.version };
      if (operation === 'REPLY') command.body = field.value;
      message.textContent = 'Saving discussion…';
      try {
        const result = await router.changeReviewThread(comment, command);
        await load(operation === 'REPLY' ? result.after : after);
      } catch (error) {
        if ([400, 403, 404, 409].includes(error?.status)) {
          message.textContent = 'The discussion or your access has changed.';
          group.append(action('Reload discussion', () => load(after, field.value)));
        } else {
          message.textContent = 'Delivery could not be confirmed. Retry the same action.';
          if (operation === 'REPLY') submit.disabled = false;
          else transition.disabled = false;
        }
      } finally {
        busy = false;
      }
    }
    if (!resolved) {
      const form = el('form', { className: 'review-comment-form' });
      const label = el('label', { text: 'Reply to discussion' });
      label.append(field);
      submit.disabled = !field.value.trim();
      field.addEventListener('input', () => { submit.disabled = !field.value.trim(); });
      form.addEventListener('submit', event => {
        event.preventDefault();
        if (!submit.disabled && field.value.trim()) void change('REPLY');
      });
      form.append(label, submit);
      group.append(form);
    }
    group.append(transition, message);
    return group;
  }

  details.addEventListener('toggle', () => {
    if (details.open && !requested) void load();
  });
  return details;
}
