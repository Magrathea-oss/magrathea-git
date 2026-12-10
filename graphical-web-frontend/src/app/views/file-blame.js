import { format } from '../route-codec.js';
import { supportsBlameTraversal, supportsBlameWhitespace } from '../hal-client.js';
import { createFileInspectionFailure } from './file-inspection-failure.js';
import { appendViewChildren, createLoadingStatus, createViewElement } from './shell-components.js';

function link(text, route, attributes = {}) {
  return createViewElement('a', { text, attributes: { ...attributes, href: format(route) } });
}

function lineRow(route, line, previousLine) {
  const row = createViewElement('li', { className: 'blame-line', attributes: { 'data-blame-line': line.number } });
  const sourceFile = { kind: 'repository-blob', repositoryId: route.repositoryId, commitId: line.objectId,
    pathSegments: line.sourcePath.split('/'), lineStart: line.sourceLine };
  const attribution = createViewElement('div', { className: 'blame-origin' });
  if (line.objectId !== previousLine?.objectId || line.sourcePath !== previousLine?.sourcePath
      || line.ignored !== previousLine?.ignored || line.unblamable !== previousLine?.unblamable) {
    const origin = { kind: 'repository-commit', repositoryId: route.repositoryId, objectId: line.objectId };
    appendViewChildren(attribution, link(line.metadata?.title || line.objectId.slice(0, 12), origin));
    if (line.metadata) appendViewChildren(attribution, createViewElement('small', {
      text: [line.metadata.author, line.metadata.authoredAt].filter(Boolean).join(' · '),
    }));
    appendViewChildren(attribution, link('Source file', sourceFile, { title: `${line.sourcePath}, line ${line.sourceLine} at ${line.objectId}` }));
    if (line.previous) appendViewChildren(attribution, link('Before this change', {
      ...route, commitId: line.previous.objectId, pathSegments: line.previous.path.split('/'), start: 1,
    }, { 'data-blame-parent': '', 'aria-label': `Blame ${line.previous.path} before the change on line ${line.number}` }));
    if (line.ignored || line.unblamable) appendViewChildren(attribution, createViewElement('small', {
      text: line.unblamable ? 'No earlier attribution' : 'Ignored revision',
    }));
  }
  appendViewChildren(row, attribution,
    link(String(line.number), sourceFile, { class: 'blame-number',
      'aria-label': `Line ${line.number}, open source line ${line.sourceLine} in ${line.sourcePath}` }),
    createViewElement('code', { text: line.text, attributes: { title: `${line.sourcePath}:${line.sourceLine} · ${line.objectId}` } }));
  return row;
}

const messages = new Map([
  ['BINARY', 'Blame requires a UTF-8 text file.'],
  ['TOO_LARGE', 'This file exceeds the blame size limit.'],
  ['INVALID_IGNORE_FILE', 'The ignore list in this revision is invalid. Choose “Show every revision” to inspect the file.'],
  ['WORK_LIMIT', 'Git reached the work limit while attributing these lines.'],
]);

export function createBlameView(state, router) {
  const route = state.route;
  const section = createViewElement('section', { className: 'repository-section file-blame', attributes: {
    'aria-labelledby': 'blame-title', 'data-file-inspection': '', tabindex: '-1',
  } });
  appendViewChildren(section, createViewElement('h2', { text: 'Blame', attributes: { id: 'blame-title' } }),
    link(`${route.pathSegments.join('/')} at ${route.commitId.slice(0, 12)}`, {
      kind: 'repository-blob', repositoryId: route.repositoryId, commitId: route.commitId, pathSegments: route.pathSegments,
    }));
  if (!state.blame || state.blame.loading) {
    appendViewChildren(section, createLoadingStatus('Line attribution'));
    return section;
  }
  const page = state.blame.representation;
  if (!page) {
    appendViewChildren(section, createFileInspectionFailure(state, router));
    return section;
  }
  const nav = createViewElement('nav', { className: 'file-actions', attributes: { 'aria-label': 'Blame options' } });
  const configured = route.mode === 'repository';
  appendViewChildren(nav, link(configured ? 'Show every revision' : 'Apply repository ignore list',
    { ...route, mode: configured ? 'all' : 'repository' }, { 'data-blame-mode': '' }));
  const { movement, ...standard } = route;
  appendViewChildren(nav, link(movement ? 'Use standard attribution' : 'Trace moved and copied lines',
    movement ? standard : { ...route, movement: 'trace' }, { 'data-blame-movement': '' }));
  if (supportsBlameWhitespace(state.code?.blame)) {
    const { whitespace, ...ordinary } = route;
    appendViewChildren(nav, link(whitespace ? 'Include whitespace changes' : 'Ignore whitespace',
      whitespace ? ordinary : { ...route, whitespace: 'ignore-all' }, { 'data-blame-whitespace': '' }));
  }
  if (supportsBlameTraversal(state.code?.blame)) {
    const { traversal, ...allParents } = route;
    appendViewChildren(nav, link(traversal ? 'All parents' : 'First parent',
      traversal ? allParents : { ...route, traversal: 'first-parent' }, { 'data-blame-traversal': '' }));
  }
  if (route.start > 1) appendViewChildren(nav, link('Previous lines', { ...route, start: Math.max(1, route.start - 64) }, { 'data-blame-prev-page': '' }));
  if (page.nextStart) appendViewChildren(nav, link('Next lines', { ...route, start: page.nextStart }, { 'data-blame-next': '' }));
  appendViewChildren(section, nav);
  if (page.status !== 'TEXT' || !page.lines.length) {
    appendViewChildren(section, createViewElement('p', { text: messages.get(page.status) ?? 'This file is empty.' }));
    return section;
  }
  appendViewChildren(section, createViewElement('p', { text: `Lines ${route.start}–${page.lines.at(-1).number} of ${page.totalLines}` }));
  const list = createViewElement('ol', { className: 'blame-lines', attributes: { start: route.start, 'aria-label': 'Source lines and attribution' } });
  page.lines.forEach((line, index) => appendViewChildren(list, lineRow(route, line, page.lines[index - 1])));
  appendViewChildren(section, list);
  return section;
}
