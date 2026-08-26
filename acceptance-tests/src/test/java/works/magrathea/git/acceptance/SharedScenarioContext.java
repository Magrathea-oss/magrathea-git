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
     * {@code RestHalApiAndSafeProblemsSteps} for the REQ-WEB-017 safe-404 exchange
     * and by {@code RepositoryRestSteps} for the REQ-WEB-021..029 repository REST
     * slice.
     */
    public static NamespaceCatalogRestAcceptanceHarness namespaceCatalogRestHarness;

    /**
     * The real repository REST response body (created/fetched/listed) captured by
     * {@code RepositoryRestSteps}, so shared steps that read a single response
     * (e.g. "it contains no recursive descendant tree", "production code does not
     * block") can assert against the repository representation too.
     */
    public static java.util.Map<String, Object> repositoryResponse;

    /**
     * The real repository problem response captured by {@code RepositoryRestSteps}
     * (REQ-WEB-024/025/026) so the shared RFC 9457 problem-shape steps in
     * {@code RestHalApiAndSafeProblemsSteps} assert against the real server body.
     */
    public static java.util.Map<String, Object> repositoryProblemResponse;

    /**
     * The real repository problem media type captured by {@code RepositoryRestSteps}
     * (REQ-WEB-024/025/026).
     */
    public static String repositoryProblemMediaType;

    /**
     * The absent-repository 404 body captured by the shared
     * {@code RestHalApiAndSafeProblemsSteps#apiRejectsRequest} branch for
     * REQ-WEB-026, compared against the existing-unreadable body.
     */
    public static java.util.Map<String, Object> repositoryAbsentProblemBody;

    /**
     * True while a repository REST problem scenario (REQ-WEB-024/025/026) is
     * active, so the shared problem-shape and 409/403 steps read the shared
     * repository problem instead of the group/API-synthesized one.
     */
    public static boolean repositoryProblemScenario;

    /**
     * The repository problem kind for stability re-checks: {@code sibling-conflict}
     * (REQ-WEB-024) or {@code resource-not-found} (REQ-WEB-026).
     */
    public static String repositoryProblemKind;

    /** Stable parent GroupId of a sibling-conflict repository attempt (REQ-WEB-024). */
    public static String repositoryProblemParentId;

    /** Admitted repository name of a sibling-conflict attempt (REQ-WEB-024). */
    public static String repositoryProblemName;

    /** Stable repository identity of an absent/unreadable 404 fetch (REQ-WEB-026). */
    public static String repositoryProblemId;

    /**
     * True while the repository-sibling scenario (REQ-WEB-024) is active so the
     * shared "one child group and one repository share one sibling slug namespace"
     * step seeds a free sibling slug instead of the group-collision one.
     */
    public static boolean repositorySiblingScenario;

    /**
     * Stable repository identity of the seeded existing-unreadable repository used
     * by the shared {@code apiRejectsRequest} branch (REQ-WEB-026).
     */
    public static String repositoryExistingId;

    /**
     * Stable GroupId of each seeded subgroup (keyed by canonical path), set by
     * {@code RepositoryRestSteps} so shared steps (e.g. NamespaceCatalogSteps' "it
     * is listed in the {string} group") can drive the real repository listing for
     * REQ-WEB-023.
     */
    public static java.util.Map<String, works.magrathea.git.namespace.catalog.domain.GroupId> repositorySeededGroupIds;

    /**
     * Focused in-process production-security harness for the REQ-WEB-022 READY
     * creation and exact-replay slice.
     */
    public static ReqWeb022ReadyCreationAcceptanceHarness reqWeb022ReadyCreationHarness;
}
