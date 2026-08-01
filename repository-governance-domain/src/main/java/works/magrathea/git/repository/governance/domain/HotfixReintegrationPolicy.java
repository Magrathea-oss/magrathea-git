package works.magrathea.git.repository.governance.domain;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationFacts;

final class HotfixReintegrationPolicy {
    private static final Diagnostic FACTS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-025", "Current lifecycle reintegration facts are required.");
    private static final Diagnostic STALE = new Diagnostic(
            "GOV-LIFECYCLE-026", "Lifecycle reintegration facts are stale.");
    private static final Diagnostic MULTIPLE = new Diagnostic(
            "GOV-LIFECYCLE-027", "Lifecycle reintegration has multiple current active refs.");
    private static final Diagnostic AMBIGUOUS = new Diagnostic(
            "GOV-LIFECYCLE-028", "Lifecycle reintegration state is ambiguous.");

    private final Resolution resolution;

    private HotfixReintegrationPolicy(
            Optional<String> selectedTargetRef,
            Optional<Diagnostic> diagnostic,
            String explanationValue) {
        resolution = new Resolution(selectedTargetRef, diagnostic, explanationValue);
    }

    static HotfixReintegrationPolicy resolve(
            LifecycleCompletionDeclaration declaration, LifecycleCompletionFacts facts) {
        if (declaration.reintegration().isEmpty()) {
            return resolved(Optional.empty(), Optional.empty(), "");
        }
        LifecycleReintegrationDeclaration reintegration = declaration.reintegration().orElseThrow();
        if (facts.reintegrationFacts().isEmpty()) {
            return resolved(Optional.empty(), Optional.of(FACTS_MISSING), "MISSING");
        }
        LifecycleReintegrationFacts selectorFacts = facts.reintegrationFacts().orElseThrow();
        if (!selectorFacts.expectedLifecycleSnapshotId().equals(selectorFacts.currentLifecycleSnapshotId())) {
            return resolved(Optional.empty(), Optional.of(STALE), "STALE");
        }
        if (selectorFacts.currentActiveRefs().size() > 1) {
            return resolved(Optional.empty(), Optional.of(MULTIPLE), "MULTIPLE");
        }
        // Interaction-aware resolution using behavior and interactionRule
        boolean hasInteractionRule = reintegration.interactionRule().isPresent();
        if (hasInteractionRule
                && reintegration.interactionRule().orElseThrow().behavior()
                        == works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior.BLOCK) {
            if (!selectorFacts.currentActiveRefs().isEmpty()) {
                return resolved(
                        Optional.empty(),
                        Optional.of(CompiledPolicy.GOV_LIFECYCLE_029),
                        "BLOCKED");
            }
            String targetRef = reintegration.behavior().noActiveRef().isBlank()
                    ? reintegration.fallbackTargetRef()
                    : reintegration.behavior().noActiveRef();
            return resolved(Optional.of(targetRef), Optional.empty(), targetRef);
        }
        // REINTEGRATE behavior
        if (selectorFacts.declaredActiveRef().isEmpty()
                && selectorFacts.currentActiveRefs().isEmpty()) {
            String noActiveRef = reintegration.behavior().noActiveRef();
            if (noActiveRef == null || noActiveRef.isBlank()) {
                return resolved(
                        Optional.empty(),
                        Optional.of(CompiledPolicy.GOV_LIFECYCLE_030),
                        "NO_ACTIVE_RELEASE");
            }
            return resolved(Optional.of(noActiveRef), Optional.empty(), noActiveRef);
        }
        if (selectorFacts.declaredActiveRef().isPresent()
                && selectorFacts.currentActiveRefs().size() == 1
                && selectorFacts.declaredActiveRef().orElseThrow()
                        .equals(selectorFacts.currentActiveRefs().getFirst())
                && includes(reintegration, selectorFacts.currentActiveRefs().getFirst())) {
            String selectedRef = selectorFacts.currentActiveRefs().getFirst();
            return resolved(Optional.of(selectedRef), Optional.empty(), selectedRef);
        }
        return resolved(Optional.empty(), Optional.of(AMBIGUOUS), "AMBIGUOUS");
    }

    Optional<String> selectedTargetRef() {
        return resolution.selectedTargetRef();
    }

    Optional<Diagnostic> diagnostic() {
        return resolution.diagnostic();
    }

    String explanationValue() {
        return resolution.explanationValue();
    }

    private static HotfixReintegrationPolicy resolved(
            Optional<String> selectedTargetRef,
            Optional<Diagnostic> diagnostic,
            String explanationValue) {
        return new HotfixReintegrationPolicy(selectedTargetRef, diagnostic, explanationValue);
    }

    private static boolean includes(LifecycleReintegrationDeclaration reintegration, String sourceRef) {
        String refPrefix = reintegration.activeSourceClass().refPrefix();
        return sourceRef.startsWith(refPrefix) && sourceRef.length() > refPrefix.length();
    }

    private record Resolution(
            Optional<String> selectedTargetRef,
            Optional<Diagnostic> diagnostic,
            String explanationValue) {
        private Resolution {
            selectedTargetRef = Objects.requireNonNull(selectedTargetRef, "selectedTargetRef");
            selectedTargetRef.ifPresent(ref -> requireExactRef(ref, "selectedTargetRef"));
            diagnostic = Objects.requireNonNull(diagnostic, "diagnostic");
            Objects.requireNonNull(explanationValue, "explanationValue");
            if (selectedTargetRef.isEmpty() && diagnostic.isEmpty()) {
                if (!explanationValue.isEmpty()) {
                    throw new IllegalArgumentException("absent reintegration must have no explanation value");
                }
            } else {
                requireText(explanationValue, "explanationValue");
                if (selectedTargetRef.isPresent() == diagnostic.isPresent()) {
                    throw new IllegalArgumentException(
                            "reintegration resolution must contain either a target or a diagnostic");
                }
            }
        }
    }

    private static String requireExactRef(String value, String name) {
        requireText(value, name);
        boolean invalidComponent = false;
        for (String component : value.split("/", -1)) {
            if (!isValidRefComponent(component)) {
                invalidComponent = true;
                break;
            }
        }
        if (!value.startsWith("refs/")
                || value.endsWith("/")
                || value.contains("//")
                || value.contains("..")
                || value.contains("@{")
                || invalidComponent) {
            throw new IllegalArgumentException(name + " must be a valid exact ref");
        }
        return value;
    }

    private static boolean isValidRefComponent(String value) {
        return value != null
                && !value.isEmpty()
                && !value.startsWith(".")
                && !value.endsWith(".")
                && !value.endsWith(".lock")
                && !value.contains("..")
                && !value.contains("@{")
                && value.indexOf('/') < 0
                && value.chars().noneMatch(character -> Character.isWhitespace(character)
                        || Character.isISOControl(character)
                        || character == 0x7f
                        || "~^:?*[\\".indexOf(character) >= 0);
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
