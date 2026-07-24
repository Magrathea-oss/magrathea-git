# REQ-GOV-034 — Analysis: Installation-supported signing mode without downgrade

## Source

`full-git-flow-and-bounded-workflow-variants.feature:171-190` (`@REQ-GOV-034`)

## Existing Domain Context

The current `LifecycleTagSigning` enum in `CompiledPolicy.java` (line ~1593) contains only one value:

```java
public enum LifecycleTagSigning { UNSIGNED }
```

The `LifecycleTagDeclaration` record (line ~1930) uses `LifecycleTagSigning` as a field alongside `LifecycleTagForm`, `LifecycleInstanceMapping`, `exactPrefix`, and `targetIntegration`. The `LifecycleAnnotatedTagIntent` effect record (line ~2967) also carries `signing` as a `LifecycleTagSigning` value.

There is **no `SIGNED_REQUIRED` value** and **no tag signing authorization infrastructure** in the domain model today.

---

## 1. Proposed Domain Entities

### 1.1 TagMode enum (profile-level)

Replace / extend `LifecycleTagSigning` to `TagMode` or introduce `TagSigningMode` as a separate concept. The scenario distinguishes:

- **`UNSIGNED`** — the profile declares it wants unsigned tags; no signing capability needed
- **`SIGNED_REQUIRED`** — the profile declares signing is mandatory; installation must have a compatible provider

```java
// In CompiledPolicy.java, extend LifecycleTagSigning or create separate enum
public enum TagSigningMode { UNSIGNED, SIGNED_REQUIRED }
```

**Design question**: Should `TagSigningMode` replace `LifecycleTagSigning` or coexist? The scenario's "profile chooses exactly one tag mode" suggests a **profile-level** choice, not a tag-declaration-level choice. Currently `LifecycleTagSigning` is per-`LifecycleTagDeclaration` (inside `LifecycleCompletionDeclaration` and `SupportFinishDeclaration`). REQ-GOV-034 introduces it as a **profile-level setting** that constrains all tag declarations.

**Recommendation**: Keep `LifecycleTagSigning` as the per-declaration value but validate at policy compilation time that all tag declarations' signing values match the profile's chosen `TagSigningMode`. Or add `TagSigningMode` at the `Snapshot` level.

### 1.2 SigningCapability (installation-optional)

An installation-optional capability — the installation may or may not have a compatible signing and trust provider configured. This is **not a domain concept** (it's an installation/configuration fact), so it belongs in the facts record:

```java
public record TagSigningFacts(
    TagSigningMode chosenMode,
    boolean signingCapabilityEnabled,    // is a compatible signing+trust provider available?
    Optional<SigningProviderIdentity> enabledProvider  // if enabled, the pinned provider
) {
    public TagSigningFacts { /* validation */ }
}
```

Where `SigningProviderIdentity` pins:

```java
public record SigningProviderIdentity(
    String providerId,
    String providerVersion,
    ImmutableTrustInput trustInput       // pinned trust inputs for offline decision
) {
    public SigningProviderIdentity { /* validation */ }
}
```

### 1.3 TagEvidencePayload (immutable payload for signing)

The scenario requires the signing provider to bind evidence to one exact immutable payload covering:

- annotated tag ref and name
- direct commit target
- tagger
- message
- operation fingerprint

```java
public record TagEvidencePayload(
    String tagRef,
    String tagName,
    String directCommitTarget,       // object ID of the commit the tag points to
    String tagger,
    String message,
    String operationFingerprint      // scoped to the exact operation
) {
    public TagEvidencePayload { /* validation */ }
}
```

### 1.4 TagDecisionEvidence (pinned provider + trust versions)

Decision evidence that identifies the pinned provider and trust versions without exposing credentials or private key material:

```java
public record TagDecisionEvidence(
    SigningProviderIdentity providerIdentity,
    List<TrustVersion> trustVersions,    // pinned, immutable trust input versions
    TagEvidencePayload payload,
    String signatureEvidence             // opaque signature blob — no key material
) {
    public TagDecisionEvidence { /* validation */ }
}
```

### 1.5 TagSigningAuthorization result

Following the existing `authorize*` pattern (e.g., `LifecycleStartAuthorization`, `LifecycleAbandonAuthorization`):

```java
public record TagSigningAuthorization(
    Decision decision,
    List<Diagnostic> diagnostics,
    Optional<TagDecisionEvidence> evidence   // present only when ALLOW and provider enabled
) {
    public TagSigningAuthorization { /* validation */ }
}
```

---

## 2. New Diagnostics in CompiledPolicy

Following the existing `GOV-*` diagnostic pattern:

| Constant | Code | Meaning |
|---|---|---|
| `TAG_SIGNING_NOT_DECLARED` | `GOV-TAG-SIGN-001` | No tag signing mode is declared by the policy |
| `TAG_SIGNING_PROVIDER_MISSING` | `GOV-TAG-SIGN-002` | SIGNED_REQUIRED mode but no compatible provider available |
| `TAG_SIGNING_EVIDENCE_STALE` | `GOV-TAG-SIGN-003` | Provided signing evidence is stale |
| `TAG_SIGNING_EVIDENCE_INVALID` | `GOV-TAG-SIGN-004` | Provided signing evidence is invalid |
| `TAG_SIGNING_EVIDENCE_EXPIRED` | `GOV-TAG-SIGN-005` | Provided signing evidence is expired |
| `TAG_SIGNING_EVIDENCE_REVOKED` | `GOV-TAG-SIGN-006` | Provided signing evidence is revoked |
| `TAG_SIGNING_UNAUTHORIZED` | `GOV-TAG-SIGN-007` | Signer or tag scope not authorized |
| `TAG_SIGNING_WRONG_PAYLOAD` | `GOV-TAG-SIGN-008` | Evidence payload does not match required payload |
| `TAG_SIGNING_WRONG_NAME` | `GOV-TAG-SIGN-009` | Evidence tag name does not match |
| `TAG_SIGNING_WRONG_TARGET` | `GOV-TAG-SIGN-010` | Evidence target does not match |
| `TAG_SIGNING_AUTHORIZED` | `GOV-TAG-SIGN-011` | Tag signing facts authorize the signature |
| `TAG_SIGNING_NETWORK_LOOKUP` | `GOV-TAG-SIGN-012` | Network or mutable trust lookup attempted at decision time |

---

## 3. Method in CompiledPolicy: `authorizeTagSigning()`

Following the existing pattern of `authorizeLifecycleStart()` → `LifecycleStartFacts` → `LifecycleStartAuthorization`:

```java
public TagSigningAuthorization authorizeTagSigning(TagSigningFacts facts) {
    Objects.requireNonNull(facts, "facts");
    
    // Step 1: Check the profile's chosen tag mode
    TagSigningMode chosenMode = snapshot.tagSigningMode();  // NEW: profile-level setting
    
    // Step 2: If UNSIGNED → allow with unsigned-tag behavior (no evidence)
    if (chosenMode == TagSigningMode.UNSIGNED) {
        return new TagSigningAuthorization(
            Decision.ALLOW,
            List.of(TAG_SIGNING_AUTHORIZED),
            Optional.empty());  // no evidence needed
    }
    
    // Step 3: If SIGNED_REQUIRED → check provider availability
    if (chosenMode == TagSigningMode.SIGNED_REQUIRED) {
        if (!facts.signingCapabilityEnabled() || facts.enabledProvider().isEmpty()) {
            return deniedTagSigning(TAG_SIGNING_PROVIDER_MISSING);
        }
        // ... pin identity, version, trust input for offline decision
    }
    
    // Step 4: Validate evidence against all rejection criteria
    // stale, invalid, expired, revoked, unauthorized, wrong-payload, wrong-name, wrong-target
    // → each maps to a specific diagnostic
    
    // Step 5: Verify no network/mutable trust lookup
    // → TAG_SIGNING_NETWORK_LOOKUP if attempted
    
    // Step 6: Produce decision evidence (no credentials, no key material)
}
```

### Authorization flow diagram

```
authorizeTagSigning(TagSigningFacts)
│
├─ UNSIGNED ──────────────→ ALLOW (no evidence required)
│
└─ SIGNED_REQUIRED
    │
    ├─ no compatible provider ──→ DENY (GOV-TAG-SIGN-002)
    │                              no transition effects
    │
    └─ provider available
        │
        ├─ pin provider identity, version, immutable trust input
        │
        ├─ validate evidence payload matches TagEvidencePayload
        │   (ref, name, target, tagger, message, fingerprint)
        │
        ├─ stale/invalid/expired/revoked ──→ DENY
        │
        ├─ unauthorized signer/scope ──→ DENY
        │
        ├─ wrong-payload/wrong-name/wrong-target ──→ DENY
        │
        └─ network/mutable trust lookup ──→ DENY
            │
            └─ all checks pass ──→ ALLOW
                                   produce TagDecisionEvidence
                                   (pinned provider + trust versions)
                                   no credentials, no key material
```

---

## 4. Relationships with Existing Application Modules

### Where the authorization is invoked

Currently tag creation is part of lifecycle completion effects (`LifecycleAnnotatedTagIntent`). The application layer (`FinishReleaseUseCase`, `FinishHotfixUseCase`) processes these effects to create tags.

REQ-GOV-034 introduces a **separate tag signing authorization step** that must happen **before** or **during** the tag creation effect. Three touch points:

1. **Profile publication** — validates that the profile's chosen `TagSigningMode` is consistent with installation capabilities
2. **Repository binding** — re-validates at bind time
3. **Transition preflight** — validates before executing a lifecycle transition that produces a tag

### Module responsibilities

| Module | Responsibility |
|---|---|
| `repository-governance-domain` | `authorizeTagSigning()` method, `TagSigningMode` enum, `TagSigningFacts`, `TagSigningAuthorization`, `TagEvidencePayload`, `TagDecisionEvidence` |
| `repository-governance-reactive-application` | Orchestrate the authorization call; collect facts from installation config, provider registry, and caller-provided evidence |
| `repository-governance-reactive-infrastructure` | Provider registry lookup, trust input persistence, evidence verification (deferred — see last scenario line) |

### New application-level use cases (or extensions to existing ones)

The last scenario line states: *"the signing backend, signature exchange, key custody, trust administration, and provider-administration flow remain deferred and are not claimed as available by this requirement"*

This means the **authorization** logic is implemented now, but the actual signing/verification is deferred. The application layer needs:

- A way to collect `SigningProviderIdentity` from configuration (not from a running provider)
- A way to accept or mock `TagEvidencePayload` and `TagDecisionEvidence` for preflight checks

---

## 5. Pattern to Follow: `authorizeLifecycleStart()` → `authorizeTagSigning()`

The existing `authorizeLifecycleStart()` pattern is:

```
1. Check declarations exist (not empty)
2. Filter by operation name
3. Validate instance format
4. Check origin ref matches
5. Check destination ref matches
6. Check origin object ID (stale check)
7. Check destination expected absent / currently present
8. Produce effect plan with ref creation + snapshot
```

`authorizeTagSigning()` follows a similar pattern but with different check steps:

```
1. Check tag signing mode is declared (profile-level)
2. If UNSIGNED → ALLOW (short-circuit, no provider needed)
3. If SIGNED_REQUIRED → check provider enabled
4. If provider missing → DENY (no transition effects)
5. If provider present → pin identity/version/trust
6. Validate evidence against payload requirements
7. Check staleness/validity/expiry/revocation
8. Check authorization (signer + scope)
9. Check payload match (ref, name, target, tagger, message, fingerprint)
10. Check no network/mutable trust lookup
11. Produce decision evidence (no credentials/key material)
```

### Key difference from existing patterns

Existing authorization methods check **declared policy rules** against **facts about the current Git state**. Tag signing adds a **third dimension**: the **installation's configured capabilities** (signing provider, trust inputs). This is neither a pure policy check nor a pure state check — it's a **capability check**.

The closest existing analogy is `BootstrapDeclaration` which checks `AtomicityRequirement` against `executedAtomically` — a capability fact, not a state fact.

---

## 6. Where TagSigningMode Lives in the Policy

### Option A: Profile-level (Snapshot)

Add `tagSigningMode` to `Snapshot`:

```java
public record Snapshot(
    String schemaId,
    String compilerId,
    String semanticHash,
    List<Rule> canonicalRules,
    Optional<BootstrapDeclaration> bootstrapDeclaration,
    Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
    List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
    List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
    List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
    List<LifecycleStartDeclaration> lifecycleStartDeclarations,
    List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
    List<SupportFinishDeclaration> supportFinishDeclarations,
    TagSigningMode tagSigningMode           // NEW
) { /* ... */ }
```

This means:
- `TagSigningMode` is a profile-level choice that applies to **all** tag declarations
- At compilation time, validate that all `LifecycleTagDeclaration.signing()` values are consistent with the profile's `tagSigningMode`
- `UNSIGNED` profile → all tag declarations must be `UNSIGNED`
- `SIGNED_REQUIRED` profile → all tag declarations must be `SIGNED_REQUIRED` (or the profile mode overrides the declaration)

### Option B: Per-declaration (existing pattern)

Keep `LifecycleTagSigning` per declaration but add a **validation pass** during policy compilation that checks consistency.

**Recommendation**: Option A (profile-level), because the scenario says "the current Git Flow profile remains explicitly UNSIGNED" and "each next-version profile chooses exactly one tag mode". This is a profile attribute, not per-tag-declaration.

---

## 7. TagEvidencePayload Binding

The scenario requires the payload to cover:

```
annotated tag ref and name
direct commit target
tagger
message
operation fingerprint
```

This maps to `TagEvidencePayload`:

| Scenario element | Record field | Source |
|---|---|---|
| annotated tag ref | `tagRef` | `refs/tags/<name>` |
| annotated tag name | `tagName` | extracted from tagRef |
| direct commit target | `directCommitTarget` | object ID the tag points to |
| tagger | `tagger` | identity from tag metadata |
| message | `message` | tag annotation message |
| operation fingerprint | `operationFingerprint` | scoped hash of the operation context |

The "one exact immutable payload" constraint means this must be a **single blob** — not separate fields. The record's `equals()`/`hashCode()` provides that immutability.

---

## 8. Authorization Requirements (Rejection Criteria)

| Scenario condition | Diagnostic | Check |
|---|---|---|
| stale evidence | `TAG_SIGNING_EVIDENCE_STALE` | evidence timestamp vs current time |
| invalid evidence | `TAG_SIGNING_EVIDENCE_INVALID` | signature doesn't verify against payload |
| expired evidence | `TAG_SIGNING_EVIDENCE_EXPIRED` | evidence validity window expired |
| revoked evidence | `TAG_SIGNING_EVIDENCE_REVOKED` | signer or key in revocation list |
| unauthorized signer | `TAG_SIGNING_UNAUTHORIZED` | signer not in authorized identities |
| wrong payload | `TAG_SIGNING_WRONG_PAYLOAD` | evidence payload ≠ TagEvidencePayload |
| wrong tag name | `TAG_SIGNING_WRONG_NAME` | evidence tag name ≠ declared tag name |
| wrong target | `TAG_SIGNING_WRONG_TARGET` | evidence commit target ≠ expected |

Each condition **rejects every tag and transition effect** — meaning if ANY of these fail, the entire operation is denied (not just the tag part).

---

## 9. Safety Constraints

### No credential or key material exposure

`TagDecisionEvidence` must expose:
- ✅ Provider identity and version
- ✅ Trust input versions (pinned, immutable)
- ❌ Private key material
- ❌ Credentials / secrets
- ❌ Raw cryptographic key bytes

### No network or mutable trust lookup at decision time

The authorization method must reject any evidence that was obtained via:
- Network call to a remote CA / KMS / signing service
- Mutable trust store (e.g., rotating CA certificates)
- Dynamic key resolution (e.g., keys fetched at decision time)

All trust inputs must be **pinned at authorization time** and **immutable for the duration of the decision**.

---

## 10. Risks and Gaps

### Risk 1: TagSigningMode as a profile attribute vs. per-declaration

If `TagSigningMode` is a profile attribute, then:
- All tag declarations in a profile share the same signing requirement
- The `LifecycleTagSigning` enum becomes redundant or constrained
- Migration: existing declarations with `UNSIGNED` are valid only under `UNSIGNED` profiles

If it's per-declaration, then:
- A profile could mix signed and unsigned tags
- The scenario forbids this: "SIGNED_REQUIRED never falls back to UNSIGNED"

**Resolution**: Make it profile-level. Add `TagSigningMode` to `Snapshot`. Remove ambiguity.

### Risk 2: When is authorizeTagSigning() called?

Currently tag creation is an **effect** of lifecycle completion, not a separate authorization step. The `LifecycleAnnotatedTagIntent` is produced as part of `authorizeLifecycleCompletion()` or `authorizeSupportFinish()`.

REQ-GOV-034 introduces tag signing authorization as a **separate concern** that may be evaluated at:
1. Profile publication (no tag yet, just capability check)
2. Repository binding (no tag yet, just capability check)
3. Transition preflight (tag facts are known but tag doesn't exist yet)

This means `authorizeTagSigning()` may be called **independently** of any lifecycle authorization. It's a **standalone authorization gate** that can be evaluated before, during, or after lifecycle authorization.

**Resolution**: Keep `authorizeTagSigning()` as a standalone method on `CompiledPolicy`. Call it from:
- Profile publication/binding validation (capability check only — no evidence required, just check provider existence)
- Transition preflight (full check with evidence)
- As part of lifecycle completion (redundant with preflight, but safe)

### Risk 3: Evidence verification is deferred

The scenario's last line defers the actual signing backend. This means:
- The `TagEvidencePayload` and `TagDecisionEvidence` records exist in the domain
- But the verification logic is a placeholder
- The application layer must accept pre-packaged evidence or mock it for preflight

**Resolution**: Implement the authorization **logic** (checks, diagnostics, decision) but leave the evidence verification as a deferred interface:

```java
// Deferred — not implemented yet
public interface TagEvidenceVerifier {
    TagDecisionEvidence verify(TagEvidencePayload payload, RawSignature signature);
}
```

### Risk 4: Interaction with existing lifecycle tag effects

When `authorizeLifecycleCompletion()` or `authorizeSupportFinish()` produces a `LifecycleAnnotatedTagIntent` with `LifecycleTagSigning.UNSIGNED`, but the profile has `TagSigningMode.SIGNED_REQUIRED`, the policy must reject compilation.

**Resolution**: Add a validation pass during `CompiledPolicy` construction that checks:

```java
if (snapshot.tagSigningMode() == TagSigningMode.SIGNED_REQUIRED) {
    for (LifecycleTagDeclaration tag : allTagDeclarations()) {
        if (tag.signing() != LifecycleTagSigning.SIGNED_REQUIRED) {
            throw new IllegalArgumentException(
                "Tag declaration signing must match profile tag signing mode");
        }
    }
}
```

But wait — `LifecycleTagSigning` currently has only `UNSIGNED`. This means we need to either:
- Extend `LifecycleTagSigning` to include `SIGNED_REQUIRED`, or
- Replace it with `TagSigningMode` everywhere

**Recommendation**: Extend `LifecycleTagSigning` with `SIGNED_REQUIRED` for backward compatibility with existing tag declarations, then add the profile-level `TagSigningMode` as a separate concept that constrains the declarations.

### Risk 5: No downgrade guarantee

"SIGNED_REQUIRED never falls back to UNSIGNED" means:
- If the provider disappears between preflight and execution, the operation must be denied — not silently downgraded
- If evidence verification fails, the operation must be denied — not silently create an unsigned tag
- The authorization method must not have a "try signed, fall back to unsigned" code path

**Resolution**: The `authorizeTagSigning()` method must have exactly two code paths:
- `UNSIGNED` → always succeeds (no provider needed)
- `SIGNED_REQUIRED` → either succeeds with evidence or fails hard

No third path. No catch-and-downgrade.

---

## 11. Summary of Proposed Changes

| Change | Location | Type |
|---|---|---|
| Add `SIGNED_REQUIRED` to `LifecycleTagSigning` enum | `CompiledPolicy.java` | Enum extension |
| Add `TagSigningMode` enum (profile-level) | `CompiledPolicy.java` (or new file) | New enum |
| Add `tagSigningMode` field to `Snapshot` | `CompiledPolicy.java` | Record extension |
| Add `TagSigningFacts` record | New file in domain package | New record |
| Add `TagEvidencePayload` record | New file in domain package | New record |
| Add `TagDecisionEvidence` record | New file in domain package | New record |
| Add `SigningProviderIdentity` record | New file in domain package | New record |
| Add `TagSigningAuthorization` record | New file in domain package | New record |
| Add `authorizeTagSigning()` method | `CompiledPolicy.java` | New method |
| Add 12+ diagnostics (`GOV-TAG-SIGN-*`) | `CompiledPolicy.java` | New constants |
| Add compilation-time validation (mode vs declarations) | `CompiledPolicy.java` constructor | Validation logic |
| Add `TagEvidenceVerifier` interface (deferred) | Domain package (deferred) | Interface (not implemented) |
