# Dependency security reporting

The root Maven `security` profile runs one aggregate OWASP Dependency-Check scan at `verify` and writes HTML, JSON, and SARIF reports to `security/reports/dependency-check/`.

```bash
# Recommended: provide the NVD key without putting it in source or command history.
export NVD_API_KEY='...'
./mvnw -Psecurity verify
```

OWASP Dependency-Check also accepts its `nvdApiKey` Maven user property, but an environment variable is preferred because command-line values can be exposed in shell history and process listings. Never commit either the key or a populated environment file. The vulnerability database cache is local at `.cache/dependency-check/`; generated machine reports and the cache are ignored by Git.

The profile is opt-in, so ordinary `./mvnw verify` does not run the security scan. Feed/update failures remain build failures. No suppression file or CVSS failure threshold is configured. Until a reviewed gate is activated, the plugin's report-only default applies; do not interpret a successful scan as evidence that every finding is exploitable or that no vulnerability exists. Review dependency evidence, dependency paths, CVEs, CVSS vectors, known-exploited status, and possible false positives before remediation or narrowly justified suppression.

See [the first scan analysis](reports/dependency-check/baseline-analysis.md) for current evidence and limitations.
