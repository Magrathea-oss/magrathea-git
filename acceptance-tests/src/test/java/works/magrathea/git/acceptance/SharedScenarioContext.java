package works.magrathea.git.acceptance;

/**
 * Shared static context for passing values between step definition classes
 * when Cucumber's instance-per-class model makes direct sharing impossible.
 */
public final class SharedScenarioContext {

    private SharedScenarioContext() {
    }

    /** The canonical repository path set by the Given step. */
    public static String canonicalPath;

    /** The bound profile family set by the repository-is-bound-to Given step. */
    public static String boundFamily;

    /** The bound profile version set by the repository-is-bound-to Given step. */
    public static String boundVersion;

    /** The candidate profile family set by compatible-version-available Given step. */
    public static String candidateFamily;

    /** The candidate profile version set by compatible-version-available Given step. */
    public static String candidateVersion;

    /** The candidate profile semantic hash set by compatible-version-available Given step. */
    public static String candidateHash;

    /**
     * The real RouterFunction acceptance harness for the namespace-catalog group
     * REST slice. Created by {@code VanillaGraphicalWebSteps} and read by
     * {@code RestHalApiAndSafeProblemsSteps} for the REQ-WEB-017 safe-404 exchange.
     */
    public static NamespaceCatalogRestAcceptanceHarness namespaceCatalogRestHarness;
}
