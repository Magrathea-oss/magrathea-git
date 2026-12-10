import { appendViewChildren, createViewElement } from './shell-components.js';
import { appendRepositoryPanelReadStatus } from './repository-panel-read-status.js';

export function createLanguageSection(widget, state, router, { expanded = false } = {}) {
  const section = createViewElement('section', {
    className: expanded ? 'repository-section repository-languages analytics-languages' : 'sidebar-section repository-languages',
    attributes: { 'aria-label': 'Repository languages', 'data-widget-id': widget.widgetId,
      'data-widget-status': widget.status, 'data-widget-data-status': widget.data.status,
      'data-repository-read-panel': 'languages', tabindex: '-1' },
  });
  const heading = createViewElement('div', { className: 'sidebar-heading' });
  appendViewChildren(heading, createViewElement(expanded ? 'h3' : 'h2', { text: 'Languages' }));
  appendViewChildren(section, heading);
  const report = widget.data.value;
  if (!report) {
    appendRepositoryPanelReadStatus(section, { read: state.languages, target: 'languages', routeHref: state.routeHref,
      retryRead: router.retryRepositoryRead, message: widget.data.status === 'loading' ? 'Analyzing default branch…' : 'Language data unavailable' });
    return section;
  }
  const branch = report.branch.slice('refs/heads/'.length);
  const breakdown = createViewElement('details', { attributes: expanded ? { open: '' } : undefined });
  const percent = bytes => {
    const share = bytes / report.classifiedBytes * 100;
    return share < 0.1 ? '<0.1%' : `${Number(share.toFixed(1))}%`;
  };
  const first = report.languages?.[0];
  const label = first ? `${first.name} ${percent(first.bytes)} · View breakdown`
    : report.status === 'unborn' ? `No commits on ${branch}`
    : report.status === 'complete' ? 'No recognized language bytes' : 'Analysis limit reached';
  appendViewChildren(breakdown, createViewElement('summary', { text: label }));
  if (first) {
    const rows = createViewElement('ul', { attributes: { 'aria-label': 'Share of classified file bytes' } });
    for (const { name, bytes } of report.languages) {
      const row = createViewElement('li');
      appendViewChildren(row, createViewElement('span', { text: name }),
        createViewElement('span', { text: percent(bytes),
          attributes: { title: `${bytes.toLocaleString()} bytes` } }));
      appendViewChildren(rows, row);
    }
    appendViewChildren(breakdown, rows);
  }
  const scope = createViewElement('p', { className: 'language-source' });
  if (report.commitId) appendViewChildren(scope, createViewElement('span', {
    text: `Default branch · ${branch} · ${report.commitId.slice(0, 12)}`,
    attributes: { title: report.commitId },
  }));
  appendViewChildren(scope, createViewElement('time', {
    text: `Analyzed ${new Date(report.computedAt).toLocaleString()}`,
    attributes: { datetime: report.computedAt },
  }));
  appendViewChildren(breakdown, scope);
  appendViewChildren(section, breakdown);
  return section;
}
