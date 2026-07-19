package works.magrathea.git.acceptance;

import io.cucumber.java.en.Given;
import java.util.Objects;
import java.util.function.BiConsumer;

/** Shared glue for the route-resolution phrase used by governed push scenarios. */
public final class CanonicalRepositoryRouteSteps {

    private static final ThreadLocal<BiConsumer<String, String>> ACTIVE_RESOLVER =
            new ThreadLocal<>();

    static void install(BiConsumer<String, String> resolver) {
        ACTIVE_RESOLVER.set(Objects.requireNonNull(resolver, "resolver"));
    }

    static void clear() {
        ACTIVE_RESOLVER.remove();
    }

    @Given("canonical repository route {string} resolves to stable repository identity {string}")
    public void canonicalRouteResolvesToStableIdentity(String route, String repositoryLabel) {
        BiConsumer<String, String> resolver = ACTIVE_RESOLVER.get();
        if (resolver == null) {
            throw new AssertionError("No governed-push route resolver is active");
        }
        resolver.accept(route, repositoryLabel);
    }
}
