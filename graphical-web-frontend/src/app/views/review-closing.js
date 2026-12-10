import { createViewElement as el } from './shell-components.js';

function button(text, attribute, action) {
  const node = el('button', { text, attributes: { type: 'button', [attribute]: '' } });
  node.addEventListener('click', action);
  return node;
}

export function createReviewClosingView(router, href) {
  const controls = el('div', { className: 'review-close-controls' });
  const begin = button('Close pull request', 'data-close-review', () => {
    const feedback = el('p', { attributes: { role: 'alert' } });
    const submit = button('Confirm close', 'data-confirm-close-review', async () => {
      submit.disabled = true;
      cancel.disabled = true;
      feedback.textContent = '';
      try {
        await router.closeReview(href);
        const result = controls.ownerDocument.querySelector('[data-review-close-result]');
        result?.focus();
      } catch {
        if (!controls.isConnected) return;
        feedback.textContent = 'Closing could not be confirmed. Try again or refresh the review.';
        submit.disabled = false;
        cancel.disabled = false;
        submit.textContent = 'Retry close';
        submit.focus();
      }
    });
    const cancel = button('Cancel', 'data-cancel-close-review', () => {
      controls.replaceChildren(begin);
      begin.focus();
    });
    controls.replaceChildren(
      el('p', { text: 'Close this pull request and keep both branches unchanged?' }),
      cancel, submit, feedback,
    );
    cancel.focus();
  });
  controls.append(begin);
  return controls;
}
