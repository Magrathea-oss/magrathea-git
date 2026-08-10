import { resolveSample } from './sample.js';

export function createRouter({ rootEl, halClient, render }) {
  let state = { kind: 'groups', href: null, title: 'Groups', breadcrumbs: [], offline: false, sample: false };

  function navigate(next) {
    state = next;
    rootEl.dataset.kind = next.kind;
    render(next);
  }

  // fetchOrNull — a HAL fetch that must never break the UI: when the API is
  // offline the router renders the page shell with an offline note instead.
  async function fetchOrNull(href) {
    try {
      return await halClient.fetchHref(href);
    } catch {
      return resolveSample(href);
    }
  }

  async function fetchRootOrNull() {
    try {
      return await halClient.fetchRoot();
    } catch {
      return resolveSample('/sample/groups');
    }
  }

  return {
    state() {
      return state;
    },
    async goGroup(groupHref, title, trail) {
      const representation = await fetchOrNull(groupHref);
      const childGroups = representation?._links?.['child-groups']?.href
        ?? representation?._links?.groups?.href;
      const childRepos = representation?._links?.repositories?.href;
      navigate({
        kind: 'groups',
        href: groupHref,
        title,
        breadcrumbs: [...trail, { href: groupHref, title }],
        representation,
        childGroupsHref: childGroups ?? null,
        childReposHref: childRepos ?? null,
        offline: representation === null,
        sample: representation !== null && representation !== undefined,
      });
    },
    async goRepository(repoHref, title, trail) {
      const representation = await fetchOrNull(repoHref);
      navigate({
        kind: 'repositories',
        href: repoHref,
        title,
        breadcrumbs: [...trail, { href: repoHref, title }],
        representation,
        offline: representation === null,
        sample: representation !== null && representation !== undefined,
      });
    },
    async goHome() {
      const root = await fetchRootOrNull();
      navigate({
        kind: 'groups',
        href: root?.href ?? null,
        title: 'Groups',
        breadcrumbs: [{ href: root?.href ?? null, title: 'Groups' }],
        representation: root,
        childGroupsHref: root?.href ?? null,
        childReposHref: root?._links?.repositories?.href ?? null,
        offline: root === null,
        sample: root !== null && root !== undefined,
      });
    },
    navigate,
  };
}
