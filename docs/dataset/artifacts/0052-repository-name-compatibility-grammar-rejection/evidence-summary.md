# Evidence summary — RepositoryName compatibility-grammar rejection

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Effective producer: `bdd-java/spec-driven` (`bdd-java-spec-driven-v11`)
- Trace: `142eb939-074b-40a4-a04d-916dfba322e7`
- Events SHA-256: `e48da1c82dd5fa078d963bf8de3bb40000c3fdee784e32753083117ddf15de5d`
- Seal SHA-256: `54dd0ad4b45212386549cb9322e6de32dc2210957b151a7f104444d0972d2777`
- Patch SHA-256: `9d42db7ae93783a592f0e2417625b478b4c8b2f62dd42f5acef31b652e7f2a4d`

The continuation preserved the existing exact-text example, appended one fixed rejection-matrix JavaSpec example, established focused RED against unchanged production, and added only a compact record constructor enforcing `[A-Za-z0-9][A-Za-z0-9._-]{0,99}`. Selected GREEN passed 1/1, the subject passed 2/2, Namespace Catalog passed 6/6, Maven passed, and affected-module diagnostics were clean. Exactly two authorized tracked paths changed and the sealed patch binds worktree tree `3f97882145b7fcada2a3d38d7cac51d588f93706`.

Raw curation status is `BEHAVIOR_VERIFIED`. The derived SFT view remains `UNAPPROVED_AWAITING_INDEPENDENT_CURATOR`; dataset-writer did not self-approve it or rerun implementation behavior.
