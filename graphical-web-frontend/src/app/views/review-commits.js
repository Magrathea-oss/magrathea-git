import { repositoryReadIssue } from '../repository-read-problem.js';
import { createErrorReference, createStatusPanel, createViewElement as el } from './shell-components.js';

function commitList(page, hrefForCommit) {
  const list = el('ol', { className: 'review-commit-list', attributes: { start: (page.number - 1) * 32 + 1 } });
  for (const commit of page.commits) {
    const item = el('li', { attributes: { 'data-review-commit-id': commit.objectId } });
    const href = hrefForCommit(commit.objectId);
    const title = commit.title || commit.objectId;
    item.append(href ? el('a', { text: title, attributes: { href } }) : el('strong', { text: title }));
    if (commit.title) item.append(el('code', { text: commit.objectId }));
    const date = new Date(commit.authoredAt);
    if (commit.author || Number.isFinite(date.getTime())) {
      const details = el('p', { text: commit.author });
      if (Number.isFinite(date.getTime())) details.append(' ', el('time', {
        text: date.toLocaleString(), attributes: { datetime: commit.authoredAt },
      }));
      item.append(details);
    }
    list.append(item);
  }
  return list;
}

function navigation(page, hrefForPage) {
  const nav = el('nav', { className: 'review-page-links', attributes: { 'aria-label': 'Recorded commit pages' } });
  if (page.previous) nav.append(el('a', {
    text: 'Previous commits', attributes: { href: hrefForPage(page.previous), 'data-review-previous-commits': '' },
  }));
  nav.append(el('span', { text: `Page ${page.number}` }));
  if (page.next) nav.append(el('a', {
    text: 'Next commits', attributes: { href: hrefForPage(page.next), 'data-review-next-commits': '' },
  }));
  return nav;
}

export function createReviewCommitsView(router, hrefForPage, hrefForCommit) {
  const panel = el('section', { className: 'review-commits', attributes: { 'aria-labelledby': 'review-commits-heading', tabindex: '-1' } });
  panel.append(el('h3', { id: 'review-commits-heading', text: 'Recorded commits' }));
  const body = el('div');
  panel.append(body);

  async function load(restoreFocus = false) {
    body.replaceChildren(el('p', { text: 'Loading recorded commits…', attributes: { role: 'status' } }));
    if (restoreFocus) panel.focus({ preventScroll: true });
    try {
      const page = await router.readReviewCommits();
      if (!panel.isConnected) return;
      if (page.total === undefined) {
        body.replaceChildren(el('p', { text: 'The full commit range exceeds the available graph limit.' }));
      } else if (page.total === 0) {
        body.replaceChildren(el('p', { text: 'No commits are unique to the recorded source.' }));
      } else {
        const count = el('p', { text: `${page.total} ${page.total === 1 ? 'commit' : 'commits'}` });
        body.replaceChildren(count, navigation(page, hrefForPage), commitList(page, hrefForCommit));
      }
    } catch (error) {
      if (!panel.isConnected) return;
      const issue = repositoryReadIssue(error);
      if (issue === 'review-commit-window-unavailable') {
        body.replaceChildren(el('p', { text: 'The recorded comparison has no commits on this page.' }),
          el('a', { text: 'First commits', attributes: { href: hrefForPage(1), 'data-review-first-commits': '' } }));
        return;
      }
      const retryable = issue === 'review-read-unavailable' || error?.problemInstance;
      const status = createStatusPanel({
        title: 'Recorded commits unavailable',
        message: retryable ? 'Try again to read the selected commit page.' : 'The exact commit page could not be read.',
        ...(retryable ? { actionLabel: 'Try again', onAction: () => load(true) } : {}),
      });
      if (retryable) status.setAttribute('data-review-commits-retry', '');
      body.replaceChildren(status);
      if (error?.problemInstance) body.append(createErrorReference(error.problemInstance, 'data-review-commits-reference'));
    }
  }
  load();
  return panel;
}
