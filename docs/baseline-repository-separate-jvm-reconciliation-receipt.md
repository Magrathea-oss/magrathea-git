# Initial requirements baseline — graceful separate-JVM startup reconciliation

- Baseline ID: `BL-REPOSITORY-SEPARATE-JVM-RECONCILIATION-v1`
- Candidate requirement: `REQ-REPO-009`
- Parent requirement: `REQ-REPO-008`
- Parent authorities: ADR-0017 and `BL-REPOSITORY-STARTUP-RECONCILIATION-v1`
- Starting revision: `f1043b76475c44a769f0e9e999a59a965532c4d3`
- Starting tree: `baa4ea56144fc7332b66600eb153a289a2f7a183`
- Recorded: 2026-08-29
- Status: approved validation-only Story BDD scope; production behavior implemented, separate-JVM evidence absent

## Initial user intent and selected next increment

After `REQ-REPO-008` received its final independent PASS, the next choices were stated as:

> Il prossimo slice separato è il vero restart JVM/processo oppure la riconciliazione schedulata/batch.

The user replied with the bounded verbatim instruction:

> procedi

This baseline selects the first option in the already stated order: prove the existing one-candidate startup reconciler across two sequential, genuinely separate JVM processes. Scheduled or batched reconciliation remains a later requirement.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because it validates operational restart, durable recovery, process isolation, security hygiene, and real SQLite/JGit collaboration as living documentation.

The production capability was implemented and independently accepted by `REQ-REPO-008`. Therefore `REQ-REPO-009` begins as `@implemented-not-e2e-validated`. This is an `ALREADY_IMPLEMENTED` validation trajectory:

- no production change is expected;
- a fully bound first separate-process execution may legitimately be GREEN;
- undefined glue, missing test infrastructure, or an absent child driver is not a production RED;
- no defective production code or artificial failing assertion may be manufactured;
- if the fully bound process journey exposes a real production defect, preserve that meaningful RED before any production edit and route only the smallest correction through `story-driven`.

Direct hand-written JUnit behavior tests remain forbidden. JUnit Platform may host the Cucumber runner only. No javaspec or training dataset is applicable.

## Architecture admission

- **Owning bounded context:** Namespace Catalog.
- **Aggregate:** the existing final `Repository`, identified by the same stable `RepositoryId`.
- **Lifecycle:** `RECOVERY_REQUIRED -> READY`; WAL `INTENT` revision 1 -> `COMPLETED/READY` revision 2.
- **Persistence:** aggregate, reservation, and grants are current state; the creation WAL is a WAL/idempotency/exact-result store; hosted Git remains Git Repository Service authority.
- **Recovery authority:** only the durable SQLite and UUID-addressed JGit state. Parent/child receipts and process output are test evidence, never product recovery state.
- **Identity and Access:** the existing completion path reauthorizes the retained principal against the stable parent before Git and before completion.
- **Bootstrap:** child JVM B recovers only through the production `ApplicationReadyEvent` lifecycle and its single runtime-boundary subscription.
- **Process boundary:** child JVM A and child JVM B are sequential, non-overlapping operating-system processes with distinct PIDs and start instants. Both run production application source on the Maven acceptance classpath; this is not packaged-artifact evidence.
- No new domain concept, aggregate, event, port, store, ACL, bounded context, ADR, or C4 element is authorized.

## Acceptance criteria

### JVM-AC-01 — Establish the exact pending state in child JVM A

A parent acceptance oracle launches child JVM A without a shell. A has a distinct PID, production Spring wiring, the real LOCAL installation lock, a fresh real file-backed SQLite database, and a real UUID-addressed JGit hosted-storage root. Through production begin and completion collaborators it establishes the exact `REQ-SQLITE-011` revision-1 aggregate/reservation/grant/WAL state. A child-A-only acceptance decorator raises exactly one controlled fault after real trusted Git verification and the required authorization but before the real SQLite completion port.

A emits no READY result. The aggregate remains `RECOVERY_REQUIRED`, the WAL remains `INTENT` revision 1, the stable reservation and creator READ/PUSH grants remain exact, and one compatible hosted repository exists for the same `RepositoryId`.

### JVM-AC-02 — Terminate A gracefully and release process-owned resources

Child A closes its production application context normally, releases all schedulers and the owner-only installation lock, terminates with the expected success receipt, and leaves no descendant process. Forced termination is cleanup only and invalidates successful evidence.

After A terminates, the parent independently acquires and releases the same installation lock before starting B. This proves lock transfer rather than inferring it from process exit.

### JVM-AC-03 — Start a distinct child JVM B sequentially

Only after A has terminated does the parent launch child JVM B without a shell. B has a different PID and later start instant, receives only the same installation configuration paths and bounded immutable oracle facts, and opens the same filesystem identities. A and B never overlap.

No application object, Spring context, bean, adapter, scheduler, subscription, cached result, queue, fault state, receipt, or IPC product state crosses from A to B.

### JVM-AC-04 — Recover only through the production startup lifecycle

Child B contains no fault decorator and does not manually invoke the reconciler or completion use case. Its production `ApplicationReadyEvent` lifecycle owns the sole subscription, discovers the exact pending key through the existing deterministic indexed `0..1 Mono` query, and delegates once to the existing completion path.

### JVM-AC-05 — Complete the same durable identity

The existing completion path in B reloads the exact retained intent, reauthorizes the retained principal against the retained stable parent immediately before UUID-only Git and again before SQLite completion, verifies the same already present compatible hosted repository, and commits exactly the same aggregate to `READY` plus the same WAL to `COMPLETED/READY` revision 2. Exactly one post-commit READY result is observed.

### JVM-AC-06 — Preserve exact totals and excluded authorities

Across both child processes there remains exactly one Repository aggregate, one stable reservation, the same creator READ/PUSH grant pair, one creation WAL row, and one UUID-addressed hosted repository directory. No second allocation, reservation, grant, WAL, Git provisioning/mutation, governance call/write, legacy write, or in-memory recovery queue occurs.

### JVM-AC-07 — Verify final state independently after B terminates

Child B closes normally, releases the installation lock, terminates, and leaves no descendant. The parent then opens the durable authorities independently and verifies the exact READY/revision-2 state, immutable identity, record totals, compatible unchanged Git bytes, and absence of legacy/governance effects. A child success receipt alone is insufficient.

### JVM-AC-08 — Preserve command, output, and credential hygiene

The parent uses argument-vector `ProcessBuilder` commands without a shell and removes unsafe ambient Java, Spring, authentication, and proxy configuration where required. Test-only configuration paths may cross as child input but are never emitted unredacted in committed evidence. No child command, environment dump, output, receipt, exception, or report exposes credentials, bearer values, signing or SSH keys, raw private paths, JDBC URLs, SQL, idempotency keys, principal IDs, grant provenance, stack traces, or unredacted command lines.

Child receipts are versioned immutable test protocol documents containing only bounded phase, PID/start evidence, opaque correlation, outcome, and non-sensitive counts or state names. They are not read by B and never influence reconciliation.

### JVM-AC-09 — Supply exact current evidence and final review

The relevant `test-compile`, `REQ-REPO-005/007/008`, and `REQ-SQLITE-011/012` baseline remains GREEN before acceptance changes. The fully bound `REQ-REPO-009` process journey must pass with real child JVMs, real file SQLite/JGit, PID/lock/termination evidence, sanitized child logs/receipts, and deterministic parent verification. The affected reactor and coverage impact must be assessed. Gherkin inventory, ARC42, and C4 status must remain synchronized, followed by an independent requirements-quality PASS at the exact final revision.

## Quality constraints

- Use Java 21 process APIs and `ProcessBuilder` without invoking a shell.
- Bound child startup, recovery, shutdown, output, and forced-cleanup timeouts.
- Drain child stdout/stderr without unbounded accumulation or deadlock; persist only bounded sanitized evidence.
- Preserve production reactive boundaries; blocking process orchestration belongs only to acceptance infrastructure.
- Preserve the owner-only installation lock and prove sequential ownership transfer.
- Use the existing production scheduler, SQLite, JGit, authorization, aggregate, and WAL behavior without test reimplementation.
- A deterministic RepositoryId fixture may use the existing begin supplier seam but must remain disclosed as test-data control.
- Story-driven work sets `datasetRecordingRequested: false` and `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove:

- abrupt death, `kill -9`, power failure, crash consistency, corrupt shutdown, host reboot, or filesystem failure;
- container restart, orchestration, packaged JAR/image, supported deployment, live socket, public endpoint, browser, or release behavior;
- scheduled reconciliation, polling, multiple-intent batching, fairness, backoff, dead-letter, operator retry, or recovery SLOs;
- detailed authorization-denial, mismatch, corrupt-row, blocked-row, incompatible-storage, or completion-failure matrices;
- changed-principal/parent behavior or any new authentication, authorization, role, membership, visibility, or security semantics;
- legacy cutover/removal, governed admission, route-keyed inherited-grant migration, rename, move, delete, or kind conversion;
- any broader ADR-0017 or v0.1 release-completion claim.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
