# Evidence summary

- **Episode:** `0001-profile-selection-exact-value`
- **Requirement:** `REQ-GOV-001`
- **Capture:** sealed `RAW_EVENT_STREAM`, 248 events, valid SHA-256 chain
- **Boundary:** `describe` created the specification; JavaSpec `run --generate` first created production
- **RED:** Java 21 missing-record structural failure with no production write
- **GREEN:** exact Java 21 record components; focused JavaSpec 1/1, module Maven PASS, full reactor PASS
- **Corrected incidents retained:** wrong working directory, missing report directory, Java 8 default profile, incomplete `-amd` reactor closure
- **Curation:** `CURATED_SFT`; independent dataset-curator trace `efbd1191-e75f-413a-b2f7-4e8ec5d62c05` approved candidate SHA-256 `33792d1e7b35e4034b4d84b1a93a6a6af59d65128e8b1c48840c3a26a32dedd6`; the immutable final-review artifact and append-only manifest promotion are authoritative.
