// One-level HAL link router for the graphical-web SPA (REQ-WEB-020).
//
// navigate() follows exactly one HAL `_links` relation and updates the current
// view. It never expands a recursive descendant tree: the "children" of a
// group are always only its immediate child groups/repositories.

import { createHalClient } from './hal-client.js';

export function createRouter({ client = createHalClient(), onView = null } = {}) {
  let current = { path: '/', title: 'Root', representation: null };

  return {
    current() {
      return current;
    },

    // TODO(core-coder): implement navigate(halLink) — resolve the ONE
    // relation (e.g. "child-group" or "repositories"), fetch that path, and
    // call onView(next). The route table and view mounting live here.
    async navigate(_halLink) {
      // Scaffold only: the route table maps relation -> fetch + view.
      // Implementation fetches one level and sets `current`, then renders.
      return current;
    },
  };
}
