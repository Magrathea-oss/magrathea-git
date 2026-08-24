# Dataset evidence — Repository matching readiness transition

- **Episode:** `0064-repository-matching-readiness-transition`
- **Trace:** `e8e45c8c-b3d3-4bbd-a4b5-024feeb51821`
- **Capture:** `RAW_EVENT_STREAM`, sealed complete, process exit `0`
- **Producer:** `spec-driven` under `bdd-java-spec-driven-v11`
- **Behavior:** A `RECOVERY_REQUIRED` Repository receiving a `RepositoryReadinessVerification` with exactly the aggregate's repository ID, parent ID, name, and kind returns a new `READY` Repository preserving those four facts; the prior immutable Repository remains `RECOVERY_REQUIRED`.
- **Boundary:** Affirmative matching path only. Mismatch rejection, null handling, READY replay, custom errors, persistence, application orchestration, adapters, and acceptance behavior remain excluded.

## Provenance

- Base commit/tree: `98ea337ae1e2f78b4f631f5dbe8fe8687dfa098c` / `ff9df3cae70a7ca3b71c6fdb7480d22feea4782c`
- Reconstructed final worktree tree: `09c60f5858f8136d8768027791431f31085d29c2`
- Sealed patch: `5e0e5bb75904a63b66f059fb3a4f598a1cf25ecf02df3b7c6ccb822f92b93ba9`
- JavaSpec launcher: `1.0.0-RC4-dev-195937f`
- Selected JAR SHA-256: `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`
- Events SHA-256: `19b89182612be5183b6ccbb14de557d8b8971d44dd599fa57bc010df19822e63`
- Event count/final chain hash: `766` / `dd1bc7b0d40315e4caca4929366d1f80a91b41c0fda6d40a45c96c6f652a1653`

## RED → GREEN

1. The existing Repository subject/specification were clean continuation inputs; no `javaspec describe` was required.
2. After one write-free discovery form was corrected, dry-run planned one production method synchronization with zero writes.
3. Disposable generation confirmed exactly one `transitionToReady(RepositoryReadinessVerification)` stub and one pending-stub sentinel.
4. Worktree `javaspec run --generate` created the same sole stub. Applied RED failed because it returned `null`; runner SHA-256: `5e1ec612fecb0ca6b41703aae2ecf5e5d22988198e87678b953f48a150282808`.
5. The smallest production edit replaced only that stub with construction of a new Repository in `READY`, retaining the existing immutable facts.
6. A behavior-preserving specification syntax refactor restored compatibility between the fingerprinted develop CLI and Maven's RC4 generator.
7. Final verification passed: selected `1/1`, Repository `7/7`, complete domain `18/18`, Maven `18/18`, affected reactor exit `0`, `NO_CHANGES`, zero pending stubs, no RefactorKit diagnostics, and clean diff checks.

## Curation boundary

Raw behavior status is `BEHAVIOR_VERIFIED`. The separately derived SFT view is only an unapproved `CURATED_SFT_CANDIDATE`; independent `dataset-curator` review and a later append-only dataset-writer decision overlay are required for promotion. No RL, preference, evaluation, reward, or promotion artifact was emitted.
