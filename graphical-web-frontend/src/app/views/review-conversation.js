import { createThreadView } from './review-thread.js';
import { format } from '../route-codec.js';
import { canFollowCommentLocation } from '../review-files.js';
import {
  appendViewChildren, createErrorReference, createLoadingStatus, createStatusPanel, createViewElement, ERROR_REFERENCE_GUIDANCE,
} from './shell-components.js';

function createCommentForm(router) {
  const form = createViewElement('form', { className: 'review-comment-form' });
  const field = createViewElement('textarea', { attributes: {
    name: 'comment', id: 'review-comment-body', required: '', maxlength: 4096, rows: 4,
  } });
  const button = createViewElement('button', { text: 'Comment', attributes: { type: 'submit', 'data-post-comment': '' } });
  const status = createViewElement('p', { attributes: { role: 'status' } });
  button.disabled = true;
  field.addEventListener('input', () => { button.disabled = !field.value.trim(); });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (button.disabled || !field.value.trim()) return;
    button.disabled = true;
    field.readOnly = true;
    status.textContent = 'Posting comment…';
    try {
      await router.submitReviewComment(field.value);
      field.value = '';
      status.textContent = 'Comment posted.';
    } catch (error) {
      const refused = [403, 404, 409].includes(error?.status);
      status.textContent = refused ? 'This review no longer accepts this submission.'
        : 'Posting could not be confirmed. Retry to check the same submission.';
      field.readOnly = refused;
      button.disabled = refused;
      if (!refused) field.focus();
    }
  });
  appendViewChildren(form, createViewElement('label', { text: 'Add a comment', attributes: { for: 'review-comment-body' } }),
    field, button, status);
  return form;
}

export function createReviewConversationView(state, router) {
  const { repositoryId, pullRequestId, after } = state.route;
  const first = { kind: 'repository-review-conversation', repositoryId, pullRequestId };
  const section = createViewElement('section', {
    className: 'review-conversation', attributes: { 'aria-labelledby': 'conversation-title', tabindex: '-1' },
  });
  appendViewChildren(section, createViewElement('h3', { text: 'Conversation', attributes: { id: 'conversation-title' } }));
  const conversation = state.conversation;
  if (state.loading || conversation?.loading || (!conversation && !state.offline && !state.contextError)) {
    appendViewChildren(section, createLoadingStatus('Conversation'));
  } else if (!conversation?.page) {
    const temporary = conversation?.issue === 'review-read-unavailable';
    const denied = conversation?.issue === 'access-denied';
    const reference = conversation?.failureReference;
    const retryable = (temporary || reference) && typeof router?.retryRepositoryRead === 'function';
    const panel = createStatusPanel({
      tone: 'danger', role: 'alert', title: 'Conversation unavailable',
      message: temporary ? 'The review store is temporarily busy.' : denied
        ? 'You do not have access to this conversation.' : reference
          ? ERROR_REFERENCE_GUIDANCE : 'This conversation could not be loaded.',
      actionLabel: retryable ? 'Try again' : undefined,
      onAction: async () => {
        const document = section.ownerDocument;
        const ownedFocus = panel.contains(document.activeElement);
        const current = await router.retryRepositoryRead('conversation', state.routeHref);
        if (current && ownedFocus && document.activeElement === document.body) {
          const conversationSection = document.querySelector('.review-conversation');
          (conversationSection?.querySelector('[data-conversation-retry] button') ?? conversationSection)?.focus();
        }
      },
    });
    if (retryable) panel.setAttribute('data-conversation-retry', '');
    appendViewChildren(section, panel);
    if (reference) appendViewChildren(section, createErrorReference(reference, 'data-conversation-error-reference'));
  } else {
    const { comments, nextAfter } = conversation.page;
    const description = state.pullRequestDetail?.representation?.description;
    if (!after && typeof description === 'string' && description) {
      appendViewChildren(section, createViewElement('p', { text: description, className: 'review-description',
        attributes: { 'data-review-description': '' },
      }));
    }
    if (comments.length === 0) {
      appendViewChildren(section, createViewElement('p', { text: after ? 'No more comments.' : 'No comments yet.' }));
    } else {
      const list = createViewElement('ol', { className: 'review-comments', attributes: { 'aria-label': 'Review comments' } });
      for (const comment of comments) {
        const row = createViewElement('li', { attributes: { 'data-comment-id': comment.id } });
        const location = canFollowCommentLocation(comment, state.pullRequestDetail?.representation, (state.code?.reviewDetailBase ?? state.code?.pullRequests))
          && format({ kind: 'repository-pull-request', repositoryId, pullRequestId, fileComment: comment.id });
        appendViewChildren(row, createViewElement('strong', { text: comment.authorId }),
          createViewElement('time', { text: new Date(comment.createdAt).toLocaleString(), attributes: { datetime: comment.createdAt } }),
          comment.anchor && createViewElement('code', {
            text: comment.anchor.path + ' · ' + (comment.anchor.side === 'LEFT' ? 'removed' : 'added') + ' line ' + comment.anchor.line,
          }), createViewElement('p', { text: comment.body }),
          location && createViewElement('a', { text: 'View changed line', attributes: {
            href: location, 'data-view-comment-in-diff': '',
          } }));
        if (comment.threadRootId) appendViewChildren(row, createViewElement('span', { text: 'Reply to comment #' + comment.threadRootId }));
        appendViewChildren(row, createThreadView(comment, router));
        appendViewChildren(list, row);
      }
      appendViewChildren(section, list);
    }
    if (after || nextAfter) {
      const pages = createViewElement('nav', { attributes: { 'aria-label': 'Conversation pages' } });
      if (after) appendViewChildren(pages, createViewElement('a', { text: 'First comments', attributes: { href: format(first) } }));
      if (nextAfter) appendViewChildren(pages, createViewElement('a', { text: 'Next comments', attributes: {
        href: format({ ...first, after: nextAfter }), 'data-next-comments': '',
      } }));
      appendViewChildren(section, pages);
    }
    if (conversation.submitHref) appendViewChildren(section, createCommentForm(router));
  }
  return section;
}
