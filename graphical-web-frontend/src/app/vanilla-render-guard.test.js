import { describe, it, expect } from 'vitest';
import { isVanillaRepository, stripVanillaGovernanceLinks } from './vanilla-render-guard.js';

describe('vanilla-render-guard (REQ-WEB-020)', () => {
  it('detects VANILLA repositories', () => {
    expect(isVanillaRepository({ name: 'repo-vanilla-1' })).toBe(true);
    expect(isVanillaRepository({ name: 'standard-repo' })).toBe(false);
  });
  it('strips governance/policy/pull-request links for VANILLA', () => {
    const guarded = stripVanillaGovernanceLinks({
      name: 'repo-vanilla-1',
      _links: {
        self: { href: '/r/1' },
        governance: { href: '/r/1/governance' },
        policy: { href: '/r/1/policy' },
        'pull-request': { href: '/r/1/pr' },
      },
    });
    expect(guarded._links.self).toBeDefined();
    expect(guarded._links.governance).toBeUndefined();
    expect(guarded._links.policy).toBeUndefined();
    expect(guarded._links['pull-request']).toBeUndefined();
  });
  it('keeps governance links for non-VANILLA repos', () => {
    const kept = stripVanillaGovernanceLinks({ name: 'standard-repo', _links: { governance: { href: '/g' } } });
    expect(kept._links.governance).toBeDefined();
  });
});
