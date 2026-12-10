import { createViewElement as el } from './shell-components.js';

export function createDiffFileVersionActions(file, attribute = 'data-diff-file-version') {
  if (!file.beforeHref && !file.afterHref) return null;
  const actions = el('div', { className: 'file-actions', attributes: { 'data-diff-file-path': file.path } });
  for (const [side, label] of [['before', 'View base version'], ['after', 'View source version']]) {
    const href = file[side + 'Href'];
    if (href) actions.append(el('a', { text: label, attributes: { href,
      'aria-label': label + ' of ' + file[side].path, [attribute]: side,
    } }));
  }
  return actions;
}
