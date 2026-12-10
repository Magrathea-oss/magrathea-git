import { describe, expect, it } from 'vitest';
import { languageMeasurement } from './repository-languages.js';

const report = {
  algorithm: 'language-bytes-v1', repositoryId: 'repo-a', branch: 'refs/heads/main',
  computedAt: '2026-11-19T03:12:08Z', commitId: 'a'.repeat(40), status: 'complete',
  classifiedBytes: 14, languages: [{ name: 'Java', bytes: 14 }],
};

describe('language projection admission', () => {
  it('accepts measured empty and populated distributions for the requested repository', () => {
    expect(languageMeasurement(report, 'repo-a')).toBe(report);
    const empty = { ...report, classifiedBytes: 0, languages: [] };
    expect(languageMeasurement(empty, 'repo-a')).toBe(empty);
  });

  it('discards reports for another repository, algorithm, branch or invalid timestamp', () => {
    for (const fields of [{ repositoryId: 'repo-b' }, { algorithm: 'unknown' },
      { branch: 'refs/tags/v1' }, { computedAt: 'unknown' }, { commitId: 'main' }]) {
      expect(languageMeasurement({ ...report, ...fields }, 'repo-a')).toBeNull();
    }
  });

  it('discards totals when the rows disagree, repeat, or exceed safe integer precision', () => {
    for (const fields of [{ classifiedBytes: 13 }, { languages: [{ name: 'Java', bytes: -2 }] },
      { classifiedBytes: 28, languages: [...report.languages, ...report.languages] },
      { classifiedBytes: Number.MAX_SAFE_INTEGER + 1 }]) {
      expect(languageMeasurement({ ...report, ...fields }, 'repo-a')).toBeNull();
    }
  });

  it('accepts unavailable and unborn snapshots only without counts', () => {
    const { classifiedBytes, languages, ...snapshot } = report;
    const limited = { ...snapshot, status: 'limit-reached' };
    const { commitId, ...unborn } = { ...snapshot, status: 'unborn' };
    expect(languageMeasurement(limited, 'repo-a')).toBe(limited);
    expect(languageMeasurement(unborn, 'repo-a')).toBe(unborn);
    expect(languageMeasurement({ ...limited, classifiedBytes }, 'repo-a')).toBeNull();
    expect(languageMeasurement({ ...unborn, languages }, 'repo-a')).toBeNull();
    expect(languageMeasurement({ ...unborn, commitId }, 'repo-a')).toBeNull();
  });
});
