export function languageMeasurement(report, repositoryId) {
  if (!report || report.repositoryId !== repositoryId || report.algorithm !== 'language-bytes-v1'
    || typeof report.branch !== 'string' || !report.branch.startsWith('refs/heads/') || report.branch.length <= 11
    || typeof report.computedAt !== 'string' || !Number.isFinite(Date.parse(report.computedAt))) return null;
  if (report.status === 'unborn') {
    return report.commitId == null && report.languages == null && report.classifiedBytes == null ? report : null;
  }
  if (!/^[0-9a-f]{40}$/u.test(report.commitId ?? '')) return null;
  if (report.status === 'limit-reached') return report.languages == null && report.classifiedBytes == null ? report : null;
  if (report.status !== 'complete' || !Number.isSafeInteger(report.classifiedBytes) || report.classifiedBytes < 0
    || !Array.isArray(report.languages) || report.languages.length > 64) return null;
  const names = new Set();
  let total = 0;
  for (const item of report.languages) {
    if (typeof item?.name !== 'string' || !item.name.trim() || names.has(item.name)
      || !Number.isSafeInteger(item.bytes) || item.bytes <= 0) return null;
    names.add(item.name);
    total += item.bytes;
  }
  return total === report.classifiedBytes ? report : null;
}
