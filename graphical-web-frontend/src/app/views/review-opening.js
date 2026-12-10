import { repositoryRevisions } from '../repository-revisions.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

export function createReviewOpeningForm(state, router) {
  const panel = createViewElement('details', { className: 'review-opening' });
  const toggle = createViewElement('summary', { text: 'New pull request', attributes: { 'data-new-review': '' } });
  const form = createViewElement('form', { className: 'review-opening-form' });
  const branches = createViewElement('datalist', { attributes: { id: 'review-branch-choices' } });
  function input(name, label) {
    const id = 'new-review-' + name;
    const field = createViewElement('input', { attributes: {
      id, name, required: '', ...(name === 'title' ? {} : { list: 'review-branch-choices', spellcheck: 'false' }),
    } });
    appendViewChildren(form, createViewElement('label', { text: label, attributes: { for: id } }), field);
    return field;
  }
  const base = input('target', 'Base branch');
  const head = input('source', 'Compare branch');
  const title = input('title', 'Title');
  const description = createViewElement('textarea', { attributes: {
    id: 'new-review-description', name: 'description', maxlength: 4096, rows: 4,
  } });
  appendViewChildren(form, createViewElement('label', { text: 'Description (optional)', attributes: { for: 'new-review-description' } }), description);
  let choicesLoaded = false;
  let baseEdited = false;
  base.addEventListener('input', () => { baseEdited = true; });
  panel.addEventListener('toggle', async () => {
    if (!panel.open || choicesLoaded) return;
    try {
      const snapshot = await router.reviewBranchChoices();
      const group = repositoryRevisions(state.representation, { representation: snapshot })?.find(item => item.name === 'branches');
      if (!group || choicesLoaded) return;
      choicesLoaded = true;
      for (const item of group.options) {
        appendViewChildren(branches, createViewElement('option', { attributes: { value: item.label } }));
      }
      const defaultRef = snapshot.defaultBranch?.fullRefName;
      if (!baseEdited && !base.value && defaultRef?.startsWith('refs/heads/')) base.value = defaultRef.slice(11);
    } catch { /* Branch names can still be entered when suggestions are unavailable. */ }
  });
  const button = createViewElement('button', { text: 'Create pull request', attributes: { type: 'submit', 'data-submit-review': '' } });
  const status = createViewElement('p', { attributes: { role: 'status' } });
  appendViewChildren(form, branches, button, status);
  const fields = [base, head, title, description];
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (button.disabled) return;
    const exact = field => field.value.startsWith('refs/') ? field.value : 'refs/heads/' + field.value;
    if (exact(base) === exact(head) || !title.value.trim()) {
      status.textContent = 'Choose two different local branches and enter a title.';
      return;
    }
    button.disabled = true;
    for (const field of fields) field.readOnly = true;
    status.textContent = 'Opening pull request…';
    try {
      await router.createPullRequest({ sourceRef: exact(head), targetRef: exact(base), title: title.value, description: description.value });
    } catch (error) {
      for (const field of fields) field.readOnly = false;
      button.disabled = false;
      if (error?.status === 403 || error?.status === 404) status.textContent = 'Access to open this review is unavailable.';
      else if (error?.status === 400 || error?.status === 422) status.textContent = 'Check the title, description and two existing local branches.';
      else if (error?.status === 409) status.textContent = 'The earlier request used different review details.';
      else status.textContent = 'Opening could not be confirmed. Retry with the same details.';
    }
  });
  appendViewChildren(panel, toggle, form);
  const draft = state.fileReviewDraft;
  if (draft?.source && draft?.target) {
    head.value = draft.source.slice('refs/heads/'.length);
    base.value = draft.target.slice('refs/heads/'.length);
    panel.open = true;
  }
  return panel;
}
