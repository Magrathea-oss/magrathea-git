package works.magrathea.git.architecture.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import org.springframework.context.annotation.Bean;
import works.magrathea.git.bootstrap.LocalCatalogConfiguration;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;

/** Story-level architecture checks over compiled dependencies, not source-text conventions. */
public final class ArchitectureBoundarySteps {
    private static final Pattern DEPENDENCY = Pattern.compile("^\\s*(\\S+)\\s+->\\s+(\\S+)\\s+.*$");
    private Path browsingClass;

    @Given("the compiled repository browsing adapter and LOCAL open runtime composition")
    public void compiledBoundary() throws Exception {
        inspect(RepositoryBrowsingRestHandler.class);
    }

    @Given("the compiled pull request HTTP adapter")
    public void compiledReviewBoundary() throws Exception {
        inspect(PullRequestRestHandler.class);
    }

    private void inspect(Class<?> adapter) throws Exception {
        String name = adapter.getSimpleName() + ".class";
        try (var bytecode = adapter.getResourceAsStream(name)) {
            require(bytecode != null, "The compiled browsing adapter is missing");
            browsingClass = Files.createTempDirectory("magrathea-read-boundary-").resolve(name);
            Files.copy(bytecode, browsingClass);
        }
    }

    @After("@REQ-ARCH-001 or @REQ-ARCH-004")
    public void releaseBytecode() throws Exception {
        if (browsingClass != null) {
            Files.deleteIfExists(browsingClass);
            Files.deleteIfExists(browsingClass.getParent());
        }
    }

    @Then("the browsing adapter depends on Git application contracts without Namespace Catalog or storage dependencies")
    public void thinAdapter() {
        List<String> dependencies = dependencies(browsingClass);
        require(dependencies.stream().anyMatch(type -> type.startsWith("works.magrathea.git.git.repository.application.")),
                "The adapter has no Git application delegation");
        List<String> violations = dependencies.stream()
                .filter(type -> type.startsWith("works.magrathea.git."))
                .filter(type -> !type.startsWith("works.magrathea.git.git.repository.application.")
                        && !type.startsWith("works.magrathea.git.web.experience.adapter."))
                .toList();
        require(violations.isEmpty(), "Browsing HTTP crosses its application boundary: " + violations);
    }

    @Then("its only product dependencies are Code Review application contracts and web presentation")
    public void thinReviewAdapter() {
        var types = dependencies(browsingClass);
        var violations = types.stream().filter(name -> name.startsWith("works.magrathea.git."))
                .filter(name -> !name.startsWith("works.magrathea.git.code.review.application.")
                        && !name.startsWith("works.magrathea.git.web.experience.adapter.")).toList();
        require(violations.isEmpty(), "Pull request HTTP crosses Code Review: " + violations);
        require(types.stream().anyMatch(name -> name.startsWith("works.magrathea.git.code.review.application.")),
                "No Code Review application boundary");
    }

    @Then("runtime composition exposes no route-based browsing or route-based read authorization bean")
    public void stableComposition() {
        List<String> violations = Arrays.stream(LocalCatalogConfiguration.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Bean.class))
                .filter(method -> method.getReturnType() == RepositoryBrowsingUseCases.class
                        || method.getReturnType() == RepositoryReadAuthorizationPort.class)
                .map(java.lang.reflect.Method::getName).toList();
        require(violations.isEmpty(), "Runtime still composes route-based read authority: " + violations);
    }

    private static List<String> dependencies(Path classes) {
        ToolProvider tool = ToolProvider.findFirst("jdeps")
                .orElseThrow(() -> new AssertionError("Architecture verification requires a full JDK with jdeps"));
        StringWriter output = new StringWriter();
        StringWriter error = new StringWriter();
        int exit = tool.run(new PrintWriter(output), new PrintWriter(error),
                "--multi-release", "21", "-verbose:class", "-filter:none", "--class-path", System.getProperty("java.class.path"), classes.toString());
        require(exit == 0, "jdeps failed: " + error + output);
        return output.toString().lines().map(DEPENDENCY::matcher).filter(java.util.regex.Matcher::matches)
                .map(match -> match.group(2)).filter(type -> type.contains(".")).distinct().sorted().toList();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
