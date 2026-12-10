import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { format } from '../route-codec.js';
import { createErrorReference, createLoadingStatus, createStatusPanel, createViewElement as el, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

export function createPinnedEntryView(state, router, resource, label, render) {
  const { repositoryId, commitId, pathSegments } = state.route;
  const view = el('section', { className: 'pinned-entry-view', attributes: { 'aria-label': label } });
  view.append(el('a', { text: 'Back to directory', attributes: {
    href: format({ kind: 'repository-tree', repositoryId, commitId, pathSegments: pathSegments.slice(0, -1) }),
  } }));
  const read = state[resource];
  if (state.loading || read?.loading) {
    view.append(createLoadingStatus(label.toLowerCase()));
    return view;
  }
  if (read?.representation) {
    view.append(render(read.representation, state.route));
    return view;
  }
  const reference = read?.failureReference;
  const retryable = canRetryRepositoryRead(read?.issue, reference);
  view.append(createStatusPanel({
    tone: 'danger', title: label + ' unavailable', role: 'alert',
    message: reference ? ERROR_REFERENCE_GUIDANCE : repositoryReadMessage(read?.issue, label.toLowerCase())
      ?? 'The selected entry could not be loaded.',
    ...(retryable ? { actionLabel: 'Try again', onAction: () => router.retryRepositoryRead(resource, state.routeHref) } : {}),
  }));
  if (reference) view.append(createErrorReference(reference, 'data-' + resource + '-error-reference'));
  return view;
}
