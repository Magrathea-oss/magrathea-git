// Sample-data preview for REQ-WEB-020.
//
// REQ-WEB-020 is @not-implemented in the feature file, and this environment
// has no backend/seed data (no SQL fixtures), so the router falls back to a
// small, clearly-labelled sample namespace whenever the HAL API is unreachable.
// This is illustrative only: it is never presented as live API data and it is
// not validated behaviour.
export function resolveSample(href) {
  const namespace = {
    '/sample/groups': {
      _links: {
        'child-groups': [
          { href: '/sample/groups/engineering', title: 'engineering' },
          { href: '/sample/groups/science', title: 'science' },
        ],
        repositories: { href: '/sample/groups/repositories' },
      },
      _counts: { groups: 2, repositories: 2 },
    },
    '/sample/groups/engineering': {
      _links: {
        'child-groups': [
          { href: '/sample/groups/engineering/platform', title: 'platform' },
        ],
        repositories: { href: '/sample/groups/engineering/repositories' },
      },
      _counts: { groups: 1, repositories: 2 },
    },
    '/sample/groups/engineering/platform': {
      _links: {
        'child-groups': [],
        repositories: { href: '/sample/groups/engineering/platform/repositories' },
      },
      _counts: { groups: 0, repositories: 1 },
    },
    '/sample/groups/science': {
      _links: {
        'child-groups': [],
        repositories: { href: '/sample/groups/science/repositories' },
      },
      _counts: { groups: 0, repositories: 1 },
    },
    '/sample/groups/repositories': {
      repositories: [{ name: 'road-runner' }, { name: 'key-service' }],
    },
    '/sample/groups/engineering/repositories': {
      repositories: [{ name: 'road-runner' }, { name: 'key-service' }],
    },
    '/sample/groups/engineering/platform/repositories': {
      repositories: [{ name: 'orchestrator' }],
    },
    '/sample/groups/science/repositories': {
      repositories: [{ name: 'deep-space' }],
    },
  };
  return namespace[href] ?? null;
}
