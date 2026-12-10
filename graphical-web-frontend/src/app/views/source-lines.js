import { fileLineHref, SOURCE_PAGE_SIZE, sourceWindow } from '../source-lines.js';
import { copyButton, createViewElement as el, isUnmodifiedPrimaryActivation } from './shell-components.js';

function rangeForm(route, count, select) {
  const details = el('details');
  const form = el('form', { className: 'line-range-form' });
  function numberField(name, label, value) {
    const container = el('label', { text: label });
    const input = el('input', { attributes: { name, type: 'number', min: '1', max: count, step: '1', required: '', value } });
    container.append(input);
    form.append(container);
    return input;
  }
  const start = numberField('lineStart', 'Start line', route.lineStart ?? 1);
  const end = numberField('lineEnd', 'End line', route.lineEnd ?? route.lineStart ?? 1);
  end.addEventListener('input', () => end.setCustomValidity(''));
  start.addEventListener('input', () => end.setCustomValidity(''));
  form.append(el('button', { text: 'Apply', attributes: { type: 'submit', 'data-apply-lines': '' } }));
  form.addEventListener('submit', event => {
    event.preventDefault();
    if (end.valueAsNumber < start.valueAsNumber) {
      end.setCustomValidity('Choose an end line at or after the start.');
      end.reportValidity();
      return;
    }
    select(start.valueAsNumber, end.valueAsNumber);
    details.open = false;
  });
  details.append(el('summary', { text: 'Select lines', attributes: { 'data-select-lines': '' } }), form);
  return details;
}

function headingOutline(route, headings, select) {
  const details = el('details', { className: 'source-headings' });
  const summary = el('summary', { text: 'Headings', attributes: { 'data-source-headings': '' } });
  const list = el('ul', { className: 'source-heading-list', attributes: { 'aria-label': 'Markdown headings', role: 'list' } });
  details.append(summary, list);
  const paging = el('div', { className: 'source-paging' });
  const previous = el('button', { text: 'Previous headings', attributes: { type: 'button' } });
  const next = el('button', { text: 'Next headings', attributes: { type: 'button' } });
  const position = el('span', { attributes: { role: 'status' } });
  paging.append(previous, position, next);
  if (headings.length > SOURCE_PAGE_SIZE) details.append(paging);
  let offset = 0;

  function show(start) {
    offset = start;
    const window = headings.slice(offset, offset + SOURCE_PAGE_SIZE);
    list.replaceChildren(...window.map(({ line, label, level }) => {
      const title = label || 'Untitled heading';
      const link = el('a', { text: title, attributes: {
        href: fileLineHref(route, line), 'data-source-heading': line, 'aria-label': `${title}, line ${line}`,
      } });
      link.addEventListener('click', event => {
        if (!isUnmodifiedPrimaryActivation(event)) return;
        event.preventDefault();
        details.open = false;
        select(line);
      });
      const item = el('li');
      item.style.setProperty('--heading-depth', level - 1);
      item.append(link);
      return item;
    }));
    previous.disabled = offset === 0;
    next.disabled = offset + window.length === headings.length;
    position.textContent = `Headings ${offset + 1}–${offset + window.length} of ${headings.length}`;
  }

  function turnPage(start) {
    show(start);
    list.querySelector('a').focus();
  }

  previous.addEventListener('click', () => turnPage(offset - SOURCE_PAGE_SIZE));
  next.addEventListener('click', () => turnPage(offset + SOURCE_PAGE_SIZE));
  details.addEventListener('toggle', () => {
    if (details.open && !list.firstChild) show(0);
  });
  return details;
}

export function fileSource(route, source, select) {
  const box = el('section', { className: 'file-source', attributes: { 'aria-label': 'Source text' } });
  if (source === null || !source.count) {
    box.append(el('p', { text: source === null ? 'Line links require UTF-8 text.' : 'This file is empty.' }));
    return box;
  }
  const { lineStart, lineEnd = lineStart } = route;
  const valid = lineStart != null && lineEnd <= source.count;
  const tools = el('div', { className: 'source-tools' });
  tools.append(rangeForm(route, source.count, select));
  if (valid) {
    const href = fileLineHref(route, lineStart, lineEnd);
    const label = lineStart === lineEnd ? 'Line ' + lineStart : `Lines ${lineStart}–${lineEnd}`;
    const link = el('a', { text: label, attributes: { href } });
    tools.append(link, ...copyButton(new URL(href, globalThis.location.origin + globalThis.location.pathname).href,
      'line-link', 'Copy permalink'));
  } else if (lineStart != null) {
    tools.append(el('span', { text: `Line selection outside this file (${source.count} lines).`, attributes: { role: 'status' } }),
      el('a', { text: 'Clear selection', attributes: { href: fileLineHref(route) } }));
  }
  if (source.headings.length) {
    tools.append(headingOutline(route, source.headings, line => {
      if (lineStart === line && lineEnd === line) show(line, true);
      else select(line);
    }));
  }
  box.append(tools);

  const viewport = el('div', { className: 'source-viewport' });
  const grid = el('div', { className: 'source-grid' });
  const gutter = el('div', { className: 'line-gutter', attributes: { role: 'group', 'aria-label': 'Line numbers' } });
  const code = el('pre', { className: 'file-blob' });
  grid.append(gutter, code);
  viewport.append(grid);
  const paging = el('nav', { className: 'source-paging', attributes: { 'aria-label': 'Source pages' } });
  const previous = el('button', { text: 'Previous lines', attributes: { type: 'button' } });
  const next = el('button', { text: 'Next lines', attributes: { type: 'button', 'data-next-lines': '' } });
  const position = el('span', { attributes: { role: 'status' } });
  paging.append(previous, position, next);
  box.append(viewport);
  if (source.pages.length > 1) box.append(paging);
  let page;

  function show(number, focus = false) {
    page = Math.floor((number - 1) / SOURCE_PAGE_SIZE);
    gutter.replaceChildren();
    code.replaceChildren();
    const lines = sourceWindow(source, page);
    for (const line of lines) {
      const n = line.number;
      const selected = valid && lineStart <= n && n <= lineEnd;
      const link = el('a', { text: String(n), attributes: { href: fileLineHref(route, n), 'data-source-line': n,
        'aria-label': `Line ${n}`, 'aria-current': n === lineStart && valid ? 'location' : null,
        tabindex: number === n ? '0' : '-1', 'data-selected': selected ? '' : null } });
      gutter.append(link);
      code.append(el('span', { text: line.text, attributes: { 'data-line-text': n, 'data-selected': selected ? '' : null } }));
    }
    previous.disabled = page === 0;
    next.disabled = page === source.pages.length - 1;
    position.textContent = `Lines ${lines[0].number}–${lines.at(-1).number} of ${source.count}`;
    if (focus) gutter.querySelector('[tabindex="0"]').focus();
  }

  previous.addEventListener('click', () => show((page - 1) * SOURCE_PAGE_SIZE + 1, true));
  next.addEventListener('click', () => show((page + 1) * SOURCE_PAGE_SIZE + 1, true));
  gutter.addEventListener('click', event => {
    const n = Number(event.target.closest('a')?.dataset.sourceLine);
    if (!n || event.ctrlKey || event.metaKey || event.altKey || event.button !== 0) return;
    event.preventDefault();
    if (valid && event.shiftKey) select(Math.min(lineStart, n), Math.max(lineStart, n));
    else select(n);
  });
  gutter.addEventListener('keydown', event => {
    if (!['ArrowUp', 'ArrowDown'].includes(event.key) || event.altKey || event.ctrlKey || event.metaKey) return;
    event.preventDefault();
    const target = Number(event.target.dataset.sourceLine) + (event.key === 'ArrowDown' ? 1 : -1);
    if (target < 1 || target > source.count) return;
    if (Math.floor((target - 1) / SOURCE_PAGE_SIZE) !== page) show(target, true);
    else {
      gutter.querySelector('[tabindex="0"]').tabIndex = -1;
      const link = gutter.querySelector(`[data-source-line="${target}"]`);
      link.tabIndex = 0;
      link.focus();
    }
  });
  show(valid ? lineStart : 1);
  return box;
}
