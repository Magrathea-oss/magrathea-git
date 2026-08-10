// Sample-data preview for REQ-WEB-020.
//
// REQ-WEB-020 is @not-implemented in the feature file. When the live backend
// HAL API is unreachable, the preview renders a small, clearly-labelled
// sample namespace (live model shape: groups / children / repositories).
// This is illustrative only: it is never presented as live API data and it is
// not validated behaviour.
const SAMPLE_ROOT = {
  groups: [
    {
      slug: 'engineering',
      route: 'engineering',
      _links: { self: { href: '/api/groups/35d1e0ca-23bb-4add-aea8-3b5e62e2a35b' } },
    },
    {
      slug: 'science',
      route: 'science',
      _links: { self: { href: '/api/groups/6f3a9c10-77d2-4e1c-8a0f-1c2b3d4e5f60' } },
    },
  ],
  _links: { self: { href: '/api/groups' } },
};

const SAMPLE_GROUPS = {
  '35d1e0ca-23bb-4add-aea8-3b5e62e2a35b': {
    slug: 'engineering',
    route: 'engineering',
    children: [
      { slug: 'platform', route: 'engineering/platform' },
      { slug: 'science', route: 'engineering/science' },
    ],
  },
  '6f3a9c10-77d2-4e1c-8a0f-1c2b3d4e5f60': {
    slug: 'science',
    route: 'science',
    children: [],
  },
};

export function resolveSample(href) {
  if (href === '/sample/groups') {
    return SAMPLE_ROOT;
  }
  const m = /\/groups\/([^/]+)$/.exec(href ?? '');
  if (m) {
    return SAMPLE_GROUPS[m[1]] ?? null;
  }
  return null;
}
