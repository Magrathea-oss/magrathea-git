import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { createErrorReference, createStatusPanel, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

export function createFileInspectionFailure(state, router) {
  const history = state.route.kind === 'repository-file-history';
  const { issue, failureReference } = history ? state.fileHistory : state.blame;
  const title = history ? 'File history unavailable' : 'Blame unavailable';
  const fallback = history ? 'This file history could not be loaded.' : 'Line attribution could not be loaded for this file.';
  const retryable = canRetryRepositoryRead(issue, failureReference) && typeof router?.retryRepositoryRead === 'function';
  const panel = createStatusPanel({
    tone: 'danger', title,
    message: failureReference ? ERROR_REFERENCE_GUIDANCE : repositoryReadMessage(issue, 'file') ?? fallback,
    role: 'alert',
    actionLabel: retryable ? 'Try again' : undefined,
    onAction: async () => {
      const document = panel.ownerDocument;
      const ownedFocus = panel.contains(document.activeElement);
      const current = await router.retryRepositoryRead('file-inspection', state.routeHref);
      if (current && ownedFocus && document.activeElement === document.body) {
        const section = document.querySelector('[data-file-inspection]');
        const target = section?.querySelector('[data-file-inspection-retry] button, [data-history-entry] a, .blame-number');
        (target ?? section)?.focus();
      }
    },
  });
  if (retryable) panel.setAttribute('data-file-inspection-retry', '');
  return [panel, failureReference ? createErrorReference(failureReference, 'data-file-inspection-error-reference') : null];
}
