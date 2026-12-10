import { repositoryShareLinks } from '../repository-share-links.js';
import { appendViewChildren, copyButton, createViewElement } from './shell-components.js';

export function createRepositoryShareMenu(state) {
  const links = repositoryShareLinks(state);
  if (!links) return null;

  const menu = createViewElement('details', {
    className: 'repository-share',
    attributes: {
      'data-repository-share': '',
      'data-share-repository': links.repository,
      ...(links.snapshot ? { 'data-share-snapshot': links.snapshot } : {}),
    },
  });
  const trigger = createViewElement('summary', { text: 'Share' });
  const panel = createViewElement('div', { className: 'repository-share-panel' });
  appendViewChildren(panel, createShareOption('Repository link', 'repository-link', links.repository));
  if (links.snapshot) appendViewChildren(panel, createShareOption('Snapshot link', 'snapshot-link', links.snapshot));
  menu.addEventListener('keydown', event => {
    if (event.key !== 'Escape' || !menu.open) return;
    event.preventDefault();
    menu.open = false;
    trigger.focus({ preventScroll: true });
  });
  return appendViewChildren(menu, trigger, panel);
}

function createShareOption(label, key, value) {
  const id = 'repository-share-' + key;
  const option = createViewElement('div', { className: 'repository-share-option' });
  const input = createViewElement('input', {
    attributes: { id, type: 'text', readonly: '', 'data-share-input': key },
  });
  input.value = value;
  input.addEventListener('focus', () => input.select());
  return appendViewChildren(option,
    createViewElement('label', { text: label, attributes: { for: id } }),
    input,
    ...copyButton(value, key, 'Copy ' + label.toLowerCase()));
}

export function restoreRepositoryShareMenu(view, previous, focused) {
  if (!previous) return;
  const current = view.querySelector('[data-repository-share]');
  if (!current || current.getAttribute('data-share-repository') !== previous.getAttribute('data-share-repository')) return;
  if (current.getAttribute('data-share-snapshot') === previous.getAttribute('data-share-snapshot')) {
    current.replaceWith(previous);
    focused?.focus({ preventScroll: true });
  } else {
    current.open = previous.open;
    if (focused) current.querySelector('summary')?.focus({ preventScroll: true });
  }
}
