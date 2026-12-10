import { format } from '../route-codec.js';
import { entryFileReadHref, linkedEntryReadHref, linkedEntryResource } from '../file-download.js';
import { canRetryRepositoryRead, repositoryReadMessage } from '../repository-read-problem.js';
import { appendViewChildren, createErrorReference, createViewElement as element, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

const controlTitles = { next: 'Next entries', previous: 'Previous entries', retry: 'Try again' };

function itemLocation(route, path, kind) {
  try {
    return format({ kind, repositoryId: route.repositoryId, commitId: route.commitId, pathSegments: path.split('/') });
  } catch {
    return null;
  }
}

function message(list, text, role = 'status') {
  const row = element('li', { attributes: { role: 'none' } });
  row.append(element('p', { className: 'file-tree-status', text, attributes: { role } }));
  list.append(row);
}

export function createFileTreeView(state, router) {
  const route = state.route;
  const { repositoryId, commitId } = route;
  const section = element('section', { className: 'repository-section file-tree', attributes: { 'aria-labelledby': 'file-tree-title' } });
  const actions = element('nav', { className: 'file-tree-actions', attributes: { 'aria-label': 'File tree navigation' } });
  actions.append(element('a', { text: 'Back to Code', attributes: { href: format({ kind: 'repository-revision-code', repositoryId, commitId }) } }));
  if (state.code?.fileSearch) actions.append(element('a', { text: 'Go to file', attributes: {
    href: format({ kind: 'repository-file-search', repositoryId, commitId }),
  } }));
  const heading = element('div', { className: 'file-tree-heading' });
  appendViewChildren(heading, element('h2', { text: 'File tree', attributes: { id: 'file-tree-title' } }),
    element('code', { text: commitId.slice(0, 12), attributes: { title: commitId, 'aria-label': `Commit ${commitId}` } }));
  appendViewChildren(section, actions, heading);

  const root = element('ul', { className: 'file-tree-list', attributes: { role: 'tree', 'aria-labelledby': 'file-tree-title', tabindex: '-1' } });
  section.append(root);
  const folders = new WeakMap();
  const requests = new Map();
  let current;
  let prefix = '';
  let lastTyped = 0;
  const rows = () => [...root.querySelectorAll('[role="treeitem"]')];

  function select(row, focus = true) {
    if (!row) return;
    if (current && current !== row) current.tabIndex = -1;
    current = row;
    row.tabIndex = 0;
    if (focus) row.focus();
  }

  function stopRequests(list) {
    for (const [group, controller] of requests) {
      if (list.contains(group)) {
        controller.abort();
        requests.delete(group);
      }
    }
  }

  function replaceRows(list, parent) {
    if (current && list.contains(current)) {
      const moveFocus = list.contains(root.ownerDocument.activeElement);
      current = null;
      if (parent) select(parent, moveFocus);
      else if (moveFocus) root.focus();
    }
    stopRequests(list);
    list.replaceChildren();
  }

  async function loadPage(list, parent, path, cursor) {
    const moveFocus = list.contains(root.ownerDocument.activeElement);
    replaceRows(list, parent);
    const controller = new AbortController();
    requests.set(list, controller);
    list.setAttribute('aria-busy', 'true');
    message(list, 'Loading directory…');
    const response = await router.readFileTreeWindow(path, cursor, controller.signal);
    if (!list.isConnected || requests.get(list) !== controller) return;
    requests.delete(list);
    list.removeAttribute('aria-busy');
    list.replaceChildren();
    renderPage(list, parent, path, cursor, response);
    if (moveFocus && root.ownerDocument.activeElement === (parent ?? root)) {
      select(list.querySelector('[role="treeitem"]') ?? parent);
    }
  }

  function collapse(row) {
    const folder = folders.get(row);
    if (!folder?.list) return;
    replaceRows(folder.list, row);
    folder.list.remove();
    folder.list = null;
    row.setAttribute('aria-expanded', 'false');
  }

  function expand(row) {
    const folder = folders.get(row);
    if (!folder || folder.list) return;
    const list = element('ul', { className: 'file-tree-list', attributes: { role: 'group' } });
    folder.list = list;
    row.append(list);
    row.setAttribute('aria-expanded', 'true');
    void loadPage(list, row, folder.path);
  }

  function toggle(row) {
    if (folders.get(row)?.list) collapse(row);
    else expand(row);
  }

  function renderEntry(list, parent, entry) {
    const path = entry?.path;
    if (typeof path !== 'string') return;
    const directory = entry.kind === 'TREE' || entry.kind === 'DIRECTORY';
    const file = entry.kind === 'BLOB' || entry.kind === 'EXECUTABLE_BLOB';
    const linkedResource = linkedEntryResource(entry.kind);
    const href = (file || directory || linkedResource) && itemLocation(route, path,
      directory ? 'repository-tree' : linkedResource ? 'repository-' + linkedResource : 'repository-blob');
    if (!href) return;
    const name = path.slice(path.lastIndexOf('/') + 1);
    const level = Number(parent?.getAttribute('aria-level') ?? 0) + 1;
    const attributes = {
      role: 'treeitem', tabindex: '-1', 'aria-level': level, 'aria-label': name,
      'data-file-tree-path': path, style: `--tree-depth: ${level - 1}`,
    };
    if (directory) {
      const row = element('li', { className: 'file-tree-folder', attributes: { ...attributes, 'aria-expanded': 'false' } });
      const label = element('span', { className: 'file-tree-row', text: name, attributes: { 'data-folder-label': '' } });
      folders.set(row, { path, list: null });
      label.addEventListener('click', () => { select(row); toggle(row); });
      row.append(label);
      list.append(row);
    } else {
      const wrapper = element('li', { attributes: { role: 'none' } });
      const fileHref = linkedResource ? linkedEntryReadHref(entry, repositoryId, commitId) : entryFileReadHref(entry, repositoryId, commitId);
      const interactive = fileHref != null;
      wrapper.append(element(interactive ? 'a' : 'span', { className: 'file-tree-row file-tree-file', text: name,
        attributes: { ...attributes, ...(interactive ? { href, 'data-hal-relation': 'urn:magrathea-git:rel:' + (linkedResource ?? 'file'),
          'data-hal-href': fileHref } : { 'aria-disabled': 'true' }) } }));
      list.append(wrapper);
    }
  }

  function pageControl(list, parent, path, cursor, action) {
    const item = element('li', { attributes: { role: 'none' } });
    const level = Number(parent?.getAttribute('aria-level') ?? 0) + 1;
    const title = controlTitles[action];
    const control = element('button', { className: 'file-tree-row file-tree-page', text: title, attributes: {
      type: 'button', role: 'treeitem', tabindex: '-1', 'aria-level': level,
      'aria-label': `${title} in ${path || 'the root directory'}`,
      [`data-file-tree-${action}`]: path, style: `--tree-depth: ${level - 1}`,
    } });
    control.addEventListener('click', () => { void loadPage(list, parent, path, cursor); });
    item.append(control);
    list.append(item);
  }

  function renderPage(list, parent, path, cursor, response) {
    const issue = response?.issue;
    const reference = response?.failureReference;
    const explanation = reference ? `Directory unavailable. ${ERROR_REFERENCE_GUIDANCE}` : repositoryReadMessage(issue, 'directory');
    if (explanation) {
      if (issue === 'access-denied') {
        replaceRows(root, null);
        message(root, explanation);
      } else {
        message(list, explanation, reference ? 'alert' : 'status');
        if (canRetryRepositoryRead(issue, reference)) pageControl(list, parent, path, cursor, 'retry');
        if (reference) {
          const item = element('li', { attributes: { role: 'none' } });
          const help = createErrorReference(reference, 'data-file-tree-error-reference');
          const copy = help.querySelector('button');
          copy.setAttribute('role', 'treeitem');
          copy.setAttribute('aria-level', Number(parent?.getAttribute('aria-level') ?? 0) + 1);
          copy.setAttribute('aria-label', `Copy error reference for ${path || 'the root directory'}`);
          copy.tabIndex = -1;
          item.append(help);
          list.append(item);
        }
        if (!current) select(rows()[0], false);
      }
      return;
    }
    const entries = response?.representation?.entries;
    const page = response?.representation?.page;
    if (!Array.isArray(entries) || !Number.isSafeInteger(page?.limit) || page.limit < 1 || entries.length > page.limit) {
      message(list, 'Directory unavailable.');
      return;
    }
    for (const entry of entries) renderEntry(list, parent, entry);
    if (list.children.length === 0) message(list, entries.length ? 'No browsable entries on this page.' : 'This directory is empty.');
    if (page.cursor) pageControl(list, parent, path, page.previousCursor, 'previous');
    if (page.nextCursor) pageControl(list, parent, path, page.nextCursor, 'next');
    if (!current) select(rows()[0], false);
  }

  root.addEventListener('focusin', event => {
    if (event.target.matches('[role="treeitem"]')) select(event.target, false);
  });
  root.addEventListener('keydown', event => {
    const row = event.target;
    if (!row.matches('[role="treeitem"]') || event.ctrlKey || event.altKey || event.metaKey || event.isComposing) return;
    const visible = rows();
    const index = visible.indexOf(row);
    const folder = folders.get(row);
    let destination;
    switch (event.key) {
      case 'ArrowDown': destination = visible[index + 1]; break;
      case 'ArrowUp': destination = visible[index - 1]; break;
      case 'Home': destination = visible[0]; break;
      case 'End': destination = visible.at(-1); break;
      case 'ArrowRight':
        if (folder?.list) destination = folder.list.querySelector('[role="treeitem"]');
        else if (folder) expand(row);
        break;
      case 'ArrowLeft':
        if (folder?.list) collapse(row);
        else destination = row.parentElement.closest('[role="treeitem"]');
        break;
      case 'Enter':
      case ' ':
        if (!folder) return;
        toggle(row);
        break;
      default: {
        if ([...event.key].length !== 1) return;
        const now = Date.now();
        const key = event.key.toLowerCase();
        prefix = now - lastTyped < 650 ? prefix + key : key;
        lastTyped = now;
        const candidates = [...visible.slice(index + 1), ...visible.slice(0, index + 1)];
        const match = term => candidates.find(item => item.getAttribute('aria-label')?.toLowerCase().startsWith(term));
        destination = match(prefix);
        if (!destination) { prefix = key; destination = match(key); }
        break;
      }
    }
    event.preventDefault();
    select(destination);
  });

  if (state.fileTree?.loading || state.loading) message(root, 'Loading file tree…');
  else renderPage(root, null, '', undefined, state.fileTree);
  return section;
}
