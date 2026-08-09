// router.js — navigate the namespace by following ONE-LEVEL HAL links.
// We never request a recursive group tree: each view fetches only the
// immediate children of the current node via the HAL _links affordances.

export function createRouter({ rootEl, halClient, render }) {
  let state = { kind: 'groups', href: null, title: 'Groups', breadcrumbs: [] };

  function navigate(next) {
    state = next;
    rootEl.dataset.kind = next.kind;
    render(next);
  }

  return {
    state() {
      return state;
    },
    // goGroup(groupHref, title) — follow the group _links["child-groups"] /
    // immediate-children affordance for the NEXT level only.
    async goGroup(groupHref, title, trail) {
      const representation = await halClient.fetchHref(groupHref);
      const childGroups = representation?._links?.['child-groups']?.href
        ?? representation?._links?.groups?.href;
      const childRepos = representation?._links?.['repositories']?.href;
      navigate({
        kind: 'groups',
        href: groupHref,
        title,
        breadcrumbs: [...trail, { href: groupHref, title }],
        representation,
        childGroupsHref: childGroups ?? null,
        childReposHref: childRepos ?? null,
      });
    },
    async goRepository(repoHref, title, trail) {
      const representation = await halClient.fetchHref(repoHref);
      navigate({
        kind: 'repositories',
        href: repoHref,
        title,
        breadcrumbs: [...trail, { href: repoHref, title }],
        representation,
      });
    },
    async goHome() {
      const root = await halClient.fetchRoot();
      navigate({
        kind: 'groups',
        href: root?.href ?? null,
        title: 'Groups',
        breadcrumbs: [{ href: root?.href ?? null, title: 'Groups' }],
        representation: root,
        childGroupsHref: root?.href ?? null,
        childReposHref: root?._links?.repositories?.href ?? null,
      });
    },
    navigate,
  };
}
