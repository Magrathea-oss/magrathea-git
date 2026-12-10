import { parse } from '../route-codec.js';
import { fileLineHref } from '../source-lines.js';
import { appendViewChildren, createViewElement as element } from './shell-components.js';

export function createCommitDiffLayout(layout, select) {
  const controls = element('div', { className: 'commit-diff-layout', attributes: { role: 'group', 'aria-label': 'Diff layout' } });
  for (const [value, label] of [['unified', 'Unified'], ['split', 'Split']]) {
    const button = element('button', { className: 'button', text: label, attributes: {
      type: 'button', 'aria-pressed': String(layout === value), 'data-commit-diff-layout': value,
    } });
    button.addEventListener('click', () => select(value, button));
    appendViewChildren(controls, button);
  }
  return controls;
}

function lineCell(side, line, changed, source) {
  const cell = element('td');
  const number = side === 'old' ? line?.oldLine : line?.newLine;
  if (number == null) return cell;
  if (changed) cell.className = `commit-split-${side}`;
  cell.setAttribute(`data-${side}-line`, String(number));
  const coordinate = { className: 'commit-split-coordinate', text: String(number) };
  const link = source.route?.kind === 'repository-blob' && Number.isSafeInteger(number) && number > 0;
  appendViewChildren(cell, link ? element('a', { ...coordinate, attributes: {
    href: fileLineHref(source.route, number), 'aria-label': `Open ${source.label} line ${number}`,
  } }) : element('span', coordinate),
    element('code', { text: (changed ? (side === 'old' ? '− ' : '+ ') : '') + line.text }));
  if (line.missingNewline) appendViewChildren(cell, element('small', { text: 'No newline at end of file' }));
  return cell;
}

function appendHunk(body, hunk, before, after) {
  const heading = element('tr', { className: 'commit-split-hunk' });
  appendViewChildren(heading, element('td', { text: `@@ -${hunk.oldStart},${hunk.oldCount} +${hunk.newStart},${hunk.newCount} @@`,
    attributes: { colspan: '2' } }));
  appendViewChildren(body, heading);
  const removed = [];
  const added = [];
  function addRow(oldLine, newLine, changed) {
    const row = element('tr');
    appendViewChildren(row, lineCell('old', oldLine, changed, before), lineCell('new', newLine, changed, after));
    appendViewChildren(body, row);
  }
  function flushChanges() {
    for (let index = 0; index < Math.max(removed.length, added.length); index += 1) {
      addRow(removed[index], added[index], true);
    }
    removed.length = 0;
    added.length = 0;
  }
  for (const line of hunk.lines) {
    if (line.oldLine == null) added.push(line);
    else if (line.newLine == null) removed.push(line);
    else {
      flushChanges();
      addRow(line, line, false);
    }
  }
  flushChanges();
}

export function createSplitDiff(file, versions, [beforeLabel, afterLabel]) {
  const before = { route: versions.beforeHref ? parse(versions.beforeHref) : null, label: beforeLabel };
  const after = { route: versions.afterHref ? parse(versions.afterHref) : null, label: afterLabel };
  const table = element('table', { className: 'commit-split-diff', attributes: {
    'aria-label': `${beforeLabel} and ${afterLabel} changes for ${file.path}`, 'data-split-path': file.path,
  } });
  const head = element('thead');
  const titles = element('tr');
  for (const text of [beforeLabel, afterLabel]) appendViewChildren(titles, element('th', { text, attributes: { scope: 'col' } }));
  appendViewChildren(head, titles);
  const body = element('tbody');
  for (const hunk of file.hunks) appendHunk(body, hunk, before, after);
  appendViewChildren(table, head, body);
  return table;
}
