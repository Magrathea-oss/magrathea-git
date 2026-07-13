package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import works.magrathea.git.governance.application.InitialProfileCatalog;
import works.magrathea.git.governance.application.InitialProfileCatalogQuery;
import works.magrathea.git.governance.application.PolicyYamlValidator;
import works.magrathea.git.governance.application.ViewInitialProfileCatalogUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;

public final class InitialGovernanceCatalogSteps {

    private static final List<String> RESOURCES = List.of(
            "/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml",
            "/works/magrathea/git/governance/profiles/protected-main-via-pr-1.0.0.yaml",
            "/works/magrathea/git/governance/profiles/classic-1.0.0.yaml");

    private final AtomicInteger validationCalls = new AtomicInteger();
    private ClasspathBundledPolicyProfileLoader loader;
    private ViewInitialProfileCatalogUseCase useCase;
    private InitialProfileCatalog catalog;

    @Before("@REQ-GOV-002 or @REQ-GOV-003")
    public void prepareInitialCatalog() {
        var publicEngine = new StrictPolicyYamlValidator();
        PolicyYamlValidator observedPublicEngine = yaml -> {
            validationCalls.incrementAndGet();
            return publicEngine.validate(yaml);
        };
        loader = new ClasspathBundledPolicyProfileLoader(observedPublicEngine);
        useCase = new ViewInitialProfileCatalogUseCase(loader);
    }

    @After("@REQ-GOV-002 or @REQ-GOV-003")
    public void closeInitialCatalog() {
        loader.close();
    }

    @When("{string} views the profile catalog while creating a repository")
    public void viewCatalog(String principal) {
        catalog = requireCatalog(useCase.view(new InitialProfileCatalogQuery(principal)).block());
    }

    @Then("the catalog presents these profile families in order:")
    public void catalogFamiliesInOrder(DataTable expectedFamilies) {
        List<String> expected = expectedFamilies.asMaps().stream()
                .map(row -> row.get("family"))
                .toList();
        List<String> actual = catalog.entries().stream()
                .map(InitialProfileCatalog.Entry::family)
                .toList();
        requireEqual(expected, actual, "catalog family order");
        require(catalog.entries().stream().allMatch(entry -> entry.version().equals("1.0.0")),
                "every bundled version to be 1.0.0");
    }

    @Then("no profile is selected merely because it appears first")
    public void noDefaultSelection() {
        require(catalog.entries().stream().noneMatch(InitialProfileCatalog.Entry::selected),
                "every catalog entry to have selected=false");
        try {
            catalog.entries().add(catalog.entries().getFirst());
            throw new AssertionError("Expected immutable catalog entries");
        } catch (UnsupportedOperationException expected) {
            // List.copyOf is the catalog's immutable application boundary.
        }
    }

    @Given("the bundled Git Flow, protected-main-via-PR, and classic YAML artifacts are installed")
    public void bundledArtifactsAreInstalled() {
        for (String resource : RESOURCES) {
            require(InitialGovernanceCatalogSteps.class.getResource(resource) != null,
                    "classpath resource " + resource);
        }
    }

    @When("the platform validates and compiles the initial catalog")
    public void validateAndCompileInitialCatalog() {
        catalog = requireCatalog(useCase.view(new InitialProfileCatalogQuery("platform")).block());
        requireEqual(3, validationCalls.get(), "public validator invocation count");
    }

    @Then("each artifact uses the same public schema, validation, normalization, compilation, and hashing path")
    public void samePublicCompilationPath() {
        requireEqual(3, catalog.entries().size(), "compiled profile count");
        requireEqual(1L, catalog.entries().stream()
                .map(entry -> entry.compiledSnapshot().schemaId())
                .distinct()
                .count(), "schema identity count");
        requireEqual(1L, catalog.entries().stream()
                .map(entry -> entry.compiledSnapshot().compilerId())
                .distinct()
                .count(), "compiler identity count");
        for (InitialProfileCatalog.Entry entry : catalog.entries()) {
            requireEqual(entry.compiledSnapshot().semanticHash(), entry.semanticHash(),
                    "displayed compiled semantic hash for " + entry.family());
        }
    }

    @Then("no bundled profile receives a private predicate, effect, precedence, or bypass")
    public void noPrivateEvaluatorSemantics() {
        for (InitialProfileCatalog.Entry entry : catalog.entries()) {
            var snapshot = entry.compiledSnapshot();
            CompiledPolicy publicPolicy;
            if (snapshot.bootstrapDeclaration().isPresent()
                    && snapshot.pullRequestMergeDeclaration().isPresent()) {
                publicPolicy = new CompiledPolicy(
                        snapshot.canonicalRules(), snapshot.bootstrapDeclaration().orElseThrow(),
                        snapshot.pullRequestMergeDeclaration().orElseThrow());
            } else if (snapshot.bootstrapDeclaration().isPresent()) {
                publicPolicy = new CompiledPolicy(
                        snapshot.canonicalRules(), snapshot.bootstrapDeclaration().orElseThrow());
            } else if (snapshot.pullRequestMergeDeclaration().isPresent()) {
                publicPolicy = CompiledPolicy.withPullRequestMerge(
                        snapshot.canonicalRules(), snapshot.pullRequestMergeDeclaration().orElseThrow());
            } else {
                publicPolicy = new CompiledPolicy(snapshot.canonicalRules());
            }
            requireEqual(snapshot, publicPolicy.snapshot(),
                    "snapshot determined only by public declarations for " + entry.family());
        }
    }

    private static InitialProfileCatalog requireCatalog(InitialProfileCatalog value) {
        if (value == null) {
            throw new AssertionError("Expected an initial profile catalog");
        }
        return value;
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
