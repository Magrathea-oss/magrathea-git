import { appendViewChildren, createViewElement } from './shell-components.js';

const STATUS = {
  deleted: 'Branch deleted.',
  conflict: 'The branch or default changed, or Git is busy. Check the current selection.',
  'not-integrated': 'Git could not prove integration into the current default.',
  denied: 'Current repository access no longer allows branch deletion.',
  invalid: 'The branch selection is invalid. Refresh Branches.',
  unconfirmed: 'Branch deletion could not be confirmed. Check Branches before trying again.',
};

export function branchDeletionStatus(outcome) {
  return createViewElement('p', {
    text: STATUS[outcome],
    attributes: { role: 'status', tabindex: '-1', 'data-branch-deletion-status': '' },
  });
}

export function createBranchDeletion(branch, main, remove) {
  const controls = createViewElement('div', { className: 'branch-deletion-controls' });
  const begin = createViewElement('button', {
    text: 'Delete branch', attributes: { type: 'button', 'data-delete-branch': '', 'aria-label': 'Delete branch ' + branch.label },
  });
  begin.addEventListener('click', () => {
    const confirmation = createViewElement('div', { attributes: {
      'data-branch-delete-confirmation': '', role: 'group', 'aria-label': 'Confirm deletion of branch ' + branch.label,
    } });
    const cancel = createViewElement('button', { text: 'Cancel', attributes: { type: 'button', 'data-cancel-branch-delete': '' } });
    const submit = createViewElement('button', { text: 'Confirm delete', attributes: { type: 'button', 'data-confirm-branch-delete': '' } });
    const feedback = createViewElement('p', { attributes: { role: 'status' } });
    let pending = false;
    const dismiss = () => {
      if (pending) return;
      controls.replaceChildren(begin);
      begin.focus();
    };
    cancel.addEventListener('click', dismiss);
    confirmation.addEventListener('keydown', event => {
      if (event.key === 'Escape' && !pending) {
        event.preventDefault();
        dismiss();
      }
    });
    submit.addEventListener('click', async () => {
      if (pending) return;
      pending = true;
      confirmation.setAttribute('aria-busy', 'true');
      submit.setAttribute('aria-disabled', 'true');
      cancel.setAttribute('aria-disabled', 'true');
      feedback.textContent = 'Deleting branch…';
      const outcome = await remove({
        ref: branch.ref, expectedObjectId: branch.commitId,
        defaultRef: main.fullRefName, expectedDefaultObjectId: main.fullCommitOid,
      });
      feedback.textContent = STATUS[outcome];
      cancel.removeAttribute('aria-disabled');
      submit.removeAttribute('aria-disabled');
      confirmation.removeAttribute('aria-busy');
      pending = false;
    });
    appendViewChildren(confirmation,
      appendViewChildren(createViewElement('p', { text: 'Delete branch ' }),
        createViewElement('strong', { text: branch.label }), ' at ', createViewElement('code', { text: branch.commitId }), '?'),
      appendViewChildren(createViewElement('p', { text: 'Merged into ' }),
        createViewElement('strong', { text: main.shortName }), ' at ', createViewElement('code', { text: main.fullCommitOid })),
      cancel, submit, feedback);
    controls.replaceChildren(confirmation);
    cancel.focus();
  });
  return appendViewChildren(controls, begin);
}
