import { describe, expect, it } from 'vitest';
import { evidenceResource, reviewEvidencePage, matchesApproval, matchesMergeReceipt } from './review-evidence.js';

const route = { repositoryId: 'repo', pullRequestId: 'review' };
const collection = 'https://example.test/api/repositories/repo/pull-requests';
const resource = new URL(collection + '/review/evidence');
const rel = 'urn:magrathea-git:rel:review-evidence';
const approve = 'urn:magrathea-git:rel:approve-revision';
const source = 'a'.repeat(40), target = 'b'.repeat(40);
const current = { source, target };
const item = { kind: 'APPROVAL', name: 'reader', status: 'APPROVED', source, target, validity: 'CURRENT' };
const links = { self: { href: resource.href }, [approve]: { href: resource.href + '/approval' } };
const page = { ...route, current, items: [item], _links: links };

describe('review status', () => {
  it('follows only the current review evidence resource', () => {
    const detail = href => ({ ...route, _links: { [rel]: { href }, 'urn:magrathea-git:rel:conversation': { href: collection + '/review/conversation' } } });
    expect(evidenceResource(detail(resource.href),collection)?.href).toBe(resource.href);
    for (const url of [resource.href.replace('example.test','other.test'), resource.href.replace('/review/','/other/'), resource.href+'?a=1']) {
      expect(evidenceResource(detail(url),collection)).toBeNull();
    }
  });

  it('requires a scoped approval and refuses misleading current results', () => {
    const olderResponse = reviewEvidencePage(page,route,resource);
    expect(olderResponse?.approve).toBe(links[approve].href);
    expect(olderResponse?.viewerApprovedCurrentRevision).toBe(false);
    expect(reviewEvidencePage({ ...page, viewerApprovedCurrentRevision: 'true' },route,resource)?.viewerApprovedCurrentRevision).toBe(false);
    for (const change of [{ current: null }, { items: [{ ...item, source: target }] }, { items: [item,item] },
      { _links: { ...links, [approve]: { href: collection+'/other/evidence/approval' } } }, { repositoryId: 'other' }]) {
      expect(reviewEvidencePage({ ...page,...change },route,resource)).toBeNull();
    }
    const unavailable = { ...page, current: null, items: [{ ...item, validity: 'UNAVAILABLE' }], _links: { self: links.self } };
    expect(reviewEvidencePage(unavailable,route,resource)?.approve).toBeUndefined();
    expect(reviewEvidencePage({ ...unavailable, viewerApprovedCurrentRevision: true },route,resource)?.viewerApprovedCurrentRevision).toBe(false);
  });

  it('accepts only a complete previous approval that differs from the observed pair', () => {
    const previousApproval = { ...current, target: 'c'.repeat(40) };
    expect(reviewEvidencePage({ ...page, previousApproval }, route, resource)?.previousApproval).toEqual(previousApproval);
    for (const overrides of [{ previousApproval: current }, { previousApproval: { source } },
      { previousApproval: { ...previousApproval, source: 'refs/heads/main' } }, { viewerApprovedCurrentRevision: true },
      { current: null, items: [], _links: { self: links.self } }]) {
      expect(reviewEvidencePage({ ...page, previousApproval, ...overrides }, route, resource)).toBeNull();
    }
  });

  it('scopes continuation to the final item and treats check names as opaque', () => {
    const items = Array.from({length:25},(_,n)=>({ ...item, name:'review / '+n }));
    const expected = { kind:'APPROVAL', name:'review / 24' };
    const next = resource.href+'?afterKind=APPROVAL&afterName=review%20%2F%2024';
    const checked = href => reviewEvidencePage({ ...page,items,_links:{...links,next:{href}} },route,resource);
    expect(checked(next)?.next).toEqual(expected);
    for (const wrong of [next.replace('24','23'),next.replace('APPROVAL','CHECK'),next.replace('/review/','/other/'),next+'&afterKind=CHECK']) {
      expect(checked(wrong)).toBeNull();
    }
  });

  it('confirms the approved revision, repository, review and a server-attributed reviewer', () => {
    const receipt = { ...route, revision: current, reviewer: 'local operator' };
    expect(matchesApproval(receipt,route,current)).toBe(true);
    for (const wrong of [{ repositoryId:'other' },{ pullRequestId:'other' },{ reviewer:'' },{ revision: {source:target,target} }]) {
      expect(matchesApproval({ ...receipt,...wrong },route,current)).toBe(false);
    }
  });
});

describe('merge requirement summaries', () => {
  const policy = { family: 'protected', version: '1.0', bindingRevision: 2, commit: target };
  const met = { state: 'MET', minimumApprovals: 2, currentApprovals: 2, policy,
    checks: [{ name: 'build', status: 'SUCCESS' }] };
  const read = (requirements, revision = current) => reviewEvidencePage(
    { ...page, requirements, current: revision, items: [], _links: { self: links.self } }, route, resource).requirements;

  it('offers only reportable checks declared for this review and its current source', () => {
    const withOffers = (overrides = {}) => reviewEvidencePage({ ...page, items: [], _links: { self: links.self },
      requirements: met, reportableRequiredChecks: ['not-declared', 'build', 'build'], ...overrides }, route, resource);
    expect(withOffers().localCheckReport).toEqual({ ...route, source, names: ['build'] });
    for (const overrides of [{ reportableRequiredChecks: [] }, { reportableRequiredChecks: undefined },
      { reportableRequiredChecks: 'build' }, { current: null }, { requirements: { state: 'CLOSED' } },
      { requirements: { state: 'UNAVAILABLE' } }, { requirements: { state: 'NO_POLICY' } }]) {
      expect(withOffers(overrides).localCheckReport).toBeNull();
    }
  });

  it('preserves the pinned result and the individual blockers', () => {
    expect(read(met)).toEqual(met);
    for (const status of ['PENDING', 'FAILURE', 'MISSING', 'STALE', 'UNVERIFIED']) {
      const outstanding = { ...met, state: 'OUTSTANDING', checks: [{ name: 'build', status }] };
      expect(read(outstanding)).toEqual(outstanding);
    }
    expect(read({ state: 'NO_POLICY' }).state).toBe('NO_POLICY');
  });

  it('requires a current governed pair, explicit permission and the assessed strategy before showing a Git result', () => {
    const clean = { actorMayMerge: true, strategies: ['MERGE_COMMIT'], git: 'CLEAN' };
    const assessment = (raw, requirements = met) => reviewEvidencePage(
      { ...page, requirements, mergeAssessment: raw }, route, resource).mergeAssessment;
    expect(assessment(clean)).toEqual(clean);
    expect(assessment({ ...clean, actorMayMerge: false, git: 'NOT_CHECKED' })?.actorMayMerge).toBe(false);
    expect(assessment({ ...clean, strategies: ['SQUASH'], git: 'NOT_CHECKED' })?.strategies).toEqual(['SQUASH']);
    for (const change of [{ actorMayMerge: false }, { strategies: ['SQUASH'] }, { strategies: [] },
      { strategies: ['MERGE_COMMIT','MERGE_COMMIT'] }, { git: 'NOT_CHECKED' }, { git: 'READY' }]) {
      expect(assessment({ ...clean, ...change })).toBeNull();
    }
    expect(assessment(clean, { state: 'NO_POLICY' })).toBeNull();
    expect(assessment(clean, { state: 'REVISION_UNAVAILABLE', policy })).toBeNull();
  });

  it('accepts bounded conflict paths only with a conflict result', () => {
    const conflict = { actorMayMerge: true, strategies: ['MERGE_COMMIT'], git: 'CONFLICT',
      conflictPaths: ['docs/a b.md'], conflictsTruncated: false };
    const read = mergeAssessment => reviewEvidencePage({ ...page, requirements: met, mergeAssessment }, route, resource).mergeAssessment;
    expect(read(conflict)).toEqual(conflict);
    expect(read({ ...conflict, conflictPaths: [], conflictsTruncated: true })?.git).toBe('CONFLICT');
    for (const overrides of [{ git: 'CLEAN' }, { conflictsTruncated: undefined }, { conflictPaths: [] },
      { conflictPaths: ['duplicate', 'duplicate'] }, { conflictPaths: ['é'.repeat(2049)] },
      { conflictPaths: Array.from({ length: 33 }, (_, i) => String(i)) }]) {
      expect(read({ ...conflict, ...overrides })).toBeNull();
    }
  });

  it('withholds contradictory success, ambiguous authority and duplicate checks', () => {
    for (const data of [undefined, { ...met, currentApprovals: 1 }, { ...met, policy: null },
      { ...met, policy: { ...policy, commit: 'HEAD' } }, { ...met, checks: [...met.checks, ...met.checks] },
      { ...met, checks: [{ name: 'build', status: 'STALE' }] }, { state: 'NO_POLICY', policy }]) {
      expect(read(data).state).toBe('UNAVAILABLE');
    }
    expect(read(met, null).state).toBe('UNAVAILABLE');
  });
});


describe('protected merge confirmation', () => {
  const hash = 'sha256:' + 'a'.repeat(64);
  const policy = { family: 'protected', version: '1.0', bindingRevision: 3, commit: source, semanticHash: hash };
  const met = { state: 'MET', minimumApprovals: 2, currentApprovals: 2, checks: [], policy };
  const assessment = { actorMayMerge: true, strategies: ['MERGE_COMMIT'], git: 'CLEAN' };
  const rel = 'urn:magrathea-git:rel:merge-pull-request';
  const href = new URL('merge', resource).href;
  const submission = { source, target, bindingRevision: 3, semanticHash: hash, strategy: 'MERGE_COMMIT' };
  const read = (extra = {}, link = href) => reviewEvidencePage({ ...page, items: [], requirements: met,
    mergeAssessment: assessment, _links: { self: links.self, [rel]: { href: link } }, ...extra }, route, resource);

  it('offers only the canonical action for the reviewed commits and satisfied policy snapshot', () => {
    expect(read().merge).toEqual({ href, submission });
    expect(read({}, 'https://elsewhere.test/merge').merge).toBeUndefined();
    expect(read({ requirements: { ...met, policy: { ...policy, semanticHash: 'unknown' } } }).merge).toBeUndefined();
    expect(read({ mergeAssessment: { ...assessment, git: 'CONFLICT' } }).merge).toBeUndefined();
    expect(read({ mergeAssessment: { ...assessment, actorMayMerge: false, git: 'NOT_CHECKED' } }).merge).toBeUndefined();
  });

  it('recovers the original pair when the currently observed target has moved', () => {
    const recovered = read({ current: { source, target: 'c'.repeat(40) }, requirements: { state: 'UNAVAILABLE' },
      mergeAssessment: null, pendingMerge: submission });
    expect(recovered.merge).toBeUndefined();
    expect(recovered.recover).toEqual({ href, submission });
    expect(read({ pendingMerge: { ...submission, target: 'HEAD' } }).recover).toBeUndefined();
    expect(read({ requirements: { state: 'MERGED' }, pendingMerge: submission }).recover).toBeUndefined();
  });

  it('checks the target ref, both parents, result, strategy and binding of a returned receipt', () => {
    const targetRef = 'refs/heads/main';
    const receipt = { ...route, targetRef, oldObjectId: target, newObjectId: 'c'.repeat(40),
      parentObjectIds: [target, source], bindingRevision: 3, semanticHash: hash, strategy: 'MERGE_COMMIT' };
    expect(matchesMergeReceipt(receipt, route, submission, targetRef)).toBe(true);
    for (const changed of [{ targetRef: 'refs/heads/release' }, { repositoryId: 'other' }, { pullRequestId: 'other' },
      { newObjectId: target }, { parentObjectIds: [source, target] }, { bindingRevision: 4 },
      { strategy: 'SQUASH' }, { semanticHash: 'unknown' }]) {
      expect(matchesMergeReceipt({ ...receipt, ...changed }, route, submission, targetRef)).toBe(false);
    }
  });
});
