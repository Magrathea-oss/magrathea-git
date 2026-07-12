# SemanticPolicyHash canonical framing evidence

- Requirement: REQ-GOV-026 — partial pure-domain support only.
- Behavior: lexical-key ordering and 4-byte big-endian UTF-8 key/value length framing produce a lowercase `sha256:<hex>` independent of map iteration order.
- JavaSpec: meaningful no-write RED; generated class skeleton; generated-stub digest RED; focused GREEN 1/1; full domain GREEN 2/2.
- Build: module Maven and full reactor passed in the sealed stream; focused JavaSpec and module Maven were independently repeated.
- Scope: only `SemanticPolicyHash.java` and `SemanticPolicyHashSpec.java`; `bin/javaspec` was pre-existing dirt.
- Excluded: YAML parsing/normalization, shorthand, compiler/evaluator decisions and effects, publication, and validation. The broader Gherkin scenario remains incomplete.
