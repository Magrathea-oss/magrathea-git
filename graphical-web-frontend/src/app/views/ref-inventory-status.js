import { repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createErrorReference, createViewElement, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

export function appendRefInventoryStatus(view, kind, message, envelope, router) {
  const { issue, retryRequest, failureReference } = envelope ?? {};
  const storageUnavailable = issue === 'storage-unavailable' || issue === 'snapshot-object-unavailable';
  const concealed = issue === 'access-denied' || issue === 'missing';
  let text = message;
  if (failureReference) text = `${message} ${ERROR_REFERENCE_GUIDANCE}`;
  else if (storageUnavailable) text = repositoryReadMessage(issue);
  else if (concealed) text = 'Repository inventory unavailable.';
  appendViewChildren(view, createViewElement('p', {
    text,
    attributes: { role: storageUnavailable || concealed || failureReference ? 'alert' : 'status',
      tabindex: '-1', [`data-${kind}-page-status`]: '' },
  }), failureReference && createErrorReference(failureReference, 'data-ref-inventory-error-reference'));
  if (!retryRequest || typeof router.retryRefInventory !== 'function') return;
  const actions = createViewElement('div', { attributes: { 'data-ref-inventory-retry': '' } });
  const retry = createViewElement('button', { text: 'Try again', attributes: { type: 'button' } });
  retry.addEventListener('click', () => { void router.retryRefInventory(); });
  appendViewChildren(actions, retry);
  appendViewChildren(view, actions);
}
