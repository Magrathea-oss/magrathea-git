package works.magrathea.git.governance.infrastructure;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyValidationDiagnostic;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Candidate;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.CanonicalPath;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.Decision;
import works.magrathea.git.repository.governance.domain.NextSchemaCapabilityCompleteness.DecisionFact;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;

/**
 * Strict schema-v2 syntax adapter for {@code REQ-GOV-017} and the incrementally supported
 * public primitives. Completeness and semantic support are separate fail-closed guards.
 */
final class StrictNextSchemaYamlParser {

    static final String API_VERSION = "magrathea.repository-governance.policy/v2";
    private static final int MAX_DIAGNOSTICS = 64;

    private static final Set<String> ROOT_FIELDS =
            Set.of("apiVersion", "kind", "metadata", "policy");
    private static final Set<String> METADATA_FIELDS = Set.of("name", "family", "version");
    private static final Set<String> POLICY_FIELDS = Set.of("refs", "lifecycles", "capabilities");
    private static final Set<String> REF_FIELDS = Set.of("production", "development", "defaultBranch");
    private static final Set<String> LIFECYCLE_FIELDS =
            Set.of("feature", "release", "hotfix", "support");
    private static final Set<String> CAPABILITY_FIELDS = Set.of(
            "disposableRebuild", "signedTagTrust", "releaseHotfixInteraction",
            "crossRepositoryIntegration", "migration");
    private static final Set<String> MIGRATION_FIELDS = Set.of("decision", "edge");

    private static final List<LifecycleSchema> LIFECYCLES = List.of(
            lifecycle("feature", CanonicalPath.FEATURE,
                    operation("start", CanonicalPath.FEATURE_START,
                            choice("origin", CanonicalPath.FEATURE_START_ORIGIN),
                            choice("destination", CanonicalPath.FEATURE_START_DESTINATION)),
                    operation("finish", CanonicalPath.FEATURE_FINISH,
                            choice("origin", CanonicalPath.FEATURE_FINISH_ORIGIN),
                            choice("target", CanonicalPath.FEATURE_FINISH_TARGET),
                            choice("preconditions", CanonicalPath.FEATURE_FINISH_PRECONDITIONS),
                            choice("topology", CanonicalPath.FEATURE_FINISH_TOPOLOGY),
                            choice("disposition", CanonicalPath.FEATURE_FINISH_DISPOSITION),
                            choice("crossRepository", CanonicalPath.FEATURE_FINISH_CROSS_REPOSITORY)),
                    operation("abandon", CanonicalPath.FEATURE_ABANDON,
                            choice("disposition", CanonicalPath.FEATURE_ABANDON_DISPOSITION))),
            lifecycle("release", CanonicalPath.RELEASE,
                    operation("start", CanonicalPath.RELEASE_START,
                            choice("origin", CanonicalPath.RELEASE_START_ORIGIN),
                            choice("destination", CanonicalPath.RELEASE_START_DESTINATION)),
                    operation("finish", CanonicalPath.RELEASE_FINISH,
                            choice("origin", CanonicalPath.RELEASE_FINISH_ORIGIN),
                            choice("target", CanonicalPath.RELEASE_FINISH_TARGET),
                            choice("preconditions", CanonicalPath.RELEASE_FINISH_PRECONDITIONS),
                            choice("topology", CanonicalPath.RELEASE_FINISH_TOPOLOGY),
                            choice("disposition", CanonicalPath.RELEASE_FINISH_DISPOSITION),
                            choice("tagTrust", CanonicalPath.RELEASE_FINISH_TAG_TRUST),
                            choice("interaction", CanonicalPath.RELEASE_FINISH_INTERACTION)),
                    operation("abandon", CanonicalPath.RELEASE_ABANDON,
                            choice("disposition", CanonicalPath.RELEASE_ABANDON_DISPOSITION))),
            lifecycle("hotfix", CanonicalPath.HOTFIX,
                    operation("start", CanonicalPath.HOTFIX_START,
                            choice("origin", CanonicalPath.HOTFIX_START_ORIGIN),
                            choice("destination", CanonicalPath.HOTFIX_START_DESTINATION)),
                    operation("finish", CanonicalPath.HOTFIX_FINISH,
                            choice("origin", CanonicalPath.HOTFIX_FINISH_ORIGIN),
                            choice("target", CanonicalPath.HOTFIX_FINISH_TARGET),
                            choice("preconditions", CanonicalPath.HOTFIX_FINISH_PRECONDITIONS),
                            choice("topology", CanonicalPath.HOTFIX_FINISH_TOPOLOGY),
                            choice("disposition", CanonicalPath.HOTFIX_FINISH_DISPOSITION),
                            choice("tagTrust", CanonicalPath.HOTFIX_FINISH_TAG_TRUST),
                            choice("interaction", CanonicalPath.HOTFIX_FINISH_INTERACTION)),
                    operation("abandon", CanonicalPath.HOTFIX_ABANDON,
                            choice("disposition", CanonicalPath.HOTFIX_ABANDON_DISPOSITION))),
            lifecycle("support", CanonicalPath.SUPPORT,
                    operation("start", CanonicalPath.SUPPORT_START,
                            choice("origin", CanonicalPath.SUPPORT_START_ORIGIN),
                            choice("destination", CanonicalPath.SUPPORT_START_DESTINATION),
                            choice("tagTrust", CanonicalPath.SUPPORT_START_TAG_TRUST)),
                    operation("finish", CanonicalPath.SUPPORT_FINISH,
                            choice("origin", CanonicalPath.SUPPORT_FINISH_ORIGIN),
                            choice("target", CanonicalPath.SUPPORT_FINISH_TARGET),
                            choice("preconditions", CanonicalPath.SUPPORT_FINISH_PRECONDITIONS),
                            choice("topology", CanonicalPath.SUPPORT_FINISH_TOPOLOGY),
                            choice("disposition", CanonicalPath.SUPPORT_FINISH_DISPOSITION),
                            choice("tagTrust", CanonicalPath.SUPPORT_FINISH_TAG_TRUST),
                            choice("crossRepository", CanonicalPath.SUPPORT_FINISH_CROSS_REPOSITORY)),
                    operation("abandon", CanonicalPath.SUPPORT_ABANDON,
                            choice("disposition", CanonicalPath.SUPPORT_ABANDON_DISPOSITION))));

    PolicyYamlValidation validate(String yaml, MappingNode root) {
        try {
            requireAllowedFields(root, ROOT_FIELDS);
            requireExactScalar(root, "apiVersion", API_VERSION);
            requireExactScalar(root, "kind", "RepositoryPolicy");
            MappingNode metadata = requireMapping(root, "metadata");
            requireAllowedFields(metadata, METADATA_FIELDS);
            requireNonBlankScalar(metadata, "name");
            String family = requireNonBlankScalar(metadata, "family");
            String version = requireNonBlankScalar(metadata, "version");

            MappingNode policy = requireMapping(root, "policy");
            requireAllowedFields(policy, POLICY_FIELDS);
            Set<CanonicalPath> choices = EnumSet.noneOf(CanonicalPath.class);
            Set<DecisionFact> decisions = new LinkedHashSet<>();
            normalizeRefs(optionalMapping(policy, "refs"), choices);
            normalizeLifecycles(optionalMapping(policy, "lifecycles"), choices, decisions);
            normalizeCapabilities(optionalMapping(policy, "capabilities"), choices, decisions);

            var completeness = NextSchemaCapabilityCompleteness.validate(
                    new Candidate(choices, decisions));
            List<PolicyValidationDiagnostic> diagnostics = completeness.diagnostics().stream()
                    .limit(MAX_DIAGNOSTICS)
                    .map(diagnostic -> new PolicyValidationDiagnostic(
                            diagnostic.code(), diagnostic.canonicalPath()))
                    .toList();
            if (!diagnostics.isEmpty()) {
                return new PolicyYamlValidation.Rejected(
                        PolicyRejectionReason.INCOMPLETE_NEXT_SCHEMA, diagnostics);
            }
            List<LifecycleStartDeclaration> starts = compileSupportedStarts(policy, decisions);
            List<LifecycleAbandonDeclaration> abandons = compileSupportedAbandons(policy, decisions);
            if ((starts.isEmpty() && abandons.isEmpty()) || hasUnsupportedEnabledPrimitive(decisions)) {
                return new PolicyYamlValidation.Rejected(
                        PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA, List.of());
            }
            CompiledPolicy compiledPolicy =
                    CompiledPolicy.withLifecycleDeclarations(List.of(), starts, abandons);
            return new PolicyYamlValidation.Passed(new ValidatedPolicyProfile(
                    yaml,
                    family,
                    version,
                    CompiledPolicyPersistenceFields.encode(
                            family, API_VERSION, "RepositoryPolicy", compiledPolicy),
                    compiledPolicy));
        } catch (InvalidNextSchema invalid) {
            return new PolicyYamlValidation.Rejected(invalid.reason());
        } catch (IllegalArgumentException invalidNormalizedFact) {
            return new PolicyYamlValidation.Rejected(PolicyRejectionReason.SCHEMA_SHAPE);
        }
    }

    static boolean supports(Node root) {
        if (!(root instanceof MappingNode mapping)) {
            return false;
        }
        Node apiVersion = value(mapping, "apiVersion");
        return apiVersion instanceof ScalarNode scalar && API_VERSION.equals(scalar.getValue());
    }

    private void normalizeRefs(MappingNode refs, Set<CanonicalPath> choices) {
        if (refs == null) {
            return;
        }
        requireAllowedFields(refs, REF_FIELDS);
        addExactHeadRef(refs, "production", CanonicalPath.PRODUCTION_REF, choices);
        addExactHeadRef(refs, "development", CanonicalPath.DEVELOPMENT_REF, choices);
        Node defaultBranch = value(refs, "defaultBranch");
        if (defaultBranch != null) {
            String branch = requireNonBlankScalar(defaultBranch);
            if (branch.startsWith("refs/") || !isExactBranchName(branch)) {
                throw shape();
            }
            choices.add(CanonicalPath.DEFAULT_BRANCH);
        }
    }

    private void normalizeLifecycles(
            MappingNode lifecycles,
            Set<CanonicalPath> choices,
            Set<DecisionFact> decisions) {
        if (lifecycles == null) {
            return;
        }
        requireAllowedFields(lifecycles, LIFECYCLE_FIELDS);
        for (LifecycleSchema schema : LIFECYCLES) {
            MappingNode lifecycle = optionalMapping(lifecycles, schema.field());
            if (lifecycle == null) {
                continue;
            }
            Set<String> allowed = new HashSet<>();
            allowed.add("decision");
            schema.operations().forEach(operation -> allowed.add(operation.field()));
            requireAllowedFields(lifecycle, allowed);
            addDecisions(lifecycle, "decision", schema.decisionPath(), decisions);
            for (OperationSchema operation : schema.operations()) {
                MappingNode operationNode = optionalMapping(lifecycle, operation.field());
                if (operationNode == null) {
                    continue;
                }
                Set<String> operationFields = new HashSet<>();
                operationFields.add("decision");
                operation.choices().forEach(choice -> operationFields.add(choice.field()));
                requireAllowedFields(operationNode, operationFields);
                addDecisions(operationNode, "decision", operation.decisionPath(), decisions);
                for (ChoiceSchema choice : operation.choices()) {
                    Node choiceNode = value(operationNode, choice.field());
                    if (choiceNode != null) {
                        requireBoundedChoice(choiceNode);
                        choices.add(choice.path());
                    }
                }
            }
        }
    }

    private void normalizeCapabilities(
            MappingNode capabilities,
            Set<CanonicalPath> choices,
            Set<DecisionFact> decisions) {
        if (capabilities == null) {
            return;
        }
        requireAllowedFields(capabilities, CAPABILITY_FIELDS);
        addDecisions(capabilities, "disposableRebuild", CanonicalPath.DISPOSABLE_REBUILD, decisions);
        addDecisions(capabilities, "signedTagTrust", CanonicalPath.SIGNED_TAG_TRUST, decisions);
        addDecisions(capabilities, "releaseHotfixInteraction",
                CanonicalPath.RELEASE_HOTFIX_INTERACTION, decisions);
        addDecisions(capabilities, "crossRepositoryIntegration",
                CanonicalPath.CROSS_REPOSITORY_INTEGRATION, decisions);
        MappingNode migration = optionalMapping(capabilities, "migration");
        if (migration != null) {
            requireAllowedFields(migration, MIGRATION_FIELDS);
            addDecisions(migration, "decision", CanonicalPath.MIGRATION, decisions);
            Node edge = value(migration, "edge");
            if (edge != null) {
                requireBoundedChoice(edge);
                choices.add(CanonicalPath.MIGRATION_EDGE);
            }
        }
    }

    private List<LifecycleStartDeclaration> compileSupportedStarts(
            MappingNode policy, Set<DecisionFact> decisions) {
        MappingNode lifecycles = requireMapping(policy, "lifecycles");
        List<LifecycleStartDeclaration> declarations = new ArrayList<>();
        for (LifecycleSchema schema : LIFECYCLES) {
            if (schema.field().equals("support")
                    || !hasDecision(decisions, schema.decisionPath(), Decision.ENABLED)) {
                continue;
            }
            OperationSchema startSchema = schema.operations().stream()
                    .filter(operation -> operation.field().equals("start"))
                    .findFirst()
                    .orElseThrow();
            if (!hasDecision(decisions, startSchema.decisionPath(), Decision.ENABLED)) {
                continue;
            }
            MappingNode lifecycle = requireMapping(lifecycles, schema.field());
            MappingNode start = requireMapping(lifecycle, "start");
            String origin = scalarChoice(start, "origin");
            String destination = scalarChoice(start, "destination");
            declarations.add(new LifecycleStartDeclaration(
                    new LifecycleOperation("start-" + schema.field()),
                    origin,
                    destination,
                    LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX));
        }
        return List.copyOf(declarations);
    }

    private List<LifecycleAbandonDeclaration> compileSupportedAbandons(
            MappingNode policy, Set<DecisionFact> decisions) {
        MappingNode lifecycles = requireMapping(policy, "lifecycles");
        List<LifecycleAbandonDeclaration> declarations = new ArrayList<>();
        for (LifecycleSchema schema : LIFECYCLES) {
            if (schema.field().equals("support")
                    || !hasDecision(decisions, schema.decisionPath(), Decision.ENABLED)) {
                continue;
            }
            OperationSchema startSchema = schema.operations().stream()
                    .filter(operation -> operation.field().equals("start"))
                    .findFirst()
                    .orElseThrow();
            OperationSchema abandonSchema = schema.operations().stream()
                    .filter(operation -> operation.field().equals("abandon"))
                    .findFirst()
                    .orElseThrow();
            if (!hasDecision(decisions, startSchema.decisionPath(), Decision.ENABLED)
                    || !hasDecision(decisions, abandonSchema.decisionPath(), Decision.ENABLED)) {
                continue;
            }
            MappingNode lifecycle = requireMapping(lifecycles, schema.field());
            MappingNode start = requireMapping(lifecycle, "start");
            MappingNode abandon = requireMapping(lifecycle, "abandon");
            String sourcePrefix = scalarChoice(start, "destination");
            if (!"DELETE".equals(scalarChoice(abandon, "disposition"))) {
                throw new InvalidNextSchema(PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA);
            }
            declarations.add(new LifecycleAbandonDeclaration(
                    new LifecycleOperation("abandon-" + schema.field()),
                    new LifecycleSourceClass(schema.field(), sourcePrefix),
                    LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                    SourceDisposition.DELETE));
        }
        return List.copyOf(declarations);
    }

    private boolean hasUnsupportedEnabledPrimitive(Set<DecisionFact> decisions) {
        for (LifecycleSchema schema : LIFECYCLES) {
            if (!hasDecision(decisions, schema.decisionPath(), Decision.ENABLED)) {
                continue;
            }
            if (schema.field().equals("support")) {
                return true;
            }
            boolean startEnabled = false;
            boolean abandonEnabled = false;
            for (OperationSchema operation : schema.operations()) {
                boolean enabled = hasDecision(
                        decisions, operation.decisionPath(), Decision.ENABLED);
                if (operation.field().equals("start")) {
                    startEnabled = enabled;
                } else if (operation.field().equals("abandon")) {
                    abandonEnabled = enabled;
                } else if (enabled) {
                    return true;
                }
            }
            if (abandonEnabled && !startEnabled) {
                return true;
            }
        }
        return hasDecision(decisions, CanonicalPath.DISPOSABLE_REBUILD, Decision.ENABLED)
                || hasDecision(decisions, CanonicalPath.SIGNED_TAG_TRUST, Decision.SIGNED_REQUIRED)
                || !hasDecision(decisions, CanonicalPath.RELEASE_HOTFIX_INTERACTION,
                        Decision.BLOCK_WHILE_RELEASE_ACTIVE)
                || hasDecision(decisions, CanonicalPath.CROSS_REPOSITORY_INTEGRATION, Decision.ENABLED)
                || hasDecision(decisions, CanonicalPath.MIGRATION, Decision.ENABLED);
    }

    private boolean hasDecision(
            Set<DecisionFact> decisions, CanonicalPath path, Decision decision) {
        return decisions.contains(new DecisionFact(path, decision));
    }

    private String scalarChoice(MappingNode parent, String field) {
        Node node = value(parent, field);
        if (!(node instanceof ScalarNode scalar)) {
            throw new InvalidNextSchema(PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA);
        }
        return requireNonBlankScalar(scalar);
    }

    private void addExactHeadRef(
            MappingNode refs,
            String field,
            CanonicalPath path,
            Set<CanonicalPath> choices) {
        Node node = value(refs, field);
        if (node == null) {
            return;
        }
        if (!isExactHeadRef(requireNonBlankScalar(node))) {
            throw shape();
        }
        choices.add(path);
    }

    private void addDecisions(
            MappingNode parent,
            String field,
            CanonicalPath path,
            Set<DecisionFact> decisions) {
        Node node = value(parent, field);
        if (node == null) {
            return;
        }
        Set<Decision> declared = new LinkedHashSet<>();
        if (node instanceof ScalarNode scalar) {
            declared.add(parseDecision(scalar));
        } else if (node instanceof SequenceNode sequence
                && !sequence.getValue().isEmpty()
                && sequence.getValue().size() <= Decision.values().length) {
            for (Node item : sequence.getValue()) {
                if (!(item instanceof ScalarNode scalar) || !declared.add(parseDecision(scalar))) {
                    throw shape();
                }
            }
        } else {
            throw shape();
        }
        for (Decision decision : declared) {
            decisions.add(new DecisionFact(path, decision));
        }
    }

    private Decision parseDecision(ScalarNode scalar) {
        try {
            return Decision.valueOf(scalar.getValue());
        } catch (IllegalArgumentException unsupported) {
            throw shape();
        }
    }

    private void requireBoundedChoice(Node node) {
        if (node instanceof ScalarNode scalar) {
            requireNonBlankScalar(scalar);
            return;
        }
        if (node instanceof SequenceNode sequence
                && !sequence.getValue().isEmpty()
                && sequence.getValue().size() <= 32) {
            Set<String> values = new HashSet<>();
            for (Node item : sequence.getValue()) {
                String value = requireNonBlankScalar(item);
                if (!values.add(value)) {
                    throw shape();
                }
            }
            return;
        }
        throw shape();
    }

    private void requireAllowedFields(MappingNode mapping, Set<String> allowed) {
        Set<String> seen = new HashSet<>();
        for (NodeTuple tuple : mapping.getValue()) {
            if (!(tuple.getKeyNode() instanceof ScalarNode key)) {
                throw shape();
            }
            if (!seen.add(key.getValue())) {
                throw new InvalidNextSchema(PolicyRejectionReason.DUPLICATE_KEY);
            }
            if (!allowed.contains(key.getValue())) {
                throw new InvalidNextSchema(PolicyRejectionReason.UNKNOWN_FIELD);
            }
        }
    }

    private void requireExactScalar(MappingNode parent, String field, String expected) {
        if (!expected.equals(requireNonBlankScalar(value(parent, field)))) {
            throw shape();
        }
    }

    private String requireNonBlankScalar(MappingNode parent, String field) {
        return requireNonBlankScalar(value(parent, field));
    }

    private String requireNonBlankScalar(Node node) {
        if (!(node instanceof ScalarNode scalar) || scalar.getValue().isBlank()) {
            throw shape();
        }
        return scalar.getValue();
    }

    private MappingNode requireMapping(MappingNode parent, String field) {
        MappingNode mapping = optionalMapping(parent, field);
        if (mapping == null) {
            throw shape();
        }
        return mapping;
    }

    private MappingNode optionalMapping(MappingNode parent, String field) {
        Node node = value(parent, field);
        if (node == null) {
            return null;
        }
        if (!(node instanceof MappingNode mapping)) {
            throw shape();
        }
        return mapping;
    }

    private static Node value(MappingNode parent, String field) {
        for (NodeTuple tuple : parent.getValue()) {
            if (tuple.getKeyNode() instanceof ScalarNode scalar
                    && scalar.getValue().equals(field)) {
                return tuple.getValueNode();
            }
        }
        return null;
    }

    private boolean isExactHeadRef(String ref) {
        if (!ref.startsWith("refs/heads/") || ref.length() > 255) {
            return false;
        }
        return isExactBranchName(ref.substring("refs/heads/".length()));
    }

    private boolean isExactBranchName(String branch) {
        return branch.matches("[A-Za-z0-9][A-Za-z0-9._/-]*")
                && !branch.contains("..")
                && !branch.contains("//")
                && !branch.contains("@{")
                && !branch.endsWith("/")
                && !branch.endsWith(".")
                && !branch.endsWith(".lock");
    }

    private static InvalidNextSchema shape() {
        return new InvalidNextSchema(PolicyRejectionReason.SCHEMA_SHAPE);
    }

    private static LifecycleSchema lifecycle(
            String field,
            CanonicalPath decisionPath,
            OperationSchema... operations) {
        return new LifecycleSchema(field, decisionPath, List.of(operations));
    }

    private static OperationSchema operation(
            String field,
            CanonicalPath decisionPath,
            ChoiceSchema... choices) {
        return new OperationSchema(field, decisionPath, List.of(choices));
    }

    private static ChoiceSchema choice(String field, CanonicalPath path) {
        return new ChoiceSchema(field, path);
    }

    private static final class InvalidNextSchema extends RuntimeException {
        private final PolicyRejectionReason reason;

        private InvalidNextSchema(PolicyRejectionReason reason) {
            this.reason = reason;
        }

        private PolicyRejectionReason reason() {
            return reason;
        }
    }

    private record ChoiceSchema(String field, CanonicalPath path) {}

    private record OperationSchema(
            String field,
            CanonicalPath decisionPath,
            List<ChoiceSchema> choices) {}

    private record LifecycleSchema(
            String field,
            CanonicalPath decisionPath,
            List<OperationSchema> operations) {}
}
