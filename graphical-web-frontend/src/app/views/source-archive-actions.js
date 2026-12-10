import { canRetryRepositoryRead, repositoryReadIssue, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, clearView, createViewElement } from './shell-components.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';

const formats = [
  { format: 'zip', label: 'ZIP', text: 'Download ZIP', attribute: 'data-download-source-archive' },
  { format: 'tar.gz', label: 'TAR.GZ', text: 'TAR.GZ', attribute: 'data-download-source-tar-gz' },
];

export function saveAttachment({ name, blob, href: nativeHref }) {
  const href = nativeHref ?? URL.createObjectURL(blob);
  const link = createViewElement('a', { attributes: { href, download: name } });
  link.click();
  if (!nativeHref) setTimeout(() => URL.revokeObjectURL(href), 1000);
}

export function createAttachmentDownloadAction({ target, item, text, attributes, download, unavailable, limits }) {
  const button = createViewElement('button', { text, attributes: { type: 'button', ...attributes } });
  const status = createViewElement('div', { className: 'attachment-read-status', attributes: { role: 'group', 'aria-label': text } });
  async function run() {
    if (button.disabled) return;
    const document = button.ownerDocument;
    const retrying = status.contains(document?.activeElement);
    button.disabled = true;
    clearView(status);
    status.append(createViewElement('p', { text: `Preparing ${item}…`, attributes: { role: 'status' } }));
    try {
      const attachment = await download();
      if (!(attachment.selectionIsCurrent?.() ?? button.isConnected)) return;
      saveAttachment(attachment);
      clearView(status);
    } catch (error) {
      if (!button.isConnected) return;
      clearView(status);
      const issue = repositoryReadIssue(error);
      const failureReference = error?.problemInstance;
      const onRetry = canRetryRepositoryRead(issue, failureReference) ? run : undefined;
      const message = onRetry ? unavailable : limits[error?.status] ?? `${unavailable}. ${repositoryReadMessage(issue, item) ?? ''}`.trimEnd();
      appendRepositoryPanelReadStatus(status, { read: { issue, failureReference }, target, message, onRetry });
    } finally {
      button.disabled = false;
      if (retrying && button.isConnected && document?.activeElement === document?.body) button.focus({ preventScroll: true });
    }
  }
  button.addEventListener('click', () => { void run(); });
  return [button, status];
}

export function createSourceArchiveActions({ available, download, directory = false, tagName }) {
  const actions = createViewElement('div', { className: 'file-actions', attributes: {
    role: 'group', 'aria-label': tagName ? `Source archives for ${tagName}` : 'Source archive downloads',
  } });
  const target = tagName ? `source at ${tagName}` : directory ? 'this directory' : 'source';
  const statuses = [];
  for (const { format, label, text, attribute } of formats) {
    if (!available(format)) continue;
    const [button, status] = createAttachmentDownloadAction({
      target: `source-archive-${format.replace('.', '-')}`, item: 'archive', text: tagName ? label : text,
      attributes: {
        [tagName ? 'data-tag-archive' : attribute]: tagName ? format : '',
        'aria-label': `Download ${target} as ${label}`,
      },
      download: () => download(format),
      unavailable: 'Source archive unavailable',
      limits: { 413: 'This source exceeds the archive limit.', 422: 'This source contains an unsupported archive entry.' },
    });
    actions.append(button);
    statuses.push(status);
  }
  return statuses.length ? appendViewChildren(actions, statuses) : null;
}
