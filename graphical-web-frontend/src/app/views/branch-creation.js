import { format } from '../route-codec.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

const STATUS = {
  created: 'Branch created.',
  conflict: 'The branch name is already in use. Choose a different name.',
  denied: 'Current repository access no longer allows branch creation.',
  invalid: 'Enter a valid Git branch name and an exact start point.',
  'start-unavailable': 'The start point could not resolve to a commit.',
  unconfirmed: 'Branch creation could not be confirmed. Check Branches before trying again.',
};

export function appendBranchCreationReceipt(view, state) {
  if (state.branchCreationStatus) appendViewChildren(view, createViewElement('p', {
    text: STATUS[state.branchCreationStatus],
    attributes: { role: 'status', tabindex: '-1', 'data-branch-creation-status': '' },
  }));
  if (state.createdBranch) {
    const { repositoryId, commitId } = state.createdBranch;
    view.append(createViewElement('a', { text: 'Open starting commit', attributes: {
      href: format({ kind: 'repository-revision-code', repositoryId, commitId }), 'data-created-branch-code': '',
    } }));
  }
}

export function createBranchEditor(main, branches, create, permittedNames) {
  const details = createViewElement('details', { className: 'branch-creation', attributes: { 'data-new-branch': '' } });
  const form = createViewElement('form', { className: 'branch-creation-form', attributes: {
    'aria-label': 'Create a Git branch', 'data-create-branch': '',
  } });
  const nameAttributes = { id: 'new-branch-name', name: 'name', required: '' };
  const name = permittedNames
    ? createViewElement('select', { attributes: nameAttributes })
    : createViewElement('input', { attributes: {
      ...nameAttributes, maxlength: '255', autocomplete: 'off', spellcheck: 'false',
    } });
  if (permittedNames) {
    const existing = new Set(branches.map(branch => branch.ref));
    existing.add(main.fullRefName);
    name.append(createViewElement('option', { text: 'Select a branch name', attributes: { value: '' } }));
    for (const candidate of permittedNames) {
      name.append(createViewElement('option', { text: candidate, attributes: {
        value: candidate, ...(existing.has('refs/heads/' + candidate) ? { disabled: '' } : {}),
      } }));
    }
  }
  const start = createViewElement('input', { attributes: {
    id: 'new-branch-start', name: 'startPoint', required: '', maxlength: '1024', autocomplete: 'off', spellcheck: 'false',
    list: 'new-branch-starts', value: main.fullCommitOid ? main.fullRefName : '',
    'aria-describedby': 'new-branch-help',
  } });
  const suggestions = createViewElement('datalist', { attributes: { id: 'new-branch-starts' } });
  for (const ref of new Set([...(main.fullCommitOid ? [main.fullRefName] : []), ...branches.map(branch => branch.ref)])) {
    suggestions.append(createViewElement('option', { attributes: { value: ref } }));
  }
  const submit = createViewElement('button', { text: 'Create branch', attributes: { type: 'submit' } });
  const status = createViewElement('p', { attributes: { role: 'status' } });
  let writing = false;
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (writing) return;
    writing = true;
    submit.setAttribute('aria-disabled', 'true');
    form.setAttribute('aria-busy', 'true');
    status.textContent = 'Creating branch…';
    status.textContent = STATUS[await create({ name: name.value, startPoint: start.value })];
    writing = false;
    submit.removeAttribute('aria-disabled');
    form.removeAttribute('aria-busy');
  });
  appendViewChildren(form,
    appendViewChildren(createViewElement('label', { text: 'Branch name', attributes: { for: 'new-branch-name' } }), name),
    appendViewChildren(createViewElement('label', { text: 'Start point', attributes: { for: 'new-branch-start' } }), start),
    submit, suggestions, createViewElement('small', {
      text: 'Use a full branch or tag ref, a 40-character Git ID, or HEAD.', attributes: { id: 'new-branch-help' },
    }), status);
  return appendViewChildren(details, createViewElement('summary', { text: 'New branch' }), form);
}
