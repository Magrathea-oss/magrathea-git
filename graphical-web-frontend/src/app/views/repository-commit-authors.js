import { format } from '../route-codec.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

export function createCommitAuthorsView(state, router, { embedded = false } = {}) {
  const { route, commitAuthors } = state;
  const panel = createViewElement('section', { className: 'repository-section commit-author-report', attributes: {
    'data-commit-authors': '', 'aria-labelledby': 'commit-authors-title', 'data-repository-read-panel': 'commit-authors', tabindex: '-1',
  } });
  if (!embedded) appendViewChildren(panel, createViewElement('a', { text: 'Back to Code', attributes: {
    href: format({ kind: 'repository-revision-code', repositoryId: route.repositoryId, commitId: route.commitId }),
  } }));
  appendViewChildren(panel, createViewElement(embedded ? 'h3' : 'h2', {
    text: 'Commit authors', attributes: { id: 'commit-authors-title' },
  }));
  if (!commitAuthors || commitAuthors.loading) {
    return appendViewChildren(panel, createViewElement('p', { text: 'Loading commit authors…', attributes: { role: 'status' } }));
  }
  if (commitAuthors.unborn) return appendViewChildren(panel,
    createViewElement('p', { text: 'No commits on the default branch.' }));
  const report = commitAuthors.representation;
  if (!report) {
    const message = commitAuthors.defaultBranchUnavailable ? 'The default branch could not be resolved'
      : commitAuthors.limitReached ? 'The Git author report exceeded its read limit'
      : commitAuthors.issue === 'access-denied' ? 'You do not have read access to this author report'
        : 'Commit author report unavailable';
    appendRepositoryPanelReadStatus(panel, { read: commitAuthors, target: 'commit-authors', message,
      routeHref: state.routeHref, retryRead: router.retryRepositoryRead });
    return panel;
  }

  const { repositoryId, commitId } = report;
  const scope = report.moreHistory ? `Newest ${report.sampledCommits} commits` : `All ${report.sampledCommits} reachable commits`;
  const history = createViewElement('a', { text: commitId.slice(0, 12), attributes: {
    href: format({ kind: 'repository-revision-commits', repositoryId, commitId }),
    'aria-label': `Open history at ${commitId}`,
  } });
  appendViewChildren(panel, appendViewChildren(createViewElement('p'),
    createViewElement('span', { text: `${scope} · Commit ` }), history));
  if (report.moreHistory) appendViewChildren(panel, createViewElement('p', { text: 'Older commits remain in history.' }));
  const table = createViewElement('table', { className: 'commit-author-counts' });
  const header = createViewElement('tr');
  for (const text of ['Git author name', 'Commits']) appendViewChildren(header,
    createViewElement('th', { text, attributes: { scope: 'col' } }));
  appendViewChildren(table, appendViewChildren(createViewElement('thead'), header));
  const body = createViewElement('tbody');
  for (const { name, commits } of report.authors) {
    const row = createViewElement('tr');
    appendViewChildren(row, createViewElement('th', { text: name, attributes: { scope: 'row' } }),
      createViewElement('td', { text: String(commits) }));
    appendViewChildren(body, row);
  }
  if (report.authors.length) appendViewChildren(panel, appendViewChildren(table, body));
  if (report.unattributedCommits) appendViewChildren(panel,
    createViewElement('p', { text: `Commits without a displayable author name · ${report.unattributedCommits}` }));
  appendViewChildren(panel, createWeeklyActivity(report, embedded ? 'h4' : 'h3'),
    createViewElement('time', { text: `Read ${new Date(report.computedAt).toLocaleString()}`,
    attributes: { datetime: report.computedAt } }));
  return panel;
}

function createWeeklyActivity({ activity, authors }, heading) {
  const section = createViewElement('section', { className: 'commit-activity', attributes: {
    'aria-labelledby': 'weekly-activity-title',
  } });
  appendViewChildren(section, createViewElement(heading, { text: 'Weekly activity', attributes: { id: 'weekly-activity-title' } }));
  if (!activity) return appendViewChildren(section,
    createViewElement('p', { text: 'Weekly activity is unavailable for this read.' }));

  const filter = createViewElement('select', { attributes: { id: 'weekly-activity-author', 'data-activity-author': '' } });
  appendViewChildren(filter, createViewElement('option', { text: 'All authors', attributes: { value: '-1' } }));
  for (const [index, author] of authors.entries()) {
    appendViewChildren(filter, createViewElement('option', { text: author.name, attributes: { value: String(index) } }));
  }
  const table = createViewElement('table', { className: 'commit-activity-table' });
  const headings = appendViewChildren(createViewElement('tr'),
    createViewElement('th', { text: 'Week starting (UTC)', attributes: { scope: 'col' } }),
    createViewElement('th', { text: 'Commits', attributes: { scope: 'col' } }));
  const body = createViewElement('tbody');
  appendViewChildren(table, appendViewChildren(createViewElement('thead'), headings), body);
  const outside = createViewElement('p', { attributes: { 'data-activity-outside': '', 'aria-live': 'polite' } });
  const peak = Math.max(1, ...activity.weeks.map(week => week.totalCommits));

  function renderCounts(index) {
    const countFor = bucket => index < 0 ? bucket.totalCommits : bucket.authorCommits[index];
    const rows = activity.weeks.map(week => {
      const count = countFor(week);
      const date = appendViewChildren(createViewElement('th', { attributes: { scope: 'row' } }),
        createViewElement('time', { text: week.weekStart, attributes: { datetime: week.weekStart } }));
      const track = createViewElement('span', { className: 'commit-activity-track', attributes: { 'aria-hidden': 'true' } });
      appendViewChildren(track, createViewElement('span', { attributes: { style: `width: ${count / peak * 100}%` } }));
      const counts = appendViewChildren(createViewElement('div', { className: 'commit-activity-count' }), track,
        createViewElement('span', { text: String(count), attributes: { 'data-activity-count': '' } }));
      return appendViewChildren(createViewElement('tr'), date, appendViewChildren(createViewElement('td'), counts));
    });
    body.replaceChildren(...rows);
    outside.textContent = `Commits outside these weeks · ${countFor(activity.outside)}`;
  }

  filter.addEventListener('change', () => renderCounts(Number(filter.value)));
  renderCounts(-1);
  return appendViewChildren(section,
    createViewElement('p', { text: 'Twelve weeks through the selected commit’s week, using Git committer dates.' }),
    appendViewChildren(createViewElement('div', { className: 'commit-activity-filter' }),
      createViewElement('label', { text: 'Git author', attributes: { for: 'weekly-activity-author' } }), filter),
    table, outside);
}
