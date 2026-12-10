@UC-GOVERNANCE-PERSISTENCE
Business Need: Preserve repository governance authority in private durable storage
  Governance Git is private application persistence reached only through semantic profile and binding ports.
  Its projections are disposable, while corruption or unverifiable authority must never enable a mutation.

  @REQ-GOV-018 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Rebuild governance projections from durable authority after restart
    Given immutable profile versions and repository binding revisions are committed through the governance semantic ports
    And compiled snapshots, catalog views, and binding lookups are discarded
    When the application restarts with an intact private Governance Git store
    Then it verifies the authoritative revisions, content hashes, schema, and compiler compatibility
    And it deterministically rebuilds the projections from the authoritative records
    And repositories retain their exact profile versions, hashes, and binding revisions

  @REQ-GOV-019 @functional-requirement @non-functional-requirement @partial
  Scenario Outline: Governance Git is never exposed as a hosted repository
    Live development examples use a published policy, the web API, and native Git over SSH.
    The webhook, import, and mirror examples await those integrations.
    Given the private Governance Git store has no hosted-repository identity or Namespace Catalog entry
    When a tenant attempts to discover it through <surface>
    Then no Governance Git repository, path, ref, or clone location is disclosed
    And the request cannot read or mutate governance authority

    @live-governance-isolation
    Examples: Live repository surfaces
      | surface                |
      | repository listing     |
      | SSH upload-pack        |
      | SSH receive-pack       |
      | a web repository route |
      | pull requests          |
      | native clone tooling   |

    @pending-governance-isolation
    Examples: Integration surfaces awaiting delivery
      | surface   |
      | webhooks  |
      | import    |
      | mirror    |

  @REQ-GOV-020 @functional-requirement @non-functional-requirement @partial
  Scenario Outline: Quarantine receive-pack when pinned governance authority cannot be verified
    This planned slice invokes production LocalBareSshGitProtocolAdapter in process for one representative fast-forward path.
    Even after GREEN it remains only partial: universal mutation fencing, packaged or network end-to-end validation,
    startup fan-out, repair, reverification and clearance, persistence-failure recovery, and multi-process behavior remain absent.
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository UUID "6f3c2e6d-1ac8-4e7f-9a2b-104200000001"
    And principal "alice" currently has repository-scoped "REPOSITORY_PUSH" for "6f3c2e6d-1ac8-4e7f-9a2b-104200000001"
    And that repository is "GOVERNANCE_WRITABLE" under binding revision "2" to exact immutable profile "magrathea:protected-main-via-pr" version "1.1.0" and its semantic hash
    And that exact bound profile explicitly allows fast-forwards of "refs/heads/feature/navigation"
    And exact ref "refs/heads/feature/navigation" points to real commit "P"
    And real commit "A" descends from "P", real commit "B" descends from "A", and neither incoming commit is ordinarily stored
    And the existing private Governance Git authority is intact and no governance-integrity fence is active for the repository
    And an alternate immutable profile, a moving "latest" profile, a stale allowing projection and cache, and platform invariants alone would each allow the same branch update
    When "alice" sends the positive-control fast-forward of "refs/heads/feature/navigation" from "P" to incoming real commit "A" through that production boundary
    And commit "A" is ingested only into a fresh physical per-attempt quarantine
    And execution freshly confirms current permission and writability, checks the inactive repository fence before authority, and verifies one pinned existing Governance Git commit
    Then the positive-control update creates accepted intent, promotes "A", changes only "refs/heads/feature/navigation" from "P" to "A", and records accepted completion
    And its physical per-attempt quarantine is removed
    Given raw Governance Git is changed to one new existing commit where <integrity failure>
    And the current permission, "GOVERNANCE_WRITABLE" state, allowing fallback fixtures, and otherwise-valid "A" to "B" fast-forward all still hold
    And the complete hosted ref snapshot and complete ordinary hosted object snapshot are captured after the positive control
    When "alice" sends the subsequent fast-forward of "refs/heads/feature/navigation" from "A" to incoming real commit "B" through the same production boundary
    And commit "B" is physically present only in a fresh per-attempt quarantine and remains absent from ordinary hosted object storage
    And execution freshly confirms current permission and writability and checks the inactive repository fence before reading authority
    And the authority read resolves its ref once, pins that one existing commit, reads every binding, source, and manifest from it, and creates no missing store, ref, commit, tree, or object
    And verification requires every binding to decode and round-trip canonically at its sole repository and revision location for the requested UUID
    And verification requires positive unique revisions contiguous from "1" and exactly one record at the greatest logical revision
    And verification reads the exact bound source and canonical manifest from the pinned commit and requires their location, family, version, storage schema, and compiler identities to be compatible and equal
    And verification strictly recompiles the source through the public compiler and requires source identity and every normalized semantic field to equal the manifest with no missing, additional, or changed field
    And verification recomputes the semantic hash and requires identity and hash agreement among the binding, manifest, strict compilation, and compiled policy snapshot
    Then authority verification fails at stage "<verification stage>" with stable operator code "<operator code>"
    And one SQLite transaction atomically activates the repository-scoped "QUARANTINED" overlay and persists bounded typed operator evidence before tenant output
    And that evidence contains only a server-controlled attempt ID, repository UUID, operator code, verification stage, pinned Governance Git commit object ID, and occurrence timing
    And receive-pack reports only "ng refs/heads/feature/navigation ref update rejected"
    And no projection, cache, alternate profile, moving "latest" profile, or platform-only invariant is used as authority or fallback
    And the failed attempt creates no accepted intent or completion and no ordinary policy-denial audit
    And neither receive-pack response stream exposes the operator code, authority bytes or layout, profile details, filesystem paths, internal exception text, or stack traces
    And the complete hosted ref and ordinary hosted object snapshots remain exactly unchanged with the ref at "A" and "B" not promoted
    And the failed attempt's physical per-attempt quarantine is removed
    When the SQLite quarantine store and authority adapter are closed and reopened against the same stores
    And raw Governance Git is repaired to the original verified authority without separately authorized reverification or clearance
    And "alice" repeats the otherwise-valid "A" to "B" fast-forward while current permission and writability still hold
    Then the durable "QUARANTINED" fence denies the repeat before another authority read, accepted intent, object promotion, accepted completion, ordinary policy denial, or hosted ref mutation
    And the repeat reports only "ng refs/heads/feature/navigation ref update rejected"
    And the complete hosted ref and ordinary hosted object snapshots remain exactly unchanged with the ref at "A" and "B" not promoted
    And the repeat attempt's physical per-attempt quarantine is removed

    Examples:
      | integrity failure                                                                                             | verification stage              | operator code                                      |
      | the exact bound source tree entry references a missing authoritative Git object                              | PROFILE_SOURCE_READ             | GOV-AUTHORITY-MISSING-OBJECT                       |
      | changed source policy semantics strictly recompile differently while the old semantic hash is retained       | PROFILE_SEMANTIC_VERIFICATION   | GOV-AUTHORITY-SEMANTIC-HASH-MISMATCH               |
      | the exact canonical manifest declares a storage schema unsupported by the running verifier                   | PROFILE_STORAGE_COMPATIBILITY   | GOV-AUTHORITY-STORAGE-FORMAT-UNSUPPORTED           |
      | two conflicting binding records at distinct authority paths claim the same greatest logical revision       | BINDING_HEAD_SELECTION          | GOV-AUTHORITY-BINDING-HEAD-AMBIGUOUS               |
