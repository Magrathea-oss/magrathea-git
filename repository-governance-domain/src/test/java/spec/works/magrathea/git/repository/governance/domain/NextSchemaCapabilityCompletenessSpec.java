package spec.works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Candidate;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.CanonicalPath;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Decision;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.DecisionFact;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Diagnostic;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Validation;

public class NextSchemaCapabilityCompletenessSpec extends NextSchemaCapabilityCompletenessSpecSupport {
    public void it_validates_next_schema_capability_completeness_in_canonical_bounded_order() {
        Validation completeDisabled = NextSchemaCapabilityCompleteness.validate(
                completeDisabledCandidate(Decision.DISABLED));
        shouldEqual(completeDisabled.complete(), true);
        shouldEqual(completeDisabled.diagnostics(), List.of());

        Validation allOmitted = NextSchemaCapabilityCompleteness.validate(allEnabledWithoutChoices());
        shouldEqual(allOmitted.complete(), false);
        shouldEqual(diagnosticStrings(allOmitted), expectedFortyEightOmissions());
        shouldEqual(allOmitted.diagnostics().size(), 48);

        Validation enabledMissingChoices = NextSchemaCapabilityCompleteness.validate(
                featureStartEnabledWithoutChoices());
        shouldEqual(
                diagnosticStrings(enabledMissingChoices),
                List.of(
                        "GOV-COMPLETE-002 lifecycles.feature.start.origin",
                        "GOV-COMPLETE-002 lifecycles.feature.start.destination"));

        Candidate disabledWithChild = withPresence(
                completeDisabledCandidate(Decision.DISABLED), CanonicalPath.FEATURE_START_ORIGIN);
        shouldEqual(
                diagnosticStrings(NextSchemaCapabilityCompleteness.validate(disabledWithChild)),
                List.of("GOV-COMPLETE-003 lifecycles.feature.start.origin"));

        Candidate conflicts = withDecisions(
                completeDisabledCandidate(Decision.DISABLED),
                decision(CanonicalPath.FEATURE, Decision.ENABLED),
                decision(CanonicalPath.SIGNED_TAG_TRUST, Decision.SIGNED_REQUIRED));
        shouldEqual(
                diagnosticStrings(NextSchemaCapabilityCompleteness.validate(conflicts)),
                List.of(
                        "GOV-COMPLETE-004 lifecycles.feature",
                        "GOV-COMPLETE-004 capabilities.signedTagTrust"));

        Validation migrationEnabledWithoutEdge = NextSchemaCapabilityCompleteness.validate(
                completeDisabledCandidate(Decision.ENABLED));
        shouldEqual(
                diagnosticStrings(migrationEnabledWithoutEdge),
                List.of("GOV-COMPLETE-002 capabilities.migration.edge"));
    }

    private Candidate completeDisabledCandidate(Decision migrationDecision) {
        return candidate(
                Set.of(
                        CanonicalPath.PRODUCTION_REF,
                        CanonicalPath.DEVELOPMENT_REF,
                        CanonicalPath.DEFAULT_BRANCH),
                decision(CanonicalPath.FEATURE, Decision.DISABLED),
                decision(CanonicalPath.RELEASE, Decision.DISABLED),
                decision(CanonicalPath.HOTFIX, Decision.DISABLED),
                decision(CanonicalPath.SUPPORT, Decision.DISABLED),
                decision(CanonicalPath.DISPOSABLE_REBUILD, Decision.DISABLED),
                decision(CanonicalPath.SIGNED_TAG_TRUST, Decision.UNSIGNED),
                decision(
                        CanonicalPath.RELEASE_HOTFIX_INTERACTION,
                        Decision.BLOCK_WHILE_RELEASE_ACTIVE),
                decision(CanonicalPath.CROSS_REPOSITORY_INTEGRATION, Decision.DISABLED),
                decision(CanonicalPath.MIGRATION, migrationDecision));
    }

    private Candidate allEnabledWithoutChoices() {
        List<DecisionFact> decisions = new ArrayList<>();
        for (CanonicalPath path : List.of(
                CanonicalPath.FEATURE,
                CanonicalPath.FEATURE_START,
                CanonicalPath.FEATURE_FINISH,
                CanonicalPath.FEATURE_ABANDON,
                CanonicalPath.RELEASE,
                CanonicalPath.RELEASE_START,
                CanonicalPath.RELEASE_FINISH,
                CanonicalPath.RELEASE_ABANDON,
                CanonicalPath.HOTFIX,
                CanonicalPath.HOTFIX_START,
                CanonicalPath.HOTFIX_FINISH,
                CanonicalPath.HOTFIX_ABANDON,
                CanonicalPath.SUPPORT,
                CanonicalPath.SUPPORT_START,
                CanonicalPath.SUPPORT_FINISH,
                CanonicalPath.SUPPORT_ABANDON)) {
            decisions.add(decision(path, Decision.ENABLED));
        }
        return new Candidate(Set.of(), Set.copyOf(decisions));
    }

    private Candidate featureStartEnabledWithoutChoices() {
        return candidate(
                Set.of(
                        CanonicalPath.PRODUCTION_REF,
                        CanonicalPath.DEVELOPMENT_REF,
                        CanonicalPath.DEFAULT_BRANCH),
                decision(CanonicalPath.FEATURE, Decision.ENABLED),
                decision(CanonicalPath.FEATURE_START, Decision.ENABLED),
                decision(CanonicalPath.FEATURE_FINISH, Decision.DISABLED),
                decision(CanonicalPath.FEATURE_ABANDON, Decision.DISABLED),
                decision(CanonicalPath.RELEASE, Decision.DISABLED),
                decision(CanonicalPath.HOTFIX, Decision.DISABLED),
                decision(CanonicalPath.SUPPORT, Decision.DISABLED),
                decision(CanonicalPath.DISPOSABLE_REBUILD, Decision.DISABLED),
                decision(CanonicalPath.SIGNED_TAG_TRUST, Decision.UNSIGNED),
                decision(
                        CanonicalPath.RELEASE_HOTFIX_INTERACTION,
                        Decision.BLOCK_WHILE_RELEASE_ACTIVE),
                decision(CanonicalPath.CROSS_REPOSITORY_INTEGRATION, Decision.DISABLED),
                decision(CanonicalPath.MIGRATION, Decision.DISABLED));
    }

    private Candidate candidate(Set<CanonicalPath> presentChoices, DecisionFact... decisions) {
        return new Candidate(presentChoices, Set.copyOf(Arrays.asList(decisions)));
    }

    private Candidate withPresence(Candidate candidate, CanonicalPath path) {
        Set<CanonicalPath> presentChoices = new LinkedHashSet<>(candidate.presentChoices());
        presentChoices.add(path);
        return new Candidate(presentChoices, candidate.decisions());
    }

    private Candidate withDecisions(Candidate candidate, DecisionFact... additions) {
        Set<DecisionFact> decisions = new LinkedHashSet<>(candidate.decisions());
        decisions.addAll(Arrays.asList(additions));
        return new Candidate(candidate.presentChoices(), decisions);
    }

    private DecisionFact decision(CanonicalPath path, Decision decision) {
        return new DecisionFact(path, decision);
    }

    private List<String> diagnosticStrings(Validation validation) {
        return validation.diagnostics().stream()
                .map(Diagnostic::canonicalForm)
                .toList();
    }

    private List<String> expectedFortyEightOmissions() {
        return List.of(
                "GOV-COMPLETE-001 refs.production",
                "GOV-COMPLETE-001 refs.development",
                "GOV-COMPLETE-001 refs.defaultBranch",
                "GOV-COMPLETE-002 lifecycles.feature.start.origin",
                "GOV-COMPLETE-002 lifecycles.feature.start.destination",
                "GOV-COMPLETE-002 lifecycles.feature.finish.origin",
                "GOV-COMPLETE-002 lifecycles.feature.finish.target",
                "GOV-COMPLETE-002 lifecycles.feature.finish.preconditions",
                "GOV-COMPLETE-002 lifecycles.feature.finish.topology",
                "GOV-COMPLETE-002 lifecycles.feature.finish.disposition",
                "GOV-COMPLETE-002 lifecycles.feature.finish.crossRepository",
                "GOV-COMPLETE-002 lifecycles.feature.abandon.disposition",
                "GOV-COMPLETE-002 lifecycles.release.start.origin",
                "GOV-COMPLETE-002 lifecycles.release.start.destination",
                "GOV-COMPLETE-002 lifecycles.release.finish.origin",
                "GOV-COMPLETE-002 lifecycles.release.finish.target",
                "GOV-COMPLETE-002 lifecycles.release.finish.preconditions",
                "GOV-COMPLETE-002 lifecycles.release.finish.topology",
                "GOV-COMPLETE-002 lifecycles.release.finish.disposition",
                "GOV-COMPLETE-002 lifecycles.release.finish.tagTrust",
                "GOV-COMPLETE-002 lifecycles.release.finish.interaction",
                "GOV-COMPLETE-002 lifecycles.release.abandon.disposition",
                "GOV-COMPLETE-002 lifecycles.hotfix.start.origin",
                "GOV-COMPLETE-002 lifecycles.hotfix.start.destination",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.origin",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.target",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.preconditions",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.topology",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.disposition",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.tagTrust",
                "GOV-COMPLETE-002 lifecycles.hotfix.finish.interaction",
                "GOV-COMPLETE-002 lifecycles.hotfix.abandon.disposition",
                "GOV-COMPLETE-002 lifecycles.support.start.origin",
                "GOV-COMPLETE-002 lifecycles.support.start.destination",
                "GOV-COMPLETE-002 lifecycles.support.start.tagTrust",
                "GOV-COMPLETE-002 lifecycles.support.finish.origin",
                "GOV-COMPLETE-002 lifecycles.support.finish.target",
                "GOV-COMPLETE-002 lifecycles.support.finish.preconditions",
                "GOV-COMPLETE-002 lifecycles.support.finish.topology",
                "GOV-COMPLETE-002 lifecycles.support.finish.disposition",
                "GOV-COMPLETE-002 lifecycles.support.finish.tagTrust",
                "GOV-COMPLETE-002 lifecycles.support.finish.crossRepository",
                "GOV-COMPLETE-002 lifecycles.support.abandon.disposition",
                "GOV-COMPLETE-001 capabilities.disposableRebuild",
                "GOV-COMPLETE-001 capabilities.signedTagTrust",
                "GOV-COMPLETE-001 capabilities.releaseHotfixInteraction",
                "GOV-COMPLETE-001 capabilities.crossRepositoryIntegration",
                "GOV-COMPLETE-001 capabilities.migration");
    }
}
