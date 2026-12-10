import { appendViewChildren, createViewElement } from './shell-components.js';

const OPERATIONS = {
  CREATE_LIGHTWEIGHT: 'Create lightweight tag',
  CREATE_ANNOTATED: 'Create annotated tag',
  DELETE: 'Delete tag',
};
const OUTCOMES = {
  PENDING: 'Pending · Git outcome unconfirmed',
  APPLIED: 'Applied',
  REJECTED: 'Rejected',
};
const REJECTIONS = {
  CONFLICT: 'The tag ref changed or its name is already in use.',
  TARGET_UNAVAILABLE: 'The commit is unavailable.',
};

export function createTagAuditPanel(load) {
  const panel = createViewElement('details', {
    className: 'tag-audit', attributes: { 'data-tag-audit': '' },
  });
  const summary = createViewElement('summary', { text: 'Tag audit' });
  const message = createViewElement('p', {
    attributes: { role: 'status', tabindex: '-1', 'data-tag-audit-message': '' },
  });
  const controls = createViewElement('nav', { attributes: { 'aria-label': 'Tag audit pages' } });
  const results = createViewElement('ol', { className: 'tag-audit-list' });
  let version = 0;

  function button(text, marker, before) {
    const control = createViewElement('button', { text, attributes: { type: 'button', [marker]: '' } });
    control.addEventListener('click', () => { void open(before, true); });
    return control;
  }

  async function open(before, focus) {
    const request = ++version;
    results.replaceChildren();
    controls.replaceChildren();
    message.textContent = 'Loading tag audit…';
    if (focus) message.focus();
    try {
      const page = await load(before);
      if (request !== version || !panel.open || !panel.isConnected) return;
      if (page === null) {
        message.textContent = 'Tag audit unavailable for this repository.';
        return;
      }
      const count = page.entries.length;
      message.textContent = count === 0 ? 'No tag attempts yet.' : count === 1 ? '1 attempt shown.' : count + ' attempts shown.';
      if (before !== undefined) controls.append(button('Latest attempts', 'data-tag-audit-latest'));
      if (page.nextBefore !== undefined) controls.append(button('Older attempts', 'data-tag-audit-older', page.nextBefore));
      appendViewChildren(results, ...page.entries.map(createAuditRow));
    } catch (error) {
      if (request !== version || !panel.open || !panel.isConnected) return;
      if (error?.status === 403 || error?.status === 404) {
        message.textContent = 'Tag audit unavailable for this repository.';
      } else {
        message.textContent = 'Tag audit could not be loaded.';
        controls.append(button('Try again', 'data-tag-audit-retry', before));
      }
      if (before !== undefined) controls.append(button('Latest attempts', 'data-tag-audit-latest'));
    }
  }

  panel.addEventListener('toggle', () => {
    if (panel.open) {
      void open(undefined, false);
    } else {
      version++;
      results.replaceChildren();
      controls.replaceChildren();
      message.textContent = '';
    }
  });
  return appendViewChildren(panel, summary, message, controls, results);
}

function createAuditRow(entry) {
  const row = createViewElement('li', { attributes: { 'data-tag-audit-row': entry.id } });
  const heading = createViewElement('div', { className: 'tag-audit-heading' });
  appendViewChildren(heading, createViewElement('strong', { text: OPERATIONS[entry.operation] }),
    createViewElement('span', { text: OUTCOMES[entry.status], attributes: { 'data-tag-audit-status': entry.status } }));
  appendViewChildren(row, heading, createViewElement('code', { text: entry.ref }));
  if (entry.rejection) row.append(createViewElement('p', { text: REJECTIONS[entry.rejection] }));
  const facts = createViewElement('dl');
  appendFact(facts, 'Operator', createViewElement('code', { text: entry.principalId }));
  appendFact(facts, 'Expected object', createViewElement('code', { text: entry.expectedObjectId }));
  appendFact(facts, 'Proposed object', createViewElement('code', { text: entry.replacementObjectId }));
  appendFact(facts, 'Requested', auditTime(entry.requestedAt));
  if (entry.finishedAt) appendFact(facts, 'Finished', auditTime(entry.finishedAt));
  return appendViewChildren(row, facts);
}

function appendFact(list, label, value) {
  appendViewChildren(list, createViewElement('dt', { text: label }), appendViewChildren(createViewElement('dd'), value));
}

function auditTime(value) {
  return createViewElement('time', { text: new Date(value).toLocaleString(), attributes: { datetime: value } });
}
