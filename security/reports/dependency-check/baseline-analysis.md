# OWASP Dependency-Check baseline analysis

**Latest Valid Baseline Date:** 2026-12-26  
**Status:** **Valid NVD baseline completed** (OWASP Dependency-Check `12.2.2`, Spring Boot `4.2.0` / Java `21.0.11`, NVD API feed `2026-12-26T19:18:00Z`, `454,212` records downloaded cleanly with `NVD_API_KEY`).

## 2026-12-26 Valid Baseline Summary

Command executed (with `NVD_API_KEY` loaded from local environment):

```bash
./mvnw -B --no-transfer-progress -Psecurity -DskipTests verify
```

Outcome: **BUILD SUCCESS** in 8:11. Generated local HTML, JSON, and SARIF reports under `security/reports/dependency-check/` (git-ignored).

- **Dependencies analyzed:** `72`
- **Vulnerable dependencies:** `1` (`sqlite-jdbc-3.50.3.0.jar`)
- **Total CVEs:** `13` (`0` CRITICAL, `5` HIGH, `7` MEDIUM, `1` LOW)
- **All other 71 dependencies** (Spring Boot `4.2.0`, Spring Framework `7.1.0`, Spring Security `7.2.0`, Reactor `3.9.0`, Netty `4.2.20.Final`, JGit `7.3.0`, Apache MINA SSHD `2.16.0`, SnakeYAML Engine `3.0.1`, Jackson `3.1.8`): **0 CVEs**.

| Severity | CVSS | CVE | Artifact |
|---|---:|---|---|
| HIGH | 7.8 | `CVE-2026-119379` | `sqlite-jdbc-3.50.3.0.jar` |
| HIGH | 7.8 | `CVE-2026-119374` | `sqlite-jdbc-3.50.3.0.jar` |
| HIGH | 7.8 | `CVE-2026-119373` | `sqlite-jdbc-3.50.3.0.jar` |
| HIGH | 7.8 | `CVE-2026-11824` | `sqlite-jdbc-3.50.3.0.jar` |
| HIGH | 7.5 | `CVE-2025-70873` | `sqlite-jdbc-3.50.3.0.jar` |
| MEDIUM | 5.5 | `CVE-2026-119591`, `CVE-2026-119378`, `CVE-2026-119376`, `CVE-2026-119375`, `CVE-2026-119372`, `CVE-2026-119371`, `CVE-2026-11822` | `sqlite-jdbc-3.50.3.0.jar` |
| LOW | 3.3 | `CVE-2026-119377` | `sqlite-jdbc-3.50.3.0.jar` |

### Next Remediation Action
Triage the 13 `sqlite-jdbc` CVEs (note: Spring Boot 4.2.0's managed `sqlite-jdbc-3.53.4.0.jar` resolves `CVE-2026-11824`, `CVE-2025-70873`, and `CVE-2026-11822`, while newer upstream SQLite patches are required for the remaining `CVE-2026-1193xx` series). Once triaged or upgraded, activate `failBuildOnCVSS=9.0` first, then tighten to `7.0`.

---

## Historical Record — 2026-07-12 (Blocked Pre-Key Baseline)

**Date:** 2026-07-12  
**Status:** blocked by vulnerability-feed update; the generated diagnostic report is incomplete and is not a clean security baseline.

## Execution evidence

The narrow aggregate goal was attempted without an NVD credential, while temporarily overriding the finding threshold only for this baseline command so findings would not stop report generation:

```bash
./mvnw -Psecurity -DfailBuildOnCVSS=11 org.owasp:dependency-check-maven:aggregate
```

Outcome: **BUILD FAILURE** after 5:43. OWASP Dependency-Check 12.2.2 downloaded 100,000 of 364,882 NVD records, then repeated API requests received HTTP 429. The plugin correctly stopped with `UpdateException` and `NoDataException: No documents exist`; it produced no report. Direct goal invocation also warned that reactor artifacts had not reached `package`, so the normal supported command remains `./mvnw -Psecurity verify`.

To inspect scan coverage rather than claim a vulnerability result, a second diagnostic command packaged the reactor, skipped tests, disabled updates, and temporarily allowed feed errors:

```bash
./mvnw -Psecurity -DskipTests -DautoUpdate=false -DfailOnError=false -DfailBuildOnCVSS=11 package org.owasp:dependency-check-maven:aggregate
```

Outcome: **BUILD SUCCESS** in 8.289 seconds. It wrote HTML, JSON, and SARIF files under this directory and enumerated 67 dependencies. Those command-line overrides are not committed profile settings.

## Findings and classification

The diagnostic JSON reports zero vulnerable dependencies, zero CVEs, and therefore no CVSS scores, but its `scanInfo.dataSource` array is empty. This means **no valid vulnerability conclusion can be drawn**. In particular, “zero” must not be treated as “no known vulnerabilities.”

- **Direct vulnerable dependencies:** none identifiable from this incomplete report.
- **Transitive vulnerable dependencies:** none identifiable from this incomplete report.
- **Build-tool/plugin vulnerabilities:** not established; the aggregate project-dependency report is not a security assessment of Maven or every build-plugin dependency.
- **False-positive candidates:** no CVE match exists to classify. The first diagnostic run did try to treat native `.dll` files embedded in Netty QUIC and SQLite JDBC artifacts as .NET assemblies. This Java-only reactor now disables the .NET Assembly Analyzer to avoid that irrelevant tool error; this is analyzer scoping, not a vulnerability suppression.

The report did inventory direct libraries such as JGit, Apache MINA SSHD, SnakeYAML Engine, SQLite JDBC, Reactor, and Spring components, plus their transitive dependencies. That inventory alone does not establish vulnerability status.

## Update and network limitations

- No NVD API key was available, and none was invented or committed.
- The unauthenticated NVD API returned HTTP 429 during initial population; the local database had no usable NVD documents.
- Sonatype OSS Index was disabled by the tool because current access requires credentials. No Sonatype credential was fabricated.
- CISA and auxiliary metadata updates cannot compensate for an empty NVD source.
- A complete baseline requires rerunning `./mvnw -Psecurity verify` with `NVD_API_KEY` set, then reviewing the regenerated JSON dependency paths and CVE evidence.

## Proposed future gate

Do not activate a gate from this incomplete baseline. After a complete report is reviewed, first propose `failBuildOnCVSS=9.0` (critical findings), with an explicit policy that CISA Known Exploited Vulnerabilities also block release through CI review. Move toward `7.0` (high findings) after direct and transitive findings have owners and remediation timelines. Any suppression must be narrow, evidence-based, expiring where practical, and reviewed individually; no blanket suppression is proposed.
