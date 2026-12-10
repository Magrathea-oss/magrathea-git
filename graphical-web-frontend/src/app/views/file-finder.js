import { format } from '../route-codec.js';
import { supportsCodeSearchWholeWord, supportsSearchPath } from '../hal-client.js';
import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createErrorReference, createStatusPanel, createViewElement as element, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

export function createFileFinderView(state, router) {
  const route = state.route;
  const { repositoryId, commitId, path, page, ...rest } = route;
  const code = route.kind === 'repository-code-search';
  const target = code ? 'code-search' : 'file-search';
  const key = code ? 'codeSearch' : 'fileSearch';
  const heading = code ? 'Search code' : 'Go to file';
  const titleId = target + '-title';
  const termId = target + '-term';
  const unavailable = code ? 'Code search unavailable.' : 'File search unavailable.';
  const section = element('section', { className: code ? 'repository-section code-search' : 'repository-section file-finder',
    attributes: { 'aria-labelledby': titleId } });
  const back = format({ kind: 'repository-revision-code', repositoryId, commitId });
  appendViewChildren(section, element('a', { text: 'Back to Code', attributes: { href: back } }),
    element('h2', { text: heading, attributes: { id: titleId } }));
  if (!state.code?.[key] || (code && (!state.code.fileBrowse || !state.code.fileRaw))
      || (path !== undefined && !supportsSearchPath(state.code[key]))) {
    section.append(element('p', { text: unavailable, attributes: { role: 'status' } }));
    return section;
  }
  const entireRepository = { repositoryId, commitId, ...rest };
  const selection = path === undefined ? entireRepository : { ...entireRepository, path };
  if (path !== undefined) {
    appendViewChildren(section, element('p', { className: 'code-search-preview', text: `Searching ${path}` }),
      element('a', { text: 'Search entire repository', attributes: { href: format(entireRepository) } }));
  }

  const form = element('form', { className: 'file-search-form', attributes: { role: 'search' } });
  const label = element('label', { text: code ? 'Exact text (case-sensitive)' : 'Filename or path', attributes: { for: termId } });
  const input = element('input', { attributes: { id: termId, type: 'search', name: 'q', required: '', value: route.term ?? '' } });
  const submit = element('button', { className: 'button button--secondary', text: 'Search', attributes: { type: 'submit' } });
  appendViewChildren(form, label, input, submit);
  let wholeWord;
  if (code && supportsCodeSearchWholeWord(state.code.codeSearch)) {
    wholeWord = element('input', { attributes: { type: 'checkbox', id: 'code-search-whole-word',
      ...(route.match === 'whole-word' ? { checked: '' } : {}) } });
    const option = element('label', { className: 'file-search-option' });
    appendViewChildren(form, appendViewChildren(option, wholeWord, element('span', { text: 'Whole word' })));
  }
  section.append(form);
  const search = state[key];
  const result = search?.result;
  const reference = search?.failureReference;
  let message;
  if (search?.loading) message = code ? 'Searching code…' : 'Searching files…';
  else if (search?.issue === 'access-denied') message = code
    ? 'You do not have read access to search code in this repository.' : 'You do not have read access to search files in this repository.';
  else if (search?.issue === 'missing') message = 'The selected commit is unavailable.';
  else if (search?.issue === 'file-search-page-unavailable') message = 'This page is unavailable for the selected filename search.';
  else if (reference) message = ERROR_REFERENCE_GUIDANCE;
  else if (search?.offline) message = repositoryReadMessage(search.issue, 'file') ?? unavailable;
  else if (result?.status === 'WORK_LIMIT') message = code
    ? 'The search reached its Git work limit. Some matching lines may be missing.'
    : 'The search reached its Git work limit. Some paths may be missing.';
  else if (result && page > 1) message = `Matches ${(page - 1) * 50 + 1}–${(page - 1) * 50 + result.matches.length}.`;
  else if (result?.status === 'MORE_MATCHES') message = result.nextPage
    ? 'Showing 50 matches.' : 'Showing 50 matches. Refine the search to narrow the results.';
  else if (result) {
    const unit = code ? 'lines' : 'files';
    message = result.matches.length === 0 ? `No matching ${unit}.` : `${result.matches.length} matching ${unit}.`;
  }
  const retryable = canRetryRepositoryRead(search?.issue, reference) && typeof router?.retryRepositoryRead === 'function';
  if (retryable || reference) {
    const panel = createStatusPanel({
      tone: 'danger', title: unavailable.slice(0, -1), message, role: reference ? 'alert' : 'status',
      actionLabel: retryable ? 'Try again' : undefined,
      onAction: () => { void router.retryRepositoryRead(target, state.routeHref); },
    });
    if (retryable) panel.setAttribute(`data-${target}-retry`, '');
    appendViewChildren(section, panel, reference ? createErrorReference(reference, `data-${target}-error-reference`) : null);
  } else if (message) {
    section.append(element('p', { text: message, attributes: { role: 'status' } }));
  }
  if (search?.issue === 'file-search-page-unavailable' && page > 1) {
    appendViewChildren(section, element('a', { text: 'First page', attributes: { href: format(selection) } }));
  }
  if (result?.previousPage || result?.nextPage) {
    const pages = element('nav', { className: 'file-actions', attributes: { 'aria-label': 'Filename search pages' } });
    for (const [number, direction, label] of [
      [result.previousPage, 'previous', 'Previous matches'], [result.nextPage, 'next', 'Next matches'],
    ]) {
      if (number === undefined) continue;
      const href = format(number === 1 ? selection : { ...selection, page: number });
      appendViewChildren(pages, element('a', { text: label, attributes: { href, 'data-file-search-page': direction } }));
    }
    appendViewChildren(section, pages);
  }

  const links = [];
  if (result?.matches.length) {
    const list = element('ul', { className: 'file-search-results', attributes: { 'aria-label': code ? 'Matching lines' : 'Matching files' } });
    for (const { path, href, label, line, preview } of result.matches) {
      const link = element('a', { attributes: { href, [`data-${target}-result`]: '' } });
      appendViewChildren(link, element('span', { text: code ? `${path}:${line}` : path }),
        label ? element('small', { className: 'file-search-kind', text: label }) : null,
        code ? element('code', { className: 'code-search-preview', text: preview }) : null);
      const item = element('li');
      item.append(link);
      list.append(item);
      links.push(link);
    }
    section.append(list);
  }

  form.addEventListener('submit', event => {
    event.preventDefault();
    const term = code ? input.value : input.value.trim();
    const { match, ...ordinary } = selection;
    let destination;
    try { destination = format({ ...ordinary, term, ...(wholeWord?.checked ? { match: 'whole-word' } : {}) }); }
    catch {
      input.setCustomValidity(code ? 'Enter text of up to 128 characters.' : 'Enter a filename or path of up to 128 characters.');
      input.reportValidity();
      return;
    }
    if (destination === window.location.hash) window.location.reload();
    else window.location.hash = destination;
  });
  input.addEventListener('input', () => input.setCustomValidity(''));
  section.addEventListener('keydown', event => {
    if (event.ctrlKey || event.altKey || event.shiftKey || event.metaKey || event.isComposing) return;
    const index = links.indexOf(event.target);
    if (event.key === 'Escape') {
      event.preventDefault();
      window.location.hash = back;
    } else if (event.key === 'ArrowDown' && (event.target === input || index >= 0) && links[index + 1]) {
      event.preventDefault();
      links[index + 1].focus();
    } else if (event.key === 'ArrowUp' && index >= 0) {
      event.preventDefault();
      (links[index - 1] ?? input).focus();
    }
  });
  return section;
}
