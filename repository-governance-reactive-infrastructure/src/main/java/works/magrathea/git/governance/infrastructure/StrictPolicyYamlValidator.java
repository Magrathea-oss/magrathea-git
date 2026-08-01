package works.magrathea.git.governance.infrastructure;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.api.lowlevel.Parse;
import org.snakeyaml.engine.v2.events.AliasEvent;
import org.snakeyaml.engine.v2.events.CollectionStartEvent;
import org.snakeyaml.engine.v2.events.DocumentStartEvent;
import org.snakeyaml.engine.v2.events.Event;
import org.snakeyaml.engine.v2.events.NodeEvent;
import org.snakeyaml.engine.v2.events.ScalarEvent;
import org.snakeyaml.engine.v2.exceptions.DuplicateKeyException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;
import org.snakeyaml.engine.v2.schema.JsonSchema;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.PolicyYamlValidator;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.IntegrationTarget;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportReintegration;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.rules.ExactMatcher;
import works.magrathea.git.repository.governance.domain.rules.Rule;
import works.magrathea.git.repository.governance.domain.rules.RuleEffect;

/** Strict SnakeYAML Engine parser for the deliberately small supported policy schema. */
public final class StrictPolicyYamlValidator implements PolicyYamlValidator {

    private static final String V1_API_VERSION = "magrathea.repository-governance.policy/v1";
    private static final String V1_KIND = "RepositoryPolicy";
    private static final Set<String> ROOT_FIELDS = Set.of("apiVersion", "kind", "metadata", "policy");
    private static final Set<String> METADATA_FIELDS = Set.of("name", "family", "version");
    private static final Set<String> POLICY_FIELDS = Set.of(
            "bootstrap", "pullRequestMerge", "lifecycleTransitions", "lifecycleCompletions",
            "compatibleUpgrades", "rules");
    private static final Set<String> CROSS_REPOSITORY_INTEGRATION_FIELDS = Set.of(
            "sourceRepositoryLocator", "exactSourceRef", "targetRepositoryLocator",
            "exactTargetRef", "allowedStrategy", "requiredSourceChecks", "requiredTargetChecks");
    private static final Set<String> BOOTSTRAP_FIELDS = Set.of("operation", "refs", "atomicity");
    private static final Set<String> COMPATIBLE_UPGRADE_FIELDS = Set.of(
            "sourceVersion", "sourceSemanticHash", "requiredRefs");
    private static final int MAX_COMPATIBLE_UPGRADES = 32;
    private static final int MAX_COMPATIBLE_UPGRADE_REFS = 32;
    private static final Set<String> PULL_REQUEST_MERGE_FIELDS = Set.of(
            "targetRefs", "strategies", "minimumApprovals", "requiredChecks");
    private static final Set<String> LIFECYCLE_TRANSITION_FIELDS = Set.of(
            "operation", "sourceClass", "permittedOriginRef", "targetRef", "mergeStrategy",
            "minimumApprovals", "requiredChecks", "sourceDisposition");
    private static final Set<String> LIFECYCLE_COMPLETION_FIELDS = Set.of(
            "operation", "sourceClass", "instanceMapping", "permittedOriginRef", "originAncestry",
            "minimumApprovals", "requiredChecks", "integrations", "reintegration", "tag",
            "sourceDisposition", "atomicity");
    private static final Set<String> LIFECYCLE_INTEGRATION_FIELDS = Set.of(
            "id", "targetRef", "mergeStrategy");
    private static final Set<String> LIFECYCLE_REINTEGRATION_FIELDS = Set.of(
            "integration", "selector", "fallbackTargetRef", "activeSourceClass",
            "interaction", "noReleaseTargetRef");
    private static final Set<String> LIFECYCLE_REINTEGRATION_BEHAVIOR_FIELDS = Set.of(
            "mode", "activeType", "fallbackRef", "noActiveRef");
    private static final Set<String> LIFECYCLE_INTERACTION_RULE_FIELDS = Set.of(
            "activeType", "behavior", "targetRoles", "fallbackRef");
    private static final Set<String> LIFECYCLE_TAG_FIELDS = Set.of(
            "exactPrefix", "instanceMapping", "form", "signing", "targetIntegration");
    private static final Set<String> LIFECYCLE_SOURCE_CLASS_FIELDS = Set.of("name", "refPrefix");
    private static final int MAX_LIFECYCLE_COMPLETIONS = 16;
    private static final int MAX_LIFECYCLE_CHECKS = 32;
    private static final Set<String> SUPPORT_FINISH_DECLARATION_FIELDS = Set.of(
            "operation", "sourceClass", "instanceMapping", "permittedOriginRef", "originAncestry",
            "minimumApprovals", "requiredChecks", "integration", "tag",
            "sourceDisposition", "integrationTarget", "reintegration");
    private static final Set<String> SUPPORT_FINISH_INTEGRATION_FIELDS = Set.of(
            "id", "exactTargetRef", "mergeStrategy");
    private static final Set<String> INSTANCE_MAPPING_FIELDS = Set.of("prefix", "pattern");
    private static final int MAX_SUPPORT_FINISH_DECLARATIONS = 16;
    private static final Set<String> RULE_FIELDS = Set.of("effect", "matcher");
    private static final Set<String> MATCHER_FIELDS = Set.of("branch", "path");
    private static final Set<String> EXECUTABLE_FIELDS = Set.of("script", "expression", "hook");
    private static final Set<String> EXTERNAL_ACCESS_FIELDS = Set.of(
            "file", "filesystem", "network", "socket", "url", "uri");
    private static final Set<String> UNBOUNDED_MATCHER_FIELDS = Set.of(
            "regex", "regexp", "glob", "wildcard", "recursive", "unbounded");
    private static final Set<String> STANDARD_TAGS = Set.of(
            Tag.MAP.getValue(), Tag.SEQ.getValue(), Tag.STR.getValue(), Tag.INT.getValue(),
            Tag.FLOAT.getValue(), Tag.BOOL.getValue(), Tag.NULL.getValue());

    private static final Scheduler YAML_SCHEDULER =
            Schedulers.newBoundedElastic(2, 64, "governance-yaml");

    private final StrictNextSchemaYamlParser nextSchemaParser = new StrictNextSchemaYamlParser();

    private final LoadSettings settings = LoadSettings.builder()
            .setLabel("policy candidate")
            .setSchema(new JsonSchema())
            .setAllowDuplicateKeys(false)
            .setAllowRecursiveKeys(false)
            .setAllowNonScalarKeys(false)
            .setMaxAliasesForCollections(0)
            .setCodePointLimit(1_000_000)
            .build();

    @Override
    public Mono<PolicyYamlValidation> validate(String yaml) {
        return Mono.fromCallable(() -> validateSynchronously(yaml)).subscribeOn(YAML_SCHEDULER);
    }

    private PolicyYamlValidation validateSynchronously(String yaml) {
        try {
            PolicyRejectionReason eventRejection = inspectEvents(yaml);
            if (eventRejection != null) {
                return rejected(eventRejection);
            }
            Node root = new Compose(settings).composeString(yaml).orElse(null);
            if (root == null) {
                return rejected(PolicyRejectionReason.SCHEMA_SHAPE);
            }
            PolicyRejectionReason vocabularyRejection = inspectClosedVocabulary(root);
            if (vocabularyRejection != null) {
                return rejected(vocabularyRejection);
            }
            if (!(root instanceof MappingNode mapping)) {
                return rejected(PolicyRejectionReason.SCHEMA_SHAPE);
            }
            String apiVersion = scalar(mapping, "apiVersion");
            if (StrictNextSchemaYamlParser.API_VERSION.equals(apiVersion)) {
                return nextSchemaParser.validate(yaml, mapping);
            }
            if (!V1_API_VERSION.equals(apiVersion)
                    || !V1_KIND.equals(scalar(mapping, "kind"))) {
                return rejected(PolicyRejectionReason.SCHEMA_SHAPE);
            }
            PolicyRejectionReason schemaRejection = inspectSchema(mapping);
            if (schemaRejection != null) {
                return rejected(schemaRejection);
            }
            ValidatedPolicyProfile profile = normalize(yaml, mapping);
            if (profile == null) {
                return rejected(PolicyRejectionReason.SCHEMA_SHAPE);
            }
            return new PolicyYamlValidation.Passed(profile);
        } catch (DuplicateKeyException duplicate) {
            return rejected(PolicyRejectionReason.DUPLICATE_KEY);
        } catch (RuntimeException malformed) {
            return rejected(PolicyRejectionReason.MALFORMED_YAML);
        }
    }

    private PolicyRejectionReason inspectEvents(String yaml) {
        int documents = 0;
        for (Event event : new Parse(settings).parseString(yaml)) {
            if (event instanceof DocumentStartEvent) {
                documents++;
            }
            if (event instanceof AliasEvent
                    || event instanceof NodeEvent nodeEvent && nodeEvent.getAnchor().isPresent()) {
                return PolicyRejectionReason.YAML_REFERENCE;
            }
            String explicitTag = switch (event) {
                case ScalarEvent scalar -> scalar.getTag().orElse(null);
                case CollectionStartEvent collection -> collection.getTag().orElse(null);
                default -> null;
            };
            if (explicitTag != null && !STANDARD_TAGS.contains(explicitTag)) {
                return PolicyRejectionReason.CUSTOM_TAG;
            }
        }
        return documents == 1 ? null : PolicyRejectionReason.MULTIPLE_DOCUMENTS;
    }

    private PolicyRejectionReason inspectClosedVocabulary(Node node) {
        if (node instanceof MappingNode mapping) {
            for (NodeTuple tuple : mapping.getValue()) {
                if (!(tuple.getKeyNode() instanceof ScalarNode key)) {
                    return PolicyRejectionReason.SCHEMA_SHAPE;
                }
                String normalized = key.getValue().toLowerCase(java.util.Locale.ROOT);
                if (normalized.equals("<<")) {
                    return PolicyRejectionReason.YAML_REFERENCE;
                }
                if (EXECUTABLE_FIELDS.contains(normalized)) {
                    return PolicyRejectionReason.EXECUTABLE_CONSTRUCT;
                }
                if (EXTERNAL_ACCESS_FIELDS.contains(normalized)) {
                    return PolicyRejectionReason.EXTERNAL_ACCESS;
                }
                if (UNBOUNDED_MATCHER_FIELDS.contains(normalized)) {
                    return PolicyRejectionReason.UNBOUNDED_MATCHER;
                }
                PolicyRejectionReason nested = inspectClosedVocabulary(tuple.getValueNode());
                if (nested != null) {
                    return nested;
                }
            }
        } else if (node instanceof SequenceNode sequence) {
            for (Node item : sequence.getValue()) {
                PolicyRejectionReason nested = inspectClosedVocabulary(item);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectSchema(Node root) {
        if (!(root instanceof MappingNode mapping)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(mapping, ROOT_FIELDS);
        if (fields != null) {
            return fields;
        }
        var rootMap = mapping.getValue();
        for (NodeTuple tuple : rootMap) {
            String key = ((ScalarNode) tuple.getKeyNode()).getValue();
            PolicyRejectionReason nested = switch (key) {
                case "apiVersion", "kind" -> requireScalar(tuple.getValueNode());
                case "metadata" -> inspectMapping(tuple.getValueNode(), METADATA_FIELDS, false);
                case "policy" -> inspectPolicy(tuple.getValueNode());
                default -> PolicyRejectionReason.UNKNOWN_FIELD;
            };
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectPolicy(Node node) {
        if (!(node instanceof MappingNode policy)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(policy, POLICY_FIELDS);
        if (fields != null) {
            return fields;
        }
        for (NodeTuple tuple : policy.getValue()) {
            String field = ((ScalarNode) tuple.getKeyNode()).getValue();
            if (field.equals("bootstrap")) {
                PolicyRejectionReason result = inspectBootstrap(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("pullRequestMerge")) {
                PolicyRejectionReason result = inspectPullRequestMerge(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("lifecycleTransitions")) {
                PolicyRejectionReason result = inspectLifecycleTransitions(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("lifecycleCompletions")) {
                PolicyRejectionReason result = inspectLifecycleCompletions(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("compatibleUpgrades")) {
                PolicyRejectionReason result = inspectCompatibleUpgrades(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("supportFinishDeclarations")) {
                PolicyRejectionReason result = inspectSupportFinishDeclarations(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("crossRepositoryIntegrations")) {
                PolicyRejectionReason result = inspectCrossRepositoryIntegrations(tuple.getValueNode());
                if (result != null) {
                    return result;
                }
            } else if (field.equals("rules")) {
                if (!(tuple.getValueNode() instanceof SequenceNode rules)) {
                    return PolicyRejectionReason.SCHEMA_SHAPE;
                }
                for (Node rule : rules.getValue()) {
                    PolicyRejectionReason result = inspectRule(rule);
                    if (result != null) {
                        return result;
                    }
                }
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectBootstrap(Node node) {
        if (!(node instanceof MappingNode bootstrap)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(bootstrap, BOOTSTRAP_FIELDS);
        if (fields != null) {
            return fields;
        }
        Node refs = value(bootstrap, "refs");
        if (!(refs instanceof SequenceNode sequence) || sequence.getValue().isEmpty()) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        if (requireScalar(value(bootstrap, "operation")) != null
                || requireScalar(value(bootstrap, "atomicity")) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node ref : sequence.getValue()) {
            if (requireScalar(ref) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectPullRequestMerge(Node node) {
        if (!(node instanceof MappingNode merge)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(merge, PULL_REQUEST_MERGE_FIELDS);
        if (fields != null) {
            return fields;
        }
        if (requireScalar(value(merge, "minimumApprovals")) != null
                || inspectScalarSequence(value(merge, "targetRefs"), false) != null
                || inspectScalarSequence(value(merge, "strategies"), false) != null
                || inspectScalarSequence(value(merge, "requiredChecks"), true) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        return null;
    }

    private PolicyRejectionReason inspectLifecycleTransitions(Node node) {
        if (!(node instanceof SequenceNode transitions) || transitions.getValue().isEmpty()) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node transitionNode : transitions.getValue()) {
            if (!(transitionNode instanceof MappingNode transition)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            PolicyRejectionReason fields = rejectUnknown(transition, LIFECYCLE_TRANSITION_FIELDS);
            if (fields != null
                    || inspectMapping(value(transition, "sourceClass"), LIFECYCLE_SOURCE_CLASS_FIELDS, true) != null
                    || requireScalar(value(transition, "operation")) != null
                    || requireScalar(value(transition, "permittedOriginRef")) != null
                    || requireScalar(value(transition, "targetRef")) != null
                    || requireScalar(value(transition, "mergeStrategy")) != null
                    || requireScalar(value(transition, "minimumApprovals")) != null
                    || inspectScalarSequence(value(transition, "requiredChecks"), true) != null
                    || requireScalar(value(transition, "sourceDisposition")) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectLifecycleCompletions(Node node) {
        if (!(node instanceof SequenceNode completions)
                || completions.getValue().isEmpty()
                || completions.getValue().size() > MAX_LIFECYCLE_COMPLETIONS) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node completionNode : completions.getValue()) {
            if (!(completionNode instanceof MappingNode completion)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            PolicyRejectionReason fields = rejectUnknown(completion, LIFECYCLE_COMPLETION_FIELDS);
            if (fields != null) {
                return fields;
            }
            Node checks = value(completion, "requiredChecks");
            Node integrations = value(completion, "integrations");
            Node reintegration = value(completion, "reintegration");
            PolicyRejectionReason reintegrationRejection = reintegration == null
                    ? null
                    : inspectLifecycleReintegration(reintegration);
            if (reintegrationRejection != null) {
                return reintegrationRejection;
            }
            if (inspectMapping(value(completion, "sourceClass"), LIFECYCLE_SOURCE_CLASS_FIELDS, true) != null
                    || requireScalar(value(completion, "operation")) != null
                    || requireScalar(value(completion, "instanceMapping")) != null
                    || requireScalar(value(completion, "permittedOriginRef")) != null
                    || requireScalar(value(completion, "originAncestry")) != null
                    || requireScalar(value(completion, "minimumApprovals")) != null
                    || inspectScalarSequence(checks, true) != null
                    || ((SequenceNode) checks).getValue().size() > MAX_LIFECYCLE_CHECKS
                    || inspectLifecycleIntegrations(integrations) != null
                    || inspectMapping(value(completion, "tag"), LIFECYCLE_TAG_FIELDS, true) != null
                    || requireScalar(value(completion, "sourceDisposition")) != null
                    || requireScalar(value(completion, "atomicity")) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectLifecycleIntegrations(Node node) {
        if (!(node instanceof SequenceNode integrations) || integrations.getValue().size() != 2) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node integration : integrations.getValue()) {
            if (inspectMapping(integration, LIFECYCLE_INTEGRATION_FIELDS, true) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectLifecycleReintegration(Node node) {
        if (!(node instanceof MappingNode reintegration)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(reintegration, LIFECYCLE_REINTEGRATION_FIELDS);
        if (fields != null) return fields;
        if (requireScalar(value(reintegration, "integration")) != null
                || requireScalar(value(reintegration, "selector")) != null
                || requireScalar(value(reintegration, "fallbackTargetRef")) != null
                || inspectMapping(value(reintegration, "activeSourceClass"),
                        LIFECYCLE_SOURCE_CLASS_FIELDS, true) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        Node interactionNode = value(reintegration, "interaction");
        Node noReleaseNode = value(reintegration, "noReleaseTargetRef");
        if ((interactionNode == null) != (noReleaseNode == null)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        if (interactionNode != null && requireScalar(interactionNode) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        if (noReleaseNode != null && requireScalar(noReleaseNode) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        return null;
    }

    private PolicyRejectionReason inspectLifecycleInteractionRule(Node node) {
        if (!(node instanceof MappingNode rule)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(rule, LIFECYCLE_INTERACTION_RULE_FIELDS);
        if (fields != null) return fields;
        if (requireScalar(value(rule, "activeType")) != null
                || requireScalar(value(rule, "behavior")) != null
                || inspectScalarSequence(value(rule, "targetRoles"), false) != null
                || requireScalar(value(rule, "fallbackRef")) != null) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        return null;
    }

    private PolicyRejectionReason inspectCompatibleUpgrades(Node node) {
        if (!(node instanceof SequenceNode upgrades)
                || upgrades.getValue().isEmpty()
                || upgrades.getValue().size() > MAX_COMPATIBLE_UPGRADES) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node upgradeNode : upgrades.getValue()) {
            if (!(upgradeNode instanceof MappingNode upgrade)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            PolicyRejectionReason fields = rejectUnknown(upgrade, COMPATIBLE_UPGRADE_FIELDS);
            Node requiredRefs = value(upgrade, "requiredRefs");
            if (fields != null
                    || requireScalar(value(upgrade, "sourceVersion")) != null
                    || requireScalar(value(upgrade, "sourceSemanticHash")) != null
                    || inspectScalarSequence(requiredRefs, false) != null
                    || ((SequenceNode) requiredRefs).getValue().size() > MAX_COMPATIBLE_UPGRADE_REFS) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectSupportFinishDeclarations(Node node) {
        if (!(node instanceof SequenceNode declarations)
                || declarations.getValue().isEmpty()
                || declarations.getValue().size() > MAX_SUPPORT_FINISH_DECLARATIONS) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node declNode : declarations.getValue()) {
            if (!(declNode instanceof MappingNode decl)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            PolicyRejectionReason fields = rejectUnknown(decl, SUPPORT_FINISH_DECLARATION_FIELDS);
            Node checks = value(decl, "requiredChecks");
            Node integration = value(decl, "integration");
            Node tag = value(decl, "tag");
            Node instanceMapping = value(decl, "instanceMapping");
            if (fields != null
                    || inspectMapping(value(decl, "sourceClass"), LIFECYCLE_SOURCE_CLASS_FIELDS, true) != null
                    || requireScalar(value(decl, "operation")) != null
                    || inspectMapping(instanceMapping, INSTANCE_MAPPING_FIELDS, true) != null
                    || requireScalar(value(decl, "permittedOriginRef")) != null
                    || requireScalar(value(decl, "originAncestry")) != null
                    || requireScalar(value(decl, "minimumApprovals")) != null
                    || inspectScalarSequence(checks, true) != null
                    || integration != null && inspectSupportFinishIntegration(integration) != null
                    || tag != null && inspectSupportFinishTag(tag) != null
                    || requireScalar(value(decl, "sourceDisposition")) != null
                    || requireScalar(value(decl, "integrationTarget")) != null
                    || requireScalar(value(decl, "reintegration")) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectSupportFinishIntegration(Node node) {
        if (!(node instanceof MappingNode integration)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(integration, SUPPORT_FINISH_INTEGRATION_FIELDS);
        return fields != null
                || requireScalar(value(integration, "id")) != null
                || requireScalar(value(integration, "exactTargetRef")) != null
                || requireScalar(value(integration, "mergeStrategy")) != null
                ? PolicyRejectionReason.SCHEMA_SHAPE : null;
    }

    private PolicyRejectionReason inspectSupportFinishTag(Node node) {
        if (!(node instanceof MappingNode tag)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(tag, LIFECYCLE_TAG_FIELDS);
        if (fields != null) {
            return fields;
        }
        for (NodeTuple tuple : tag.getValue()) {
            String key = ((ScalarNode) tuple.getKeyNode()).getValue();
            Node value = tuple.getValueNode();
            if ("instanceMapping".equals(key)) {
                PolicyRejectionReason result = inspectMapping(value, INSTANCE_MAPPING_FIELDS, true);
                if (result != null) {
                    return result;
                }
            } else {
                PolicyRejectionReason result = requireScalar(value);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectCrossRepositoryIntegrations(Node node) {
        if (!(node instanceof SequenceNode integrations)
                || integrations.getValue().isEmpty()
                || integrations.getValue().size() > 1) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node integrationNode : integrations.getValue()) {
            if (!(integrationNode instanceof MappingNode integration)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            PolicyRejectionReason fields = rejectUnknown(integration, CROSS_REPOSITORY_INTEGRATION_FIELDS);
            if (fields != null
                    || requireScalar(value(integration, "sourceRepositoryLocator")) != null
                    || requireScalar(value(integration, "exactSourceRef")) != null
                    || requireScalar(value(integration, "targetRepositoryLocator")) != null
                    || requireScalar(value(integration, "exactTargetRef")) != null
                    || requireScalar(value(integration, "allowedStrategy")) != null
                    || inspectScalarSequence(value(integration, "requiredSourceChecks"), false) != null
                    || inspectScalarSequence(value(integration, "requiredTargetChecks"), false) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectScalarSequence(Node node, boolean allowEmpty) {
        if (!(node instanceof SequenceNode sequence) || !allowEmpty && sequence.getValue().isEmpty()) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        for (Node item : sequence.getValue()) {
            if (requireScalar(item) != null) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectRule(Node node) {
        if (!(node instanceof MappingNode rule)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(rule, RULE_FIELDS);
        if (fields != null) {
            return fields;
        }
        for (NodeTuple tuple : rule.getValue()) {
            String key = ((ScalarNode) tuple.getKeyNode()).getValue();
            PolicyRejectionReason result = key.equals("effect")
                    ? requireScalar(tuple.getValueNode())
                    : inspectMatcher(tuple.getValueNode());
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private ValidatedPolicyProfile normalize(String yaml, MappingNode root) {
        String apiVersion = scalar(root, "apiVersion");
        String kind = scalar(root, "kind");
        MappingNode metadata = mapping(root, "metadata");
        MappingNode policy = mapping(root, "policy");
        if (apiVersion == null || kind == null || metadata == null || policy == null) {
            return null;
        }
        String family = scalar(metadata, "family");
        String version = scalar(metadata, "version");
        Node rulesNode = value(policy, "rules");
        if (family == null || family.isBlank() || version == null || version.isBlank()
                || !(rulesNode instanceof SequenceNode rules)) {
            return null;
        }
        List<Rule> domainRules = new ArrayList<>();
        for (Node ruleNode : rules.getValue()) {
            if (!(ruleNode instanceof MappingNode rule)) {
                return null;
            }
            String effect = scalar(rule, "effect");
            Node matcher = value(rule, "matcher");
            String branch = matcher instanceof ScalarNode shorthand
                    ? shorthand.getValue()
                    : matcher instanceof MappingNode expanded ? scalar(expanded, "branch") : null;
            String path = matcher instanceof MappingNode expanded ? scalar(expanded, "path") : null;
            if (effect == null || branch == null) {
                return null;
            }
            RuleEffect ruleEffect;
            try {
                ruleEffect = RuleEffect.valueOf(effect.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unsupported) {
                return null;
            }
            domainRules.add(new Rule(new ExactMatcher(branch, Optional.ofNullable(path)), ruleEffect));
        }
        MappingNode bootstrapNode = mapping(policy, "bootstrap");
        MappingNode mergeNode = mapping(policy, "pullRequestMerge");
        Node lifecycleNode = value(policy, "lifecycleTransitions");
        Node lifecycleCompletionsNode = value(policy, "lifecycleCompletions");
        Node compatibleUpgradesNode = value(policy, "compatibleUpgrades");
        Node supportFinishDeclarationsNode = value(policy, "supportFinishDeclarations");
        Node crossRepositoryIntegrationsNode = value(policy, "crossRepositoryIntegrations");
        try {
            BootstrapDeclaration bootstrap = normalizeBootstrap(bootstrapNode);
            PullRequestMergeDeclaration merge = normalizePullRequestMerge(mergeNode);
            List<LifecycleTransitionDeclaration> lifecycleTransitions =
                    normalizeLifecycleTransitions(lifecycleNode);
            List<LifecycleCompletionDeclaration> lifecycleCompletions =
                    normalizeLifecycleCompletions(lifecycleCompletionsNode);
            List<CompatibleUpgradeDeclaration> compatibleUpgrades =
                    normalizeCompatibleUpgrades(compatibleUpgradesNode);
            List<SupportFinishDeclaration> supportFinishDeclarations =
                    normalizeSupportFinishDeclarations(supportFinishDeclarationsNode);
            Optional<CrossRepositoryIntegrationDeclaration> crossIntegration =
                    normalizeCrossRepositoryIntegrations(crossRepositoryIntegrationsNode);
            CompiledPolicy compiledPolicy;
            if (crossIntegration.isPresent()) {
                compiledPolicy = CompiledPolicy.withCrossRepositoryIntegrationDeclaration(
                        domainRules, crossIntegration.orElseThrow());
            } else {
                compiledPolicy = new CompiledPolicy(
                        domainRules,
                        Optional.ofNullable(bootstrap),
                        Optional.ofNullable(merge),
                        lifecycleTransitions,
                        compatibleUpgrades,
                        lifecycleCompletions,
                        supportFinishDeclarations);
            }
            return new ValidatedPolicyProfile(
                    yaml,
                    family,
                    version,
                    CompiledPolicyPersistenceFields.encode(family, apiVersion, kind, compiledPolicy),
                    compiledPolicy);
        } catch (IllegalArgumentException unsupported) {
            return null;
        }
    }

    private BootstrapDeclaration normalizeBootstrap(MappingNode bootstrap) {
        if (bootstrap == null) {
            return null;
        }
        String operation = scalar(bootstrap, "operation");
        String atomicity = scalar(bootstrap, "atomicity");
        List<String> refs = scalarList(bootstrap, "refs");
        if (operation == null || atomicity == null || refs == null) {
            throw new IllegalArgumentException("Incomplete bootstrap declaration");
        }
        return new BootstrapDeclaration(
                BootstrapOperation.valueOf(operation.toUpperCase(Locale.ROOT)),
                refs,
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement
                        .valueOf(atomicity.toUpperCase(Locale.ROOT)));
    }

    private PullRequestMergeDeclaration normalizePullRequestMerge(MappingNode merge) {
        if (merge == null) {
            return null;
        }
        List<String> targets = scalarList(merge, "targetRefs");
        List<String> strategyNames = scalarList(merge, "strategies");
        String minimumApprovals = scalar(merge, "minimumApprovals");
        List<String> checks = scalarList(merge, "requiredChecks");
        if (targets == null || strategyNames == null || minimumApprovals == null || checks == null) {
            throw new IllegalArgumentException("Incomplete pull-request merge declaration");
        }
        List<MergeStrategy> strategies = strategyNames.stream()
                .map(strategy -> MergeStrategy.valueOf(strategy.toUpperCase(Locale.ROOT)))
                .toList();
        return new PullRequestMergeDeclaration(
                targets, strategies, Integer.parseInt(minimumApprovals), checks);
    }

    private List<LifecycleTransitionDeclaration> normalizeLifecycleTransitions(Node node) {
        if (node == null) {
            return List.of();
        }
        if (!(node instanceof SequenceNode transitions)) {
            throw new IllegalArgumentException("Invalid lifecycle transition declarations");
        }
        List<LifecycleTransitionDeclaration> declarations = new ArrayList<>();
        for (Node transitionNode : transitions.getValue()) {
            if (!(transitionNode instanceof MappingNode transition)) {
                throw new IllegalArgumentException("Invalid lifecycle transition declaration");
            }
            MappingNode sourceClass = mapping(transition, "sourceClass");
            List<String> checks = scalarList(transition, "requiredChecks");
            if (sourceClass == null || checks == null) {
                throw new IllegalArgumentException("Incomplete lifecycle transition declaration");
            }
            declarations.add(new LifecycleTransitionDeclaration(
                    new LifecycleOperation(scalar(transition, "operation")),
                    new LifecycleSourceClass(
                            scalar(sourceClass, "name"), scalar(sourceClass, "refPrefix")),
                    scalar(transition, "permittedOriginRef"),
                    scalar(transition, "targetRef"),
                    MergeStrategy.valueOf(scalar(transition, "mergeStrategy").toUpperCase(Locale.ROOT)),
                    Integer.parseInt(scalar(transition, "minimumApprovals")),
                    checks,
                    SourceDisposition.valueOf(
                            scalar(transition, "sourceDisposition").toUpperCase(Locale.ROOT))));
        }
        return List.copyOf(declarations);
    }

    private List<LifecycleCompletionDeclaration> normalizeLifecycleCompletions(Node node) {
        if (node == null) {
            return List.of();
        }
        if (!(node instanceof SequenceNode completions)) {
            throw new IllegalArgumentException("Invalid lifecycle completion declarations");
        }
        List<LifecycleCompletionDeclaration> declarations = new ArrayList<>();
        for (Node completionNode : completions.getValue()) {
            if (!(completionNode instanceof MappingNode completion)) {
                throw new IllegalArgumentException("Invalid lifecycle completion declaration");
            }
            MappingNode sourceClass = mapping(completion, "sourceClass");
            MappingNode tag = mapping(completion, "tag");
            List<String> checks = scalarList(completion, "requiredChecks");
            Node integrationsNode = value(completion, "integrations");
            if (sourceClass == null || tag == null || checks == null
                    || !(integrationsNode instanceof SequenceNode integrations)) {
                throw new IllegalArgumentException("Incomplete lifecycle completion declaration");
            }
            List<LifecycleIntegrationDeclaration> integrationDeclarations = new ArrayList<>();
            for (Node integrationNode : integrations.getValue()) {
                MappingNode integration = (MappingNode) integrationNode;
                integrationDeclarations.add(new LifecycleIntegrationDeclaration(
                        new LifecycleIntegrationId(scalar(integration, "id")),
                        scalar(integration, "targetRef"),
                        MergeStrategy.valueOf(scalar(integration, "mergeStrategy").toUpperCase(Locale.ROOT))));
            }
            MappingNode reintegration = mapping(completion, "reintegration");
            Optional<LifecycleReintegrationDeclaration> reintegrationDeclaration = reintegration == null
                    ? Optional.empty()
                    : Optional.of(createReintegration(reintegration));
            LifecycleInstanceMapping mapping = LifecycleInstanceMapping.valueOf(
                    scalar(completion, "instanceMapping").toUpperCase(Locale.ROOT));
            declarations.add(new LifecycleCompletionDeclaration(
                    new LifecycleOperation(scalar(completion, "operation")),
                    new LifecycleSourceClass(
                            scalar(sourceClass, "name"), scalar(sourceClass, "refPrefix")),
                    mapping,
                    scalar(completion, "permittedOriginRef"),
                    LifecycleOriginAncestry.valueOf(
                            scalar(completion, "originAncestry").toUpperCase(Locale.ROOT)),
                    Integer.parseInt(scalar(completion, "minimumApprovals")),
                    checks,
                    integrationDeclarations,
                    new LifecycleTagDeclaration(
                            scalar(tag, "exactPrefix"),
                            LifecycleInstanceMapping.valueOf(
                                    scalar(tag, "instanceMapping").toUpperCase(Locale.ROOT)),
                            LifecycleTagForm.valueOf(scalar(tag, "form").toUpperCase(Locale.ROOT)),
                            LifecycleTagSigning.valueOf(
                                    scalar(tag, "signing").toUpperCase(Locale.ROOT)),
                            new LifecycleIntegrationId(scalar(tag, "targetIntegration"))),
                    SourceDisposition.valueOf(
                            scalar(completion, "sourceDisposition").toUpperCase(Locale.ROOT)),
                    AtomicityRequirement.valueOf(
                            scalar(completion, "atomicity").toUpperCase(Locale.ROOT)),
                    reintegrationDeclaration));
        }
        return List.copyOf(declarations);
    }

    private List<SupportFinishDeclaration> normalizeSupportFinishDeclarations(Node node) {
        if (node == null) {
            return List.of();
        }
        if (!(node instanceof SequenceNode declarations)) {
            throw new IllegalArgumentException("Invalid support finish declarations");
        }
        List<SupportFinishDeclaration> result = new ArrayList<>();
        for (Node declNode : declarations.getValue()) {
            if (!(declNode instanceof MappingNode decl)) {
                throw new IllegalArgumentException("Invalid support finish declaration");
            }
            MappingNode sourceClass = mapping(decl, "sourceClass");
            MappingNode tag = mapping(decl, "tag");
            MappingNode integration = mapping(decl, "integration");
            List<String> checks = scalarList(decl, "requiredChecks");
            if (sourceClass == null || tag == null || integration == null || checks == null) {
                throw new IllegalArgumentException("Incomplete support finish declaration");
            }
            // instanceMapping in the YAML is a mapping (prefix + pattern); the domain enum
            // has a single value EXACT_SINGLE_SEGMENT_SUFFIX. We accept the mapping presence
            // and use the only available enum value.
            Node instanceMappingNode = value(decl, "instanceMapping");
            if (!(instanceMappingNode instanceof MappingNode)) {
                throw new IllegalArgumentException(
                        "instanceMapping must be a mapping in support finish declarations");
            }
            // tag.instanceMapping is also a mapping; same handling.
            Node tagInstanceMappingNode = value(tag, "instanceMapping");
            if (!(tagInstanceMappingNode instanceof MappingNode)) {
                throw new IllegalArgumentException(
                        "tag.instanceMapping must be a mapping in support finish declarations");
            }
            result.add(new SupportFinishDeclaration(
                    new LifecycleOperation(scalar(decl, "operation")),
                    new LifecycleSourceClass(
                            scalar(sourceClass, "name"), scalar(sourceClass, "refPrefix")),
                    LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                    scalar(decl, "permittedOriginRef"),
                    LifecycleOriginAncestry.valueOf(
                            scalar(decl, "originAncestry").toUpperCase(Locale.ROOT)),
                    Integer.parseInt(scalar(decl, "minimumApprovals")),
                    checks,
                    new LifecycleIntegrationDeclaration(
                            new LifecycleIntegrationId(scalar(integration, "id")),
                            scalar(integration, "exactTargetRef"),
                            MergeStrategy.valueOf(
                                    scalar(integration, "mergeStrategy").toUpperCase(Locale.ROOT))),
                    new LifecycleTagDeclaration(
                            scalar(tag, "exactPrefix"),
                            LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                            LifecycleTagForm.valueOf(scalar(tag, "form").toUpperCase(Locale.ROOT)),
                            LifecycleTagSigning.valueOf(
                                    scalar(tag, "signing").toUpperCase(Locale.ROOT)),
                            new LifecycleIntegrationId(scalar(tag, "targetIntegration"))),
                    SourceDisposition.valueOf(
                            scalar(decl, "sourceDisposition").toUpperCase(Locale.ROOT)),
                    IntegrationTarget.valueOf(
                            scalar(decl, "integrationTarget").toUpperCase(Locale.ROOT)),
                    SupportReintegration.valueOf(
                            scalar(decl, "reintegration").toUpperCase(Locale.ROOT))));
        }
        return List.copyOf(result);
    }

    private List<CompatibleUpgradeDeclaration> normalizeCompatibleUpgrades(Node node) {
        if (node == null) {
            return List.of();
        }
        if (!(node instanceof SequenceNode upgrades)) {
            throw new IllegalArgumentException("Invalid compatible-upgrade declarations");
        }
        List<CompatibleUpgradeDeclaration> declarations = new ArrayList<>();
        for (Node upgradeNode : upgrades.getValue()) {
            if (!(upgradeNode instanceof MappingNode upgrade)) {
                throw new IllegalArgumentException("Invalid compatible-upgrade declaration");
            }
            String sourceVersion = scalar(upgrade, "sourceVersion");
            String sourceHash = scalar(upgrade, "sourceSemanticHash");
            List<String> refs = scalarList(upgrade, "requiredRefs");
            if (!isExactVersion(sourceVersion) || sourceHash == null || sourceHash.isBlank()
                    || refs == null || refs.isEmpty() || refs.stream().anyMatch(ref -> !isExactHeadRef(ref))) {
                throw new IllegalArgumentException("Compatible upgrades require exact source facts and head refs");
            }
            declarations.add(new CompatibleUpgradeDeclaration(
                    sourceVersion,
                    sourceHash,
                    refs.stream().map(RequiredRef::new).toList()));
        }
        return List.copyOf(declarations);
    }

    private boolean isExactVersion(String version) {
        return version != null
                && version.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
                && !version.equalsIgnoreCase("latest");
    }

    private boolean isExactHeadRef(String ref) {
        if (ref == null || !ref.startsWith("refs/heads/") || ref.length() > 255) {
            return false;
        }
        String suffix = ref.substring("refs/heads/".length());
        return suffix.matches("[A-Za-z0-9][A-Za-z0-9._/-]*")
                && !suffix.contains("..")
                && !suffix.contains("//")
                && !suffix.contains("@{")
                && !suffix.endsWith("/")
                && !suffix.endsWith(".")
                && !suffix.endsWith(".lock");
    }

    private List<String> scalarList(MappingNode parent, String field) {
        Node node = value(parent, field);
        if (!(node instanceof SequenceNode sequence)) {
            return null;
        }
        List<String> values = new ArrayList<>();
        for (Node item : sequence.getValue()) {
            if (!(item instanceof ScalarNode scalar)) {
                return null;
            }
            values.add(scalar.getValue());
        }
        return values;
    }

    private MappingNode mapping(MappingNode parent, String field) {
        Node node = value(parent, field);
        return node instanceof MappingNode mapping ? mapping : null;
    }

    private String scalar(MappingNode parent, String field) {
        Node node = value(parent, field);
        return node instanceof ScalarNode scalar ? scalar.getValue() : null;
    }

    private Node value(MappingNode parent, String field) {
        for (NodeTuple tuple : parent.getValue()) {
            if (((ScalarNode) tuple.getKeyNode()).getValue().equals(field)) {
                return tuple.getValueNode();
            }
        }
        return null;
    }

    private PolicyRejectionReason inspectMatcher(Node node) {
        if (node instanceof ScalarNode) {
            return null;
        }
        return inspectMapping(node, MATCHER_FIELDS, true);
    }

    private PolicyRejectionReason inspectMapping(Node node, Set<String> allowedFields, boolean scalarValues) {
        if (!(node instanceof MappingNode mapping)) {
            return PolicyRejectionReason.SCHEMA_SHAPE;
        }
        PolicyRejectionReason fields = rejectUnknown(mapping, allowedFields);
        if (fields != null || !scalarValues) {
            return fields;
        }
        for (NodeTuple tuple : mapping.getValue()) {
            PolicyRejectionReason result = requireScalar(tuple.getValueNode());
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private PolicyRejectionReason rejectUnknown(MappingNode mapping, Set<String> allowedFields) {
        Set<String> seen = new HashSet<>();
        for (NodeTuple tuple : mapping.getValue()) {
            if (!(tuple.getKeyNode() instanceof ScalarNode key)) {
                return PolicyRejectionReason.SCHEMA_SHAPE;
            }
            String field = key.getValue();
            if (!seen.add(field)) {
                return PolicyRejectionReason.DUPLICATE_KEY;
            }
            if (!allowedFields.contains(field)) {
                return PolicyRejectionReason.UNKNOWN_FIELD;
            }
        }
        return null;
    }

    private PolicyRejectionReason requireScalar(Node node) {
        return node instanceof ScalarNode ? null : PolicyRejectionReason.SCHEMA_SHAPE;
    }

    private LifecycleReintegrationDeclaration createReintegration(MappingNode reintegration) {
        String selector = scalar(reintegration, "selector");
        if (!"ACTIVE_RELEASE_ELSE_DEVELOP".equals(selector.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Unsupported frozen v1 reintegration selector");
        }
        String fallbackTargetRef = scalar(reintegration, "fallbackTargetRef");
        MappingNode activeSourceClass = mapping(reintegration, "activeSourceClass");
        String activeType = scalar(activeSourceClass, "name");
        String interaction = scalar(reintegration, "interaction");
        String noReleaseTargetRef = scalar(reintegration, "noReleaseTargetRef");
        String noActiveRef = noReleaseTargetRef == null
                ? fallbackTargetRef
                : noReleaseTargetRef;
        Optional<LifecycleInteractionRule> interactionRule = interaction == null
                ? Optional.empty()
                : Optional.of(legacyInteractionRule(
                        interaction, activeType, fallbackTargetRef));
        return new LifecycleReintegrationDeclaration(
                new LifecycleIntegrationId(scalar(reintegration, "integration")),
                new ReintegrationBehavior(
                        ReintegrationMode.WHEN_ACTIVE, activeType, fallbackTargetRef, noActiveRef),
                fallbackTargetRef,
                new LifecycleSourceClass(
                        activeType, scalar(activeSourceClass, "refPrefix")),
                interactionRule);
    }

    private LifecycleInteractionRule legacyInteractionRule(
            String interaction,
            String activeType,
            String fallbackTargetRef) {
        InteractionBehavior behavior;
        List<String> targetRoles;
        switch (interaction.toUpperCase(Locale.ROOT)) {
            case "BLOCK_WHILE_RELEASE_ACTIVE" -> {
                behavior = InteractionBehavior.BLOCK;
                targetRoles = List.of();
            }
            case "REINTEGRATE_ACTIVE_RELEASE" -> {
                behavior = InteractionBehavior.REINTEGRATE;
                targetRoles = List.of("production", "active-release");
            }
            case "REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP" -> {
                behavior = InteractionBehavior.REINTEGRATE;
                targetRoles = List.of("production", "active-release", "development");
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported frozen v1 reintegration interaction");
        }
        return new LifecycleInteractionRule(
                activeType, behavior, targetRoles, fallbackTargetRef);
    }

    private Optional<CrossRepositoryIntegrationDeclaration> normalizeCrossRepositoryIntegrations(Node node) {
        if (node == null) {
            return Optional.empty();
        }
        if (!(node instanceof SequenceNode integrations) || integrations.getValue().isEmpty()) {
            throw new IllegalArgumentException("Invalid cross-repository integration declarations");
        }
        if (integrations.getValue().size() > 1) {
            throw new IllegalArgumentException("Maximum one cross-repository integration declaration");
        }
        Node integrationNode = integrations.getValue().get(0);
        CrossRepositoryIntegrationDeclaration decl = createCrossRepositoryIntegration(integrationNode);
        if (decl == null) {
            throw new IllegalArgumentException("Invalid cross-repository integration declaration");
        }
        return Optional.of(decl);
    }

    private CrossRepositoryIntegrationDeclaration createCrossRepositoryIntegration(Node node) {
        if (!(node instanceof MappingNode mapping)) {
            return null;
        }
        String sourceRepositoryLocator = scalar(mapping, "sourceRepositoryLocator");
        String exactSourceRef = scalar(mapping, "exactSourceRef");
        String targetRepositoryLocator = scalar(mapping, "targetRepositoryLocator");
        String exactTargetRef = scalar(mapping, "exactTargetRef");
        String allowedStrategy = scalar(mapping, "allowedStrategy");
        List<String> requiredSourceChecks = scalarList(mapping, "requiredSourceChecks");
        List<String> requiredTargetChecks = scalarList(mapping, "requiredTargetChecks");
        if (sourceRepositoryLocator == null || exactSourceRef == null
                || targetRepositoryLocator == null || exactTargetRef == null
                || allowedStrategy == null || requiredSourceChecks == null
                || requiredTargetChecks == null) {
            return null;
        }
        try {
            return new CrossRepositoryIntegrationDeclaration(
                    sourceRepositoryLocator, exactSourceRef,
                    targetRepositoryLocator, exactTargetRef,
                    works.magrathea.git.repository.governance.domain.merge.MergeStrategy.valueOf(allowedStrategy.toUpperCase(Locale.ROOT)),
                    requiredSourceChecks, requiredTargetChecks);
        } catch (IllegalArgumentException unsupported) {
            return null;
        }
    }

    private PolicyYamlValidation rejected(PolicyRejectionReason reason) {
        return new PolicyYamlValidation.Rejected(reason);
    }
}
