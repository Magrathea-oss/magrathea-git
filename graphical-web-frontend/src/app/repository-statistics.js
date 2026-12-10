function measured(metric) {
  return metric?.status === 'exact' && Number.isSafeInteger(metric.count) && metric.count >= 0;
}

function unmeasured(metric, status) {
  return metric?.status === status && !Object.hasOwn(metric, 'count');
}

function isUtcInstant(value) {
  return typeof value === 'string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?Z$/u.test(value)
    && Number.isFinite(Date.parse(value));
}

export function hostedStorageMeasurement(metric) {
  if (metric?.status === 'limit-reached' && !Object.hasOwn(metric, 'bytes')) return metric;
  if (metric?.status !== 'measured' || !isUtcInstant(metric.observedAt)
    || typeof metric.bytes !== 'string' || !/^(?:0|[1-9]\d{0,18})$/u.test(metric.bytes)
    || BigInt(metric.bytes) > 9223372036854775807n) return null;
  return metric;
}

export function repositoryStatistics(report, repositoryId) {
  if (!report || report.repositoryId !== repositoryId || typeof report.branch !== 'string'
    || !/^refs\/heads\/.+/u.test(report.branch) || !isUtcInstant(report.observedAt)) return null;
  if (![report.branches, report.tags].every(metric => measured(metric) || unmeasured(metric, 'limit-reached'))) return null;
  if (unmeasured(report.defaultHistory, 'unborn')) return report.commitId == null ? report : null;
  if (!/^[0-9a-f]{40}$/u.test(report.commitId ?? '')) return null;
  return (measured(report.defaultHistory) && report.defaultHistory.count > 0)
    || unmeasured(report.defaultHistory, 'limit-reached') ? report : null;
}
