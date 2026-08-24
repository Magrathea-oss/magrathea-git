# Episode 0065 evidence summary

- **Trace:** `dc2293be-a773-4ea4-b177-23e589428463` (`RAW_EVENT_STREAM`, 521 events, complete exit 0).
- **Behavior:** `RepositoryReadinessMismatch` is a typed `RuntimeException` whose no-argument construction exposes exact stable message `Repository readiness verification does not match admitted repository facts`.
- **Base:** `0356273e3f3eba126acf278ca47897d72def2332` / `378acbe7bf2b581ea7a978bb9f200622b38f41b0`, clean; both subject paths absent.
- **JavaSpec executable:** `1.0.0-RC4-dev-195937f`, selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- **Authoring boundary:** `javaspec describe` created the specification; production stayed absent through the first spec edit.
- **Generation boundary:** `call_Kgqznt3sxx9KvSXkPI09EowT|fc_01e4fab32dad7fda016a8c03fc788887d28a119e51c8b0d158` first created `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessMismatch.java` and emitted `Generated class skeleton: src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessMismatch.java`.
- **RED:** structural report `82f5be4c94e85d4b593e26e76eb2bb9bf3d39e70334b5dd25e1b4af840924e5f` planned one type with zero writes; generated runner `ce4e837d244bfce635e5dc439a3b919fc2b1bf0cbccce395571855a45bf81002` failed because the expected message was `null`.
- **GREEN:** selected/subject `1/1`, complete Java 21 domain and Maven `19/19`, complete reactor PASS, `NO_CHANGES`, zero pending stubs, no diagnostics.
- **Postimages:** production `263c75a7c5f8947105252d40a13d18db00d157f2ef30d956febe2a807216bd05`; specification `4d3cbce9ac1e20bc266b2b520479aeb9716d9f8f77dee692215353ac2b746b1e`.
- **Patch/tree:** `07e63a2d63881ae7619831ff6944c4d162e16543e07880a8108c7731c4bee69f` reconstructs `d18b8fcc58dab71030322e059e7a728a9afda3b2`.
- **Scope:** exactly two authorized new files; Repository transition, mismatch matrix/replay, fields, serialization, application, and persistence remain excluded.
- **Curation:** raw behavior is `BEHAVIOR_VERIFIED`; any SFT view remains unapproved until independent `dataset-curator` review and append-only decision persistence.
