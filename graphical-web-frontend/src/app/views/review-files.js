import { createThreadView } from './review-thread.js';
import { createDiffFileVersionActions } from './diff-file-versions.js';
import { createAttachmentDownloadAction } from './source-archive-actions.js';
import { createErrorReference, createStatusPanel, createViewElement as el, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';
import { sameLine } from '../review-conversation.js';
import { repositoryReadIssue, repositoryReadMessage } from '../repository-read-problem.js';
import { format } from '../route-codec.js';

const currentLocationMessages = {
  OUTDATED: 'This line no longer appears as the same change in the current comparison.',
  AMBIGUOUS: 'More than one line matches the recorded text.',
  AMBIGUOUS_PATH: 'Git found more than one possible file correspondence.',
  UNAVAILABLE: 'The current location could not be verified.',
};

function currentLocationControl(router, href, anchor) {
  const control = el('div', { className: 'review-current-location' });
  const button = el('button', { text: 'Check current location', attributes: { type: 'button', 'data-check-current-review-location': '' } });
  const result = el('div', { attributes: { role: 'status' } });
  control.append(button, result);
  button.addEventListener('click', async () => {
    if (button.getAttribute('aria-disabled') === 'true') return;
    button.setAttribute('aria-disabled', 'true');
    result.textContent = 'Checking the current comparison…';
    try {
      const assessment = await router.readCurrentReviewLocation(href, anchor);
      if (!control.isConnected) return;
      if (assessment.status !== 'MATCHED') {
        result.textContent = currentLocationMessages[assessment.status];
        return;
      }
      const { target, head, side, line, path } = assessment.position;
      const url = format({ kind: 'repository-compare', repositoryId: assessment.repositoryId,
        base: target, head, method: 'merge-base', ...(assessment.filePage > 1 ? { filePage: assessment.filePage } : {}) });
      result.replaceChildren(el('p', { text: 'Current comparison · ' + (side === 'LEFT' ? 'Removed' : 'Added') + ' line ' + line }));
      if (assessment.pathMatch === 'RENAMED') {
        const renamed = el('p', { text: 'Renamed file · ' });
        renamed.append(el('code', { text: path }));
        result.append(renamed);
      }
      result.append(el('a', { text: 'Open current comparison', attributes: { href: url, 'data-current-review-comparison': '' } }));
    } catch (error) {
      if (!control.isConnected) return;
      result.textContent = error?.problemInstance ? ERROR_REFERENCE_GUIDANCE : currentLocationMessages.UNAVAILABLE;
      if (error?.problemInstance) result.append(createErrorReference(error.problemInstance, 'data-current-review-location-reference'));
    } finally {
      button.removeAttribute('aria-disabled');
    }
  });
  return control;
}

function showComment(row, comment, router, selected = false, currentLocation) {
  const note = el('article', { className: 'review-inline-note', attributes: { 'data-inline-comment': comment.id } });
  if (selected) {
    note.setAttribute('data-selected-comment', '');
    note.setAttribute('tabindex', '-1');
  }
  note.append(el('strong', { text: comment.authorId }), el('time', {
    text: new Date(comment.createdAt).toLocaleString(), attributes: { datetime: comment.createdAt },
  }), el('p', { text: comment.body }));
  const thread = createThreadView(comment, router);
  if (thread) note.append(thread);
  if (selected && currentLocation) note.append(currentLocationControl(router, currentLocation, comment.anchor));
  row.append(note);
}

function lineEditor(row, trigger, router, anchor, filePage) {
  const form = el('form', { className: 'review-comment-form', attributes: { 'data-inline-editor': '' } });
  const field = el('textarea', { attributes: { required: '', maxlength: 4096, rows: 3 } });
  const label = el('label', { text: trigger.getAttribute('aria-label') });
  label.append(field);
  const send = el('button', { text: 'Comment', attributes: { type: 'submit' } });
  const cancel = el('button', { text: 'Cancel', attributes: { type: 'button' } });
  const status = el('p', { attributes: { role: 'status' } });
  const close = () => { form.remove(); trigger.disabled = false; trigger.focus(); };
  cancel.addEventListener('click', close);
  send.disabled = true;
  field.addEventListener('input', () => { send.disabled = !field.value.trim(); });
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (send.disabled || !field.value.trim()) return;
    send.disabled = true;
    cancel.disabled = true;
    field.readOnly = true;
    status.textContent = 'Posting comment…';
    try {
      showComment(row, await router.submitInlineComment(field.value, anchor, filePage), router);
      close();
    } catch (error) {
      const refused = [400, 403, 404, 409, 422].includes(error?.status);
      status.textContent = refused ? 'This change no longer accepts this comment.'
        : 'Posting could not be confirmed. Retry the same comment.';
      cancel.disabled = false;
      send.disabled = refused;
      field.readOnly = refused;
      if (!refused) send.focus();
    }
  });
  trigger.disabled = true;
  form.append(label, send, cancel, status);
  row.append(form);
  field.focus();
}

function reviewLine(line, file, page, router, writable, column) {
  const row = el('div', { className: 'review-diff-row' });
  const side = line.kind === 'ADD' ? 'RIGHT' : line.kind === 'REMOVE' ? 'LEFT' : null;
  const prefix = side === 'RIGHT' ? '+' : side === 'LEFT' ? '−' : '';
  const coordinate = column ? String(column === 'LEFT' ? line.oldLine : line.newLine)
    : [line.oldLine, line.newLine].map(n => n ?? '·').join(' / ');
  row.append(el('span', { className: 'review-diff-number', text: coordinate }), el('code', { text: prefix + line.text }));
  if (!side) return row;
  const number = side === 'LEFT' ? line.oldLine : line.newLine;
  row.dataset.side = side;
  row.dataset.line = String(number);
  const anchor = { target: page.target, base: page.base, head: page.head, path: file.path, side, line: number };
  if (writable) {
    const button = el('button', { text: 'Comment', attributes: {
      type: 'button', 'aria-label': 'Comment on ' + file.path + ', ' + (side === 'LEFT' ? 'removed' : 'added') + ' line ' + number,
    } });
    button.addEventListener('click', () => lineEditor(row, button, router, anchor, page.filePage));
    row.append(button);
  }
  for (const comment of page.comments) if (sameLine(anchor, comment.anchor)) showComment(row, comment, router);
  if (sameLine(anchor, page.selectedComment?.anchor)) showComment(row, page.selectedComment, router, true, page.currentLocation);
  return row;
}

function splitReviewDiff(file, page, router, writable) {
  const table = el('table', { className: 'commit-split-diff review-split-diff', attributes: {
    'aria-label': `Merge base and recorded source changes for ${file.path}`, 'data-review-split-path': file.path,
  } });
  const header = el('thead');
  const titles = el('tr');
  for (const label of ['Merge base', 'Recorded source']) titles.append(el('th', { text: label, attributes: { scope: 'col' } }));
  header.append(titles);
  const body = el('tbody');
  table.append(header, body);

  const removed = [];
  const added = [];
  let previous = [];
  function addRow(left, right) {
    const row = el('tr');
    for (const [side, content] of [['LEFT', left], ['RIGHT', right]]) {
      const cell = el('td', { attributes: { 'data-review-split-side': side } });
      if (content) cell.append(content);
      row.append(cell);
    }
    body.append(row);
  }
  function flushChanges() {
    for (let index = 0; index < Math.max(removed.length, added.length); index += 1) addRow(removed[index], added[index]);
    removed.length = 0;
    added.length = 0;
  }
  for (const line of file.lines) {
    switch (line.kind) {
      case 'REMOVE':
        previous = [reviewLine(line, file, page, router, writable, 'LEFT')];
        removed.push(previous[0]);
        break;
      case 'ADD':
        previous = [reviewLine(line, file, page, router, writable, 'RIGHT')];
        added.push(previous[0]);
        break;
      case 'CONTEXT':
        flushChanges();
        previous = ['LEFT', 'RIGHT'].map(side => reviewLine(line, file, page, router, writable, side));
        addRow(...previous);
        break;
      case 'NOTE':
        if (previous.length) {
          for (const row of previous) row.append(el('small', { text: line.text, className: 'review-split-note' }));
          break;
        }
        // A note with no visible source row remains a full-width record.
        // Fall through to the hunk layout.
      case 'HUNK': {
        flushChanges();
        previous = [];
        const row = el('tr', { className: 'commit-split-hunk' });
        row.append(el('td', { text: line.text, attributes: { colspan: '2' } }));
        body.append(row);
        break;
      }
    }
  }
  flushChanges();
  return table;
}

function fileSection(file, page, router, writable, layout) {
  const section = el('section', { className: 'review-diff-file', attributes: { 'data-review-file-path': file.path } });
  section.append(el('h4', { text: file.path }));
  const versions = createDiffFileVersionActions(file, 'data-review-file-version');
  if (versions) section.append(versions);
  if (file.status !== 'TEXT') section.append(el('p', { text: 'Patch unavailable · ' + file.status }));
  else if (layout === 'split' && file.lines.length) section.append(splitReviewDiff(file, page, router, writable));
  else for (const line of file.lines) section.append(reviewLine(line, file, page, router, writable));
  return section;
}

function reviewDiffLayout(layout, hrefForLayout) {
  const navigation = el('nav', { className: 'review-list-filters', attributes: { 'aria-label': 'Diff layout' } });
  for (const [value, label] of [['unified', 'Unified'], ['split', 'Split']]) {
    navigation.append(el('a', { text: label, attributes: {
      href: hrefForLayout(value), 'data-review-diff-layout': value, ...(layout === value ? { 'aria-current': 'page' } : {}),
    } }));
  }
  return navigation;
}

function patchTotalsControl(router, href, base) {
  const control = el('div', { attributes: { 'data-review-patch-totals': '' } });
  const button = el('button', { text: 'Show patch totals', attributes: { type: 'button' } });
  const result = el('p', { attributes: { role: 'status', hidden: '' } });
  control.append(button, result);
  button.addEventListener('click', async () => {
    if (button.getAttribute('aria-disabled') === 'true') return;
    button.setAttribute('aria-disabled', 'true');
    result.hidden = false;
    result.textContent = 'Reading complete patch totals…';
    try {
      const { additions, deletions } = await router.readReviewPatchSummary(href, base);
      if (!control.isConnected) return;
      result.textContent = `Complete patch · ${additions} addition${additions === 1 ? '' : 's'} · ${deletions} deletion${deletions === 1 ? '' : 's'}`;
      button.textContent = 'Refresh patch totals';
    } catch (error) {
      if (!control.isConnected) return;
      result.textContent = error?.status === 422 ? 'A complete patch is unavailable for the recorded comparison.'
        : 'The recorded patch totals could not be read.';
      button.textContent = 'Retry patch totals';
    } finally {
      button.removeAttribute('aria-disabled');
    }
  });
  return control;
}

export function createReviewFilesView(router, writable, { filePage, fileComment, layout = 'unified', hrefForPage, hrefForLayout } = {}) {
  const details = el('details', { className: 'review-files', attributes: { 'data-review-files': '' } });
  const summary = el('summary', { text: filePage == null && !fileComment ? 'Files changed' : 'Recorded diff' });
  const panel = el('div', { attributes: { tabindex: '-1' } });
  details.append(summary, panel);
  let loaded = false;
  async function load(after) {
    loaded = true;
    const document = panel.ownerDocument;
    const ownedFocus = panel.contains(document.activeElement);
    panel.replaceChildren(el('p', { text: 'Loading changed files…', attributes: { role: 'status' } }));
    if (ownedFocus && document.activeElement === document.body) panel.focus({ preventScroll: true });
    try {
      const page = await router.readReviewFiles(after);
      if (!details.isConnected) return;
      const content = [];
      if (page.graphStatus !== 'COMPLETE') content.push(el('p', { text: 'No single merge base is available for this comparison.' }));
      else if (!page.files.length && !page.truncated) content.push(el('p', { text: 'No files changed.' }));
      if (page.truncated) content.push(el('p', { text: 'Only part of the recorded diff is displayed.' }));
      if (page.patchHref) content.push(...createAttachmentDownloadAction({
        target: 'recorded-review-patch', item: 'recorded diff', text: 'Download diff',
        attributes: { 'data-download-review-patch': '' },
        download: () => router.downloadReviewPatch(page.patchHref),
        unavailable: 'The recorded diff could not be downloaded.',
        limits: { 422: 'A complete patch is unavailable for the recorded comparison.' },
      }));
      if (page.patchSummaryHref && typeof router.readReviewPatchSummary === 'function') {
        content.push(patchTotalsControl(router, page.patchSummaryHref, page.base));
      }
      if (page.selectedComment) content.push(el('a', { text: 'Show file page',
        attributes: { href: hrefForPage(page.filePage) } }));
      if (page.previousFiles || page.nextFiles) {
        const nav = el('nav', { className: 'review-file-pages', attributes: { 'aria-label': 'Changed file pages' } });
        if (page.previousFiles) nav.append(el('a', { text: 'Previous files',
          attributes: { href: hrefForPage(page.previousFiles), 'data-review-previous-files': '' } }));
        nav.append(el('span', { text: 'Page ' + page.filePage }));
        if (page.nextFiles) nav.append(el('a', { text: 'Next files',
          attributes: { href: hrefForPage(page.nextFiles), 'data-review-next-files': '' } }));
        content.push(nav);
      }
      if (hrefForLayout && page.files.length) content.push(reviewDiffLayout(layout, hrefForLayout));
      for (const file of page.files) content.push(fileSection(file, page, router, writable, layout));
      function pageButton(label, cursor) {
        const button = el('button', { text: label, attributes: { type: 'button' } });
        button.addEventListener('click', () => load(cursor));
        return button;
      }
      if (after) content.push(pageButton('First inline comments'));
      if (page.nextAfter) content.push(pageButton('Next inline comments', page.nextAfter));
      panel.replaceChildren(...content);
      if (page.selectedComment && (ownedFocus || document.activeElement === document.body)) {
        panel.querySelector('[data-selected-comment]')?.focus();
      }
    } catch (error) {
      if (!details.isConnected) return;
      const issue = repositoryReadIssue(error);
      const reference = error?.problemInstance;
      const temporary = issue === 'review-files-unavailable' || (fileComment && issue === 'review-read-unavailable');
      const denied = issue === 'access-denied';
      const missingPage = issue === 'review-file-window-unavailable';
      const missingLine = fileComment && (issue === 'review-line-unavailable' || missingPage);
      const retryable = temporary || Boolean(reference);
      loaded = retryable || denied || missingPage || missingLine;
      const status = createStatusPanel({
        tone: 'danger', title: 'Changed files unavailable', role: 'alert', live: 'assertive',
        message: reference ? ERROR_REFERENCE_GUIDANCE
          : temporary ? 'The recorded comparison is temporarily unavailable.'
          : denied ? repositoryReadMessage(issue, 'recorded comparison')
            : missingLine ? 'This comment’s line is unavailable in the recorded comparison.'
              : missingPage ? 'The recorded comparison has no changed files on this page.'
            : 'Changed files could not be loaded. Reopen the diff to retry.',
        ...(retryable ? { actionLabel: 'Try again', onAction: () => load(after) } : {}),
      });
      if (retryable) status.setAttribute('data-review-files-retry', '');
      panel.replaceChildren(status);
      if ((missingPage || missingLine) && hrefForPage) panel.append(el('a', { text: 'First files',
        attributes: { href: hrefForPage(1), 'data-review-first-files': '' } }));
      if (reference) panel.append(createErrorReference(reference, 'data-review-files-error-reference'));
    } finally {
      if (ownedFocus && details.isConnected && details.open
          && (document.activeElement === panel || document.activeElement === document.body)) {
        (panel.querySelector('[data-review-files-retry] button') ?? panel).focus();
      }
    }
  }
  details.addEventListener('toggle', () => {
    if (details.open && !loaded) void load();
  });
  if (filePage != null || fileComment) details.open = true;
  return details;
}
