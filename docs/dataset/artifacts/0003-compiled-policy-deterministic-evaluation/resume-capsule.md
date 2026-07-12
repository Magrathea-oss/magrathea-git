# Resume capsule — episode 0003

- Current commit: `f1c7e5f1ac0e23c96efa019ae319c9db01e61557`
- Base tree: `dfd7177892e43442d023b98e6d96957e9cf63ccc`
- Candidate tree: `f9a365503a4ea8ffa704b7f41af9e9d8f07c45ba`
- Requirement/scenario: `REQ-GOV-026` / “Equivalent policy semantics compile to the same decision snapshot”
- Behavior: deterministic immutable exact-match policy compilation/evaluation with canonical duplicate-free rules, fixed identities, stable hash/snapshot, deny precedence, and fail-closed diagnostics/effect plan.
- Owner: `spec-driven`
- Production SHA-256: `58a3cf8e530cf56ac28e420701dc4d6b67eb4b881b57646e13bb63977bfa7789`
- Spec SHA-256: `e70129332d69b47dae0f8581a5238bbe05a9cc77d207fa766fb8404e578c33aa`
- Last verified: focused JavaSpec 1/1 and module Maven independently pass; sealed full domain JavaSpec 3/3 and full reactor pass; zero pending.
- Last failure/stop: none; generated skeleton RED was resolved.
- Allowed behavior files: the two `CompiledPolicy` paths only.
- JavaSpec fingerprint: `launcher=1.0.0-RC4-dev-7fd7054; jarSha256=201e7702f61066e976ec7092cfb3c550a1e146a55c2dc92a555f5e4401374beb`.
- Unresolved: broader YAML normalization/parsing, publication, and application integration remain outside this slice; final SFT status requires separate dataset-curator approval.
- Next permitted action: parent may delegate read-only curation of the exact candidate; additional behavior requires a separately authorized slice.
