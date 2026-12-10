import { mergeCombinedDiffLink } from '../commit-merge-diff.js';
import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

export function createMergeCombinedDiff(detail, router) {
  if (typeof router?.toggleMergeCombinedDiff !== 'function' || !mergeCombinedDiffLink(detail?.representation)) return null;
  const state = detail.combinedDiff;
  const retry = canRetryRepositoryRead(state?.issue);
  const section = createViewElement('section', {
    className: 'merge-combined-diff', attributes: { 'aria-label': 'Git combined merge diff' },
  });
  const label = state?.diff ? 'Hide combined diff' : retry ? 'Try again' : 'Show combined diff';
  const load = createViewElement('button', { text: label, attributes: {
    type: 'button', 'data-load-merge-combined-diff': '', 'aria-expanded': String(Boolean(state?.diff)),
    ...(state?.loading ? { 'aria-disabled': 'true' } : {}),
  } });
  load.addEventListener('click', () => { if (!state?.loading) void router.toggleMergeCombinedDiff(); });
  section.append(load);
  if (!state) return section;
  if (!state.diff || !state.diff.content) {
    const text = state.diff ? 'No combined changes for this merge.' : state.loading ? 'Reading the combined diff…' : ({
      403: 'Current access does not allow reading this combined diff.',
      413: 'The combined diff exceeds the Git inspection limit.',
      415: 'The combined diff is unavailable as UTF-8 text.',
    })[state.status] ?? repositoryReadMessage(state.issue, 'combined diff') ?? 'The combined diff is unavailable.';
    return appendViewChildren(section, createViewElement('p', { text, attributes: { role: 'status' } }));
  }
  return appendViewChildren(section,
    createViewElement('p', { text: 'Shows paths changed from every parent.' }),
    createViewElement('pre', { text: state.diff.content, attributes: { 'data-combined-merge-diff': '', tabindex: '0' } }));
}
