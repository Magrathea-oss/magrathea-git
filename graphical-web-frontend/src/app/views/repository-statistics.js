import { appendViewChildren, createViewElement } from './shell-components.js';
import { hostedStorageMeasurement } from '../repository-statistics.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';

export function addStatisticsDisclosure(heading, section, state, router) {
  const current = state.statistics;
  const button = createViewElement('button', {
    className: 'statistics-toggle',
    text: 'Statistics',
    attributes: { type: 'button', 'aria-expanded': String(Boolean(current)), 'data-repository-statistics': state.routeHref },
  });
  button.addEventListener('click', () => { void router.toggleStatistics(); });
  appendViewChildren(heading, button);
  if (!current) return;
  const panelId = 'repository-statistics-panel';
  button.setAttribute('aria-controls', panelId);
  const panel = createViewElement('section', {
    className: 'repository-statistics', attributes: { id: panelId, 'aria-label': 'Repository statistics', 'aria-live': 'polite',
      'data-repository-read-panel': 'statistics', tabindex: '-1' },
  });
  const report = current.report;
  if (report) {
    const facts = createViewElement('dl');
    for (const [key, label] of [['branches', 'Local branches'], ['tags', 'Tags'], ['defaultHistory', 'Reachable commits']]) {
      const metric = report[key];
      const value = metric.status === 'exact' ? String(metric.count)
        : metric.status === 'unborn' ? 'No commits yet' : 'Analysis limit reached';
      appendViewChildren(facts, createViewElement('dt', { text: label }),
        createViewElement('dd', { text: value, attributes: { 'data-statistic': key } }));
    }
    const storage = hostedStorageMeasurement(report.hostedStorage);
    const size = storage?.status === 'measured' ? BigInt(storage.bytes).toLocaleString() + ' bytes'
      : storage?.status === 'limit-reached' ? 'Scan limit reached' : 'Storage unavailable';
    appendViewChildren(facts, createViewElement('dt', { text: 'Hosted Git file sizes' }),
      createViewElement('dd', { text: size, attributes: { 'data-statistic': 'hostedStorage' } }));
    const branch = report.branch.slice('refs/heads/'.length);
    appendViewChildren(panel, facts, createViewElement('p', {
      text: `Default branch · ${branch}${report.commitId ? ' · ' + report.commitId.slice(0, 12) : ''}`,
    }), createViewElement('time', {
      text: `Observed ${new Date(report.observedAt).toLocaleString()}`, attributes: { datetime: report.observedAt },
    }));
    if (storage?.status === 'measured') {
      const measuredAt = createViewElement('time', {
        text: `Storage measured ${new Date(storage.observedAt).toLocaleString()}`,
        attributes: { datetime: storage.observedAt, 'data-storage-observed': '' },
      });
      appendViewChildren(panel, appendViewChildren(createViewElement('p'), measuredAt));
    }
  } else {
    appendRepositoryPanelReadStatus(panel, { read: current, target: 'statistics', routeHref: state.routeHref,
      retryRead: router.retryRepositoryRead, message: current.loading ? 'Reading statistics…' : 'Statistics unavailable' });
  }
  if (current.issue === 'access-denied' || current.issue === 'missing') {
    appendViewChildren(section, panel);
    return;
  }
  const createdAt = state.representation?.createdAt;
  const created = createViewElement('p');
  if (state.representation?.repositoryId === state.route?.repositoryId && typeof createdAt === 'string'
    && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,3})?Z$/u.test(createdAt)
    && Number.isFinite(Date.parse(createdAt))) {
    appendViewChildren(created, createViewElement('span', { text: 'Repository created · ' }), createViewElement('time', {
      text: new Date(createdAt).toLocaleString(), attributes: { datetime: createdAt, 'data-repository-created': '' },
    }));
  } else {
    created.textContent = 'Creation date unavailable';
  }
  appendViewChildren(panel, created);
  appendViewChildren(section, panel);
}
