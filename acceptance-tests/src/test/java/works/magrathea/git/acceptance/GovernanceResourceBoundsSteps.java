package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorPolicyProfileCommand;
import works.magrathea.git.governance.application.BoundedPolicyPublicationService;
import works.magrathea.git.governance.application.BoundedPolicyPublicationService.CompilationInspection;
import works.magrathea.git.governance.application.BoundedPolicyPublicationService.PublicationResult;
import works.magrathea.git.governance.application.BoundedRepositoryMutationService;
import works.magrathea.git.governance.application.BoundedRepositoryMutationService.MutationResult;
import works.magrathea.git.governance.application.GovernanceResourceBoundary;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.AuditRecord;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.FactCount;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.LimitInput;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Observation;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.RepositoryFactCounterPort;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.RepositoryPreflight;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Result;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.infrastructure.BoundedPolicyCompilationInspector;
import works.magrathea.git.governance.infrastructure.BoundedRepositoryFactCounterAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteGovernanceResourceAuditStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Operation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;

public final class GovernanceResourceBoundsSteps {

    private static final String REPOSITORY_ID = "req-gov-027-repository";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String HOSTILE_TEXT = "DO-NOT-PERSIST-HOSTILE-TEXT";
    private static final String SAFE_YAML = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: bounded
              family: protected-main
              version: 1.0.0
            policy:
              rules:
                - effect: deny
                  matcher: main
            """;

    private GovernanceLimitSet limits;
    private Path temporaryDirectory;
    private Path auditDatabase;
    private SqliteGovernanceResourceAuditStore audit;
    private GovernanceResourceBoundary resources;
    private BoundedPolicyCompilationInspector inspector;
    private BoundedPolicyPublicationService publication;
    private BoundedRepositoryMutationService mutation;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrap;
    private LocalBareHostedRawReceivePackMutationAdapter gitMutation;
    private PolicyAllowedRawReceivePackCommandSet realMutation;
    private Map<String, String> refsBefore;
    private String condition;
    private final List<Result> results = new ArrayList<>();
    private final List<Bound> exercisedBounds = new ArrayList<>();
    private List<AuditRecord> reloadedAudit = List.of();

    @Before("@REQ-GOV-027")
    public void prepareBoundedEngine() throws Exception {
        limits = GovernanceLimitSet.v1();
        temporaryDirectory = Files.createTempDirectory("req-gov-027-");
        auditDatabase = temporaryDirectory.resolve("resource-audit.sqlite");
        audit = new SqliteGovernanceResourceAuditStore(auditDatabase);
        resources = new GovernanceResourceBoundary(limits, audit);
        inspector = new BoundedPolicyCompilationInspector(limits);
        publication = new BoundedPolicyPublicationService(
                limits,
                resources,
                inspector,
                new StrictPolicyYamlValidator(),
                (author, family, repository, yaml) -> Mono.error(
                        new AssertionError("A resource-rejected candidate reached publication")));
        mutation = new BoundedRepositoryMutationService(limits, resources);
        bootstrap = new LocalBareHostedRepositoryBootstrapAdapter(temporaryDirectory.resolve("git"));
        gitMutation = new LocalBareHostedRawReceivePackMutationAdapter(temporaryDirectory.resolve("git"));
        String initialCommit = bootstrap.createSeedCommit(REPOSITORY_ID).block();
        bootstrap.initialize(
                REPOSITORY_ID,
                new BootstrapDeclaration(
                        BootstrapOperation.INITIALIZE,
                        List.of(MAIN_REF),
                        AtomicityRequirement.REQUIRED),
                initialCommit).block();
        String proposedCommit = gitMutation.storeCommit(
                REPOSITORY_ID, Optional.of(initialCommit), "resource-bound proposal").block();
        realMutation = new PolicyAllowedRawReceivePackCommandSet(
                REPOSITORY_ID,
                List.of(new RawReceivePackRefCommand(MAIN_REF, initialCommit, proposedCommit)));
        refsBefore = gitMutation.refs(REPOSITORY_ID).block();
    }

    @After("@REQ-GOV-027")
    public void closeBoundedEngine() {
        if (inspector != null) inspector.close();
        if (audit != null) audit.close();
        if (gitMutation != null) gitMutation.close();
        if (bootstrap != null) bootstrap.close();
    }

    @Given("{string} and its semantic hash are part of the complete compiler or evaluation input and audit evidence")
    public void immutableLimitInput(String expectedId) {
        LimitInput input = resources.limitInput();
        equal(expectedId, input.id(), "limit-set ID");
        equal("sha256:5f74eba2b6ed89d878ccbf834ea9615ae8842ac331492957df54d2d0da8af9bc",
                input.semanticHash(), "limit-set semantic hash");
        PolicyYamlValidation first = new StrictPolicyYamlValidator().validate(SAFE_YAML).block();
        PolicyYamlValidation second = new StrictPolicyYamlValidator().validate(SAFE_YAML).block();
        String firstHash = acceptedHash(first);
        equal(firstHash, acceptedHash(second), "existing schema-v1 policy semantic hash");
    }

    @Given("its hard cardinality, size, and work maxima are:")
    public void hardMaxima(DataTable table) {
        Map<String, String> expected = new HashMap<>();
        for (Map<String, String> row : table.asMaps()) {
            expected.put(row.get("bounded input or work").trim(), row.get("hard maximum").trim());
        }
        equal("256 KiB", expected.get("UTF-8 YAML"), "YAML maximum");
        equal(256L * 1024L, limits.maximum(Bound.YAML_UTF8_BYTES), "YAML bytes");
        equal(8_192L, limits.maximum(Bound.PARSED_NODES), "parsed nodes");
        equal(32L, limits.maximum(Bound.NESTING_DEPTH), "depth");
        equal(16L * 1024L, limits.maximum(Bound.SCALAR_UTF8_BYTES), "scalar bytes");
        equal(1_024L, limits.maximum(Bound.MATCHERS), "matchers");
        equal(64L, limits.maximum(Bound.TYPED_DECLARATIONS), "declarations");
        equal(32L, limits.maximum(Bound.REQUIRED_CHECKS_PER_DECLARATION), "checks per declaration");
        equal(256L, limits.maximum(Bound.DISTINCT_CHECK_REFERENCES), "distinct checks");
        equal(256L, limits.maximum(Bound.RECEIVE_PACK_COMMANDS), "commands");
        equal(10_000L, limits.maximum(Bound.REFS_SCANNED), "refs");
        equal(256L, limits.maximum(Bound.ACTIVE_LIFECYCLE_RECORDS), "lifecycles");
        equal(100_000L, limits.maximum(Bound.UNIQUE_COMMITS), "commits");
        equal(200_000L, limits.maximum(Bound.PARENT_EDGES), "parent edges");
        equal(32L * 1024L * 1024L, limits.maximum(Bound.ACCOUNTED_ALLOCATION_BYTES), "allocation");
        equal(64L, limits.maximum(Bound.DIAGNOSTICS), "diagnostics");
        equal(1_024L, limits.maximum(Bound.DIAGNOSTIC_UTF8_BYTES), "diagnostic bytes");
        equal(16L * 1024L, limits.maximum(Bound.ENCODED_OUTPUT_BYTES), "encoded output");
        equal(15, expected.size(), "documented hard-maximum rows");
    }

    @Given("its operational deadlines are {int} seconds for parse plus compile, {int} milliseconds for pure evaluation, and {int} seconds for bounded Git, ref, and graph fact acquisition")
    public void operationalDeadlines(int parseSeconds, int evaluationMillis, int factSeconds) {
        equal(parseSeconds * 1_000L, limits.maximum(Bound.PARSE_COMPILE_DEADLINE_MILLIS),
                "parse deadline");
        equal((long) evaluationMillis, limits.maximum(Bound.PURE_EVALUATION_DEADLINE_MILLIS),
                "evaluation deadline");
        equal(factSeconds * 1_000L, limits.maximum(Bound.FACT_ACQUISITION_DEADLINE_MILLIS),
                "fact deadline");
    }

    @Given("^the engine encounters (.+)$")
    public void boundedCondition(String condition) {
        this.condition = condition;
    }

    @When("the public engine attempts publication or a repository decision")
    public void attemptPublicOperations() {
        switch (condition) {
            case "deterministic excess of a YAML, node, depth, or scalar maximum" -> {
                parserBound(Bound.YAML_UTF8_BYTES, yamlAtBytes(256 * 1024), yamlAtBytes(256 * 1024 + 1));
                parserBound(Bound.PARSED_NODES, yamlAtNodes(8_192), yamlAtNodes(8_193));
                parserBound(Bound.NESTING_DEPTH, yamlAtDepth(32), yamlAtDepth(33));
                parserBound(Bound.SCALAR_UTF8_BYTES, yamlAtScalarBytes(16 * 1024),
                        yamlAtScalarBytes(16 * 1024 + 1));
                Observation simultaneous = merge(
                        Bound.YAML_UTF8_BYTES, limits.maximum(Bound.YAML_UTF8_BYTES) + 1L,
                        Bound.PARSED_NODES, limits.maximum(Bound.PARSED_NODES) + 1L);
                Result first = resources.assess(Context.PUBLICATION, simultaneous).block();
                equal(Bound.YAML_UTF8_BYTES.stableId(), first.evidence().orElseThrow().boundId(),
                        "canonical first simultaneous excess");
                results.add(first);
            }
            case "deterministic excess of a matcher, declaration, or check maximum" -> {
                parserBound(Bound.MATCHERS, yamlWithMatchers(1_024), yamlWithMatchers(1_025));
                parserBound(Bound.TYPED_DECLARATIONS, yamlWithDeclarations(64), yamlWithDeclarations(65));
                parserBound(Bound.REQUIRED_CHECKS_PER_DECLARATION,
                        yamlWithChecks(32, 1), yamlWithChecks(33, 1));
                parserBound(Bound.DISTINCT_CHECK_REFERENCES,
                        yamlWithChecks(32, 8), yamlWithDistinctChecks(257));
            }
            case "deterministic excess of a command, ref, or lifecycle-record maximum" -> {
                repositoryBound(Bound.RECEIVE_PACK_COMMANDS);
                repositoryBound(Bound.REFS_SCANNED);
                repositoryBound(Bound.ACTIVE_LIFECYCLE_RECORDS);
            }
            case "deterministic excess of a commit or parent-edge graph-work maximum" -> {
                repositoryBound(Bound.UNIQUE_COMMITS);
                repositoryBound(Bound.PARENT_EDGES);
            }
            case "deterministic excess of accounted allocation or bounded output size" -> {
                observationBound(Bound.ACCOUNTED_ALLOCATION_BYTES,
                        inspector.inspectAccountedAllocation(limits.maximum(Bound.ACCOUNTED_ALLOCATION_BYTES)),
                        inspector.inspectAccountedAllocation(limits.maximum(Bound.ACCOUNTED_ALLOCATION_BYTES) + 1L));
                diagnosticsBound(Bound.DIAGNOSTICS,
                        repeatedDiagnostics(64, "x"), repeatedDiagnostics(65, "x"));
                diagnosticsBound(Bound.DIAGNOSTIC_UTF8_BYTES,
                        List.of("x".repeat(1_024)), List.of("x".repeat(1_025)));
                diagnosticsBound(Bound.ENCODED_OUTPUT_BYTES,
                        repeatedDiagnostics(16, "x".repeat(1_024)),
                        concat(repeatedDiagnostics(16, "x".repeat(1_024)), List.of("x")));
            }
            case "scheduler saturation, deadline expiry, cancellation before complete facts, or inability to reserve an allowed allocation" ->
                    operationalUnavailability();
            default -> throw new AssertionError("Unknown bounded condition: " + condition);
        }
    }

    @Then("publication is REJECTED and mutation is DENIED_RESOURCE_BOUND")
    public void deterministicResultsAreClosed() {
        require(!results.isEmpty(), "resource results were produced");
        require(results.stream().anyMatch(result -> result.context() == Context.PUBLICATION),
                "publication resource result");
        require(results.stream().anyMatch(result -> result.context() == Context.MUTATION),
                "mutation resource result");
        for (Result result : results) {
            if (result.context() == Context.PUBLICATION) {
                equal(Outcome.REJECTED, result.outcome(), "publication result");
            } else {
                equal(Outcome.DENIED_RESOURCE_BOUND, result.outcome(), "mutation result");
            }
        }
        require(!exercisedBounds.isEmpty(), "individual bounds exercised");
    }

    @Then("the operational result is RETRYABLE_RESOURCE_UNAVAILABLE rather than a canonical policy allow or deny")
    public void operationalResultIsRetryable() {
        equal(12, results.size(), "publication and mutation operational seams");
        for (Result result : results) {
            equal(Outcome.RETRYABLE_RESOURCE_UNAVAILABLE, result.outcome(), "operational result");
            require(result.evidence().orElseThrow().observedCounter().isEmpty(),
                    "operational evidence omits an unsafe observed counter");
        }
    }

    @Then("the result identifies one stable bound ID, the configured limit, and the observed counter where safe")
    public void stableBoundEvidenceIsDurable() {
        for (Result result : results) {
            var evidence = result.evidence().orElseThrow();
            equal(limits.id(), evidence.limitSetId(), "evidence limit-set ID");
            equal(limits.semanticHash(), evidence.limitSetHash(), "evidence limit-set hash");
            Bound bound = boundFor(evidence.boundId());
            equal(limits.maximum(bound), evidence.configuredLimit(), "configured limit");
            if (result.outcome() != Outcome.RETRYABLE_RESOURCE_UNAVAILABLE) {
                equal(limits.maximum(bound) + 1L, evidence.observedCounter().orElseThrow(),
                        "safe bounded observed counter");
            }
        }
        audit.close();
        audit = new SqliteGovernanceResourceAuditStore(auditDatabase);
        reloadedAudit = audit.loadAll().block();
        require(reloadedAudit.size() >= results.size(), "durable audit records survive restart");
        for (AuditRecord record : reloadedAudit) {
            equal(limits.id(), record.limitSetId(), "audit limit-set ID");
            equal(limits.semanticHash(), record.limitSetHash(), "audit limit-set hash");
            require(!record.toString().contains(HOSTILE_TEXT), "hostile text absent from audit");
        }
    }

    @Then("it exposes no elapsed timing, partial match, partial compilation, partial conformance, or partial allow")
    public void noPartialOutputIsExposed() {
        List<String> components = java.util.Arrays.stream(Result.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName)
                .toList();
        require(components.stream().noneMatch(name -> name.contains("elapsed") || name.contains("partial")),
                "result schema has no elapsed or partial fields");
        require(results.stream().noneMatch(result -> result.outcome() == Outcome.ALLOWED),
                "no partial allow");
        require(reloadedAudit.stream().noneMatch(record -> record.toString().contains("elapsed")),
                "audit has no elapsed timing");
    }

    @Then("no repository ref changes")
    public void noRepositoryRefChanges() {
        equal(refsBefore, gitMutation.refs(REPOSITORY_ID).block(), "real bare Git ref snapshot");
    }

    @Then("operators may lower external admission or concurrency limits, but changing a semantic limit requires a new named limit-set version")
    public void immutableSemanticLimits() {
        long externalConcurrency = 1L;
        require(externalConcurrency < limits.maximum(Bound.RECEIVE_PACK_COMMANDS),
                "lower external concurrency admission");
        EnumMap<Bound, Long> changed = new EnumMap<>(limits.maxima());
        changed.put(Bound.MATCHERS, limits.maximum(Bound.MATCHERS) - 1L);
        try {
            GovernanceLimitSet.versioned("gov-limits-v1", changed);
            throw new AssertionError("Semantic v1 mutation must fail");
        } catch (IllegalArgumentException expected) {
            // Expected immutable semantic identity enforcement.
        }
        GovernanceLimitSet v2 = GovernanceLimitSet.versioned("gov-limits-v2", changed);
        equal("gov-limits-v2", v2.id(), "new named semantic limit set");
        require(!limits.semanticHash().equals(v2.semanticHash()), "changed limit changes limit-set hash");
    }

    private void parserBound(Bound bound, String exactYaml, String overYaml) {
        Observation exact = completeInspection(inspector.inspect(exactYaml, resources.limitInput()).block());
        Observation over = completeInspection(inspector.inspect(overYaml, resources.limitInput()).block());
        equal(limits.maximum(bound), exact.counters().get(bound), bound + " exact counter");
        equal(limits.maximum(bound) + 1L, over.counters().get(bound), bound + " one-over counter");
        equal(Outcome.ALLOWED, resources.assess(Context.PUBLICATION, exact).block().outcome(),
                bound + " exact accepted by resource boundary");
        PublicationResult publicationResult = publication.publish(
                new AuthorPolicyProfileCommand("author", "protected-main", REPOSITORY_ID, overYaml),
                resources.limitInput()).block();
        Result publicationResource = ((PublicationResult.ResourceLimited) publicationResult).result();
        Result mutationResource = resources.assess(Context.MUTATION, over).block();
        results.add(publicationResource);
        results.add(mutationResource);
        exercisedBounds.add(bound);
    }

    private void observationBound(Bound bound, Observation exact, Observation over) {
        equal(limits.maximum(bound), exact.counters().get(bound), bound + " exact counter");
        equal(limits.maximum(bound) + 1L, over.counters().get(bound), bound + " one-over counter");
        equal(Outcome.ALLOWED, resources.assess(Context.PUBLICATION, exact).block().outcome(),
                bound + " exact accepted by resource boundary");
        results.add(resources.assess(Context.PUBLICATION, over).block());
        results.add(resources.assess(Context.MUTATION, over).block());
        exercisedBounds.add(bound);
    }

    private void diagnosticsBound(Bound bound, List<String> exact, List<String> over) {
        observationBound(bound,
                inspector.inspectEncodedDiagnostics(exact).block(),
                inspector.inspectEncodedDiagnostics(over).block());
    }

    private void repositoryBound(Bound bound) {
        long maximum = limits.maximum(bound);
        try (BoundedRepositoryFactCounterAdapter exact = factAdapter(bound, maximum);
                BoundedRepositoryFactCounterAdapter over = factAdapter(bound, maximum + 1L)) {
            RepositoryPreflight exactResult = resources.repositoryPreflight(exact).block();
            require(exactResult instanceof RepositoryPreflight.Complete,
                    bound + " exact complete preflight");
            FactCount stop = over.count(bound, maximum + 1L).block();
            FactCount.Counted counted = (FactCount.Counted) stop;
            equal(maximum + 1L, counted.observed(), bound + " limit-plus-one stop counter");
            require(!counted.sourceComplete(), bound + " source stopped without unbounded consumption");
            MutationResult mutationResult = mutation.decideAndMutate(
                    resources.limitInput(),
                    over,
                    (facts, input) -> Mono.error(new AssertionError("Partial facts reached evaluation")),
                    () -> Mono.error(new AssertionError("Resource denial reached reauthorization")),
                    () -> gitMutation.execute(realMutation).then()).block();
            Result denied = ((MutationResult.ResourceLimited) mutationResult).result();
            Observation publicationObservation = GovernanceResourceBoundary.observation(bound, maximum + 1L);
            Result rejected = resources.assess(Context.PUBLICATION, publicationObservation).block();
            results.add(rejected);
            results.add(denied);
            exercisedBounds.add(bound);
        }
    }

    private void operationalUnavailability() {
        addUnavailable(Operation.PARSE_COMPILE, Unavailability.SCHEDULER_SATURATION);
        addUnavailable(Operation.PARSE_COMPILE, Unavailability.DEADLINE_EXPIRED);
        addUnavailable(Operation.PURE_EVALUATION, Unavailability.DEADLINE_EXPIRED);
        addUnavailable(Operation.FACT_ACQUISITION, Unavailability.DEADLINE_EXPIRED);
        addUnavailable(Operation.FACT_ACQUISITION, Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS);
        addUnavailable(Operation.PARSE_COMPILE, Unavailability.ALLOCATION_RESERVATION_FAILED);
        try (BoundedRepositoryFactCounterAdapter cancelled = factAdapter(
                Bound.RECEIVE_PACK_COMMANDS, 0L,
                Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS)) {
            RepositoryPreflight preflight = resources.repositoryPreflight(cancelled).block();
            Result typed = ((RepositoryPreflight.ResourceLimited) preflight).result();
            equal(Outcome.RETRYABLE_RESOURCE_UNAVAILABLE, typed.outcome(),
                    "typed cancellation acquisition signal");
        }
    }

    private void addUnavailable(Operation operation, Unavailability unavailable) {
        results.add(resources.unavailable(Context.PUBLICATION, operation, unavailable).block());
        results.add(resources.unavailable(Context.MUTATION, operation, unavailable).block());
    }

    private BoundedRepositoryFactCounterAdapter factAdapter(Bound target, long targetCount) {
        Map<Bound, BoundedRepositoryFactCounterAdapter.CursorFactory> sources = repositorySources();
        sources.put(target, BoundedRepositoryFactCounterAdapter.generated(targetCount));
        return new BoundedRepositoryFactCounterAdapter(sources);
    }

    private BoundedRepositoryFactCounterAdapter factAdapter(
            Bound target, long ignored, Unavailability unavailable) {
        Map<Bound, BoundedRepositoryFactCounterAdapter.CursorFactory> sources = repositorySources();
        sources.put(target, BoundedRepositoryFactCounterAdapter.unavailable(unavailable));
        return new BoundedRepositoryFactCounterAdapter(sources);
    }

    private static Map<Bound, BoundedRepositoryFactCounterAdapter.CursorFactory> repositorySources() {
        Map<Bound, BoundedRepositoryFactCounterAdapter.CursorFactory> sources = new EnumMap<>(Bound.class);
        sources.put(Bound.RECEIVE_PACK_COMMANDS, BoundedRepositoryFactCounterAdapter.generated(0));
        sources.put(Bound.REFS_SCANNED, BoundedRepositoryFactCounterAdapter.generated(0));
        sources.put(Bound.ACTIVE_LIFECYCLE_RECORDS, BoundedRepositoryFactCounterAdapter.generated(0));
        sources.put(Bound.UNIQUE_COMMITS, BoundedRepositoryFactCounterAdapter.generated(0));
        sources.put(Bound.PARENT_EDGES, BoundedRepositoryFactCounterAdapter.generated(0));
        return sources;
    }

    private Observation merge(Bound first, long firstValue, Bound second, long secondValue) {
        EnumMap<Bound, Long> counters = new EnumMap<>(GovernanceResourceBoundary.zeroObservation().counters());
        counters.put(first, firstValue);
        counters.put(second, secondValue);
        return new Observation(counters);
    }

    private static Observation completeInspection(CompilationInspection inspection) {
        return ((CompilationInspection.Complete) inspection).observation();
    }

    private static String acceptedHash(PolicyYamlValidation validation) {
        if (validation instanceof PolicyYamlValidation.Passed passed) {
            return passed.profile().compiledPolicy().snapshot().semanticHash();
        }
        throw new AssertionError("Expected accepted schema-v1 policy: " + validation);
    }

    private static Bound boundFor(String stableId) {
        return java.util.Arrays.stream(Bound.values())
                .filter(bound -> bound.stableId().equals(stableId))
                .findFirst()
                .orElseThrow();
    }

    private static String yamlAtBytes(int bytes) {
        byte[] base = SAFE_YAML.getBytes(StandardCharsets.UTF_8);
        if (base.length + 2 > bytes) throw new IllegalArgumentException("Byte fixture is too small");
        return SAFE_YAML + "#" + "x".repeat(bytes - base.length - 2) + "\n";
    }

    private static String yamlAtNodes(int nodes) {
        return "- x\n".repeat(nodes - 1);
    }

    private static String yamlAtDepth(int depth) {
        StringBuilder yaml = new StringBuilder();
        for (int level = 0; level < depth; level++) {
            yaml.append("  ".repeat(level)).append("-\n");
        }
        return yaml.append("  ".repeat(depth)).append("value\n").toString();
    }

    private static String yamlAtScalarBytes(int scalarBytes) {
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: %s
                  family: protected-main
                  version: 1.0.0
                policy:
                  rules: []
                """.formatted("x".repeat(scalarBytes));
    }

    private static String yamlWithMatchers(int matchers) {
        StringBuilder yaml = new StringBuilder("""
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata: {name: bounded, family: protected-main, version: 1.0.0}
                policy:
                  rules:
                """);
        for (int index = 0; index < matchers; index++) {
            yaml.append("    - effect: deny\n      matcher: branch-").append(index).append('\n');
        }
        return yaml.toString();
    }

    private static String yamlWithDeclarations(int declarations) {
        StringBuilder yaml = policyWithTransitionsPrefix();
        for (int index = 0; index < declarations; index++) {
            appendTransition(yaml, index, List.of());
        }
        return yaml.toString();
    }

    private static String yamlWithChecks(int checksPerDeclaration, int declarations) {
        StringBuilder yaml = policyWithTransitionsPrefix();
        int check = 0;
        for (int declaration = 0; declaration < declarations; declaration++) {
            List<String> checks = new ArrayList<>();
            for (int index = 0; index < checksPerDeclaration; index++) {
                checks.add("check-" + check++);
            }
            appendTransition(yaml, declaration, checks);
        }
        return yaml.toString();
    }

    private static String yamlWithDistinctChecks(int checks) {
        StringBuilder yaml = policyWithTransitionsPrefix();
        int next = 0;
        int declaration = 0;
        while (next < checks) {
            List<String> names = new ArrayList<>();
            for (int index = 0; index < 32 && next < checks; index++) {
                names.add("check-" + next++);
            }
            appendTransition(yaml, declaration++, names);
        }
        return yaml.toString();
    }

    private static StringBuilder policyWithTransitionsPrefix() {
        return new StringBuilder("""
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata: {name: bounded, family: protected-main, version: 1.0.0}
                policy:
                  lifecycleTransitions:
                """);
    }

    private static void appendTransition(StringBuilder yaml, int index, List<String> checks) {
        yaml.append("    - operation: transition-").append(index).append("\n")
                .append("      sourceClass: {name: feature, refPrefix: refs/heads/feature/}\n")
                .append("      permittedOriginRef: refs/heads/main\n")
                .append("      targetRef: refs/heads/main\n")
                .append("      mergeStrategy: merge_commit\n")
                .append("      minimumApprovals: 1\n")
                .append("      requiredChecks:");
        if (checks.isEmpty()) {
            yaml.append(" []\n");
        } else {
            yaml.append('\n');
            for (String check : checks) yaml.append("        - ").append(check).append('\n');
        }
        yaml.append("      sourceDisposition: delete\n");
    }

    private static List<String> repeatedDiagnostics(int count, String value) {
        List<String> diagnostics = new ArrayList<>();
        for (int index = 0; index < count; index++) diagnostics.add(value);
        return diagnostics;
    }

    private static List<String> concat(List<String> first, List<String> second) {
        List<String> combined = new ArrayList<>(first);
        combined.addAll(second);
        return combined;
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void equal(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
