import { defaultBranchChangeResource } from '../repository-branch-creation.js';
import { repositoryRevisions } from '../repository-revisions.js';
import { format } from '../route-codec.js';
import { appendRefInventoryStatus } from './ref-inventory-status.js';
import { createSettingsBranchRules } from './settings-branch-rules.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

const RESULT = {
  updated: 'Default branch updated.',
  conflict: 'The branch selection changed or Git is busy. Review the current branches.',
  denied: 'Current access does not allow changing the default branch.',
  invalid: 'Choose a valid, different local branch name.',
  unconfirmed: 'The change could not be confirmed. Check the displayed default before retrying.',
};

function createBranchPicker(main, branches, router, { nameUnborn = false, secondary = false } = {}) {
  const form = createViewElement('form', { className: 'default-branch-picker',
    attributes: { [secondary ? 'data-unborn-default-settings' : 'data-default-branch-settings']: '' },
  });
  const field = {
    id: secondary ? 'unborn-default-name' : 'default-branch-selection', name: 'defaultBranch', required: '',
  };
  const input = nameUnborn
    ? createViewElement('input', { attributes: { ...field, maxlength: '255', autocomplete: 'off', spellcheck: 'false' } })
    : createViewElement('select', { attributes: field });
  const choices = new Map(branches.map(branch => [branch.ref, branch]));
  if (!nameUnborn) {
    input.append(createViewElement('option', { text: 'Select a branch', attributes: { value: '' } }));
    for (const branch of choices.values()) {
      input.append(createViewElement('option', { text: branch.label, attributes: { value: branch.ref } }));
    }
  }
  const review = createViewElement('button', { text: 'Review change', attributes: { type: 'submit', 'data-review-default-branch': '' } });
  const actions = createViewElement('div', { className: 'default-branch-actions' });
  actions.append(review);
  form.addEventListener('submit', event => {
    event.preventDefault();
    const target = nameUnborn
      ? { ref: 'refs/heads/' + input.value, label: input.value, commitId: null }
      : choices.get(input.value);
    if (!target || !actions.contains(review)) return;
    const confirmation = createViewElement('div', { attributes: {
      role: 'group', 'aria-label': 'Confirm default branch change', 'data-confirmation-default-branch': '',
    } });
    const cancel = createViewElement('button', { text: 'Cancel', attributes: { type: 'button', 'data-cancel-default-branch': '' } });
    const confirm = createViewElement('button', { text: 'Change default branch', attributes: { type: 'button', 'data-confirm-default-branch': '' } });
    const progress = createViewElement('p', { attributes: { role: 'status' } });
    let writing = false;
    function dismiss() {
      if (writing) return;
      input.disabled = false;
      actions.replaceChildren(review);
      review.focus();
    }
    cancel.addEventListener('click', dismiss);
    confirmation.addEventListener('keydown', event => {
      if (event.key === 'Escape' && !writing) {
        event.preventDefault();
        dismiss();
      }
    });
    confirm.addEventListener('click', async () => {
      if (writing) return;
      writing = true;
      confirmation.setAttribute('aria-busy', 'true');
      confirm.setAttribute('aria-disabled', 'true');
      cancel.setAttribute('aria-disabled', 'true');
      progress.textContent = 'Changing default branch…';
      const outcome = await router.changeDefaultBranch({
        currentRef: main.fullRefName, currentObjectId: main.fullCommitOid ?? null,
        targetRef: target.ref, targetObjectId: target.commitId,
      });
      progress.textContent = RESULT[outcome];
      confirmation.removeAttribute('aria-busy');
      confirm.removeAttribute('aria-disabled');
      cancel.removeAttribute('aria-disabled');
      writing = false;
    });
    input.disabled = true;
    appendViewChildren(confirmation,
      appendViewChildren(createViewElement('p', { text: 'Current default ' }),
        createViewElement('strong', { text: main.shortName }),
        ...(main.fullCommitOid == null ? [] : [' at ', createViewElement('code', { text: main.fullCommitOid })])),
      appendViewChildren(createViewElement('p', { text: 'New default ' }),
        createViewElement('strong', { text: target.label }),
        ...(target.commitId == null ? [] : [' at ', createViewElement('code', { text: target.commitId })])),
      cancel, confirm, progress);
    actions.replaceChildren(confirmation);
    cancel.focus();
  });
  return appendViewChildren(form,
    createViewElement('label', { text: 'New default branch', attributes: { for: field.id } }),
    input, actions);
}

export function createRepositorySettings(state, router) {
  const view = createViewElement('section', { className: 'branch-inventory default-branch-settings',
    attributes: { 'aria-labelledby': 'repository-settings-title' } });
  const inventory = state.branchInventory;
  const page = inventory?.representation;
  const query = inventory?.query ?? '';
  const [window] = repositoryRevisions(state.representation, inventory, query || undefined, 'branches') ?? [];
  const main = page?.defaultBranch;
  appendViewChildren(view, createViewElement('h2', { text: 'Settings', attributes: { id: 'repository-settings-title' } }),
    createViewElement('a', { text: 'Branches',
      attributes: { href: format({ kind: 'repository-branches', repositoryId: state.route.repositoryId }) } }),
    createViewElement('h3', { text: 'Default branch' }));
  if (state.defaultBranchStatus) appendViewChildren(view, createViewElement('p', {
    text: RESULT[state.defaultBranchStatus],
    attributes: { 'data-default-change-status': '', role: 'status', tabindex: '-1' },
  }));
  if (!window || typeof main?.shortName !== 'string' || main.fullRefName !== `refs/heads/${main.shortName}`
    || (main.fullCommitOid != null && (typeof main.fullCommitOid !== 'string' || !/^[0-9a-f]{40}$/u.test(main.fullCommitOid)))) {
    const message = state.loading || inventory?.loading ? 'Loading branches…' : 'Default branch unavailable.';
    appendRefInventoryStatus(view, 'branch', message, inventory, router);
    return view;
  }
  appendViewChildren(view, createViewElement('p', {
    text: main.fullCommitOid ? `Current default ${main.shortName}` : `Default branch ${main.shortName} has no commits.`,
    attributes: { 'data-current-default-branch': '' },
  }));
  const canChangeDefault = defaultBranchChangeResource(state) && typeof router.changeDefaultBranch === 'function';
  const hasRules = page.branchPolicy === 'profile-applied';
  if (!canChangeDefault && !hasRules) return appendViewChildren(view, createSettingsBranchRules(state, window, main));
  const unborn = main.fullCommitOid == null;
  if (canChangeDefault && unborn && !query && !window.options.length && !window.truncated && !page._links?.prev) {
    return appendViewChildren(view, createBranchPicker(main, [], router, { nameUnborn: true }));
  }

  const search = createViewElement('form', { attributes: { role: 'search', 'aria-label': 'Find a branch for Settings' } });
  const input = createViewElement('input', { attributes: {
    id: 'branch-inventory-term', type: 'search', maxlength: '256', value: query,
  } });
  search.addEventListener('submit', event => {
    event.preventDefault();
    void router.loadBranchInventory(input.value);
  });
  appendViewChildren(search, createViewElement('label', { text: 'Find a branch', attributes: { for: 'branch-inventory-term' } }),
    input, createViewElement('button', { text: 'Search', attributes: { type: 'submit', 'data-settings-branch-search': '' } }));
  appendViewChildren(view, search);
  const navigation = createViewElement('nav', { attributes: { 'aria-label': 'Branch pages' } });
  for (const [key, text] of [['prev', 'Previous'], ['next', 'Next']]) {
    if (!page._links?.[key]) continue;
    const button = createViewElement('button', { text, attributes: { type: 'button', 'data-branch-page': key } });
    button.addEventListener('click', () => { void router.loadBranchInventory(query, key); });
    navigation.append(button);
  }
  if (query || navigation.childElementCount) {
    appendRefInventoryStatus(view, 'branch', window.options.length ? `Page ${page.page}` : 'No matching branches.', inventory, router);
  }
  if (navigation.childElementCount) appendViewChildren(view, navigation);
  if (canChangeDefault) {
    const choices = window.options.filter(branch => branch.ref !== main.fullRefName);
    appendViewChildren(view, choices.length ? createBranchPicker(main, choices, router)
      : createViewElement('p', { text: 'No other branches in this window.' }));
    if (unborn) {
      appendViewChildren(view, appendViewChildren(createViewElement('details'),
        createViewElement('summary', { text: 'Set an unborn branch name' }),
        createBranchPicker(main, [], router, { nameUnborn: true, secondary: true })));
    }
  }
  return appendViewChildren(view, createSettingsBranchRules(state, window, main));
}
