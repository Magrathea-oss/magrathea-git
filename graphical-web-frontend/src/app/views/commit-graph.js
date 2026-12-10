import { appendViewChildren, createViewElement } from './shell-components.js';

const MAX_LANES = 6;
const MAX_VISIBLE_PARENTS = 8;
const MAX_DRAWN_COMMITS = 64;
const FULL_ID = /^[0-9a-f]{40}$/u;
const validId = value => typeof value === 'string' && FULL_ID.test(value);

function graphRows(commits) {
  // The history window uses Git timestamps. Put a child ahead of its in-window parents
  // even when a parent has a later timestamp. Prefer the history order between ties.
  const remaining = new Map(commits.map(commit => [commit.objectId, 0]));
  for (const commit of commits) {
    for (const parent of new Set(commit.parents)) {
      if (remaining.has(parent)) remaining.set(parent, remaining.get(parent) + 1);
    }
  }
  const ordered = [];
  while (remaining.size) {
    const commit = commits.find(row => remaining.get(row.objectId) === 0);
    if (!commit) return null;
    ordered.push(commit);
    remaining.delete(commit.objectId);
    for (const parent of new Set(commit.parents)) {
      if (remaining.has(parent)) remaining.set(parent, remaining.get(parent) - 1);
    }
  }
  return ordered;
}

function occupyLane(active, objectId) {
  const existing = active.indexOf(objectId);
  if (existing >= 0) return existing;
  const free = active.indexOf(null);
  if (free >= 0) active[free] = objectId;
  return free;
}

export function projectCommitGraph(commits) {
  if (!Array.isArray(commits) || commits.length > 512 || commits.some(commit => !validId(commit?.objectId)
    || !Array.isArray(commit.parents) || commit.parents.some(parent => !validId(parent)))) return null;
  const ids = new Set(commits.map(commit => commit.objectId));
  if (ids.size !== commits.length) return null;
  const fallback = { rows: commits, tracks: null, ids };
  if (commits.length > MAX_DRAWN_COMMITS) return fallback;
  const rows = graphRows(commits);
  if (rows == null) return null;
  const active = Array(MAX_LANES).fill(null);
  const tracks = [];
  for (const commit of rows) {
    const arriving = active.flatMap((id, lane) => id == null ? [] : [lane]);
    const lane = occupyLane(active, commit.objectId);
    if (lane < 0) return fallback;
    active[lane] = null;
    const outgoing = [...new Set(commit.parents)].filter(parent => ids.has(parent)).map(parent => occupyLane(active, parent));
    if (outgoing.includes(-1)) return fallback;
    tracks.push({ lane, arriving, outgoing });
  }
  return { rows, tracks, ids };
}

function drawTrack({ lane, arriving, outgoing }, merge) {
  const track = createViewElement('div', { className: 'commit-graph__track', attributes: { 'aria-hidden': 'true' } });
  const canvas = createViewElement('canvas', { attributes: { width: 84, height: 48, 'aria-hidden': 'true' } });
  appendViewChildren(track, canvas);
  const pen = canvas.getContext?.('2d');
  if (!pen) return track;
  const x = index => 7 + index * 14;
  const center = x(lane);
  pen.strokeStyle = '#176d66';
  pen.lineWidth = 2;
  for (const incoming of arriving) {
    pen.beginPath();
    pen.moveTo(x(incoming), 0);
    pen.lineTo(x(incoming), incoming === lane ? 24 : 48);
    pen.stroke();
  }
  for (const target of outgoing) {
    pen.beginPath();
    pen.moveTo(center, 24);
    pen.bezierCurveTo(center, 36, x(target), 36, x(target), 48);
    pen.stroke();
  }
  return appendViewChildren(track, createViewElement('span', {
    className: merge ? 'commit-graph__node commit-graph__node--merge' : 'commit-graph__node', attributes: { 'data-lane': lane },
  }));
}

function parentLinks(commit, hrefFor, ids) {
  if (!commit.parents.length) return createViewElement('span', { text: 'Root commit', className: 'commit-graph__root' });
  const group = createViewElement('details', { className: 'commit-graph__parents' });
  const links = createViewElement('ol');
  for (const parent of commit.parents.slice(0, MAX_VISIBLE_PARENTS)) {
    const row = createViewElement('li');
    const link = createViewElement('a', { text: parent.slice(0, 12), attributes: {
      href: hrefFor(parent), 'data-graph-parent': parent, 'aria-label': `Parent commit ${parent}`,
    } });
    appendViewChildren(row, link, ids.has(parent) ? null : createViewElement('span', { text: 'Outside this page' }));
    appendViewChildren(links, row);
  }
  return appendViewChildren(group, createViewElement('summary', {
    text: commit.parents.length === 1 ? '1 parent' : `${commit.parents.length} parents`,
  }), links, commit.parents.length > MAX_VISIBLE_PARENTS ? createViewElement('p', {
    text: 'Open the commit to see its complete parent list.',
  }) : null);
}

export function createCommitGraph(commits, hrefFor) {
  const graph = projectCommitGraph(commits);
  if (graph == null) return createViewElement('p', { text: 'Commit graph unavailable.', attributes: { role: 'alert' } });
  const content = createViewElement('div', { attributes: { 'data-commit-graph': '' } });
  if (!graph.rows.length) return appendViewChildren(content, createViewElement('p', { text: 'No commits.' }));
  if (graph.tracks == null) appendViewChildren(content, createViewElement('p', {
    text: graph.rows.length > MAX_DRAWN_COMMITS
      ? 'This window is too large to draw. Commit and parent links are still available.'
      : 'This window has too many paths to draw. Commit and parent links are still available.',
  }));
  const list = createViewElement('ol', { className: 'commit-graph', attributes: { 'aria-label': 'Commits and Git parents' } });
  graph.rows.forEach((commit, index) => {
    const row = createViewElement('li', {
      className: graph.tracks ? 'commit-graph__row commit-graph__row--drawn' : 'commit-graph__row',
      attributes: { 'data-graph-node': commit.objectId },
    });
    if (graph.tracks) appendViewChildren(row, drawTrack(graph.tracks[index], commit.parents.length > 1));
    const info = createViewElement('div', { className: 'commit-graph__entry' });
    const label = commit.metadata?.title || commit.objectId.slice(0, 12);
    const link = createViewElement('a', { text: label, className: 'commit-graph__commit', attributes: { href: hrefFor(commit.objectId) } });
    const context = createViewElement('div', { className: 'commit-graph__context' });
    appendViewChildren(context, createViewElement('code', { text: commit.objectId.slice(0, 12) }), parentLinks(commit, hrefFor, graph.ids));
    appendViewChildren(row, appendViewChildren(info, link, context));
    appendViewChildren(list, row);
  });
  return appendViewChildren(content, list);
}
