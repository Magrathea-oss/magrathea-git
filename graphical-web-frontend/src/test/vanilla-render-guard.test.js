import { describe, it, expect } from 'vitest';
import { isVanillaRepository, filterLinkRelsForRepository } from '../app/vanilla-render-guard.js';

// REQ-WEB-020 contract: a VANILLA repository exposes no Governance, Policy,
// or pull-request affordances in the graphical web.
describe('vanilla-render-guard', () => {
  it('detects VANILLA repositories', () => {
    expect(isVanillaRepository({ repositoryKind: 'VANILLA' })).toBe(true);
    expect(isVanillaRepository({ kind: 'vanilla' })).toBe(true);
    expect(isVanillaRepository({ repositoryKind: 'GOVERNED' })).toBe(false);
  });

  it('drops governance/policy/pull-request rels for VANILLA repositories', () => {
    const rels = ['child-group', 'governance', 'policy', 'pull-request', 'files'];
    const kept = filterLinkRelsForRepository({ repositoryKind: 'VANILLA' }, rels);
    expect(kept).toEqual(['child-group', 'files']);
  });

  it('keeps all rels for non-VANILLA repositories', () => {
    const rels = ['governance', 'policy', 'pull-request'];
    expect(filterLinkRelsForRepository({ repositoryKind: 'GOVERNED' }, rels)).toEqual(rels);
  });
});
