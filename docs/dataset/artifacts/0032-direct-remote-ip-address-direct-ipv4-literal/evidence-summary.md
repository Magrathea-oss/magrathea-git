# Evidence summary — 0032-direct-remote-ip-address-direct-ipv4-literal

Accepted as one continuation pure-domain `spec-driven` JavaSpec RAW_EVENT_STREAM behavior for REQ-AUTH-002. The pre-baseline launcher fingerprint binds JavaSpec `1.0.0-RC4-dev-3790931` to JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`. The existing subject/specification preimages match episode 0028 postimages, so continuation discipline correctly omitted `describe` and generation.

After the existing IPv6 example passed 1/1 with zero pending generation work, one specification edit added only the ordinary direct IPv4 literal `192.0.2.40`. The selected JavaSpec run produced meaningful `CONSTRUCTION_FAILURE` RED because the IPv6-only constructor rejected that literal. One production edit dispatched colon-form text to the existing IPv6 path and all other text to a strict four-octet ASCII decimal parser. The IPv4 path validates syntax and range, returns the literal unchanged, and never invokes `InetAddress` or hostname/DNS resolution.

Focused JavaSpec passed 1/1, the complete `DirectRemoteIpAddress` specification passed 2/2, final generation evidence reported zero pending work/stubs, and `./mvnw -q -pl identity-access-domain -am verify` exited 0. Final postimage hashes are `adbf2339a1d803a379cc810064de6df6a0061454b30cd3fcfa01dd5c39087bfb` and `2b7de23f3511432beedd3a634362882d1786269b27348161993aaae578acc548`.

A first baseline command used the wrong working directory and exited 127 without writes; the corrected pre-edit baseline immediately passed and the incident remains in immutable raw evidence. Both behavior files were already untracked, so the authentic sealed patch contains only pre-existing tracked Story/dataset state. Sealed pre/postimages and the reversible bounded patch `7702f26d8a3c0024881d79f398b9ad5a2cdfa3cc7eec1f04feedb5ea36b7e818` define the continuation delta.

The derived view is only `CURATED_SFT_CANDIDATE`. Independent dataset-curator review remains required; no self-approval, preference, evaluation, RL, or reward artifact is emitted.
