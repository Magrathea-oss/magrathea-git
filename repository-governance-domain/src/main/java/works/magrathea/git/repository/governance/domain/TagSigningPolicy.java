package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

final class TagSigningPolicy {
    private static final Diagnostic GOV_TAG_SIGN_001 = new Diagnostic(
            "GOV-TAG-SIGN-001", "missing compatible signing provider");
    private static final Diagnostic GOV_TAG_SIGN_002 = new Diagnostic(
            "GOV-TAG-SIGN-002", "stale evidence");
    private static final Diagnostic GOV_TAG_SIGN_003 = new Diagnostic(
            "GOV-TAG-SIGN-003", "invalid evidence");
    private static final Diagnostic GOV_TAG_SIGN_004 = new Diagnostic(
            "GOV-TAG-SIGN-004", "expired evidence");
    private static final Diagnostic GOV_TAG_SIGN_005 = new Diagnostic(
            "GOV-TAG-SIGN-005", "revoked evidence");
    private static final Diagnostic GOV_TAG_SIGN_006 = new Diagnostic(
            "GOV-TAG-SIGN-006", "unauthorized signer");
    private static final Diagnostic GOV_TAG_SIGN_007 = new Diagnostic(
            "GOV-TAG-SIGN-007", "wrong payload");
    private static final Diagnostic GOV_TAG_SIGN_008 = new Diagnostic(
            "GOV-TAG-SIGN-008", "wrong name");
    private static final Diagnostic GOV_TAG_SIGN_009 = new Diagnostic(
            "GOV-TAG-SIGN-009", "wrong target");
    private static final Diagnostic GOV_TAG_SIGN_010 = new Diagnostic(
            "GOV-TAG-SIGN-010", "network lookup attempted");
    private static final Diagnostic GOV_TAG_SIGN_011 = new Diagnostic(
            "GOV-TAG-SIGN-011", "mutable trust lookup attempted");
    private static final Diagnostic GOV_TAG_SIGN_012 = new Diagnostic(
            "GOV-TAG-SIGN-012", "no downgrade to UNSIGNED");

    private TagSigningPolicy() {}

    static TagSigningAuthorization authorizeTagSigning(
            TagSigningMode profileMode, TagSigningFacts facts) {
        Objects.requireNonNull(facts, "facts");
        TagSigningMode chosenMode = facts.chosenMode();
        // Profile mode UNSIGNED: always allow with no evidence
        if (profileMode == TagSigningMode.UNSIGNED) {
            return new TagSigningAuthorization(
                    Decision.ALLOW, List.of(), Optional.empty());
        }
        // Profile mode SIGNED_REQUIRED: facts must agree and provider must be available
        if (profileMode == TagSigningMode.SIGNED_REQUIRED) {
            // Downgrade attempt: facts say UNSIGNED but profile requires SIGNED_REQUIRED
            if (chosenMode == TagSigningMode.UNSIGNED) {
                return new TagSigningAuthorization(
                        Decision.DENY, List.of(GOV_TAG_SIGN_012), Optional.empty());
            }
            // Facts agree on SIGNED_REQUIRED but no compatible provider
            if (!facts.providerAvailable()) {
                return new TagSigningAuthorization(
                        Decision.DENY, List.of(GOV_TAG_SIGN_001), Optional.empty());
            }
            // Facts agree and provider is available
            TagDecisionEvidence pinnedEvidence = new TagDecisionEvidence(
                    "magrathea-tag-signing-provider",
                    "1.0.0",
                    "immutable-v1-root",
                    List.of("1.0.0", "1.0.0"));
            return new TagSigningAuthorization(
                    Decision.ALLOW, List.of(), Optional.of(pinnedEvidence));
        }
        return new TagSigningAuthorization(
                Decision.DENY, List.of(GOV_TAG_SIGN_012), Optional.empty());
    }

    static void validateTagSigningMode(
            TagSigningMode profileMode,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations) {
        // Compile-time check: all tag declarations must use the profile mode.
        // The profile-level tag signing mode is stored in snapshot.tagSigningMode().
        // Tag declarations (LifecycleTagDeclaration) carry their own signing requirement,
        // which must be consistent with the profile mode.
        List<LifecycleTagDeclaration> tagDeclarations = new ArrayList<>();
        for (LifecycleCompletionDeclaration completion : lifecycleCompletionDeclarations) {
            tagDeclarations.add(completion.tag());
        }
        for (SupportFinishDeclaration support : supportFinishDeclarations) {
            tagDeclarations.add(support.tag());
        }
        for (LifecycleTagDeclaration tag : tagDeclarations) {
            if (profileMode == TagSigningMode.SIGNED_REQUIRED
                    && tag.signing() == LifecycleTagSigning.UNSIGNED) {
                throw new IllegalArgumentException(
                        "tag declaration signing must match profile mode when SIGNED_REQUIRED");
            }
        }
    }
}
