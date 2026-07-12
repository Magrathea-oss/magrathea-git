# Evidence summary

- **Episode:** `0001-profile-selection-exact-value`
- **Requirement:** `REQ-GOV-001`
- **Capture:** sealed `RAW_EVENT_STREAM`, 248 events, valid SHA-256 chain
- **Boundary:** `describe` created the specification; JavaSpec `run --generate` first created production
- **RED:** Java 21 missing-record structural failure with no production write
- **GREEN:** exact Java 21 record components; focused JavaSpec 1/1, module Maven PASS, full reactor PASS
- **Corrected incidents retained:** wrong working directory, missing report directory, Java 8 default profile, incomplete `-amd` reactor closure
- **Curation:** candidate only; independent dataset-curator approval required
