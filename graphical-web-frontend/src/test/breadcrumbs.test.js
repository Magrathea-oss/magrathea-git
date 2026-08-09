import { describe, it, expect } from 'vitest';
import { buildBreadcrumbs } from '../app/breadcrumbs.js';

// REQ-WEB-020 contract: a page shows the visible navigation root -> current
// group, plus the current group's IMMEDIATE child groups/repositories — never
// a recursive descendant tree.
describe('breadcrumbs one-level trail', () => {
  it('builds visible-root -> current-group crumbs plus immediate children', () => {
    const trail = buildBreadcrumbs({
      visibleRoot: { slug: 'engineering', label: 'Engineering' },
      currentGroup: { id: 'g1', slug: 'platform' },
      immediateChildren: [
        { slug: 'security', type: 'group', id: 'g2' },
        { slug: 'road-runner', type: 'repository', repositoryId: 'r1' },
      ],
    });
    expect(trail.crumbs).toEqual([
      { label: 'Engineering', type: 'root' },
      { label: 'platform', type: 'group', id: 'g1' },
    ]);
    expect(trail.children).toHaveLength(2);
    expect(trail.children[0]).toEqual({ label: 'security', type: 'group', id: 'g2' });
    expect(trail.children[1]).toEqual({ label: 'road-runner', type: 'repository', id: 'r1' });
  });

  it('omits the root and current group when absent', () => {
    const trail = buildBreadcrumbs({ visibleRoot: null, currentGroup: null, immediateChildren: [] });
    expect(trail.crumbs).toEqual([]);
    expect(trail.children).toEqual([]);
  });
});
