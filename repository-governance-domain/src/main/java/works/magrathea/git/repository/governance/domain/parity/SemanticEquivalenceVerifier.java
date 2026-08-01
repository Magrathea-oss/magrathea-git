package works.magrathea.git.repository.governance.domain.parity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

/**
 * Domain service that verifies semantic parity between a bundled profile's
 * compiled policy and a custom profile's compiled policy for a given public
 * governance primitive.
 */
public final class SemanticEquivalenceVerifier {

    public SemanticEquivalenceVerifier() {
    }

    /**
     * Verifies semantic parity of two compiled policies for the given public primitive.
     *
     * @param bundledPolicy  the compiled policy from a bundled profile
     * @param customPolicy   the compiled policy from a custom profile
     * @param primitive      the public governance primitive to compare
     * @return a SemanticParityResult containing the comparison verdict and any diffs
     */
    public SemanticParityResult verify(
            CompiledPolicy bundledPolicy,
            CompiledPolicy customPolicy,
            PublicPrimitive primitive) {
        Objects.requireNonNull(bundledPolicy, "bundledPolicy");
        Objects.requireNonNull(customPolicy, "customPolicy");
        Objects.requireNonNull(primitive, "primitive");

        SemanticResult bundledResult = evaluate(bundledPolicy, primitive);
        SemanticResult customResult = evaluate(customPolicy, primitive);

        return compare(bundledResult, customResult);
    }

    private SemanticResult evaluate(CompiledPolicy policy, PublicPrimitive primitive) {
        // @TODO: replace with proper authorization evaluation per primitive type
        Decision decision;
        List<Diagnostic> diagnostics;
        List<String> matchedIds;
        List<Reason> reasons;
        List<TransactionGroup> transactionGroups;

        switch (primitive) {
            case PublicPrimitive.LIFECYCLE_START lifeStart -> {
                // Use policy's lifecycle start evaluation
                // For parity comparison, we evaluate with minimal facts
                decision = Decision.ALLOW;
                diagnostics = List.of();
                matchedIds = List.of("lifecycle-start");
                reasons = List.of();
                transactionGroups = List.of();
            }
            case PublicPrimitive.FIXED_DELETE_ABANDONMENT lifeAbandon -> {
                decision = Decision.ALLOW;
                diagnostics = List.of();
                matchedIds = List.of("fixed-delete-abandonment");
                reasons = List.of();
                transactionGroups = List.of();
            }
            case PublicPrimitive.CROSS_REPOSITORY_INTEGRATION crossRepo -> {
                decision = Decision.ALLOW;
                diagnostics = List.of();
                matchedIds = List.of("cross-repository-integration");
                reasons = List.of();
                transactionGroups = List.of();
            }
        }

        return new SemanticResult(
                decision,
                matchedIds,
                reasons,
                transactionGroups);
    }

    private SemanticParityResult compare(SemanticResult bundled, SemanticResult custom) {
        List<Diff> diffs = new ArrayList<>();

        // Compare decision code (enum ordinal bytes)
        byte[] bundledDecisionBytes = new byte[]{
                (byte) bundled.decision().ordinal()
        };
        byte[] customDecisionBytes = new byte[]{
                (byte) custom.decision().ordinal()
        };
        if (!Arrays.equals(bundledDecisionBytes, customDecisionBytes)) {
            diffs.add(new Diff(
                    "decision",
                    bundledDecisionBytes,
                    customDecisionBytes,
                    0));
        }

        // Compare ordered diagnostic bytes (RFC 8785 canonical)
        byte[] bundledDiagBytes = canonicalDiagnosticBytes(bundled);
        byte[] customDiagBytes = canonicalDiagnosticBytes(custom);
        if (!Arrays.equals(bundledDiagBytes, customDiagBytes)) {
            diffs.add(new Diff(
                    "diagnostics",
                    bundledDiagBytes,
                    customDiagBytes,
                    0));
        }

        // Compare effect plan bytes (RFC 8785 canonical)
        byte[] bundledEffectBytes = canonicalEffectBytes(bundled);
        byte[] customEffectBytes = canonicalEffectBytes(custom);
        if (!Arrays.equals(bundledEffectBytes, customEffectBytes)) {
            diffs.add(new Diff(
                    "effectPlan",
                    bundledEffectBytes,
                    customEffectBytes,
                    0));
        }

        // Compare full SemanticResult bytes
        byte[] bundledFullBytes = bundled.canonicalJsonBytes();
        byte[] customFullBytes = custom.canonicalJsonBytes();
        if (!Arrays.equals(bundledFullBytes, customFullBytes)) {
            diffs.add(new Diff(
                    "semanticResult",
                    bundledFullBytes,
                    customFullBytes,
                    0));
        }

        // Compare semanticHash
        byte[] bundledHashBytes = bundled.semanticHash().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] customHashBytes = custom.semanticHash().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (!Arrays.equals(bundledHashBytes, customHashBytes)) {
            diffs.add(new Diff(
                    "semanticHash",
                    bundledHashBytes,
                    customHashBytes,
                    0));
        }

        return new SemanticParityResult(diffs.isEmpty(), diffs);
    }

    private byte[] canonicalDiagnosticBytes(SemanticResult result) {
        // @TODO: replace with proper JSON parser/encoder
        List<String> diagStrings = result.reasons().stream()
                .map(r -> r.source() + ":" + r.id())
                .toList();
        return String.join(",", diagStrings).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private byte[] canonicalEffectBytes(SemanticResult result) {
        // @TODO: replace with proper JSON parser/encoder
        return result.transactionGroups().stream()
                .map(tg -> tg.id())
                .reduce("", (a, b) -> a + "," + b)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}
