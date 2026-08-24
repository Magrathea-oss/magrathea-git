# Episode 0067 evidence summary

## Status

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- SFT status: `CURATED_SFT_CANDIDATE` only after mechanical derivation validation
- Final curation: not approved; an independent `dataset-curator` review is required

## Atomic behavior

The existing Namespace Catalog `Repository` aggregate rejects controlled admission with `IllegalArgumentException` when exactly one required fact is null: `RepositoryId`, parent `GroupId`, `RepositoryName`, or `RepositoryKind`. One JavaSpec example contains a fixed four-case matrix. No aggregate instance can escape from an incomplete admission tuple.

Null transition input, READY replay, persistence, application orchestration, adapters, serialization, versioning, and wider remediation are excluded.

## RED → GREEN chronology

1. Clean base: commit `12627a6da9b41c8a2dcf0ac6801fe7f3db2ce833`, tree `0d8f917d2a800edc029a68ade4302977860b367c`.
2. Pre-baseline launcher fingerprint: version `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
3. Baseline: Repository `8/8`, domain/Maven `20/20`.
4. Specification-first edit: one example, four one-null rows.
5. Meaningful execution RED: `0/1`; expected `IllegalArgumentException`, but nothing was thrown. Production remained SHA-256 `5bef591f5c90dee96bc9903a68a5f46f1cc1f37fcbe5792e8d1758de5ef744fc`; generation made zero writes and reported zero pending stubs.
6. Smallest GREEN: one four-fact null guard at `admitRecoveryRequired`.
7. Verification: focused `1/1`, Repository `9/9`, domain/Maven `21/21`, affected reactor `10886` tests with zero failures/errors, and RefactorKit `No diagnostics.`
8. Exact two-file patch reconstructs worktree tree `5fe19dce006607f3b447e620a016b79ee33532db`.

## Immutable source binding

- Trace: `8cfa8cbe-3ffc-4226-ae95-fce18c594169`
- Events: `d203da0b73b1ad51be63c2567add59a8f56c88f19bf1d4d03cb426ef939ccbce`
- Final event hash: `1260428e875898a0baf302a8551e8b65a5617eda324ff29aa1ec96e22d84cc5a`
- Metadata: `c896742d40df67dd9989fefe95460853e4bfd26c77a4a2436713783f3abadf41`
- Seal file: `4fc8d376fa3fd746aa44798a2544b67a04562aa79e4bc2e9debb2a9f86ad1865`
- Sealed/bounded patch: `e1cdee0a46e6a9409d32398ea556798caec61c0a9d7cac106b035066e84bc33d`
- RED report: `7bd9c411c27097be1d6e76de0eb111ba68a8a8f7dab2c3cc77665f9388e326eb`
- Focused GREEN report: `5cb6c1bdc1c56ceb87ab2d6d699c77deb6b4307c5037b3db6118c795c45be6b8`

The raw evidence remains immutable and unsanitized. Any SFT view is separately derived, privacy-neutralized, mechanically validated, and unapproved until independent review.
