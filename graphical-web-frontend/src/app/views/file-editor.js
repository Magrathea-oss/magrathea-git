import { fileUploadOperation, hasFileDestinationPath, MAX_BATCH_FILES, MAX_UPLOAD_BYTES, newFileOperation } from '../repository-file-edit.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

const messages = {
  conflict: 'The default branch changed. Your draft is still here.',
  'branch-conflict': 'The selected branch changed. Your draft is still here.',
  'branch-occupied': 'That branch name is already in use. Your draft is still here.',
  occupied: 'A file or directory already occupies that path. Your draft is still here.',
  'no-change': 'The file content has not changed.',
  invalid: 'Check the path, content, and commit message. Your draft is still here.',
  'too-large': 'Choose a file up to 1 MiB. Your draft is still here.',
  denied: 'Current repository access does not permit this change. Your draft is still here.',
  unconfirmed: 'The commit could not be confirmed. Check the current branch before retrying.',
};

const labels = {
  'initialize-upload': { summary: 'Upload first file', submit: 'Commit first upload' },
  upload: { summary: 'Upload file', submit: 'Commit upload' },
  replace: { summary: 'Replace file', submit: 'Commit replacement' },
  initialize: { summary: 'Create first commit', submit: 'Commit first file' },
  create: { summary: 'New file', submit: 'Commit new file' },
  edit: { summary: 'Edit file', submit: 'Commit changes' },
  move: { summary: 'Move file', submit: 'Commit move' },
  copy: { summary: 'Copy file', submit: 'Commit copy' },
  delete: { summary: 'Delete file', submit: 'Commit deletion' },
};

function labelled(text, control) {
  return appendViewChildren(createViewElement('label', { text }), control);
}

function branchNameControl(options) {
  if (options == null) return createViewElement('input', {
    attributes: { name: 'newBranch', type: 'text', maxlength: '255', spellcheck: 'false' },
  });
  const select = createViewElement('select', { attributes: { name: 'newBranch' } });
  appendViewChildren(select, createViewElement('option', { text: 'Choose a branch', attributes: { value: '' } }));
  for (const name of options) appendViewChildren(select, createViewElement('option', { text: name, attributes: { value: name } }));
  return select;
}

export function createFileEditor(selection, router) {
  if (!selection || typeof router.saveFileChange !== 'function') return null;
  const { operation } = selection;
  const creating = newFileOperation(operation);
  const uploading = fileUploadOperation(operation);
  const fromRoot = operation === 'initialize' || operation === 'initialize-upload';
  const deleting = operation === 'delete';
  const hasTargetPath = hasFileDestinationPath(operation);
  const multiple = Boolean(selection.batchHref);
  const { summary, submit } = labels[operation];
  const details = createViewElement('details', { className: 'file-editor', attributes: { ['data-' + operation + '-file']: '' } });
  const toggle = createViewElement('summary', { text: summary });
  const form = createViewElement('form', { attributes: { ['data-file-' + operation + '-form']: '' } });
  const path = (creating || hasTargetPath) ? createViewElement('input', { attributes: { name: 'path', type: 'text',
    required: '', maxlength: '4096', autocomplete: 'off', spellcheck: 'false' } }) : null;
  const content = deleting || uploading || hasTargetPath ? null : createViewElement('textarea', {
    attributes: { name: 'content', rows: '12', spellcheck: 'false', wrap: 'off' },
  });
  const file = uploading ? createViewElement('input', { attributes: { name: 'file', type: 'file', required: '',
    ...(multiple ? { multiple: '' } : {}) } }) : null;
  const message = createViewElement('input', { attributes: { name: 'message', type: 'text', required: '', maxlength: '512' } });
  const destination = selection.branches ? createViewElement('select', { attributes: { name: 'destination' } }) : null;
  const mayCreateBranch = destination && (selection.newBranchNames == null || selection.newBranchNames.length > 0);
  const newBranch = mayCreateBranch ? branchNameControl(selection.newBranchNames) : null;
  const branchName = newBranch ? labelled('New branch name', newBranch) : null;
  const basis = branchName ? createViewElement('p', { className: 'file-revision', text: 'Start from ' + selection.branch }) : null;
  if (destination) {
    for (const ref of selection.branches) {
      const label = ref === selection.defaultBranch ? ref + ' (default)' : ref;
      appendViewChildren(destination, createViewElement('option', { text: label, attributes: { value: ref } }));
    }
    if (mayCreateBranch) {
      appendViewChildren(destination, createViewElement('option', { text: 'Create a new branch', attributes: { value: 'new' } }));
    }
    destination.value = selection.branches.includes(selection.branch) ? selection.branch : selection.branches[0] ?? 'new';
    const refreshNewBranch = () => {
      if (!newBranch) return;
      const creatingBranch = destination.value === 'new';
      branchName.hidden = !creatingBranch;
      basis.hidden = !creatingBranch;
      newBranch.disabled = !creatingBranch;
      newBranch.required = creatingBranch;
    };
    destination.addEventListener('change', refreshNewBranch);
    refreshNewBranch();
  }
  const commit = createViewElement('button', { text: submit, attributes: { type: 'submit' } });
  const cancel = deleting ? createViewElement('button', { text: 'Cancel', attributes: { type: 'button', 'data-cancel-file-delete': '' } }) : null;
  const status = createViewElement('p', { attributes: { role: 'status', 'aria-atomic': 'true' } });
  if (content) content.value = selection.content;
  if (cancel) cancel.addEventListener('click', () => {
    details.open = false;
    message.value = '';
    status.textContent = '';
    toggle.focus();
  });
  const controls = createViewElement('div', { className: 'file-editor-actions' });
  appendViewChildren(controls, cancel, commit);
  const sourceAction = { delete: 'Remove', replace: 'Replace', move: 'Move', copy: 'Copy' }[operation];
  const pathLabel = hasTargetPath ? 'Destination path from repository root'
    : fromRoot ? 'File path' : 'File path relative to this directory';
  const pathField = path ? labelled(pathLabel, path) : null;
  if (file && path) file.addEventListener('change', () => {
    const batch = multiple && file.files?.length > 1;
    pathField.hidden = batch;
    path.disabled = batch;
    path.required = !batch;
    if (!batch && !path.value && file.files?.[0]) path.value = file.files[0].name;
  });
  appendViewChildren(form,
    destination ? labelled('Commit destination', destination)
      : createViewElement('p', { className: 'file-revision', text: 'Commit to ' + selection.branch }),
    branchName, basis,
    sourceAction ? createViewElement('p', {
      className: 'file-revision', text: sourceAction + ' ' + selection.path,
    }) : null,
    file ? labelled(multiple ? `Local files (up to ${MAX_BATCH_FILES}, 1 MiB combined)` : 'Local file (up to 1 MiB)', file) : null,
    pathField,
    content ? labelled('File content', content) : null,
    labelled('Commit message', message), controls, status);
  appendViewChildren(details, toggle, form);

  function setPending(pending) {
    commit.disabled = pending;
    if (cancel) cancel.disabled = pending;
    if (file) file.disabled = pending;
    if (destination) destination.disabled = pending;
    if (newBranch) newBranch.disabled = pending || destination.value !== 'new';
    for (const control of [path, content, message]) {
      if (control) control.readOnly = pending;
    }
    if (pending) form.setAttribute('aria-busy', 'true');
    else form.removeAttribute('aria-busy');
  }
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (commit.disabled) return;
    const files = Array.from(file?.files ?? []);
    const batch = multiple && files.length > 1;
    const sizeMessage = batch ? 'Choose files totaling up to 1 MiB. Your draft is still here.' : messages['too-large'];
    if (files.length > MAX_BATCH_FILES) {
      status.textContent = `Choose up to ${MAX_BATCH_FILES} files. Your draft is still here.`;
      return;
    }
    if (uploading && (!files.length || files.reduce((bytes, item) => bytes + item.size, 0) > MAX_UPLOAD_BYTES)) {
      status.textContent = files.length ? sizeMessage : messages.invalid;
      return;
    }
    setPending(true);
    status.textContent = 'Committing changes…';
    try {
      const outcome = await router.saveFileChange(selection, {
        path: path?.value, content: content?.value, blob: files[0], files: batch ? files : undefined, message: message.value,
        destination: destination?.value, newBranch: newBranch?.value,
      });
      if (outcome !== 'saved') status.textContent = outcome === 'too-large' ? sizeMessage : messages[outcome] ?? messages.unconfirmed;
    } catch {
      status.textContent = messages.unconfirmed;
    } finally {
      setPending(false);
    }
  });
  return details;
}
