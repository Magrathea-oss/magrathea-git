import { format } from '../route-codec.js';
import { supportsAncestryPath, supportsCommitChangedObject, supportsCommitChangedText, supportsCommitPatchPattern, supportsCommitPath,
  supportsCommitRange, supportsCommitTraversal, supportsCommitType, supportsFullPathHistory } from '../hal-client.js';
import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createErrorReference, createLoadingStatus, createStatusPanel, createViewElement, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

function searchForm(route, router, template) {
  const form = createViewElement('form', { className: 'commit-search-form', attributes: { 'aria-label': 'Filter commits' } });
  const fields = {};
  const pathHistory = supportsFullPathHistory(template)
    ? createViewElement('select', { attributes: { name: 'pathHistory', id: 'commit-search-pathHistory' } }) : null;
  const ancestry = supportsAncestryPath(template)
    ? createViewElement('input', { attributes: { type: 'checkbox', id: 'commit-search-ancestryPath' } }) : null;
  const supportedFields = [['author', 'Author name', 'search'], ['message', 'Message contains', 'search'],
    ['since', 'From (UTC)', 'date'], ['until', 'Through (UTC)', 'date']];
  if (supportsCommitPath(template)) supportedFields.push(['path', 'File or directory path', 'search']);
  if (supportsCommitChangedText(template)) supportedFields.push(['changedText', 'Changed text (case-sensitive)', 'search']);
  if (supportsCommitPatchPattern(template)) supportedFields.push(['patchPattern', 'Changed lines (Git regex)', 'search']);
  if (supportsCommitChangedObject(template)) supportedFields.push(['changedObject', 'Changed object ID', 'search']);
  if (supportsCommitRange(template)) supportedFields.push(['excludeCommit', 'Exclude history through commit', 'search']);
  for (const [name, label, type] of supportedFields) {
    const id = 'commit-search-' + name;
    const objectField = name === 'changedObject' || name === 'excludeCommit';
    const input = createViewElement('input', { attributes: { name, type, value: route[name] ?? '', id,
      ...(objectField ? { pattern: '[0-9a-f]{40}', placeholder: 'Full Git object ID' } : {}) } });
    fields[name] = input;
    const field = createViewElement('div');
    appendViewChildren(field, createViewElement('label', { text: label, attributes: { for: id } }), input);
    appendViewChildren(form, field);
    if (name === 'path' && pathHistory) {
      appendViewChildren(pathHistory,
        createViewElement('option', { text: 'Simplified', attributes: { value: '' } }),
        createViewElement('option', { text: 'Full history', attributes: { value: 'full' } }));
      pathHistory.value = route.pathHistory ?? '';
      const updatePathHistory = () => {
        pathHistory.disabled = input.value === '';
        if (pathHistory.disabled) pathHistory.value = '';
      };
      input.addEventListener('input', updatePathHistory);
      updatePathHistory();
      const modeField = createViewElement('div');
      appendViewChildren(modeField, createViewElement('label', { text: 'Path history', attributes: { for: pathHistory.id } }), pathHistory);
      appendViewChildren(form, modeField);
    }
    if (name === 'excludeCommit' && ancestry) {
      ancestry.checked = route.ancestryPath === 'true';
      const updateAncestry = () => {
        ancestry.disabled = !/^[0-9a-f]{40}$/u.test(input.value);
        if (ancestry.disabled) ancestry.checked = false;
      };
      input.addEventListener('input', updateAncestry);
      updateAncestry();
      const label = createViewElement('label', { className: 'commit-search-ancestry' });
      appendViewChildren(label, ancestry, createViewElement('span', { text: 'Only descendants of this commit' }));
      appendViewChildren(field, label);
    }
  }
  const traversal = createViewElement('select', { attributes: { name: 'traversal', id: 'commit-search-traversal' } });
  if (supportsCommitTraversal(template)) {
    appendViewChildren(traversal,
      createViewElement('option', { text: 'All parents', attributes: { value: '' } }),
      createViewElement('option', { text: 'First parent', attributes: { value: 'first-parent' } }));
    traversal.value = route.traversal ?? '';
    const field = createViewElement('div');
    appendViewChildren(field, createViewElement('label', { text: 'History traversal', attributes: { for: 'commit-search-traversal' } }), traversal);
    appendViewChildren(form, field);
  }
  const commitType = createViewElement('select', { attributes: { name: 'commitType', id: 'commit-search-commitType' } });
  if (supportsCommitType(template)) {
    appendViewChildren(commitType,
      createViewElement('option', { text: 'All commits', attributes: { value: '' } }),
      createViewElement('option', { text: 'Merge commits', attributes: { value: 'merges' } }),
      createViewElement('option', { text: 'Non-merge commits', attributes: { value: 'no-merges' } }));
    commitType.value = route.commitType ?? '';
    const field = createViewElement('div');
    appendViewChildren(field, createViewElement('label', { text: 'Commit type', attributes: { for: 'commit-search-commitType' } }), commitType);
    appendViewChildren(form, field);
  }
  const clear = () => Object.values(fields).forEach(input => input.setCustomValidity(''));
  form.addEventListener('input', clear);
  form.addEventListener('submit', event => {
    event.preventDefault();
    clear();
    const query = { kind: route.kind, repositoryId: route.repositoryId, commitId: route.commitId };
    for (const [name, input] of Object.entries(fields)) {
      if (name === 'path') {
        if (input.value !== '') query.path = input.value;
        continue;
      }
      const changeFilter = name === 'changedText' || name === 'patchPattern';
      if (!(changeFilter ? input.value : input.value.trim())) continue;
      if ([...input.value].length > 128 || /[\u0000-\u001f\u007f-\u009f]/u.test(input.value)) {
        input.setCustomValidity('Use up to 128 characters of plain text.');
        input.reportValidity();
        return;
      }
      query[name] = input.value;
    }
    const changeFilters = ['changedText', 'patchPattern', 'changedObject'].filter(name => query[name] !== undefined);
    if (changeFilters.length > 1) {
      const field = fields[changeFilters.at(-1)];
      field.setCustomValidity('Choose a single change filter.');
      field.reportValidity();
      return;
    }
    if (query.since && query.until && query.since > query.until) {
      fields.until.setCustomValidity('Choose an end date on or after the start date.');
      fields.until.reportValidity();
      return;
    }
    if (traversal.value) query.traversal = traversal.value;
    if (commitType.value) query.commitType = commitType.value;
    if (query.excludeCommit && ancestry?.checked) query.ancestryPath = 'true';
    if (query.path) {
      if (pathHistory?.value) query.pathHistory = pathHistory.value;
      try {
        format(query);
      } catch {
        fields.path.setCustomValidity('Enter a repository-relative file or directory path.');
        fields.path.reportValidity();
        return;
      }
    }
    void router.goCommitSearch(query);
  });
  appendViewChildren(form, createViewElement('button', { text: 'Apply filters', attributes: { type: 'submit', 'data-search-submit': '' } }));
  return form;
}

function searchFailure(state, router) {
  const { issue, failureReference } = state.commitSearch;
  let message = failureReference ? ERROR_REFERENCE_GUIDANCE
    : repositoryReadMessage(issue, 'commit') ?? 'The selected history could not be loaded.';
  if (issue === 'access-denied') message = 'You do not have read access to search this commit history.';
  if (issue === 'missing') message = state.route?.excludeCommit
    ? 'The selected tip or excluded commit is unavailable.'
    : 'The selected commit is unavailable.';
  if (issue === 'invalid-change-pattern') message = 'The changed-lines pattern is not a valid Git regular expression.';
  const canRetry = canRetryRepositoryRead(issue, failureReference) && typeof router?.retryRepositoryRead === 'function';
  const panel = createStatusPanel({
    tone: 'danger', title: 'Commit search unavailable', message, role: 'alert',
    actionLabel: canRetry ? 'Try again' : undefined,
    onAction: async () => {
      const document = panel.ownerDocument;
      const restoreFocus = panel.contains(document.activeElement);
      const current = await router.retryRepositoryRead('commit-search', state.routeHref);
      if (current && restoreFocus && document.activeElement === document.body) {
        const section = document.querySelector('.commit-search');
        (section?.querySelector('[data-search-commit], [data-commit-search-retry] button') ?? section)?.focus();
      }
    },
  });
  if (canRetry) panel.setAttribute('data-commit-search-retry', '');
  return [panel, failureReference ? createErrorReference(failureReference, 'data-commit-search-error-reference') : null];
}

export function createCommitSearchView(state, router) {
  const route = state.route;
  const section = createViewElement('section', { className: 'repository-section commit-search', attributes: {
    'aria-labelledby': 'commit-search-title', tabindex: '-1',
  } });
  appendViewChildren(section, createViewElement('h2', { text: 'Search history', attributes: { id: 'commit-search-title' } }),
    createViewElement('a', { text: 'Commits at ' + route.commitId.slice(0, 12), attributes: {
      href: format({ kind: 'repository-revision-commits', repositoryId: route.repositoryId, commitId: route.commitId }),
    } }));
  const search = state.commitSearch;
  if (state.code?.commitSearch && search && (!search.loading || search.retrying)) {
    appendViewChildren(section, searchForm(route, router, state.code.commitSearch));
  }
  if (!search || search.loading) {
    appendViewChildren(section, createLoadingStatus('Matching commits'));
    return section;
  }
  const page = search.representation;
  if (!page) {
    appendViewChildren(section, searchFailure(state, router));
    return section;
  }
  const list = createViewElement('ol', { className: 'search-commits', attributes: { 'aria-label': 'Matching commits' } });
  for (const commit of page.commits) {
    const li = createViewElement('li');
    appendViewChildren(li, createViewElement('a', { text: commit.metadata?.title || commit.objectId.slice(0, 12), attributes: {
      'data-search-commit': commit.objectId, href: format({ kind: 'repository-commit', repositoryId: route.repositoryId, objectId: commit.objectId }),
    } }));
    if (commit.metadata) appendViewChildren(li, createViewElement('small', {
      text: [commit.metadata.author, commit.metadata.committedAt, commit.objectId.slice(0, 12)].join(' · '),
    }));
    appendViewChildren(list, li);
  }
  if (page.commits.length) appendViewChildren(section, list);
  else if (page.status === 'COMPLETE') appendViewChildren(section, createViewElement('p', {
    text: route.cursor ? 'No further matches.' : 'No matching commits.',
  }));
  else if (page.status === 'MORE') appendViewChildren(section, createViewElement('p', {
    text: 'No matches in this window. More commits are available to search.',
  }));
  if (page.status === 'LIMIT_REACHED') appendViewChildren(section, createViewElement('p', {
    text: 'Search reached the Git work limit. Older results may be unavailable.', attributes: { role: 'status' },
  }));
  const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Search pages' } });
  if (route.cursor) {
    const { cursor, ...first } = route;
    appendViewChildren(nav, createViewElement('a', { text: 'First page', attributes: { href: format(first) } }));
  }
  if (page.nextCursor) appendViewChildren(nav, createViewElement('a', { text: 'Next commits',
    attributes: { 'data-search-next': '', href: format({ ...route, cursor: page.nextCursor }) } }));
  if (nav.children.length) appendViewChildren(section, nav);
  return section;
}

export function createBranchFeedControl(template, branches, selectedRef) {
  const suffix = '{?ref}';
  if (!branches.length || !template.endsWith(suffix)) return null;
  let endpoint;
  try {
    endpoint = new URL(template.slice(0, -suffix.length), window.location.origin);
    if (endpoint.origin !== window.location.origin || endpoint.username || endpoint.password || endpoint.search || endpoint.hash) return null;
  } catch { return null; }
  const field = createViewElement('div', { className: 'branch-feed-control' });
  const select = createViewElement('select', { attributes: { id: 'feed-branch', 'data-feed-branch': '' } });
  appendViewChildren(select, createViewElement('option', { text: 'Choose a branch', attributes: { value: '' } }));
  for (const branch of branches) appendViewChildren(select, createViewElement('option', { text: branch.label, attributes: { value: branch.ref } }));
  const link = createViewElement('a', { text: 'Open RSS feed', attributes: { 'data-feed-link': '', hidden: '' } });
  function updateLink() {
    if (!branches.some(branch => branch.ref === select.value)) {
      link.removeAttribute('href');
      link.hidden = true;
      return;
    }
    const target = new URL(endpoint);
    target.searchParams.set('ref', select.value);
    link.setAttribute('href', target.href);
    link.hidden = false;
  }
  select.addEventListener('change', updateLink);
  if (selectedRef && branches.some(branch => branch.ref === selectedRef)) {
    select.value = selectedRef;
    updateLink();
  }
  appendViewChildren(field, createViewElement('label', { text: 'Branch feed', attributes: { for: 'feed-branch' } }), select, link);
  return field;
}
