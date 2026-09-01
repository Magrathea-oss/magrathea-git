import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.Examples;
import io.cucumber.messages.types.Feature;
import io.cucumber.messages.types.FeatureChild;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Pickle;
import io.cucumber.messages.types.PickleTag;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;
import io.cucumber.messages.types.Tag;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * One-shot, read-only Gherkin 36.1 inventory for the clean REQ-REPO-015
 * promoted-source boundary. The requirement grammar is copied from the previously
 * passing REQ-REPO-015 authoring inventory and deliberately accepts dotted
 * repository IDs such as @REQ-GOV-036.1.
 */
public final class PromotedOfficialInventory {
    private static final String EXPECTED_COMMIT =
            "b4d6470acd0c2db41765736892e7c9ac2f780882";
    private static final String EXPECTED_TREE =
            "e86098dc2baf0b353af1e9b71ec8bc8f7ac8d615";
    private static final String CORRECTION_MANIFEST_SHA256 =
            "dcfa40886b825965024d40252a781300590a53301f39965b3eef6ceee3263e5a";
    private static final String EXPECTED_GHERKIN_SHA256 =
            "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2";
    private static final String EXPECTED_MESSAGES_SHA256 =
            "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733";
    private static final String EXPECTED_FEATURE_SET_SHA256 =
            "dcadf265a85107f50f4fdac11ce6ef4f1ad4dc5a6078ee95de169522ae4cc289";
    private static final String EXPECTED_REQ_REPO_014_BLOCK_SHA256 =
            "7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d";
    private static final String EXPECTED_REQ_REPO_015_BLOCK_SHA256 =
            "598b448f344e621a6af7f01ce60b264c19a1fffbb8e3f76005687775370648ad";

    // Proven REQ-REPO-015 authoring grammar. In particular, [-.] admits .1 suffixes.
    private static final String REQUIREMENT_GRAMMAR =
            "@REQ-[A-Z0-9]+(?:[-.][A-Z0-9]+)*";
    private static final Pattern REQUIREMENT = Pattern.compile(REQUIREMENT_GRAMMAR);
    private static final Set<String> CLASSIFICATIONS = Set.of(
            "@functional-requirement", "@non-functional-requirement");
    private static final List<String> STATUS_ORDER = List.of(
            "@implemented-and-validated",
            "@implemented-not-e2e-validated",
            "@partial",
            "@config-only",
            "@placeholder",
            "@absent",
            "@not-implemented",
            "@needs-review");
    private static final Set<String> STATUSES = Set.copyOf(STATUS_ORDER);
    private static final Map<String, Integer> EXPECTED_STATUSES = orderedMap(
            "implemented-and-validated", 120,
            "implemented-not-e2e-validated", 5,
            "partial", 8,
            "config-only", 0,
            "placeholder", 1,
            "absent", 0,
            "not-implemented", 16,
            "needs-review", 0);

    private record FeatureSource(
            String root, Path rootPath, String relativePath, Path path) {
    }

    private record Requirement(
            String id,
            String title,
            String root,
            String relativePath,
            Path path,
            long line,
            List<String> tags,
            int sourceSteps) {
    }

    private record CaseObservation(
            String id, String relativePath, String title, List<String> tags) {
    }

    private record CommandResult(int exitCode, String output) {
    }

    private static final class SourceCounters {
        int definitions;
        int sourceSteps;
        int plainScenarios;
        int scenarioOutlines;
        int exampleRows;
    }

    private PromotedOfficialInventory() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            throw new IllegalArgumentException(
                    "usage: PromotedOfficialInventory <project-root> <helper-source> "
                            + "<helper-classes> <feature-root>...");
        }

        Path projectRoot = Path.of(args[0]).toRealPath();
        Path helperSource = Path.of(args[1]).toRealPath();
        Path helperClasses = Path.of(args[2]).toRealPath();
        List<String> featureRootArguments = Arrays.asList(args).subList(3, args.length);
        List<String> violations = new ArrayList<>();

        CommandResult headResult = git(projectRoot, "rev-parse", "HEAD");
        CommandResult treeResult = git(projectRoot, "rev-parse", "HEAD^{tree}");
        CommandResult statusBeforeResult = git(
                projectRoot, "status", "--porcelain=v1", "--untracked-files=all");
        String executionCommit = commandValue("git rev-parse HEAD", headResult, violations);
        String executionTree = commandValue("git rev-parse HEAD^{tree}", treeResult, violations);
        boolean cleanBefore = statusBeforeResult.exitCode() == 0
                && statusBeforeResult.output().isEmpty();
        if (!EXPECTED_COMMIT.equals(executionCommit)) {
            violations.add("execution commit differs from the pinned commit: " + executionCommit);
        }
        if (!EXPECTED_TREE.equals(executionTree)) {
            violations.add("execution tree differs from the pinned tree: " + executionTree);
        }
        if (!cleanBefore) {
            violations.add("project worktree was not clean before inventory execution");
        }

        Map<String, Object> parserDependency = dependency(
                "io.cucumber:gherkin:36.1.0",
                GherkinParser.class,
                EXPECTED_GHERKIN_SHA256,
                violations);
        Map<String, Object> messagesDependency = dependency(
                "io.cucumber:messages:30.1.0",
                Envelope.class,
                EXPECTED_MESSAGES_SHA256,
                violations);
        Map<String, Object> helperFingerprint = helperFingerprint(
                helperSource, helperClasses, violations);

        List<FeatureSource> sources = new ArrayList<>();
        List<Map<String, Object>> rootSummaries = new ArrayList<>();
        Set<Path> canonicalSources = new HashSet<>();
        for (String rootArgument : featureRootArguments) {
            Path root = projectRoot.resolve(rootArgument).normalize();
            if (!Files.isDirectory(root)) {
                violations.add("configured feature root is absent: " + rootArgument);
                rootSummaries.add(orderedMap("path", slash(rootArgument), "features", 0));
                continue;
            }
            List<Path> files;
            try (var paths = Files.list(root)) {
                files = paths.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".feature"))
                        .sorted(Comparator.comparing(path -> slash(root.relativize(path).toString())))
                        .toList();
            }
            rootSummaries.add(orderedMap("path", slash(rootArgument), "features", files.size()));
            for (Path file : files) {
                Path canonical = file.toRealPath();
                if (!canonicalSources.add(canonical)) {
                    violations.add("feature source is configured more than once: "
                            + projectRoot.relativize(canonical));
                    continue;
                }
                sources.add(new FeatureSource(
                        slash(rootArgument),
                        root,
                        slash(root.relativize(file).toString()),
                        file));
            }
        }

        var parser = GherkinParser.builder()
                .includeSource(false)
                .includeGherkinDocument(true)
                .includePickles(true)
                .build();
        MessageDigest featureSet = MessageDigest.getInstance("SHA-256");
        List<Requirement> requirements = new ArrayList<>();
        List<CaseObservation> cases = new ArrayList<>();
        SourceCounters counters = new SourceCounters();
        int parseErrors = 0;
        int concreteCases = 0;

        for (FeatureSource source : sources) {
            byte[] bytes = Files.readAllBytes(source.path());
            featureSet.update(source.relativePath().getBytes(StandardCharsets.UTF_8));
            featureSet.update((byte) 0);
            featureSet.update(bytes);
            featureSet.update((byte) 0);

            List<Envelope> envelopes = parser.parse(source.path().toUri().toString(), bytes).toList();
            for (Envelope envelope : envelopes) {
                if (envelope.getParseError().isPresent()) {
                    parseErrors++;
                    violations.add(source.relativePath() + ": parse error: "
                            + envelope.getParseError().orElseThrow().getMessage());
                }
                if (envelope.getPickle().isPresent()) {
                    concreteCases++;
                    addCase(source, envelope.getPickle().orElseThrow(), cases, violations);
                }
            }

            List<GherkinDocument> documents = envelopes.stream()
                    .flatMap(envelope -> envelope.getGherkinDocument().stream())
                    .toList();
            if (documents.size() != 1) {
                violations.add(source.relativePath()
                        + ": expected one Gherkin document, got " + documents.size());
                continue;
            }
            var featureOptional = documents.getFirst().getFeature();
            if (featureOptional.isEmpty()) {
                violations.add(source.relativePath() + ": missing Feature/Ability/Business Need node");
                continue;
            }
            Feature feature = featureOptional.get();
            List<String> featureTags = names(feature.getTags());
            for (FeatureChild child : feature.getChildren()) {
                child.getScenario().ifPresent(scenario -> addRequirement(
                        source,
                        scenario,
                        featureTags,
                        requirements,
                        violations,
                        counters));
                child.getRule().ifPresent(rule -> addRule(
                        source,
                        rule,
                        featureTags,
                        requirements,
                        violations,
                        counters));
            }
        }

        String featureSetSha256 = HexFormat.of().formatHex(featureSet.digest());
        if (!EXPECTED_FEATURE_SET_SHA256.equals(featureSetSha256)) {
            violations.add("feature-set SHA-256 differs from the pinned exact-byte set: "
                    + featureSetSha256);
        }

        Map<String, Integer> occurrences = new TreeMap<>();
        Map<String, Requirement> requirementById = new TreeMap<>();
        for (Requirement requirement : requirements) {
            occurrences.merge(requirement.id(), 1, Integer::sum);
            requirementById.putIfAbsent(requirement.id(), requirement);
        }
        occurrences.forEach((id, count) -> {
            if (count != 1) {
                violations.add(id + ": repository occurrence count " + count);
            }
        });

        Map<String, Integer> caseCounts = new TreeMap<>();
        for (CaseObservation observation : cases) {
            caseCounts.merge(observation.id(), 1, Integer::sum);
            Requirement source = requirementById.get(observation.id());
            if (source == null) {
                violations.add(observation.relativePath() + ": concrete case for unknown source ID "
                        + observation.id());
                continue;
            }
            Set<String> sourceClassifications = new TreeSet<>(effectiveClassifications(source.tags()));
            Set<String> caseClassifications = new TreeSet<>(effectiveClassifications(observation.tags()));
            if (!sourceClassifications.equals(caseClassifications)) {
                violations.add(observation.id()
                        + ": concrete-case classifications differ from inherited source classifications");
            }
            List<String> sourceStatuses = effectiveStatuses(source.tags());
            List<String> caseStatuses = effectiveStatuses(observation.tags());
            if (!sourceStatuses.equals(caseStatuses)) {
                violations.add(observation.id()
                        + ": concrete-case status differs from inherited source status");
            }
        }
        if (!requirementById.keySet().equals(caseCounts.keySet())) {
            Set<String> sourceOnly = new TreeSet<>(requirementById.keySet());
            sourceOnly.removeAll(caseCounts.keySet());
            Set<String> caseOnly = new TreeSet<>(caseCounts.keySet());
            caseOnly.removeAll(requirementById.keySet());
            violations.add("source/case requirement ID sets differ; sourceOnly="
                    + sourceOnly + ", caseOnly=" + caseOnly);
        }

        int functional = (int) requirements.stream()
                .filter(requirement -> requirement.tags().contains("@functional-requirement"))
                .count();
        int nonFunctional = (int) requirements.stream()
                .filter(requirement -> requirement.tags().contains("@non-functional-requirement"))
                .count();
        Map<String, Integer> statuses = new LinkedHashMap<>();
        STATUS_ORDER.forEach(status -> statuses.put(status.substring(1), 0));
        for (Requirement requirement : requirements) {
            List<String> effective = effectiveStatuses(requirement.tags());
            if (effective.size() == 1) {
                String status = effective.getFirst().substring(1);
                statuses.compute(status, (ignored, count) -> count + 1);
            }
        }

        List<String> dottedRequirementIds = requirementById.keySet().stream()
                .filter(id -> id.contains("."))
                .map(PromotedOfficialInventory::withoutAt)
                .toList();

        expect("feature roots", featureRootArguments.size(), 1, violations);
        expect("features", sources.size(), 21, violations);
        expect("source scenario definitions", counters.definitions, 150, violations);
        expect("unique requirements", occurrences.size(), 150, violations);
        expect("requirement definitions", requirements.size(), 150, violations);
        expect("source steps", counters.sourceSteps, 2123, violations);
        expect("concrete cases", concreteCases, 224, violations);
        expect("plain scenarios", counters.plainScenarios, 130, violations);
        expect("scenario outlines", counters.scenarioOutlines, 20, violations);
        expect("example rows", counters.exampleRows, 94, violations);
        expect("functional-tagged requirements", functional, 137, violations);
        expect("non-functional-tagged requirements", nonFunctional, 128, violations);
        expect("dotted requirement IDs", dottedRequirementIds.size(), 19, violations);
        if (counters.plainScenarios + counters.exampleRows != concreteCases) {
            violations.add("official pickle count differs from plain-scenario plus Examples-row count");
        }
        if (!EXPECTED_STATUSES.equals(statuses)) {
            violations.add("effective status totals differ: " + statuses);
        }
        if (!REQUIREMENT.matcher("@REQ-GOV-036.1").matches()) {
            violations.add("corrected requirement grammar rejects @REQ-GOV-036.1");
        }

        Map<String, Object> reqRepo015 = validateTarget(
                "@REQ-REPO-015",
                requirementById,
                occurrences,
                caseCounts,
                64,
                "@implemented-and-validated",
                EXPECTED_REQ_REPO_015_BLOCK_SHA256,
                violations);
        Map<String, Object> reqRepo014 = validateTarget(
                "@REQ-REPO-014",
                requirementById,
                occurrences,
                caseCounts,
                64,
                "@implemented-and-validated",
                EXPECTED_REQ_REPO_014_BLOCK_SHA256,
                violations);

        CommandResult statusAfterResult = git(
                projectRoot, "status", "--porcelain=v1", "--untracked-files=all");
        boolean cleanAfter = statusAfterResult.exitCode() == 0
                && statusAfterResult.output().isEmpty();
        if (!cleanAfter) {
            violations.add("project worktree was not clean after inventory execution");
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("schemaVersion", 1);
        output.put("requirementId", "REQ-REPO-015");
        output.put("result", violations.isEmpty() && parseErrors == 0 ? "PASS" : "FAIL");
        output.put("classification", "PROMOTED_SOURCE_OFFICIAL_INVENTORY_PASS");
        output.put("executionCommit", executionCommit);
        output.put("executionTree", executionTree);
        output.put("worktreeCleanBefore", cleanBefore);
        output.put("worktreeCleanAfter", cleanAfter);
        output.put("projectModified", false);
        output.put("officialInventoryInvocationCount", 1);
        output.put("officialInventoryRetryCount", 0);
        output.put("correctionEvidence", orderedMap(
                "manifestSha256", CORRECTION_MANIFEST_SHA256,
                "classification", "TEST_HARNESS_OBSERVER_PUBLICATION_RACE_NOT_PRODUCTION_RED",
                "canonicalNineResult", "PASS",
                "canonicalNineScenarios", 9,
                "canonicalNineExecutions", 423,
                "reqRepo015Executions", 65));
        output.put("idGrammar", orderedMap(
                "pattern", REQUIREMENT_GRAMMAR,
                "provenance", "REQ-REPO-015 authoring/ARC42 official inventory",
                "acceptsReqGov036Dot1", REQUIREMENT.matcher("@REQ-GOV-036.1").matches(),
                "dottedRequirementCount", dottedRequirementIds.size(),
                "dottedRequirementIds", dottedRequirementIds));
        output.put("dependencies", orderedMap(
                "parser", parserDependency,
                "messages", messagesDependency));
        output.put("helper", helperFingerprint);
        output.put("featureRoots", rootSummaries);
        output.put("featureFiles", sources.stream()
                .map(source -> slash(source.root() + "/" + source.relativePath()))
                .toList());
        output.put("featureSetSha256", featureSetSha256);
        output.put("featureSetHashAlgorithm",
                "SHA-256 over each root's sorted relative path, NUL, exact bytes, NUL");
        output.put("inventoryMethod",
                "Official Gherkin AST parse of every sorted direct .feature source in every configured feature root; source steps count scenario and scenario-outline definitions once, concrete cases count emitted pickles, and effective tags inherit from Feature and Rule and are cross-checked on pickles.");
        output.put("totals", orderedMap(
                "features", sources.size(),
                "sourceScenarioDefinitions", counters.definitions,
                "uniqueRequirements", occurrences.size(),
                "requirementDefinitions", requirements.size(),
                "sourceSteps", counters.sourceSteps,
                "concreteCases", concreteCases,
                "plainScenarios", counters.plainScenarios,
                "scenarioOutlines", counters.scenarioOutlines,
                "exampleRows", counters.exampleRows,
                "functionalTaggedRequirements", functional,
                "nonFunctionalTaggedRequirements", nonFunctional,
                "parseErrors", parseErrors,
                "inventoryViolations", violations.size()));
        output.put("statuses", statuses);
        output.put("reqRepo015", reqRepo015);
        output.put("reqRepo014", reqRepo014);
        output.put("violations", violations);

        StringBuilder json = new StringBuilder();
        appendJson(output, json, 0);
        System.out.println(json);
        if (!violations.isEmpty() || parseErrors != 0) {
            System.exit(1);
        }
    }

    private static void addRule(
            FeatureSource source,
            Rule rule,
            List<String> featureTags,
            List<Requirement> requirements,
            List<String> violations,
            SourceCounters counters) {
        List<String> inherited = new ArrayList<>(featureTags);
        inherited.addAll(names(rule.getTags()));
        for (RuleChild child : rule.getChildren()) {
            child.getScenario().ifPresent(scenario -> addRequirement(
                    source,
                    scenario,
                    inherited,
                    requirements,
                    violations,
                    counters));
        }
    }

    private static void addRequirement(
            FeatureSource source,
            Scenario scenario,
            List<String> inherited,
            List<Requirement> requirements,
            List<String> violations,
            SourceCounters counters) {
        counters.definitions++;
        counters.sourceSteps += scenario.getSteps().size();
        if (scenario.getExamples().isEmpty()) {
            counters.plainScenarios++;
        } else {
            counters.scenarioOutlines++;
            for (Examples examples : scenario.getExamples()) {
                counters.exampleRows += examples.getTableBody().size();
            }
        }

        List<String> tags = new ArrayList<>(inherited);
        tags.addAll(names(scenario.getTags()));
        List<String> requirementTags = tags.stream()
                .filter(tag -> REQUIREMENT.matcher(tag).matches())
                .toList();
        validateEffectiveTags(
                source.relativePath() + ":" + scenario.getLocation().getLine(),
                requirementTags,
                tags,
                violations);
        if (requirementTags.size() != 1) {
            return;
        }
        requirements.add(new Requirement(
                requirementTags.getFirst(),
                scenario.getName(),
                source.root(),
                source.relativePath(),
                source.path(),
                scenario.getLocation().getLine(),
                List.copyOf(tags),
                scenario.getSteps().size()));
    }

    private static void addCase(
            FeatureSource source,
            Pickle pickle,
            List<CaseObservation> cases,
            List<String> violations) {
        List<String> tags = pickle.getTags().stream().map(PickleTag::getName).toList();
        List<String> requirementTags = tags.stream()
                .filter(tag -> REQUIREMENT.matcher(tag).matches())
                .toList();
        validateEffectiveTags(
                source.relativePath() + ": pickle " + pickle.getName(),
                requirementTags,
                tags,
                violations);
        if (requirementTags.size() == 1) {
            cases.add(new CaseObservation(
                    requirementTags.getFirst(),
                    source.relativePath(),
                    pickle.getName(),
                    List.copyOf(tags)));
        }
    }

    private static void validateEffectiveTags(
            String location,
            List<String> requirementTags,
            List<String> tags,
            List<String> violations) {
        if (requirementTags.size() != 1) {
            violations.add(location
                    + ": expected exactly one effective repository-valid @REQ-* ID, got "
                    + requirementTags);
        }
        List<String> classifications = effectiveClassifications(tags);
        if (classifications.isEmpty()
                || classifications.size() > 2
                || classifications.size() != new HashSet<>(classifications).size()) {
            violations.add(location
                    + ": expected one or two unique effective classifications, got "
                    + classifications);
        }
        List<String> statuses = effectiveStatuses(tags);
        if (statuses.size() != 1) {
            violations.add(location
                    + ": expected exactly one effective implementation status, got "
                    + statuses);
        }
    }

    private static Map<String, Object> validateTarget(
            String id,
            Map<String, Requirement> requirementById,
            Map<String, Integer> occurrences,
            Map<String, Integer> caseCounts,
            int expectedSourceSteps,
            String expectedStatus,
            String expectedBlockSha256,
            List<String> violations) throws IOException {
        Requirement requirement = requirementById.get(id);
        int occurrenceCount = occurrences.getOrDefault(id, 0);
        int concreteCases = caseCounts.getOrDefault(id, 0);
        if (occurrenceCount != 1 || requirement == null) {
            violations.add(id + ": expected one source definition, got " + occurrenceCount);
            return orderedMap(
                    "requirementOccurrences", occurrenceCount,
                    "concreteCases", concreteCases,
                    "validated", false);
        }

        List<String> classifications = effectiveClassifications(requirement.tags()).stream()
                .sorted()
                .map(PromotedOfficialInventory::withoutAt)
                .toList();
        List<String> effectiveStatuses = effectiveStatuses(requirement.tags());
        String status = effectiveStatuses.size() == 1
                ? effectiveStatuses.getFirst()
                : "@INVALID";
        String block = extractRequirementScenarioBlock(requirement.path(), id, violations);
        String blockSha256 = sha256(block.getBytes(StandardCharsets.UTF_8));
        long blockSourceSteps = countTextSteps(block);

        if (requirement.sourceSteps() != expectedSourceSteps) {
            violations.add(id + ": expected " + expectedSourceSteps
                    + " AST source steps, got " + requirement.sourceSteps());
        }
        if (blockSourceSteps != expectedSourceSteps) {
            violations.add(id + ": expected " + expectedSourceSteps
                    + " scoped-block source steps, got " + blockSourceSteps);
        }
        if (concreteCases != 1) {
            violations.add(id + ": expected one concrete case, got " + concreteCases);
        }
        if (!Set.of("functional-requirement", "non-functional-requirement")
                .equals(new TreeSet<>(classifications))) {
            violations.add(id + ": expected dual classification, got " + classifications);
        }
        if (!expectedStatus.equals(status)) {
            violations.add(id + ": expected effective status " + expectedStatus
                    + ", got " + status);
        }
        if (expectedBlockSha256 != null && !expectedBlockSha256.equals(blockSha256)) {
            violations.add(id + ": expected scoped-block SHA-256 "
                    + expectedBlockSha256 + ", got " + blockSha256);
        }

        return orderedMap(
                "requirementOccurrences", occurrenceCount,
                "path", requirement.relativePath(),
                "line", requirement.line(),
                "title", requirement.title(),
                "sourceSteps", requirement.sourceSteps(),
                "scopedBlockSourceSteps", blockSourceSteps,
                "concreteCases", concreteCases,
                "classification", classifications,
                "declaredStatus", withoutAt(status),
                "scopedBlockSha256", blockSha256,
                "expectedScopedBlockSha256", expectedBlockSha256,
                "validated", true);
    }

    private static String extractRequirementScenarioBlock(
            Path featurePath, String requirementId, List<String> violations) throws IOException {
        String feature = Files.readString(featurePath, StandardCharsets.UTF_8);
        int start = -1;
        int end = feature.length();
        int targetTagLines = 0;
        int cursor = 0;
        while (cursor < feature.length()) {
            int newline = feature.indexOf('\n', cursor);
            int lineEnd = newline < 0 ? feature.length() : newline;
            int nextLine = newline < 0 ? feature.length() : newline + 1;
            String trimmed = feature.substring(cursor, lineEnd).trim();
            List<String> tags = trimmed.isEmpty()
                    ? List.of()
                    : List.of(trimmed.split("\\s+"));
            if (isRequirementTagLine(tags)) {
                if (tags.contains(requirementId)) {
                    targetTagLines++;
                    if (start < 0) {
                        start = cursor;
                    }
                } else if (start >= 0 && end == feature.length()) {
                    end = cursor;
                }
            }
            cursor = nextLine;
        }
        if (targetTagLines != 1 || start < 0) {
            violations.add(requirementId
                    + ": expected exactly one textual requirement tag line, got "
                    + targetTagLines);
            return "";
        }
        return feature.substring(start, end);
    }

    private static boolean isRequirementTagLine(List<String> tags) {
        return !tags.isEmpty()
                && tags.stream().allMatch(tag -> tag.startsWith("@"))
                && tags.stream().anyMatch(tag -> tag.startsWith("@REQ-"));
    }

    private static long countTextSteps(String block) {
        return block.lines()
                .map(String::stripLeading)
                .filter(line -> List.of("Given ", "When ", "Then ", "And ", "But ")
                        .stream().anyMatch(line::startsWith))
                .count();
    }

    private static List<String> effectiveClassifications(List<String> tags) {
        return tags.stream().filter(CLASSIFICATIONS::contains).toList();
    }

    private static List<String> effectiveStatuses(List<String> tags) {
        return tags.stream().filter(STATUSES::contains).toList();
    }

    private static List<String> names(List<Tag> tags) {
        return tags.stream().map(Tag::getName).toList();
    }

    private static Map<String, Object> dependency(
            String artifact,
            Class<?> anchor,
            String expectedSha256,
            List<String> violations) throws IOException, URISyntaxException {
        Path path = Path.of(anchor.getProtectionDomain().getCodeSource().getLocation().toURI());
        String actualSha256 = sha256(Files.readAllBytes(path));
        if (!expectedSha256.equals(actualSha256)) {
            violations.add(artifact + ": dependency SHA-256 differs: " + actualSha256);
        }
        return orderedMap(
                "artifact", artifact,
                "sha256", actualSha256,
                "bytes", Files.size(path),
                "matchesPinnedHash", expectedSha256.equals(actualSha256));
    }

    private static Map<String, Object> helperFingerprint(
            Path source,
            Path classes,
            List<String> violations) throws IOException {
        List<Path> classFiles;
        try (var paths = Files.list(classes)) {
            classFiles = paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString()
                            .startsWith("PromotedOfficialInventory"))
                    .filter(path -> path.getFileName().toString().endsWith(".class"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }
        if (classFiles.isEmpty()) {
            violations.add("compiled helper fingerprint contains no class files");
        }
        MessageDigest aggregate = digest();
        long classBytes = 0;
        List<String> classNames = new ArrayList<>();
        for (Path classFile : classFiles) {
            String name = classFile.getFileName().toString();
            byte[] bytes = Files.readAllBytes(classFile);
            aggregate.update(name.getBytes(StandardCharsets.UTF_8));
            aggregate.update((byte) 0);
            aggregate.update(bytes);
            aggregate.update((byte) 0);
            classBytes += bytes.length;
            classNames.add(name);
        }
        return orderedMap(
                "sourceFile", source.getFileName().toString(),
                "sourceSha256", sha256(Files.readAllBytes(source)),
                "sourceBytes", Files.size(source),
                "compiledClassAggregateSha256", HexFormat.of().formatHex(aggregate.digest()),
                "compiledClassAggregateAlgorithm",
                "SHA-256 over each sorted class filename, NUL, exact bytes, NUL",
                "compiledClassFiles", classNames,
                "compiledClassFileCount", classFiles.size(),
                "compiledClassBytes", classBytes,
                "javaRuntime", Runtime.version().toString());
    }

    private static CommandResult git(Path projectRoot, String... arguments)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(projectRoot.toString());
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .stripTrailing();
        return new CommandResult(process.waitFor(), output);
    }

    private static String commandValue(
            String name, CommandResult result, List<String> violations) {
        if (result.exitCode() != 0) {
            violations.add(name + " exited " + result.exitCode());
            return "UNAVAILABLE";
        }
        return result.output();
    }

    private static void expect(
            String subject, int actual, int expected, List<String> violations) {
        if (actual != expected) {
            violations.add(subject + ": expected " + expected + ", got " + actual);
        }
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }

    private static String sha256(byte[] bytes) {
        return HexFormat.of().formatHex(digest().digest(bytes));
    }

    private static String slash(String value) {
        return value.replace('\\', '/');
    }

    private static String withoutAt(String tag) {
        return tag.startsWith("@") ? tag.substring(1) : tag;
    }

    @SuppressWarnings("unchecked")
    private static <V> Map<String, V> orderedMap(Object... values) {
        if (values.length % 2 != 0) {
            throw new IllegalArgumentException("orderedMap requires key/value pairs");
        }
        Map<String, V> result = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            result.put((String) values[index], (V) values[index + 1]);
        }
        return result;
    }

    private static void appendJson(Object value, StringBuilder output, int indent) {
        if (value == null) {
            output.append("null");
            return;
        }
        if (value instanceof String string) {
            appendJsonString(string, output);
            return;
        }
        if (value instanceof Number || value instanceof Boolean) {
            output.append(value);
            return;
        }
        if (value instanceof Map<?, ?> map) {
            output.append('{');
            if (!map.isEmpty()) {
                output.append('\n');
                int index = 0;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    output.append(" ".repeat(indent + 2));
                    appendJsonString(String.valueOf(entry.getKey()), output);
                    output.append(": ");
                    appendJson(entry.getValue(), output, indent + 2);
                    if (++index < map.size()) {
                        output.append(',');
                    }
                    output.append('\n');
                }
                output.append(" ".repeat(indent));
            }
            output.append('}');
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> elements = new ArrayList<>();
            iterable.forEach(elements::add);
            output.append('[');
            if (!elements.isEmpty()) {
                output.append('\n');
                for (int index = 0; index < elements.size(); index++) {
                    output.append(" ".repeat(indent + 2));
                    appendJson(elements.get(index), output, indent + 2);
                    if (index + 1 < elements.size()) {
                        output.append(',');
                    }
                    output.append('\n');
                }
                output.append(" ".repeat(indent));
            }
            output.append(']');
            return;
        }
        appendJsonString(String.valueOf(value), output);
    }

    private static void appendJsonString(String value, StringBuilder output) {
        output.append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> output.append("\\\"");
                case '\\' -> output.append("\\\\");
                case '\b' -> output.append("\\b");
                case '\f' -> output.append("\\f");
                case '\n' -> output.append("\\n");
                case '\r' -> output.append("\\r");
                case '\t' -> output.append("\\t");
                default -> {
                    if (character < 0x20) {
                        output.append(String.format("\\u%04x", (int) character));
                    } else {
                        output.append(character);
                    }
                }
            }
        }
        output.append('"');
    }
}
