import { describe, expect, it } from 'vitest';
import { projectCommitGraph } from './commit-graph.js';

const id = digit => digit.repeat(40);
const row = (objectId, parents) => ({ objectId, parents });

describe('commit graph projection', () => {
  it('draws both in-window parent lanes and rejoins them despite timestamp order', () => {
    const [merge, left, right, root] = ['a', 'b', 'c', 'd'].map(id);
    const graph = projectCommitGraph([row(merge, [left, right]), row(root, []), row(right, [root]), row(left, [root])]);
    expect(graph.rows.map(commit => commit.objectId)).toEqual([merge, right, left, root]);
    expect(graph.tracks).toEqual([
      { lane: 0, arriving: [], outgoing: [0, 1] },
      { lane: 1, arriving: [0, 1], outgoing: [1] },
      { lane: 0, arriving: [0, 1], outgoing: [1] },
      { lane: 1, arriving: [1], outgoing: [] },
    ]);
  });

  it('retains a parent outside the window without connecting it to a local row', () => {
    const [tip, outside] = ['a', 'f'].map(id);
    const graph = projectCommitGraph([row(tip, [outside])]);
    expect(graph.rows[0].parents).toEqual([outside]);
    expect(graph.tracks[0].outgoing).toEqual([]);
    expect(graph.ids.has(outside)).toBe(false);
  });
});
