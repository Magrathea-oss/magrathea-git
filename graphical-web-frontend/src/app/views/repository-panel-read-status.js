import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createErrorReference, createViewElement, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

export function appendRepositoryPanelReadStatus(panel, { read, target, message, routeHref, retryRead, onRetry }) {
  const { issue, failureReference, retryHref } = read ?? {};
  const explanation = failureReference ? ERROR_REFERENCE_GUIDANCE
    : canRetryRepositoryRead(issue) ? repositoryReadMessage(issue) : null;
  appendViewChildren(panel, createViewElement('p', {
    text: explanation ? `${message}. ${explanation}` : message,
    attributes: { role: issue || failureReference ? 'alert' : 'status' },
  }), failureReference && createErrorReference(failureReference, `data-${target}-error-reference`));
  const activate = onRetry ?? (retryHref != null && typeof retryRead === 'function' ? () => retryRead(target, routeHref) : null);
  if (activate == null) return;
  const actions = createViewElement('div', { attributes: { [`data-${target}-retry`]: '' } });
  const retry = createViewElement('button', {
    className: 'button button--secondary', text: 'Try again', attributes: { type: 'button', 'data-panel-read-retry': '' },
  });
  retry.addEventListener('click', () => { void activate(); });
  appendViewChildren(panel, appendViewChildren(actions, retry));
}
