import { format } from '../route-codec.js';
import { createCommitAuthorsView } from './repository-commit-authors.js';
import { createLanguageSection } from './repository-languages.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

export function createRepositoryAnalyticsView(state, router, languageWidget) {
  const { repositoryId, commitId } = state.route;
  const code = commitId == null ? { kind: 'repository-code', repositoryId }
    : { kind: 'repository-revision-code', repositoryId, commitId };
  const page = createViewElement('section', {
    attributes: { 'data-repository-analytics': '', 'aria-labelledby': 'repository-analytics-title' },
  });
  const heading = createViewElement('header', { className: 'repository-section analytics-heading' });
  appendViewChildren(heading, createViewElement('a', { text: 'Back to Code', attributes: { href: format(code) } }),
    createViewElement('h2', { text: 'Analytics', attributes: { id: 'repository-analytics-title' } }));

  const panels = createViewElement('div', { className: 'repository-analytics-panels' });
  appendViewChildren(panels, createLanguageSection(languageWidget, state, router, { expanded: true }),
    createCommitAuthorsView(state, router, { embedded: true }));
  return appendViewChildren(page, heading, panels);
}

export function refreshRepositoryAnalyticsPanels(page, state, previous, router, languageWidget) {
  if (state.languages !== previous.languages) {
    replacePanel(page, 'languages', createLanguageSection(languageWidget, state, router, { expanded: true }));
  }
  if (state.commitAuthors !== previous.commitAuthors) {
    replacePanel(page, 'commit-authors', createCommitAuthorsView(state, router, { embedded: true }));
  }
}

function replacePanel(page, name, replacement) {
  const panel = page.querySelector(`[data-repository-read-panel="${name}"]`);
  const restoreFocus = panel.contains(page.ownerDocument.activeElement);
  panel.replaceWith(replacement);
  if (restoreFocus) replacement.focus({ preventScroll: true });
}
