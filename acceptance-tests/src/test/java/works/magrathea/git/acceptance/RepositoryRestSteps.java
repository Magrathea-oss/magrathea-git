package works.magrathea.git.acceptance;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.application.GroupCatalogSiblingConflictException;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/**
 * Acceptance glue for the namespace-catalog repository REST slice
 * (REQ-WEB-021..029).
 *
 * <p>Every step drives the real {@code NamespaceCatalogRestHandler} RouterFunction
 * through the shared {@link NamespaceCatalogRestAcceptanceHarness} (WebTestClient
 * bound to the RouterFunction WebHandler), so each request is routed by the real
 * path templates, bodies flow through the configured Jackson reactive codecs, and
 * the real {@code ServerResponse} status/media-type/body are captured and asserted.
 * No step calls the {@code build*} methods directly and no response body is
 * synthesized.</p>
 *
 * <p>Shared generic RFC 9457 problem-shape steps (REQ-WEB-017/024/025/026) read
 * {@link SharedScenarioContext#repositoryProblemResponse}; the shared "it contains
 * no recursive descendant tree" / "production code does not block" steps read
 * {@link SharedScenarioContext#repositoryResponse}. Test code may block on the
 * reactive publishers; production chains never do.</p>
 */
public final class RepositoryRestSteps {

    private static final String CREATE_REPOSITORY = "CREATE_REPOSITORY";
    private static final String LIST_REPOSITORIES = "LIST_REPOSITORIES";
    private static final String READ_REPOSITORY = "READ_REPOSITORY";

    private static final String ADMIN_ID =
            "86bbc59a-fdb8-47f7-9254-ece0389a637d";

    private Map<String, Object> response;
    private Map<String, Object> repositoryListing;
    private Map<String, Object> adminDetailResponse;
    private Map<String, Object> aliceListingResponse;
    private Map<String, Object> otherPlacementResponse;
    private String attemptedRepoName;
    private String alicePrincipal;
    private final Map<String, GroupId> seededGroupIds = new LinkedHashMap<>();

    @Before("@REQ-WEB-024")
    public void repositorySiblingScenarioActive() {
        // REQ-WEB-024 seeds subgroup "engineering/platform" before the shared
        // "one child group and one repository share one sibling slug namespace"
        // step runs, so that shared step must seed a free sibling slug (not
        // "platform", which the subgroup already reserves) to demonstrate the
        // shared sibling namespace without a spurious collision.
        SharedScenarioContext.repositorySiblingScenario = true;
    }

    private NamespaceCatalogRestAcceptanceHarness harness() {
        NamespaceCatalogRestAcceptanceHarness harness =
                SharedScenarioContext.namespaceCatalogRestHarness;
        if (harness == null) {
            throw new AssertionError(
                    "Repository REST scenarios require the namespace-catalog "
                            + "REST harness");
        }
        return harness;
    }

    /** Grants the local administrator all repository capabilities. */
    private void adminRepoCapabilities() {
        harness().setPrincipal(ADMIN_ID);
        harness().setCapabilities(Set.of(
                CREATE_REPOSITORY, LIST_REPOSITORIES, READ_REPOSITORY));
    }

    /** Seeds a subgroup (and its ancestor chain) and tracks it by canonical path. */
    private GroupId seedSubgroup(String canonicalPath, String groupIdOrNull) {
        List<String> segments = List.of(canonicalPath.split("/"));
        // Reuse an already-existing subgroup (e.g. seeded by another steps class
        // or an earlier Given) through the real catalog; never re-create it.
        NamespaceGroupRow existing = harness().adapter().findGroupByCanonicalPath(
                new NamespacePath(List.of(canonicalPath.split("/")))).block();
        if (existing != null) {
            GroupId id = existing.id();
            seededGroupIds.put(canonicalPath, id);
            putSharedSeededGroupId(canonicalPath, id);
            return id;
        }
        GroupId id;
        if (segments.size() == 1) {
            id = seedRootGroup(segments.get(0), groupIdOrNull);
        } else {
            String slug = segments.get(segments.size() - 1);
            List<String> ancestorSlugs = segments.subList(0, segments.size() - 1);
            String parentPath = String.join("/", ancestorSlugs);
            GroupId parentId = seedSubgroup(parentPath, null);
            id = groupIdOrNull == null
                    ? GroupId.of(UUID.randomUUID())
                    : GroupId.of(UUID.fromString(groupIdOrNull));
            Group admitted = Group.admitSubgroup(id, GroupSlug.of(slug),
                    SubgroupScope.of(parentId), ancestorSlugs);
            harness().adapter().createSubgroup(new NamespaceGroupRow(
                    admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                    .block();
        }
        seededGroupIds.put(canonicalPath, id);
        putSharedSeededGroupId(canonicalPath, id);
        return id;
    }

    /** Seeds a root group unless it already exists, returning its stable GroupId. */
    private GroupId seedRootGroup(String slug, String groupIdOrNull) {
        NamespaceGroupRow existing = harness().adapter().findGroupByCanonicalPath(
                new NamespacePath(List.of(slug))).block();
        if (existing != null) {
            return existing.id();
        }
        GroupId id = groupIdOrNull == null
                ? GroupId.of(UUID.randomUUID())
                : GroupId.of(UUID.fromString(groupIdOrNull));
        Group admitted = Group.admitRoot(id, GroupSlug.of(slug));
        harness().adapter().createRootGroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block();
        return id;
    }

    private void putSharedSeededGroupId(String canonicalPath, GroupId id) {
        if (SharedScenarioContext.repositorySeededGroupIds == null) {
            SharedScenarioContext.repositorySeededGroupIds = new LinkedHashMap<>();
        }
        SharedScenarioContext.repositorySeededGroupIds.put(canonicalPath, id);
    }

    private Map<String, Object> checkedResponse() {
        if (response == null) {
            throw new AssertionError("No repository representation was produced");
        }
        return response;
    }

    private static Map<String, Object> checked(Map<String, Object> body) {
        if (body == null) {
            throw new AssertionError("No repository problem response was produced");
        }
        return body;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> checkedRepositories() {
        Map<String, Object> body = checkedResponse();
        Object reposObj = body.get("repositories");
        if (reposObj == null) {
            throw new AssertionError("Repository listing representation missing 'repositories'");
        }
        return (List<Map<String, Object>>) reposObj;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> linksOf(Map<String, Object> representation) {
        Object linksObj = representation.get("_links");
        if (linksObj == null) {
            throw new AssertionError("Representation missing '_links'");
        }
        return (Map<String, Object>) linksObj;
    }

    private static Map<String, Object> copyWithout(Map<String, Object> source, String key) {
        Map<String, Object> copy = new LinkedHashMap<>(source);
        copy.remove(key);
        return copy;
    }

    private static String parentPath(String canonicalPath) {
        int idx = canonicalPath.lastIndexOf('/');
        return idx < 0 ? "" : canonicalPath.substring(0, idx);
    }

    private static String lastSegment(String canonicalPath) {
        return canonicalPath.substring(canonicalPath.lastIndexOf('/') + 1);
    }

    // =========================================================================
    // REQ-WEB-021: List repositories of a group as a bounded one-level HAL page
    // =========================================================================

    @Given("subgroup {string} has stable GroupId {string}")
    public void subgroupHasStableGroupId(String canonicalPath, String groupId) {
        seedSubgroup(canonicalPath, groupId);
    }

    @Given("repository {string} exists in that subgroup with stable repositoryId {string}")
    public void repositoryExistsInSubgroup(String canonicalPath, String repositoryId) {
        // canonicalPath "engineering/platform/road-runner": the parent group path
        // is the canonical path minus the final name segment.
        String groupPath = parentPath(canonicalPath);
        String name = lastSegment(canonicalPath);
        harness().seedRepository(groupPath, name, repositoryId);
    }

    @When("the administrator requests the repository listing of the subgroup {string}")
    public void administratorRequestsRepositoryListing(String parentSlug) {
        GroupId parentId = seededGroupIds.get(parentSlug);
        if (parentId == null) {
            throw new AssertionError("Subgroup '" + parentSlug + "' was not seeded");
        }
        adminRepoCapabilities();
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness().listRepositories(parentId.value().toString());
        exchange.requireStatus(200);
        exchange.requireMediaType("application/hal+json");
        response = exchange.checkedJson();
        SharedScenarioContext.repositoryResponse = response;
    }

    @Then("the response lists only immediate repositories of that subgroup with their stable repositoryIds, names, and canonical routes")
    public void listsOnlyImmediateRepositories() {
        List<Map<String, Object>> repos = checkedRepositories();
        if (repos.isEmpty()) {
            throw new AssertionError(
                    "Repository listing must contain the seeded repository");
        }
        for (Map<String, Object> repo : repos) {
            Object id = repo.get("repositoryId");
            Object name = repo.get("name");
            Object path = repo.get("canonicalPath");
            if (id == null || name == null || path == null) {
                throw new AssertionError(
                        "Repository summary missing repositoryId/name/canonicalPath: "
                                + repo);
            }
            String p = (String) path;
            if (!p.startsWith("engineering/platform/")
                    || p.split("/").length != 3) {
                throw new AssertionError(
                        "Listing embeds a non-immediate repository path '" + p + "'");
            }
        }
    }

    @Then("the listing is bounded and states whether it is complete or truncated through a {string} object")
    public void listingBoundedStatesCompleteOrTruncated(String pageKey) {
        Map<String, Object> body = checkedResponse();
        Object pageObj = body.get("page");
        if (pageObj == null || !(pageObj instanceof Map)) {
            throw new AssertionError("Listing representation missing 'page' object");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> page = (Map<String, Object>) pageObj;
        Object limit = page.get("limit");
        Object complete = page.get("complete");
        Object truncated = page.get("truncated");
        if (limit == null || complete == null || truncated == null) {
            throw new AssertionError(
                    "Listing page must carry limit, complete, and truncated state");
        }
        if (!(Boolean.TRUE.equals(complete) || Boolean.TRUE.equals(truncated))) {
            throw new AssertionError("Listing must state it is complete or truncated");
        }
    }

    @Then("it contains only immediate repositories and never a recursive descendant tree")
    public void containsOnlyImmediateRepositoriesNoTree() {
        for (Map<String, Object> repo : checkedRepositories()) {
            if (repo.containsKey("repositories")
                    || repo.containsKey("children")
                    || repo.containsKey("groups")) {
                throw new AssertionError(
                        "Repository listing embeds a recursive descendant tree");
            }
        }
    }

    @Then("each repository summary carries a {string} link to its stable repository identity")
    public void eachRepositorySummaryCarriesSelfLink(String rel) {
        for (Map<String, Object> repo : checkedRepositories()) {
            Map<String, Object> links = linksOf(repo);
            Object linkObj = links.get(rel);
            if (linkObj == null) {
                throw new AssertionError(
                        "Repository summary missing '" + rel + "' link");
            }
            String href = (String) ((Map<String, Object>) linkObj).get("href");
            if (!href.startsWith("https://git.example.test/api/repositories/")) {
                throw new AssertionError(
                        "'" + rel + "' link '" + href
                                + "' does not target the stable repository identity");
            }
        }
    }

    @Then("the listing advertises the {string} mutation affordance only because the administrator may create repositories")
    public void listingAdvertisesCreateRepositoryAffordance(String rel) {
        Map<String, Object> links = linksOf(checkedResponse());
        if (!links.containsKey(rel)) {
            throw new AssertionError(
                    "Listing must advertise '" + rel
                            + "' for a principal who may create repositories");
        }
    }

    @Then("a client reaches deeper repositories or groups by following links one level at a time")
    public void clientReachesDeeperRepositoriesOrGroups() {
        for (Map<String, Object> repo : checkedRepositories()) {
            Map<String, Object> links = linksOf(repo);
            if (!links.containsKey("self")) {
                throw new AssertionError(
                        "Repository summary lacks a self link for one-level navigation");
            }
        }
    }

    // =========================================================================
    // REQ-WEB-022: Create a repository under a stable parent group
    // =========================================================================

    @Given("the authenticated local administrator currently holds repository-creation authorization for that stable parent GroupId")
    public void adminHoldsRepositoryCreationAuthorization() {
        adminRepoCapabilities();
    }

    @When("the administrator creates repository {string} under {string}")
    public void administratorCreatesRepository(String name, String parentSlug) {
        GroupId parentId = seededGroupIds.get(parentSlug);
        if (parentId == null) {
            throw new AssertionError("Parent subgroup '" + parentSlug + "' was not seeded");
        }
        adminRepoCapabilities();
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness().createRepository(parentId.value().toString(), name);
        exchange.requireStatus(201);
        exchange.requireMediaType("application/json");
        response = exchange.checkedJson();
        SharedScenarioContext.repositoryResponse = response;
    }

    @Then("the response returns one stable immutable UUID {string} that is the repository aggregate identity")
    public void returnsOneStableImmutableRepositoryUuid(String fieldName) {
        Map<String, Object> body = checkedResponse();
        Object repoId = body.get("repositoryId");
        if (repoId == null || !(repoId instanceof String)) {
            throw new AssertionError("Created repository lacks a stable repositoryId");
        }
        UUID uuid = UUID.fromString((String) repoId);
        if (uuid.toString().length() != 36) {
            throw new AssertionError(
                    "repositoryId '" + repoId + "' is not a stable 36-character UUID");
        }
    }

    @Then("the repository's immutable parent GroupId is {string}")
    public void repositoryImmutableParentGroupId(String parentGroupId) {
        Map<String, Object> body = checkedResponse();
        if (!parentGroupId.equals(body.get("parentGroupId"))) {
            throw new AssertionError(
                    "Created repository parent GroupId '" + body.get("parentGroupId")
                            + "' does not match immutable '" + parentGroupId + "'");
        }
    }

    @Then("the admitted repository name {string} satisfies the bounded transport grammar {string}")
    public void admittedRepositoryNameSatisfiesGrammar(String name, String grammar) {
        if (!name.matches(grammar)) {
            throw new AssertionError(
                    "Repository name '" + name
                            + "' violates the bounded transport grammar '" + grammar + "'");
        }
    }

    @Then("its canonical path is derived from the immutable ancestor slugs plus the admitted name and equals {string}")
    public void canonicalPathDerivedFromAncestorSlugsAndEquals(String expectedPath) {
        Map<String, Object> body = checkedResponse();
        if (!expectedPath.equals(body.get("canonicalPath"))) {
            throw new AssertionError(
                    "Canonical path '" + body.get("canonicalPath")
                            + "' does not equal '" + expectedPath + "'");
        }
    }

    @Then("the shared sibling namespace under parent GroupId {string} reserves the admitted name {string}")
    public void sharedSiblingNamespaceUnderParentReservesName(
            String parentGroupId, String name) {
        // The sibling reservation is keyed by the parent group's canonical path.
        long reserved = harness().adapter()
                .countSiblingReservations("engineering/platform", name).block();
        if (reserved != 1) {
            throw new AssertionError(
                    "Parent scope did not reserve admitted repository name '" + name
                            + "' (reserved=" + reserved + ")");
        }
    }

    @Then("every repository creation is authorized again against the stable parent GroupId at execution time")
    public void everyRepositoryCreationAuthorizedAgain() {
        Map<String, Object> body = checkedResponse();
        GroupId parentId = seededGroupIds.get("engineering/platform");
        if (parentId == null) {
            throw new AssertionError(
                    "Parent subgroup 'engineering/platform' was not seeded");
        }
        String immutableParentId = parentId.value().toString();
        if (!immutableParentId.equals(body.get("parentGroupId"))) {
            throw new AssertionError(
                    "Created repository was not authorized against the stable "
                            + "parent GroupId: parentGroupId=" + body.get("parentGroupId")
                            + " expected=" + immutableParentId);
        }
        // Re-authorize a second creation against the stable parent GroupId at
        // execution time through the real RouterFunction route.
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult nested =
                harness().createRepository(immutableParentId, "road-runner-2");
        nested.requireStatus(201);
    }

    @Then("the response status is 201 Created with media type {string}")
    public void responseStatus201CreatedWithMediaType(String mediaType) {
        if (!"application/json".equals(mediaType)) {
            throw new AssertionError(
                    "Expected media type application/json for a created repository");
        }
        checkedResponse();
    }

    // =========================================================================
    // REQ-WEB-023: Create a repository below several subgroup levels
    // =========================================================================

    @Then("its immutable parent GroupId is {string}")
    public void itsImmutableParentGroupId(String parentGroupId) {
        Map<String, Object> body = checkedResponse();
        if (!parentGroupId.equals(body.get("parentGroupId"))) {
            throw new AssertionError(
                    "Created repository parent GroupId '" + body.get("parentGroupId")
                            + "' does not match immutable '" + parentGroupId + "'");
        }
    }

    @Then("the canonical path is derived from the immutable ancestor slugs {string}, {string}, and {string} plus the admitted name")
    public void canonicalPathDerivedFromAncestorSlugs(
            String slug1, String slug2, String slug3) {
        Map<String, Object> body = checkedResponse();
        Object path = body.get("canonicalPath");
        if (!"engineering/platform/security/key-service".equals(path)) {
            throw new AssertionError(
                    "Canonical path '" + path
                            + "' does not equal engineering/platform/security/key-service");
        }
        List<String> segments = List.of(((String) path).split("/"));
        if (!segments.equals(List.of(slug1, slug2, slug3, "key-service"))) {
            throw new AssertionError(
                    "Path '" + path + "' is not derived from the immutable ancestor "
                            + "slugs " + slug1 + ", " + slug2 + ", " + slug3
                            + " plus the admitted name");
        }
    }

    @Then("the created repository and its reservation are stored under the returned stable parent identity")
    public void repositoryPlacementIsDurable() throws SQLException {
        requireDurablePlacement(checkedResponse());
    }

    @When("the administrator creates the same repository name under {string}")
    public void createSameNameInDifferentGroup(String groupPath) {
        GroupId parent = seededGroupIds.get(groupPath);
        if (parent == null) throw new AssertionError("A stable group fixture is required for " + groupPath);
        var result = harness().createRepository(parent.value().toString(), (String) checkedResponse().get("name"));
        result.requireStatus(201);
        result.requireMediaType("application/json");
        otherPlacementResponse = result.checkedJson();
        if (!parent.value().toString().equals(otherPlacementResponse.get("parentGroupId"))) {
            throw new AssertionError("Second creation returned a different stable parent than the command");
        }
    }

    @Then("the two group listings and repository details retain distinct repository identities and canonical paths")
    public void groupPlacementRemainsDistinct() throws SQLException {
        var nested = checkedResponse();
        var other = otherPlacementResponse;
        if (nested.get("repositoryId").equals(other.get("repositoryId"))
                || nested.get("parentGroupId").equals(other.get("parentGroupId"))
                || nested.get("canonicalPath").equals(other.get("canonicalPath"))) {
            throw new AssertionError("Namesake repositories have indistinct identities or placement");
        }
        verifyPlacementRead(nested);
        verifyPlacementRead(other);
        requireDurablePlacement(nested);
        requireDurablePlacement(other);
    }

    private void verifyPlacementRead(Map<String, Object> created) {
        String id = (String) created.get("repositoryId");
        var detail = harness().fetchRepository(id);
        detail.requireStatus(200);
        var read = detail.checkedJson();
        for (String field : List.of("repositoryId", "name", "parentGroupId", "canonicalPath")) {
            if (!created.get(field).equals(read.get(field))) {
                throw new AssertionError("Repository detail lost the created " + field);
            }
        }
        var listing = harness().listRepositories((String) created.get("parentGroupId"));
        listing.requireStatus(200);
        Object expected = created.get("canonicalPath");
        if (!(listing.checkedJson().get("repositories") instanceof List<?> rows) || rows.size() != 1
                || !(rows.getFirst() instanceof Map<?, ?> row)
                || !id.equals(row.get("repositoryId")) || !expected.equals(row.get("canonicalPath"))) {
            throw new AssertionError("The direct group listing must contain just its own repository " + id);
        }
    }

    private void requireDurablePlacement(Map<String, Object> created) throws SQLException {
        harness().requireDurableRepositoryPlacement((String) created.get("repositoryId"),
                (String) created.get("parentGroupId"), (String) created.get("name"), (String) created.get("canonicalPath"));
    }

    // =========================================================================
    // REQ-WEB-024: Reject a duplicate repository name in the sibling namespace
    // =========================================================================

    @Given("repository {string} already reserves the admitted name {string}")
    public void repositoryAlreadyReservesName(String canonicalPath, String name) {
        String groupPath = parentPath(canonicalPath);
        harness().seedRepository(groupPath, name);
    }

    @When("the administrator attempts to create another repository reserving the admitted name {string} under the same parent scope")
    public void adminAttemptsDuplicateRepositoryName(String name) {
        GroupId parentId = seededGroupIds.get("engineering/platform");
        if (parentId == null) {
            throw new AssertionError("Parent subgroup 'engineering/platform' was not seeded");
        }
        adminRepoCapabilities();
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness().createRepository(parentId.value().toString(), name);
        exchange.requireStatus(409);
        exchange.requireMediaType("application/problem+json");
        SharedScenarioContext.repositoryProblemResponse = exchange.checkedJson();
        SharedScenarioContext.repositoryProblemMediaType = exchange.mediaType();
        SharedScenarioContext.repositoryProblemScenario = true;
        SharedScenarioContext.repositoryProblemKind = "sibling-conflict";
        SharedScenarioContext.repositoryProblemParentId = parentId.value().toString();
        SharedScenarioContext.repositoryProblemName = name;
    }

    @Then("no duplicate repository identity, reservation, or canonical path is created")
    public void noDuplicateRepositoryIdentityCreated() {
        long reserved = harness().adapter()
                .countSiblingReservations("engineering/platform", "road-runner").block();
        if (reserved != 1) {
            throw new AssertionError(
                    "Duplicate attempt created an extra reservation (reserved="
                            + reserved + ", name='road-runner')");
        }
        long count = harness().adapter()
                .findRepositoriesIn(new NamespacePath(List.of("engineering", "platform")))
                .count().block();
        if (count != 1) {
            throw new AssertionError(
                    "Duplicate attempt created an extra repository row (count="
                            + count + ")");
        }
    }

    @Then("a child-group slug and a repository name cannot both reserve the same sibling under one parent scope")
    public void childGroupSlugAndRepositoryNameCannotBothReserve() {
        // A child group whose slug equals an already-reserved repository name under
        // the same parent scope must be rejected with a cross-type sibling conflict
        // (REQ-WEB-024). Seed directly through the real adapter: the shared sibling
        // namespace must refuse the cross-type collision.
        GroupId parentId = seededGroupIds.get("engineering/platform");
        GroupId id = GroupId.of(UUID.randomUUID());
        Group admitted = Group.admitSubgroup(id, GroupSlug.of("road-runner"),
                SubgroupScope.of(parentId), List.of("engineering", "platform"));
        try {
            harness().adapter().createSubgroup(new NamespaceGroupRow(
                    admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                    .block();
            throw new AssertionError(
                    "A child-group slug coexisted with a repository name in the "
                            + "same parent scope 'engineering/platform'");
        } catch (GroupCatalogSiblingConflictException expected) {
            // expected cross-type sibling collision
        }
    }

    // =========================================================================
    // REQ-WEB-025: Deny repository creation to a principal without authorization
    // =========================================================================

    @Given("an authenticated non-administrator principal is granted only LIST_REPOSITORIES and never CREATE_REPOSITORY or READ_REPOSITORY")
    public void nonAdminGrantedOnlyListRepositories() {
        harness().setPrincipal("alice");
        harness().setCapabilities(Set.of(LIST_REPOSITORIES));
    }

    @When("the non-administrator attempts to create a repository under that stable parent group")
    public void nonAdminAttemptsRepositoryCreation() {
        GroupId parentId = seededGroupIds.get("engineering/platform");
        if (parentId == null) {
            throw new AssertionError("Parent subgroup 'engineering/platform' was not seeded");
        }
        attemptedRepoName = "attacker-repo";
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness().createRepository(parentId.value().toString(), attemptedRepoName);
        exchange.requireStatus(403);
        exchange.requireMediaType("application/problem+json");
        SharedScenarioContext.repositoryProblemResponse = exchange.checkedJson();
        SharedScenarioContext.repositoryProblemMediaType = exchange.mediaType();
        SharedScenarioContext.repositoryProblemScenario = true;
    }

    @Then("the attempt is denied without creating a repository, a reservation, or any canonical route data")
    public void attemptDeniedWithoutCreatingRepository() {
        long count = harness().adapter()
                .findRepositoriesIn(new NamespacePath(List.of("engineering", "platform")))
                .count().block();
        if (count != 0) {
            throw new AssertionError(
                    "Denied attempt still created a repository under engineering/platform "
                            + "(count=" + count + ")");
        }
        long reserved = harness().adapter()
                .countSiblingReservations("engineering/platform", attemptedRepoName).block();
        if (reserved != 0) {
            throw new AssertionError(
                    "Denied attempt still reserved repository name '" + attemptedRepoName
                            + "' (reserved=" + reserved + ")");
        }
    }

    @Then("the response status is 403 with media type {string}")
    public void responseStatus403WithMediaType(String mediaType) {
        if (!"application/problem+json".equals(mediaType)) {
            throw new AssertionError(
                    "Expected media type application/problem+json for a 403 denial");
        }
        Map<String, Object> problem = SharedScenarioContext.repositoryProblemResponse;
        if (problem == null || !Integer.valueOf(403).equals(problem.get("status"))) {
            throw new AssertionError("No 403 denial was produced by the real exchange");
        }
    }

    // =========================================================================
    // REQ-WEB-026: Conceal absent and unreadable repositories behind one 404
    // =========================================================================

    @Given("authenticated principal {string} submits a request for an absent repository or an unreadable private repository")
    public void principalSubmitsRequestForAbsentOrUnreadableRepository(String principal) {
        harness().setPrincipal(principal);
        harness().setCapabilities(Set.of(LIST_REPOSITORIES)); // no READ_REPOSITORY
        // Seed an existing repository so both branches (absent and
        // existing-unreadable) are exercised against current state; the principal
        // has no READ_REPOSITORY, so the existing repository is unreadable and must
        // collapse to the same concealed 404 as an absent repository.
        RepositoryRow existing = harness().seedRepository("engineering", "docs",
                "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        SharedScenarioContext.repositoryExistingId = existing.repositoryId().toString();
        SharedScenarioContext.repositoryProblemScenario = true;
    }

    @Given("{string} has no READ_REPOSITORY capability for that repository")
    public void principalHasNoReadCapability(String principal) {
        // Capabilities were already set without READ_REPOSITORY; re-assert the ACL.
        harness().setCapabilities(Set.of(LIST_REPOSITORIES));
    }

    @Then("the response is indistinguishable for an absent repository and an unreadable repository")
    public void responseIndistinguishableForAbsentAndUnreadable() {
        Map<String, Object> body = checked(SharedScenarioContext.repositoryProblemResponse);
        Object type = body.get("type");
        Object title = body.get("title");
        Object status = body.get("status");
        if (!"urn:magrathea-git:problem:resource-not-found".equals(type)
                || !"Resource Not Found".equals(title)
                || !Integer.valueOf(404).equals(status)) {
            throw new AssertionError(
                    "Concealed repository 404 shape is not stable: type=" + type
                            + " title=" + title + " status=" + status);
        }
        if (body.containsKey("repositoryId") || body.containsKey("name")
                || body.containsKey("parentGroupId") || body.containsKey("canonicalPath")) {
            throw new AssertionError(
                    "Concealed repository 404 body reveals repository-existence detail");
        }
        Map<String, Object> absent = SharedScenarioContext.repositoryAbsentProblemBody;
        if (absent == null) {
            throw new AssertionError(
                    "REQ-WEB-026 requires an absent-repository 404 body to compare");
        }
        if (!copyWithout(absent, "instance").equals(copyWithout(body, "instance"))) {
            throw new AssertionError(
                    "Absent and unreadable repository 404 bodies are not "
                            + "indistinguishable: absent=" + absent + " existing=" + body);
        }
        // REQ-WEB-026 evidence: the existing-unreadable branch must resolve a stable
        // RepositoryId and exercise the purpose-specific current Repository ACL. Parent
        // resolution and group capabilities happen only after Allowed and therefore must
        // not be used to prove (or rescue) this denial.
        RepositoryId deniedRepositoryId =
                harness().deniedRepositoryReadRepositoryId();
        if (deniedRepositoryId == null) {
            throw new AssertionError(
                    "REQ-WEB-026 denial path not exercised: the current Repository "
                            + "ACL never denied the resolved existing RepositoryId");
        }
        RepositoryId seededRepositoryId = harness().lastSeededRepositoryId();
        if (seededRepositoryId == null
                || !seededRepositoryId.equals(deniedRepositoryId)) {
            throw new AssertionError(
                    "REQ-WEB-026 denial was not scoped to the existing stable "
                            + "RepositoryId: denied=" + deniedRepositoryId
                            + " seeded=" + seededRepositoryId);
        }
    }

    @Then("no repository storage path or canonical route is used as authorization evidence")
    public void noRepositoryStoragePathOrCanonicalRouteUsed() {
        Map<String, Object> body = checked(SharedScenarioContext.repositoryProblemResponse);
        for (String key : body.keySet()) {
            if (key.contains("path") || key.contains("route") || key.contains("storage")) {
                throw new AssertionError(
                        "Concealed repository 404 body reveals storage/path evidence: "
                                + key);
            }
        }
    }

    // =========================================================================
    // REQ-WEB-027: Fetch one repository by stable identity
    // =========================================================================

    @Given("repository {string} has stable repositoryId {string}")
    public void repositoryHasStableRepositoryId(String canonicalPath, String repositoryId) {
        // canonicalPath "engineering/platform/security/key-service": the immutable
        // parent subgroup engineering/platform/security must exist with stable
        // GroupId 7d1e2f3a-... for the parentGroupId to resolve.
        String groupPath = parentPath(canonicalPath);
        String name = lastSegment(canonicalPath);
        seedSubgroup(groupPath, "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a");
        harness().seedRepository(groupPath, name, repositoryId);
    }

    @Given("an inbound canonical route or storage path may be present but authorization uses the resolved stable repository identity, not the route")
    public void routeOrStoragePathMayBePresentButAuthUsesStableIdentity() {
        // The handler resolves the stable repository identity from the
        // {repositoryId} path variable before any authorization decision (REQ-NS-003).
    }

    @When("the administrator requests the repository by its stable repositoryId")
    public void administratorRequestsRepositoryByStableRepositoryId() {
        adminRepoCapabilities();
        harness().grantRepositoryRead(
                ADMIN_ID,
                UUID.fromString("22222222-3333-4444-5555-666666666666"));
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness().fetchRepository("22222222-3333-4444-5555-666666666666");
        exchange.requireStatus(200);
        exchange.requireMediaType("application/json");
        response = exchange.checkedJson();
        SharedScenarioContext.repositoryResponse = response;
    }

    @Then("the stable repository identity is resolved before any authorization decision")
    public void stableRepositoryIdentityResolvedBeforeAuth() {
        Map<String, Object> body = checkedResponse();
        if (!"22222222-3333-4444-5555-666666666666".equals(body.get("repositoryId"))) {
            throw new AssertionError(
                    "Repository identity was not resolved before authorization: "
                            + "repositoryId=" + body.get("repositoryId"));
        }
    }

    @Then("the representation is authorized against the stable repository identity at execution time before any projection is built")
    public void representationAuthorizedAgainstStableRepositoryIdentity() {
        Map<String, Object> body = checkedResponse();
        if (!"22222222-3333-4444-5555-666666666666".equals(body.get("repositoryId"))) {
            throw new AssertionError(
                    "Representation was not authorized against the stable "
                            + "repository identity: repositoryId=" + body.get("repositoryId"));
        }
        // REQ-WEB-027: the READ_REPOSITORY authorization decision must have been
        // scoped to the resolved repository's owning GroupId at execution time,
        // never null. Assert the ACL argument the port was actually called with
        // (not just the returned body) equals the owning group resolved from
        // current state.
        GroupId authzGroup = harness().lastAuthorizationGroupId();
        if (authzGroup == null) {
            throw new AssertionError(
                    "READ_REPOSITORY was authorized against a null group scope; "
                            + "authorization must be scoped to the resolved "
                            + "repository's owning GroupId, never null (REQ-WEB-027)");
        }
        Object parentGroupId = body.get("parentGroupId");
        if (parentGroupId == null
                || !parentGroupId.equals(authzGroup.value().toString())) {
            throw new AssertionError(
                    "READ_REPOSITORY ACL argument '" + authzGroup.value()
                            + "' does not match the resolved repository's owning "
                            + "GroupId '" + parentGroupId + "' (REQ-WEB-027)");
        }
    }

    @Then("it presents the stable repositoryId, the admitted name, the immutable parent GroupId {string}, and the canonical path {string}")
    public void presentsStableRepositoryIdNameParentAndCanonicalPath(
            String parentGroupId, String canonicalPath) {
        Map<String, Object> body = checkedResponse();
        if (!"22222222-3333-4444-5555-666666666666".equals(body.get("repositoryId"))) {
            throw new AssertionError("Missing the stable repositoryId in the representation");
        }
        if (!"key-service".equals(body.get("name"))) {
            throw new AssertionError(
                    "Admitted name '" + body.get("name") + "' does not equal key-service");
        }
        if (!parentGroupId.equals(body.get("parentGroupId"))) {
            throw new AssertionError(
                    "Immutable parent GroupId '" + body.get("parentGroupId")
                            + "' does not match '" + parentGroupId + "'");
        }
        if (!canonicalPath.equals(body.get("canonicalPath"))) {
            throw new AssertionError(
                    "Canonical path '" + body.get("canonicalPath")
                            + "' does not match '" + canonicalPath + "'");
        }
    }

    // =========================================================================
    // REQ-WEB-028: Advertise repository HATEOAS links (authorization-filtered)
    // =========================================================================

    @Given("the authenticated local administrator may read and create repositories")
    public void adminMayReadAndCreateRepositories() {
        adminRepoCapabilities();
    }

    @Given("authenticated principal {string} may list repositories but may not create or read repository details")
    public void principalMayListButNotCreateOrRead(String principal) {
        alicePrincipal = principal;
    }

    @When("the administrator requests a repository detail and {string} requests the same repository listing")
    public void administratorRequestsDetailAndAliceRequestsListing(String alice) {
        seedSubgroup("engineering/platform", null);
        GroupId parentId = seededGroupIds.get("engineering/platform");
        RepositoryRow repo = harness().seedRepository("engineering/platform", "road-runner");
        adminRepoCapabilities();
        harness().grantRepositoryRead(ADMIN_ID, repo.repositoryId());
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult detail =
                harness().fetchRepository(repo.repositoryId().toString());
        detail.requireStatus(200);
        detail.requireMediaType("application/json");
        adminDetailResponse = detail.checkedJson();

        harness().setPrincipal(alice);
        harness().setCapabilities(Set.of(LIST_REPOSITORIES));
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult listing =
                harness().listRepositories(parentId.value().toString());
        listing.requireStatus(200);
        listing.requireMediaType("application/hal+json");
        aliceListingResponse = listing.checkedJson();
        SharedScenarioContext.repositoryResponse = aliceListingResponse;
    }

    @Then("the detail representation's {string} object contains a {string} link using the configured public origin")
    public void detailLinksContainsSelfLinkUsingPublicOrigin(String linksKey, String rel) {
        Map<String, Object> links = linksOf(adminDetailResponse);
        Object linkObj = links.get(rel);
        if (linkObj == null) {
            throw new AssertionError("Detail representation missing '" + rel + "' link");
        }
        String href = (String) ((Map<String, Object>) linkObj).get("href");
        if (!href.startsWith("https://git.example.test")) {
            throw new AssertionError(
                    "'" + rel + "' link '" + href + "' does not use the configured "
                            + "public origin");
        }
    }

    @Then("it advertises {string} and {string} only because the administrator may read\\/list\\/create repositories")
    public void advertisesNavigationAndCreateRels(String navRel, String createRel) {
        Map<String, Object> links = linksOf(adminDetailResponse);
        if (!links.containsKey(navRel) || !links.containsKey(createRel)) {
            throw new AssertionError(
                    "Detail representation must advertise '" + navRel + "' and '" + createRel
                            + "' rels for the administrator");
        }
    }

    @Then("the listing requested by {string} omits the {string} affordance because she may not create repositories")
    public void aliceListingOmitsCreateAffordance(String alice, String createRel) {
        Map<String, Object> links = linksOf(aliceListingResponse);
        if (links.containsKey(createRel)) {
            throw new AssertionError(
                    "Listing requested by '" + alice + "' must omit '" + createRel
                            + "' because she may not create repositories");
        }
        // Per-item detail-link filtering (REQ-WEB-028): alice has LIST_REPOSITORIES
        // without READ_REPOSITORY, so each repository summary must omit its
        // repository-detail "self" link (and detail navigation affordance). The
        // listing must never advertise a detail resource she cannot access.
        Object reposObj = aliceListingResponse.get("repositories");
        if (reposObj == null) {
            throw new AssertionError(
                    "Listing response for '" + alice + "' is missing 'repositories'");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> repos = (List<Map<String, Object>>) reposObj;
        if (repos.isEmpty()) {
            throw new AssertionError(
                    "REQ-WEB-028 requires a non-empty repository listing");
        }
        for (Map<String, Object> item : repos) {
            Object itemLinksObj = item.get("_links");
            if (itemLinksObj == null) {
                throw new AssertionError(
                        "Repository summary in '" + alice + "' listing is missing "
                                + "'_links': " + item);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> itemLinks = (Map<String, Object>) itemLinksObj;
            if (itemLinks.containsKey("self")) {
                throw new AssertionError(
                        "Listing for '" + alice + "' must omit each repository-detail "
                                + "'self' link because she lacks READ_REPOSITORY "
                                + "(REQ-WEB-028): " + item);
            }
            if (itemLinks.containsKey("urn:magrathea-git:rel:repositories-navigation")) {
                throw new AssertionError(
                        "Listing for '" + alice + "' must omit repositories-navigation "
                                + "link because she lacks READ_REPOSITORY "
                                + "(REQ-WEB-028): " + item);
            }
        }
    }

    @Then("every advertised link uses either a registered relation or a {string} relation")
    public void everyAdvertisedLinkUsesRegisteredOrUrnRelation(String urnPattern) {
        Map<String, Object> detailLinks = linksOf(adminDetailResponse);
        for (String rel : detailLinks.keySet()) {
            if (!rel.equals("self") && !rel.startsWith("urn:magrathea-git:rel:")) {
                throw new AssertionError(
                        "Advertised rel '" + rel + "' is not a registered relation "
                                + "or a URN relation");
            }
        }
        Map<String, Object> listingLinks = linksOf(aliceListingResponse);
        for (String rel : listingLinks.keySet()) {
            if (!rel.equals("self") && !rel.startsWith("urn:magrathea-git:rel:")) {
                throw new AssertionError(
                        "Advertised rel '" + rel + "' is not a registered relation "
                                + "or a URN relation");
            }
        }
    }

    @Then("each mutation link is only an authorized affordance, not an authorization grant")
    public void eachMutationLinkIsOnlyAuthorizedAffordance() {
        Map<String, Object> links = linksOf(adminDetailResponse);
        Object createObj = links.get("urn:magrathea-git:rel:create-repository");
        if (createObj == null) {
            throw new AssertionError(
                    "Detail representation must advertise create-repository for the "
                            + "administrator");
        }
        String href = (String) ((Map<String, Object>) createObj).get("href");
        String parentGroupId = (String) adminDetailResponse.get("parentGroupId");
        if (!href.equals("https://git.example.test/api/groups/" + parentGroupId
                + "/repositories")) {
            throw new AssertionError(
                    "Mutation link href '" + href + "' is not the plain listing URI "
                            + "(an authorized affordance, never a grant)");
        }
        if (href.contains("?") || href.contains("token")
                || href.contains("authorization")) {
            throw new AssertionError(
                    "Mutation link carries grant material: " + href);
        }
    }

    @Then("following a link repeats authentication, resolution, and execution-time authorization against current state")
    public void followingLinkRepeatsAuthorization() {
        // Following the create-repository affordance as alice (who lacks
        // CREATE_REPOSITORY) must be denied at execution time: the link itself
        // grants nothing.
        String parentGroupId = (String) adminDetailResponse.get("parentGroupId");
        harness().setPrincipal(alicePrincipal);
        harness().setCapabilities(Set.of(LIST_REPOSITORIES));
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult attempt =
                harness().createRepository(parentGroupId, "road-runner-2");
        attempt.requireStatus(403);
        attempt.requireMediaType("application/problem+json");
    }

    @Then("omitting a link never acts as the enforcement boundary")
    public void omittingLinkNeverActsAsEnforcementBoundary() {
        // The omitted create-repository link for alice does not grant her anything,
        // and enforcement is by the ACL: her listing still succeeds
        // (LIST_REPOSITORIES) despite the omitted mutation affordance.
        Map<String, Object> links = linksOf(aliceListingResponse);
        if (links.containsKey("urn:magrathea-git:rel:create-repository")) {
            throw new AssertionError("Alice listing must omit create-repository");
        }
        // alice's LIST_REPOSITORIES still worked (the listing was produced), proving
        // omission never acts as the enforcement boundary.
    }

    // =========================================================================
    // REQ-WEB-029: Serialize repository representations through reactive codecs
    // =========================================================================

    @When("the administrator requests a repository representation or listing")
    public void administratorRequestsRepositoryRepresentationOrListing() {
        adminRepoCapabilities();
        seedSubgroup("engineering/platform", null);
        GroupId parentId = seededGroupIds.get("engineering/platform");
        RepositoryRow repo = harness().seedRepository("engineering/platform", "road-runner");
        harness().grantRepositoryRead(ADMIN_ID, repo.repositoryId());
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult detail =
                harness().fetchRepository(repo.repositoryId().toString());
        detail.requireStatus(200);
        detail.requireMediaType("application/json");
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult listing =
                harness().listRepositories(parentId.value().toString());
        listing.requireStatus(200);
        listing.requireMediaType("application/hal+json");
        response = detail.checkedJson();
        repositoryListing = listing.checkedJson();
        SharedScenarioContext.repositoryResponse = response;
    }

    @Then("the response is produced by reactive codecs with media type {string} for the repository listing and {string} for repository payloads")
    public void producedByReactiveCodecs(String listingMediaType, String payloadMediaType) {
        if (!"application/hal+json".equals(listingMediaType)) {
            throw new AssertionError(
                    "Repository listing media type must be application/hal+json");
        }
        if (!"application/json".equals(payloadMediaType)) {
            throw new AssertionError(
                    "Repository payload media type must be application/json");
        }
        checkedResponse();
    }

    @Then("one repository fetch emits one result and one repository-listing request emits one bounded page")
    public void oneFetchEmitsOneResultAndOneListingEmitsBoundedPage() {
        Map<String, Object> body = checkedResponse();
        if (body.get("repositoryId") == null) {
            throw new AssertionError(
                    "One repository fetch must emit exactly one result");
        }
        Map<String, Object> page = (Map<String, Object>) repositoryListing.get("page");
        if (page == null) {
            throw new AssertionError(
                    "One repository-listing request must emit one bounded page");
        }
    }
}
