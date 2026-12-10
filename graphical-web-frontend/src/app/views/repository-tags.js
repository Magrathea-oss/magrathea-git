import { annotatedTagResource, deleteTagResource, governedDeleteResource, governedTagNames, lightweightTagResource, tagAuditResource } from '../repository-tag-mutations.js';
import { archiveFormat } from '../file-download.js';
import { format } from '../route-codec.js';
import { repositoryRevisions, TAG_EXACT_OBJECT_TEMPLATE_SUFFIX, TAG_ORDER_TEMPLATE_SUFFIX, TAG_REACHABILITY_TEMPLATE_SUFFIX,
  tagInventoryTemplateSuffix } from '../repository-revisions.js';
import { appendViewChildren, createViewElement } from './shell-components.js';
import { appendRefInventoryStatus } from './ref-inventory-status.js';
import { createSourceArchiveActions } from './source-archive-actions.js';
import { createTagAuditPanel } from './repository-tag-audit.js';

export function createTagInventory(state, router) {
  const view = createViewElement('section', { className: 'tag-inventory', attributes: { 'aria-labelledby': 'tags-title' } });
  appendViewChildren(view, createViewElement('h2', { text: 'Tags', attributes: { id: 'tags-title' } }));

  const envelope = state.tagInventory;
  const page = envelope?.representation;
  if (state.code?.tags && typeof router.loadTagInventory === 'function') {
    const filter = createViewElement('form', { attributes: { role: 'search', 'aria-label': 'Tag inventory' } });
    const label = createViewElement('label', { text: 'Find a tag', attributes: { for: 'tag-inventory-term' } });
    const input = createViewElement('input', { attributes: { id: 'tag-inventory-term', type: 'search', maxlength: '256',
      value: envelope?.query ?? '' } });
    const suffix = tagInventoryTemplateSuffix(state.code.tags);
    const canFilterExactObject = suffix === TAG_EXACT_OBJECT_TEMPLATE_SUFFIX;
    const canFilterReachability = canFilterExactObject || suffix === TAG_REACHABILITY_TEMPLATE_SUFFIX;
    const canSort = canFilterReachability || suffix === TAG_ORDER_TEMPLATE_SUFFIX;
    const order = canSort ? appendViewChildren(createViewElement('select', { attributes: { id: 'tag-inventory-order' } }),
      createViewElement('option', { text: 'Name', attributes: { value: 'name' } }),
      createViewElement('option', { text: 'Version (descending)', attributes: { value: 'version-desc' } }),
      createViewElement('option', { text: 'Git date (newest first)', attributes: { value: 'date-desc' } })) : null;
    if (order) order.value = state.route.tagOrder ?? 'name';
    const orderLabel = order ? createViewElement('label', { text: 'Sort tags', attributes: { for: order.id } }) : null;
    const mergedId = 'tag-inventory-mergedInto';
    const mergedLabel = canFilterReachability
      ? createViewElement('label', { text: 'Merged into commit', attributes: { for: mergedId } }) : null;
    const merged = canFilterReachability ? createViewElement('input', { attributes: { id: mergedId, type: 'search',
      pattern: '[0-9a-f]{40}', placeholder: 'Full Git commit ID', value: state.route.mergedInto ?? '' } }) : null;
    const exactId = 'tag-inventory-pointsAt';
    const exactLabel = canFilterExactObject
      ? createViewElement('label', { text: 'Points at Git object', attributes: { for: exactId } }) : null;
    const exact = canFilterExactObject ? createViewElement('input', { attributes: { id: exactId, type: 'search',
      pattern: '[0-9a-f]{40}', placeholder: 'Full Git object ID', value: state.route.pointsAt ?? '' } }) : null;
    const submit = createViewElement('button', { text: 'Search', attributes: { type: 'submit' } });
    filter.addEventListener('submit', event => {
      event.preventDefault();
      void router.loadTagInventory(input.value, undefined, order?.value, merged?.value, exact?.value);
    });
    appendViewChildren(filter, label, input, orderLabel, order, mergedLabel, merged, exactLabel, exact, submit);
    appendViewChildren(view, filter);
  }

  if (state.tagCreationStatus) appendViewChildren(view, createViewElement('p', {
    text: TAG_STATUS[state.tagCreationStatus],
    attributes: { role: 'status', tabindex: '-1', 'data-tag-creation-status': '' },
  }));
  if (state.tagDeletionStatus) appendViewChildren(view, createViewElement('p', {
    text: DELETION_STATUS[state.tagDeletionStatus],
    attributes: { role: 'status', tabindex: '-1', 'data-tag-deletion-status': '' },
  }));
  if (state.createdTag) {
    const { repositoryId, commitId } = state.createdTag;
    appendViewChildren(view, createViewElement('a', { text: 'Open tagged commit', attributes: {
      'data-created-tag-code': '', href: format({ kind: 'repository-revision-code', repositoryId, commitId }),
    } }));
  }
  if (lightweightTagResource(state) && typeof router.createLightweightTag === 'function') {
    const editor = createViewElement('details', { className: 'tag-creation', attributes: { 'data-new-tag': '' } });
    appendViewChildren(view, appendViewChildren(editor,
      createViewElement('summary', { text: 'New tag' }), createTagForm(router,
        Boolean(annotatedTagResource(state) && typeof router.createAnnotatedTag === 'function'), governedTagNames(state))));
  }

  if (tagAuditResource(state) && typeof router.loadTagAudit === 'function') {
    appendViewChildren(view, createTagAuditPanel(router.loadTagAudit));
  }

  const [window] = repositoryRevisions(state.representation, envelope, envelope?.query || undefined, 'tags') ?? [];
  const capture = typeof page?.capturedAt === 'string' ? Date.parse(page.capturedAt) : NaN;
  const ready = window && Number.isInteger(page.page) && Number.isFinite(capture);
  let message = 'Tags unavailable.';
  if (state.loading || envelope?.loading) message = 'Loading tags…';
  else if (envelope?.issue === 'concurrent-change') message = 'Tags changed. Submit the search again for the current list.';
  else if (ready) {
    if (window.options.length) message = `Page ${page.page}`;
    else if (envelope.query || (page.pointsAt && page.mergedInto)) message = 'No matching tags.';
    else if (page.pointsAt) message = 'No tags point at this object.';
    else message = page.mergedInto ? 'No tags are reachable from this commit.' : 'No tags yet.';
  }
  appendRefInventoryStatus(view, 'tag', message, envelope, router);
  if (!ready) return view;
  if (page.tagPolicy === 'unavailable') appendViewChildren(view, createViewElement('p', {
    text: 'Tag rules unavailable.', attributes: { 'data-tag-policy-status': '' },
  }));
  if (!window.options.length) return view;

  appendViewChildren(view, createViewElement('time', {
    text: `Captured ${new Date(capture).toLocaleString()}`, attributes: { datetime: page.capturedAt },
  }));
  const pages = createViewElement('nav', { attributes: { 'aria-label': 'Tag pages' } });
  for (const [direction, label] of [['prev', 'Previous'], ['next', 'Next']]) {
    if (typeof page._links?.[direction]?.href !== 'string') continue;
    const button = createViewElement('button', {
      text: label, attributes: { type: 'button', 'data-tag-page': direction },
    });
    button.addEventListener('click', () => { void router.loadTagInventory(envelope.query, direction); });
    appendViewChildren(pages, button);
  }
  if (pages.childElementCount) appendViewChildren(view, pages);

  const list = createViewElement('ul', { className: 'tag-inventory-list' });
  const canDelete = deleteTagResource(state) && typeof router.deleteTag === 'function';
  const requiresPolicy = governedDeleteResource(state);
  for (const tag of window.options) {
    const mayDelete = canDelete && (!requiresPolicy || tag.governedDeleteAvailable && tag.directPush === 'permitted');
    appendViewChildren(list, createTagRow(tag, page.repositoryId, state.code, router, mayDelete));
  }
  appendViewChildren(view, list);
  return view;
}

const TAG_STATUS = {
  created: 'Lightweight tag created.',
  annotated: 'Annotated tag created.',
  denied: 'Current repository access no longer allows tag creation.',
  conflict: 'The ref name is already in use. Choose a different tag name.',
  invalid: 'Enter a valid Git tag name and a full commit ID.',
  'invalid-annotation': 'Enter a valid Git tag name, full commit ID and a message of up to 8 KiB without a signature.',
  'missing-commit': 'The selected object is not an available commit.',
  unconfirmed: 'Tag creation could not be confirmed. Check Tags before trying again.',
};

function createTagForm(router, canAnnotate, permittedNames) {
  const form = createViewElement('form', {
    className: 'tag-creation-form',
    attributes: { 'data-create-lightweight-tag': '', 'aria-label': canAnnotate ? 'Create a Git tag' : 'Create a lightweight tag' },
  });
  const name = permittedNames.length ? appendViewChildren(createViewElement('select', {
    attributes: { id: 'new-tag-name', name: 'name', required: '' },
  }), createViewElement('option', { text: 'Select a tag name', attributes: { value: '', disabled: '', selected: '' } }),
  ...permittedNames.map(value => createViewElement('option', { text: value, attributes: { value } })))
    : createViewElement('input', {
      attributes: { id: 'new-tag-name', name: 'name', required: '', maxlength: '255', autocomplete: 'off' },
    });
  const commit = createViewElement('input', {
    attributes: { id: 'new-tag-commit', name: 'commitId', required: '', maxlength: '40',
      pattern: '[0-9a-f]{40}', autocomplete: 'off', spellcheck: 'false' },
  });
  const submit = createViewElement('button', { text: 'Create lightweight tag', attributes: { type: 'submit' } });
  const status = createViewElement('p', { attributes: { role: 'status' } });
  const annotated = canAnnotate ? createViewElement('input', {
    attributes: { type: 'checkbox', id: 'new-tag-annotated', name: 'annotated', 'aria-controls': 'new-tag-annotation' },
  }) : null;
  const message = canAnnotate ? createViewElement('textarea', {
    attributes: { id: 'new-tag-message', name: 'message', rows: '4', maxlength: '8192' },
  }) : null;
  const field = canAnnotate ? appendViewChildren(createViewElement('label', {
    className: 'tag-annotation-field', text: 'Annotation', attributes: { id: 'new-tag-annotation', for: 'new-tag-message', hidden: '' },
  }), message) : null;
  annotated?.addEventListener('change', () => {
    field.hidden = !annotated.checked;
    message.required = annotated.checked;
    submit.textContent = annotated.checked ? 'Create annotated tag' : 'Create lightweight tag';
  });
  let pending = false;
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (pending) return;
    pending = true;
    submit.setAttribute('aria-disabled', 'true');
    form.setAttribute('aria-busy', 'true');
    status.textContent = 'Creating tag…';
    const fields = { name: name.value, commitId: commit.value };
    const isAnnotated = annotated?.checked;
    const outcome = isAnnotated
      ? await router.createAnnotatedTag({ ...fields, message: message.value })
      : await router.createLightweightTag(fields);
    status.textContent = TAG_STATUS[isAnnotated && outcome === 'invalid' ? 'invalid-annotation' : outcome];
    pending = false;
    submit.removeAttribute('aria-disabled');
    form.removeAttribute('aria-busy');
  });
  if (annotated) {
    appendViewChildren(form, appendViewChildren(createViewElement('label', {
      className: 'tag-annotation-choice', attributes: { for: 'new-tag-annotated' },
    }), annotated, createViewElement('span', { text: 'Annotated tag' })));
  }
  return appendViewChildren(form,
    appendViewChildren(createViewElement('label', { text: 'Tag name', attributes: { for: 'new-tag-name' } }), name),
    appendViewChildren(createViewElement('label', { text: 'Full commit ID', attributes: { for: 'new-tag-commit' } }), commit),
    field, submit, status);
}

function createTagRow(tag, repositoryId, relations, router, canDelete) {
  const row = createViewElement('li', { attributes: { 'data-tag-row': tag.ref } });
  const title = tag.selectable
    ? createViewElement('a', { text: tag.name, attributes: {
      href: format({ kind: 'repository-revision-code', repositoryId, commitId: tag.commitId }),
      'data-tag-code': '',
    } })
    : createViewElement('strong', { text: tag.name });
  const summary = createViewElement('div', { className: 'tag-inventory-summary' });
  appendViewChildren(summary, title, createViewElement('small', {
    text: tag.form === 'annotated' ? 'Annotated' : 'Lightweight',
  }));
  if (tag.directPush) appendViewChildren(summary, createViewElement('small', {
    text: tag.directPush === 'blocked' ? 'Protected' : 'Direct push permitted by policy',
    attributes: { 'data-tag-protection': tag.directPush, ...(tag.directPush === 'blocked'
      ? { title: 'Direct push blocked by policy', 'aria-label': 'Protected. Direct push blocked by policy.' } : {}) },
  }));
  if (tag.annotation?.taggedAt) {
    const taggedAt = new Date(tag.annotation.taggedAt);
    appendViewChildren(summary, createViewElement('time', {
      text: taggedAt.toLocaleString(), attributes: { datetime: tag.annotation.taggedAt },
    }));
  }
  if (tag.annotation?.signaturePresent === true) {
    appendViewChildren(summary, createViewElement('small', {
      text: 'Signature present · Unverified', attributes: { 'data-tag-signature': '' },
    }));
  }
  appendViewChildren(row, summary);
  if (tag.annotation?.message) appendViewChildren(row, createViewElement('p', { text: tag.annotation.message }));

  const objects = createViewElement('dl');
  if (tag.form === 'annotated') {
    appendViewChildren(objects, createViewElement('dt', { text: 'Tag object' }), objectId(tag.directOid));
  }
  const targetLabel = { commit: 'Commit', tree: 'Tree', blob: 'Blob' }[tag.targetType];
  appendViewChildren(objects, createViewElement('dt', { text: targetLabel }), objectId(tag.commitId));
  appendViewChildren(row, objects);
  if (tag.selectable && typeof router?.downloadTagSourceArchive === 'function') {
    appendViewChildren(row, createSourceArchiveActions({
      available: format => Boolean(relations?.[archiveFormat(format).key]),
      download: format => router.downloadTagSourceArchive(format, tag.ref, tag.commitId),
      tagName: tag.name,
    }));
  }
  if (canDelete) appendViewChildren(row, createTagDeletion(tag, router));
  return row;
}

const DELETION_STATUS = {
  deleted: 'Tag deleted.',
  conflict: 'The tag changed or is already absent.',
  denied: 'Current repository access no longer allows tag deletion.',
  invalid: 'The tag selection is invalid. Refresh Tags.',
  unconfirmed: 'Tag deletion could not be confirmed. Check Tags before trying again.',
};

function createTagDeletion(tag, router) {
  const controls = createViewElement('div', { className: 'tag-deletion-controls' });
  const begin = createViewElement('button', { text: 'Delete tag', attributes: {
    type: 'button', 'data-delete-tag': '', 'aria-label': 'Delete tag ' + tag.name,
  } });
  begin.addEventListener('click', () => {
    let pending = false;
    const confirmation = createViewElement('div', { attributes: {
      'data-tag-delete-confirmation': '', role: 'group', 'aria-label': 'Confirm deletion of tag ' + tag.name,
    } });
    const cancel = createViewElement('button', { text: 'Cancel', attributes: { type: 'button', 'data-cancel-delete-tag': '' } });
    const submit = createViewElement('button', { text: 'Confirm delete', attributes: { type: 'button', 'data-confirm-delete-tag': '' } });
    const feedback = createViewElement('p', { attributes: { role: 'status' } });
    const returnToTag = () => {
      if (pending) return;
      controls.replaceChildren(begin);
      begin.focus();
    };
    cancel.addEventListener('click', returnToTag);
    confirmation.addEventListener('keydown', event => {
      if (event.key === 'Escape' && !pending) {
        event.preventDefault();
        returnToTag();
      }
    });
    submit.addEventListener('click', async () => {
      if (pending) return;
      pending = true;
      submit.setAttribute('aria-disabled', 'true');
      cancel.setAttribute('aria-disabled', 'true');
      confirmation.setAttribute('aria-busy', 'true');
      feedback.textContent = 'Deleting tag…';
      const outcome = await router.deleteTag(tag.ref, tag.directOid);
      feedback.textContent = DELETION_STATUS[outcome];
      confirmation.removeAttribute('aria-busy');
      submit.removeAttribute('aria-disabled');
      cancel.removeAttribute('aria-disabled');
      pending = false;
    });
    appendViewChildren(confirmation,
      appendViewChildren(createViewElement('p', { text: 'Delete tag ' }),
        createViewElement('strong', { text: tag.name }), ' at ', createViewElement('code', { text: tag.directOid }), '?'),
      cancel, submit, feedback);
    controls.replaceChildren(confirmation);
    cancel.focus();
  });
  return appendViewChildren(controls, begin);
}

function objectId(oid) {
  const description = createViewElement('dd');
  appendViewChildren(description, createViewElement('code', { text: oid }));
  return description;
}
