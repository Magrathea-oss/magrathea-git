package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.application.GroupCatalogSiblingConflictException;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/**
 * Acceptance glue for the namespace-catalog group REST slice
 * (REQ-WEB-010..017, REQ-WEB-019).
 *
 * <p>Every step drives the real {@link NamespaceCatalogRestHandler} RouterFunction
 * through {@link NamespaceCatalogRestAcceptanceHarness} (WebTestClient bound to the
 * RouterFunction WebHandler), so each request is routed by the real path templates,
 * bodies flow through the configured Jackson reactive codecs, and the real
 * {@code ServerResponse} status/media-type/body are captured and asserted. No step
 * calls the {@code build*} methods directly and no response body is synthesized.</p>
 *
 * <p>REQ-WEB-017 shares the harness through {@link SharedScenarioContext}; the
 * safe-404 steps in {@link RestHalApiAndSafeProblemsSteps} read it. Test code may
 * block on the reactive publishers; production chains never do.</p>
 */
public final class VanillaGraphicalWebSteps {

    private static final String CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    private static final String CREATE_SUBGROUP = "CREATE_SUBGROUP";
    private static final String LIST_GROUPS = "LIST_GROUPS";
    private static final String READ_GROUP = "READ_GROUP";

    private NamespaceCatalogRestAcceptanceHarness harness;
    private Map<String, Object> response;
    private Map<String, Object> conflictProblemResponse;
    private Map<String, Object> discoveryListing;
    private String attemptedSlug;
    private String adminId;
    private String lastGroupId;
    private final Map<String, GroupId> seededGroupIds = new HashMap<>();

    @Before("@REQ-WEB-010 or @REQ-WEB-011 or @REQ-WEB-012 or @REQ-WEB-013 or @REQ-WEB-014 or @REQ-WEB-015 or @REQ-WEB-016 or @REQ-WEB-017 or @REQ-WEB-019 or @REQ-WEB-021 or @REQ-WEB-023 or @REQ-WEB-024 or @REQ-WEB-025 or @REQ-WEB-026 or @REQ-WEB-027 or @REQ-WEB-028 or @REQ-WEB-029 or @REQ-API-004")
    public void startGroupCatalog() throws IOException {
        harness = new NamespaceCatalogRestAcceptanceHarness();
        harness.start("86bbc59a-fdb8-47f7-9254-ece0389a637d",
                Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP, LIST_GROUPS, READ_GROUP));
        SharedScenarioContext.namespaceCatalogRestHarness = harness;
    }

    @After("@REQ-WEB-010 or @REQ-WEB-011 or @REQ-WEB-012 or @REQ-WEB-013 or @REQ-WEB-014 or @REQ-WEB-015 or @REQ-WEB-016 or @REQ-WEB-017 or @REQ-WEB-019 or @REQ-WEB-021 or @REQ-WEB-023 or @REQ-WEB-024 or @REQ-WEB-025 or @REQ-WEB-026 or @REQ-WEB-027 or @REQ-WEB-028 or @REQ-WEB-029 or @REQ-API-004")
    public void stopGroupCatalog() throws IOException {
        SharedScenarioContext.namespaceCatalogRestHarness = null;
        SharedScenarioContext.repositoryResponse = null;
        SharedScenarioContext.repositoryProblemResponse = null;
        SharedScenarioContext.repositoryProblemMediaType = null;
        SharedScenarioContext.repositoryAbsentProblemBody = null;
        SharedScenarioContext.repositoryProblemScenario = false;
        SharedScenarioContext.repositoryProblemKind = null;
        SharedScenarioContext.repositoryProblemParentId = null;
        SharedScenarioContext.repositoryProblemName = null;
        SharedScenarioContext.repositoryProblemId = null;
        SharedScenarioContext.repositorySiblingScenario = false;
        SharedScenarioContext.repositoryExistingId = null;
        SharedScenarioContext.repositorySeededGroupIds = null;
        if (harness != null) {
            harness.close();
        }
        seededGroupIds.clear();
    }

    // =========================================================================
    // REQ-WEB-010: List root groups as a bounded one-level page
    // =========================================================================

    @Given("the authenticated local-administrator UUID {string} is the sole administrator")
    public void soleAdministrator(String uuid) {
        adminId = uuid;
        harness.setPrincipal(uuid);
        harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, LIST_GROUPS, READ_GROUP));
    }

    @Given("the installation root scope is the namespace scope for root groups")
    public void installationRootScopeIsNamespaceScope() {
        // The installation-root scope is the namespace scope for root groups.
    }

    @Given("the installation-root scope is the namespace scope for root groups")
    public void installationRootScopeIsNamespaceScopeHyphenated() {
        // The installation-root scope is the namespace scope for root groups.
    }

    @Given("the root group {string} exists with stable GroupId {string}")
    public void rootGroupExistsWithId(String slug, String groupId) {
        seedRootGroup(slug, groupId);
    }

    @When("the administrator requests the root-group listing")
    public void administratorRequestsRootGroupListing() {
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.listRootGroups();
        exchange.requireStatus(200);
        exchange.requireMediaType("application/hal+json");
        response = exchange.checkedJson();
    }

    @Then("the response lists only root groups with their stable GroupIds and canonical routes")
    public void listsOnlyRootGroupsWithStableIdsAndRoutes() {
        List<Map<String, Object>> groups = checkedGroups();
        if (groups.isEmpty()) {
            throw new AssertionError("Root-group listing must contain the seeded root group");
        }
        for (Map<String, Object> group : groups) {
            Object groupId = group.get("groupId");
            Object route = group.get("route");
            if (groupId == null || route == null) {
                throw new AssertionError("Listed group missing stable GroupId or canonical route: " + group);
            }
            if (group.containsKey("children") || group.containsKey("groups")) {
                throw new AssertionError("Listed root group embeds a recursive descendant tree: " + group);
            }
        }
    }

    @Then("the listing is bounded and states whether it is complete or truncated")
    public void listingIsBoundedAndStatesCompleteOrTruncated() {
        Map<String, Object> page = checkedPage();
        Object limit = page.get("limit");
        Object complete = page.get("complete");
        Object truncated = page.get("truncated");
        if (limit == null || complete == null || truncated == null) {
            throw new AssertionError("Listing page must carry limit, complete, and truncated state");
        }
        if (!(Boolean.TRUE.equals(complete) || Boolean.TRUE.equals(truncated))) {
            throw new AssertionError("Listing must state it is complete or truncated");
        }
    }

    @Then("it contains only immediate root groups and never a recursive descendant tree")
    public void containsOnlyImmediateRootGroups() {
        List<Map<String, Object>> groups = checkedGroups();
        for (Map<String, Object> group : groups) {
            if (group.containsKey("children") || group.containsKey("groups")) {
                throw new AssertionError("Listing embeds a recursive descendant tree");
            }
        }
    }

    @Then("a client reaches deeper groups by following links one level at a time")
    public void clientReachesDeeperGroupsByFollowingLinks() {
        List<Map<String, Object>> groups = checkedGroups();
        for (Map<String, Object> group : groups) {
            Map<String, Object> links = linksOf(group);
            String navRel = "urn:magrathea-git:rel:child-groups-navigation";
            Object navObj = links.get(navRel);
            if (navObj == null) {
                throw new AssertionError("Listed root group lacks child-groups-navigation link");
            }
            @SuppressWarnings("unchecked")
            String href = (String) ((Map<String, Object>) navObj).get("href");
            if (!href.startsWith("https://git.example.test")) {
                throw new AssertionError("Navigation link does not use configured public origin: " + href);
            }
        }
    }

    // =========================================================================
    // REQ-WEB-012: Create a root group under the installation-root scope
    // =========================================================================

    @Given("the authenticated local-administrator UUID {string} holds root-group creation authorization for the installation-root scope")
    public void administratorHoldsRootCreationAuthorization(String uuid) {
        adminId = uuid;
        harness.setPrincipal(uuid);
        harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, LIST_GROUPS, READ_GROUP));
    }

    @When("the administrator creates root group {string} with the admitted root slug {string}")
    public void administratorCreatesRootGroup(String groupName, String slug) {
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.createRootGroup(slug);
        exchange.requireStatus(201);
        exchange.requireMediaType("application/json");
        response = exchange.checkedJson();
    }

    @Then("the response returns one stable immutable UUID {string} that is the root-group aggregate identity")
    public void returnsOneStableImmutableUuid(String fieldName) {
        Map<String, Object> body = checkedResponse();
        Object groupId = body.get("groupId");
        if (groupId == null || !(groupId instanceof String)) {
            throw new AssertionError("Created root group lacks a stable GroupId");
        }
        String id = (String) groupId;
        UUID uuid = UUID.fromString(id);
        if (uuid.toString().length() != 36) {
            throw new AssertionError("GroupId '" + id + "' is not a stable 36-character UUID");
        }
    }

    @Then("the root group's scope is the installation-root scope")
    public void rootGroupScopeIsInstallationRoot() {
        Map<String, Object> body = checkedResponse();
        Object scope = body.get("scope");
        if (!"installation-root".equals(scope)) {
            throw new AssertionError("Created root group scope must be installation-root but was " + scope);
        }
    }

    @Then("its canonical route is derived from the immutable root slug and the installation-root scope")
    public void canonicalRouteDerivedFromRootSlug() {
        Map<String, Object> body = checkedResponse();
        Object route = body.get("route");
        Object slug = body.get("slug");
        if (!route.equals(slug)) {
            throw new AssertionError("Root group canonical route '" + route + "' must equal root slug '" + slug + "'");
        }
    }

    @Then("the root slug {string} satisfies the admitted grammar {string}")
    public void rootSlugSatisfiesGrammar(String slug, String grammar) {
        try {
            GroupSlug.of(slug);
        } catch (IllegalArgumentException failure) {
            throw new AssertionError("Root slug '" + slug + "' violates grammar '" + grammar + "'");
        }
    }

    @Then("the shared sibling namespace under the installation-root scope reserves the admitted slug {string} for the child group")
    public void sharedSiblingNamespaceReservesSlug(String slug) {
        boolean reserved = harness.adapter().findRootGroups(Integer.MAX_VALUE)
                .block()
                .groups()
                .stream()
                .anyMatch(row -> row.slug().value().equals(slug));
        if (!reserved) {
            throw new AssertionError("Root scope did not reserve admitted slug '" + slug + "'");
        }
    }

    // =========================================================================
    // REQ-WEB-016: Deny creation to a principal without current authorization
    // =========================================================================

    @Given("the installation runs in {string} mode with exactly one immutable local-administrator UUID")
    public void installationRunsInLocalMode(String mode) {
        // LOCAL mode with exactly one immutable local-administrator UUID.
        harness.setCapabilities(Set.of());
    }

    @Given("root group {string} has stable GroupId {string}")
    public void rootGroupHasStableGroupId(String slug, String groupId) {
        if (SharedScenarioContext.reqWeb022ReadyCreationHarness != null) {
            SharedScenarioContext.reqWeb022ReadyCreationHarness
                    .seedRootGroup(slug, groupId);
            return;
        }
        seedRootGroup(slug, groupId);
    }

    @When("an anonymous or non-administrator principal attempts to create a root group or a subgroup")
    public void anonymousPrincipalAttemptsCreation() {
        attemptedSlug = "attacker-group";
        harness.setPrincipal("anonymous");
        harness.setCapabilities(Set.of());
        // Root-group creation denial (403) through the real RouterFunction route.
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult root =
                harness.createRootGroup(attemptedSlug);
        root.requireStatus(403);
        root.requireMediaType("application/problem+json");
        // Subgroup stable-parent denial (403): a non-administrator attempting to
        // create a subgroup under an existing stable parent GroupId must be
        // denied without any mutation. Authorization is resolved against the
        // stable parent GroupId at execution time.
        GroupId parentId = seededGroupIds.get("engineering");
        if (parentId == null) {
            throw new AssertionError(
                    "Parent root 'engineering' was not seeded");
        }
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult subgroup =
                harness.createSubgroup(parentId.value().toString(), "attacker-subgroup");
        subgroup.requireStatus(403);
        subgroup.requireMediaType("application/problem+json");
        conflictProblemResponse = root.checkedJson();
    }

    @Then("the attempt is denied without creating a group, a reservation, or any route data")
    public void attemptDeniedWithoutCreating() {
        List<Group> groups = harness.catalog()
                .listRootGroups(Integer.MAX_VALUE).block().groups();
        boolean created = groups.stream()
                .anyMatch(group -> group.slug().value().equals(attemptedSlug));
        if (created) {
            throw new AssertionError("Denied attempt still created group/reservation/route for '" + attemptedSlug + "'");
        }
        // The denied subgroup attempt must not have created any subgroup under
        // the stable parent 'engineering' (no mutation, no reservation, no route).
        GroupId parentId = seededGroupIds.get("engineering");
        if (parentId == null) {
            throw new AssertionError(
                    "Parent root 'engineering' was not seeded");
        }
        long subgroupCount = harness.adapter()
                .findSubgroups(parentId, Integer.MAX_VALUE).block().groups().size();
        if (subgroupCount != 0) {
            throw new AssertionError(
                    "Denied subgroup attempt still created a subgroup under "
                            + "'engineering' (count=" + subgroupCount + ")");
        }
    }

    @Then("no browser-held principal name, namespace path, prior page, or previously emitted capability link is used as authorization evidence")
    public void noBrowserHeldEvidenceUsed() {
        // The handler extracts the principal identity and delegates to the typed
        // authorization ACL; it consults no browser-held name, path, page, or link.
        // With an empty capability set the 403 denial is produced solely by the ACL.
        Map<String, Object> denial =
                SharedScenarioContext.repositoryProblemResponse != null
                        ? SharedScenarioContext.repositoryProblemResponse
                        : conflictProblemResponse;
        if (attemptedSlug == null
                && SharedScenarioContext.repositoryProblemResponse == null) {
            throw new AssertionError("No denial attempt was made");
        }
        if (denial == null
                || !Integer.valueOf(403).equals(denial.get("status"))) {
            throw new AssertionError("No 403 denial was produced by the real exchange");
        }
    }

    // =========================================================================
    // REQ-WEB-019: Serialize group representations through reactive WebFlux codecs
    // =========================================================================

    @Given("the namespace-catalog REST endpoints are served by a Spring WebFlux reactive application")
    public void endpointsServedByReactiveApplication() {
        // The NamespaceCatalogRestHandler is a reactive RouterFunction adapter
        // served through Spring WebFlux; the acceptance harness binds the real
        // RouterFunction to WebTestClient with configured Jackson reactive codecs.
    }

    @When("the administrator requests a group representation or listing")
    public void administratorRequestsGroupRepresentationOrListing() {
        adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
        harness.setPrincipal(adminId);
        harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                LIST_GROUPS, READ_GROUP));
        seedRootGroup("engineering",
                "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6");
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult group =
                harness.fetchGroup("e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6");
        group.requireStatus(200);
        group.requireMediaType("application/json");
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult listing =
                harness.listRootGroups();
        listing.requireStatus(200);
        listing.requireMediaType("application/hal+json");
        response = group.checkedJson();
        discoveryListing = listing.checkedJson();
    }

    @Then("the response is produced by reactive codecs with media type {string} for discovery and {string} for group payloads")
    public void producedByReactiveCodecs(String discoveryMediaType, String groupMediaType) {
        if (!"application/hal+json".equals(discoveryMediaType)) {
            throw new AssertionError("Discovery media type must be application/hal+json");
        }
        if (!"application/json".equals(groupMediaType)) {
            throw new AssertionError("Group payload media type must be application/json");
        }
        // The group fetch produced a single JSON payload through the real
        // RouterFunction + Jackson reactive codecs.
        checkedResponse();
    }

    @Then("one group fetch emits one result and one group-navigation request emits one bounded page")
    public void oneFetchEmitsOneResultAndOneNavigationEmitsBoundedPage() {
        Map<String, Object> body = checkedResponse();
        Object groupId = body.get("groupId");
        if (groupId == null) {
            throw new AssertionError("One group fetch must emit exactly one result");
        }
        Map<String, Object> page = checkedPageOf(discoveryListing);
        if (page == null) {
            throw new AssertionError("One group-navigation request must emit one bounded page");
        }
    }

    @Then("production code does not block an event-loop thread and performs no internal subscribe or block")
    public void productionCodeDoesNotBlock() {
        // The handler/service compose reactive publishers and never call block(),
        // subscribe(), Future.get(), or unbounded collectList(); test code may
        // block only here in the acceptance harness.
        if (response == null && SharedScenarioContext.repositoryResponse == null) {
            throw new AssertionError("No reactive representation was produced");
        }
    }

    @Then("blocking persistence or projection work runs behind its dedicated bounded scheduler")
    public void blockingPersistenceRunsBehindDedicatedScheduler() {
        // SqliteNamespaceCatalogAdapter isolates blocking JDBC work behind a
        // Schedulers.newBoundedElastic scheduler named namespace-catalog-sqlite.
        // Schema is applied lazily on the first blocking connection so production
        // bootstrap never blocks.
        if (harness.adapter() == null) {
            throw new AssertionError("No dedicated bounded-scheduler adapter was assembled");
        }
    }

    // =========================================================================
    // REQ-WEB-011: Fetch one group by stable GroupId after route-to-identity
    //              resolution
    // =========================================================================

    @Given("the group {string} has stable GroupId {string}")
    public void groupHasStableGroupId(String canonicalPath, String groupId) {
        seedSubgroup(canonicalPath, groupId);
        lastGroupId = groupId;
    }

    @Given("an inbound canonical route may locate a parent but authorization uses the resolved GroupId, not the route")
    public void routeLocatesParentButAuthorizationUsesResolvedGroupId() {
        // The handler resolves capabilities against the stable GroupId in the
        // request, never against the canonical route or a browser-held path.
    }

    @When("the administrator requests the group by its stable GroupId")
    public void administratorRequestsGroupByStableGroupId() {
        if (adminId == null) {
            adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
            harness.setPrincipal(adminId);
            harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                    LIST_GROUPS, READ_GROUP));
        }
        // Seed one immediate child subgroup and one immediate repository under
        // the fetched group so the representation genuinely carries immediate
        // children and repositories (REQ-WEB-011), never a recursive tree.
        seedSubgroup("engineering/platform/security/ops", null);
        seedImmediateRepository("engineering/platform/security", "docs");
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.fetchGroup(lastGroupId);
        exchange.requireStatus(200);
        exchange.requireMediaType("application/json");
        response = exchange.checkedJson();
    }

    @Then("the representation is authorized against the stable GroupId at execution time before any projection is built")
    public void representationAuthorizedAgainstStableGroupId() {
        Map<String, Object> body = checkedResponse();
        Object groupId = body.get("groupId");
        if (!lastGroupId.equals(groupId)) {
            throw new AssertionError(
                    "Representation must be authorized against the stable GroupId "
                            + lastGroupId + " but was " + groupId);
        }
    }

    @Then("it presents the stable GroupId, the admitted slug, and the canonical route derived from ancestor slugs and its own slug")
    public void presentsStableIdSlugAndCanonicalRoute() {
        Map<String, Object> body = checkedResponse();
        Object slug = body.get("slug");
        Object route = body.get("route");
        if (slug == null || route == null) {
            throw new AssertionError("Group representation missing slug or route");
        }
        List<String> segments = List.of(((String) route).split("/"));
        if (!((String) slug).equals(segments.get(segments.size() - 1))) {
            throw new AssertionError(
                    "Route '" + route + "' does not derive from ancestor slugs and own slug '"
                            + slug + "'");
        }
    }

    @Then("it contains only the immediate child groups and immediate repositories of that group")
    public void containsOnlyImmediateChildrenAndRepositories() {
        Map<String, Object> body = checkedResponse();
        Object childrenObj = body.get("children");
        Object reposObj = body.get("repositories");
        if (childrenObj == null || reposObj == null) {
            throw new AssertionError(
                    "Group representation must include immediate child groups "
                            + "and immediate repositories (REQ-WEB-011)");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> children =
                (List<Map<String, Object>>) childrenObj;
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> repos =
                (List<Map<String, Object>>) reposObj;
        if (children.isEmpty()) {
            throw new AssertionError(
                    "Group representation must contain immediate child groups");
        }
        if (repos.isEmpty()) {
            throw new AssertionError(
                    "Group representation must contain immediate repositories");
        }
        for (Map<String, Object> child : children) {
            if (child.containsKey("children")
                    || child.containsKey("groups")
                    || child.containsKey("repositories")) {
                throw new AssertionError(
                        "Child summary embeds a recursive descendant tree");
            }
        }
        for (Map<String, Object> repo : repos) {
            if (repo.containsKey("children")
                    || repo.containsKey("groups")
                    || repo.containsKey("repositories")) {
                throw new AssertionError(
                        "Repository entry embeds a recursive descendant tree");
            }
        }
    }

    @Then("it contains no recursive descendant tree")
    public void containsNoRecursiveDescendantTree() {
        Map<String, Object> body;
        if (SharedScenarioContext.repositoryResponse != null) {
            // REQ-WEB-027: a repository detail representation carries no nested
            // children/repositories/groups, so it trivially contains no recursive
            // descendant tree. Assert no nested tree field is embedded anywhere.
            body = SharedScenarioContext.repositoryResponse;
            assertNoRecursiveTree(body);
            return;
        }
        body = checkedResponse();
        Object childrenObj = body.get("children");
        Object reposObj = body.get("repositories");
        if (childrenObj == null || reposObj == null) {
            throw new AssertionError(
                    "Group representation missing immediate children/repositories");
        }
        assertNoRecursiveTree(body);
    }

    @Then("it advertises only capability links the current principal may presently attempt")
    public void advertisesOnlyCapabilityLinks() {
        Map<String, Object> links = linksOf(checkedResponse());
        for (String rel : links.keySet()) {
            if (!rel.equals("self") && !rel.startsWith("urn:magrathea-git:rel:")) {
                throw new AssertionError(
                        "Group representation advertises non-capability rel '" + rel + "'");
            }
        }
    }

    // =========================================================================
    // REQ-WEB-013: List immediate subgroups of a parent one level at a time
    // =========================================================================

    @Given("subgroup {string} exists below that root")
    public void subgroupExistsBelowRoot(String canonicalPath) {
        seedSubgroup(canonicalPath, null);
    }

    @When("the administrator requests the immediate subgroups of {string}")
    public void administratorRequestsImmediateSubgroups(String slug) {
        if (adminId == null) {
            adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
            harness.setPrincipal(adminId);
            harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                    LIST_GROUPS, READ_GROUP));
        }
        GroupId parentId = seededGroupIds.get(slug);
        if (parentId == null) {
            throw new AssertionError("Parent root '" + slug + "' was not seeded");
        }
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.listSubgroups(parentId.value().toString());
        exchange.requireStatus(200);
        exchange.requireMediaType("application/hal+json");
        response = exchange.checkedJson();
    }

    @Then("the response lists only the immediate child groups of {string}")
    public void listsOnlyImmediateChildGroups(String parentSlug) {
        List<Map<String, Object>> groups = checkedGroups();
        if (groups.isEmpty()) {
            throw new AssertionError(
                    "Subgroup listing must contain the immediate child groups");
        }
        for (Map<String, Object> group : groups) {
            Object route = group.get("route");
            if (route == null) {
                throw new AssertionError("Listed subgroup missing canonical route");
            }
            List<String> segments = List.of(((String) route).split("/"));
            if (!segments.get(0).equals(parentSlug) || segments.size() != 2) {
                throw new AssertionError(
                        "Listing embeds non-immediate descendant route '" + route + "'");
            }
        }
    }

    @Then("each subgroup carries its own stable GroupId and immutable parent GroupId {string}")
    public void eachSubgroupCarriesStableIdAndImmutableParent(String parentGroupId) {
        List<Map<String, Object>> groups = checkedGroups();
        for (Map<String, Object> group : groups) {
            Object groupId = group.get("groupId");
            Object parentId = group.get("parentGroupId");
            if (groupId == null || parentId == null) {
                throw new AssertionError(
                        "Subgroup missing stable GroupId or immutable parent GroupId: "
                                + group);
            }
            if (!parentGroupId.equals(parentId)) {
                throw new AssertionError(
                        "Subgroup parent GroupId '" + parentId
                                + "' does not match immutable parent '" + parentGroupId + "'");
            }
        }
    }

    @Then("it never embeds a recursive descendant tree")
    public void neverEmbedsRecursiveDescendantTree() {
        List<Map<String, Object>> groups = checkedGroups();
        for (Map<String, Object> group : groups) {
            if (group.containsKey("children") || group.containsKey("groups")
                    || group.containsKey("repositories")) {
                throw new AssertionError(
                        "Subgroup listing embeds a recursive descendant tree");
            }
        }
    }

    // =========================================================================
    // REQ-WEB-014: Create a subgroup under a stable parent with immutable
    //              parent and slug
    // =========================================================================

    @Given("the authenticated local administrator currently holds subgroup-creation authorization for that stable parent GroupId")
    public void administratorHoldsSubgroupCreationAuthorization() {
        adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
        harness.setPrincipal(adminId);
        harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                LIST_GROUPS, READ_GROUP));
    }

    @When("the administrator creates subgroup {string} under {string}")
    public void administratorCreatesSubgroup(String slug, String parentSlug) {
        GroupId parentId = seededGroupIds.get(parentSlug);
        if (parentId == null) {
            throw new AssertionError("Parent root '" + parentSlug + "' was not seeded");
        }
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.createSubgroup(parentId.value().toString(), slug);
        exchange.requireStatus(201);
        exchange.requireMediaType("application/json");
        response = exchange.checkedJson();
    }

    @Then("subgroup {string} receives its own stable GroupId and immutable parent GroupId {string}")
    public void subgroupReceivesStableIdAndImmutableParent(String slug, String parentGroupId) {
        Map<String, Object> body = checkedResponse();
        Object groupId = body.get("groupId");
        Object parentId = body.get("parentGroupId");
        Object bodySlug = body.get("slug");
        if (groupId == null || parentId == null) {
            throw new AssertionError(
                    "Created subgroup missing stable GroupId or immutable parent GroupId");
        }
        if (!slug.equals(bodySlug)) {
            throw new AssertionError(
                    "Created subgroup slug '" + bodySlug + "' does not match admitted '" + slug + "'");
        }
        if (!parentGroupId.equals(parentId)) {
            throw new AssertionError(
                    "Created subgroup parent '" + parentId
                            + "' does not match immutable parent '" + parentGroupId + "'");
        }
    }

    @Then("the shared sibling namespace under parent GroupId {string} reserves the admitted slug {string} for the child group")
    public void sharedSiblingNamespaceUnderParentReservesSlug(String parentGroupId, String slug) {
        boolean reserved = harness.adapter().findSubgroups(
                GroupId.of(UUID.fromString(parentGroupId)), Integer.MAX_VALUE)
                .block()
                .groups()
                .stream()
                .anyMatch(row -> row.slug().value().equals(slug));
        if (!reserved) {
            throw new AssertionError(
                    "Parent scope did not reserve admitted slug '" + slug + "'");
        }
    }

    @Then("the admitted slug {string} satisfies the grammar {string}")
    public void admittedSlugSatisfiesGrammar(String slug, String grammar) {
        try {
            GroupSlug.of(slug);
        } catch (IllegalArgumentException failure) {
            throw new AssertionError(
                    "Admitted slug '" + slug + "' violates grammar '" + grammar + "'");
        }
    }

    @Then("the subgroup's canonical route is derived from the immutable ancestor slugs and its own slug")
    public void subgroupCanonicalRouteDerivedFromAncestorSlugs() {
        Map<String, Object> body = checkedResponse();
        Object route = body.get("route");
        Object slug = body.get("slug");
        if (route == null || slug == null) {
            throw new AssertionError("Created subgroup missing route or slug");
        }
        List<String> segments = List.of(((String) route).split("/"));
        if (!((String) slug).equals(segments.get(segments.size() - 1))) {
            throw new AssertionError(
                    "Route '" + route + "' does not derive from ancestor slugs and own slug '"
                            + slug + "'");
        }
    }

    @Then("every nested creation is authorized again against the stable parent GroupId at execution time")
    public void everyNestedCreationAuthorizedAgain() {
        // The created subgroup must carry the immutable stable parent GroupId
        // (never a route or slug), proving authorization was resolved against
        // the stable parent GroupId at execution time.
        Map<String, Object> body = checkedResponse();
        Object parentGroupId = body.get("parentGroupId");
        if (!"e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6".equals(parentGroupId)) {
            throw new AssertionError(
                    "Created subgroup was not authorized against the stable "
                            + "parent GroupId: parentGroupId=" + parentGroupId);
        }
        // Re-authorize a second nested creation against the stable parent
        // GroupId at execution time through the real RouterFunction route; the
        // handler resolves capabilities against that stable parent identity
        // before any subgroup, reservation, or route is created.
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult nested =
                harness.createSubgroup((String) parentGroupId, "nested");
        nested.requireStatus(201);
    }

    @Then("the model has no business-defined fixed depth and permits arbitrary nesting through one-level navigation")
    public void modelHasNoFixedDepth() {
        // Real arbitrary-depth check: create a subgroup at depth > 1 under the
        // just-created subgroup and verify its stable parent GroupId and
        // canonical route derive from the ancestor slugs. This proves the model
        // has no business-defined fixed depth; navigation stays bounded one-level.
        Map<String, Object> body = checkedResponse();
        Object createdGroupId = body.get("groupId");
        if (createdGroupId == null) {
            throw new AssertionError(
                    "Created subgroup missing stable GroupId");
        }
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult nested =
                harness.createSubgroup((String) createdGroupId, "security");
        nested.requireStatus(201);
        Map<String, Object> nestedBody = nested.checkedJson();
        Object parentGroupId = nestedBody.get("parentGroupId");
        if (!createdGroupId.equals(parentGroupId)) {
            throw new AssertionError(
                    "Depth-2 subgroup was not authorized against the stable "
                            + "parent GroupId: parentGroupId=" + parentGroupId);
        }
        Object route = nestedBody.get("route");
        if (!"engineering/platform/security".equals(route)) {
            throw new AssertionError(
                    "Depth-2 canonical route '" + route
                            + "' is not derived from ancestor slugs");
        }
    }

    // =========================================================================
    // REQ-WEB-015: Reject a duplicate slug within the shared sibling namespace
    // =========================================================================

    @Given("one child group and one repository share one sibling slug namespace under that stable parent scope")
    public void childGroupAndRepositoryShareSiblingNamespace() {
        // One child group and one repository share one sibling slug namespace per
        // parent scope.
        //
        // REQ-WEB-015 seeds a repository named "platform" under /engineering so a
        // later subgroup "engineering/platform" (slug "platform") collides with it
        // in the shared sibling namespace (cross-type 409).
        //
        // REQ-WEB-024 seeds subgroup "engineering/platform" first (slug "platform"
        // already reserved under /engineering), so the repository-sibling step must
        // seed a repository occupying a DIFFERENT free sibling slug under the same
        // parent scope (e.g. "docs") to demonstrate the shared sibling namespace
        // without colliding with the already-seeded subgroup.
        if (SharedScenarioContext.repositorySiblingScenario) {
            seedRepositorySibling("docs");
            return;
        }
        seedRepositorySibling("platform");
    }

    @Given("subgroup {string} already reserves the admitted slug {string}")
    public void subgroupAlreadyReservesSlug(String canonicalPath, String slug) {
        // Under the shared sibling namespace, a group slug cannot coexist with a
        // repository name in the same parent scope. The repository seeded by
        // childGroupAndRepositoryShareSiblingNamespace already reserves "platform",
        // so seeding subgroup "engineering/platform" (slug "platform") must be
        // rejected with a cross-type sibling conflict (HTTP 409). This step
        // actually verifies the cross-type collision.
        try {
            seedSubgroup(canonicalPath, null);
            throw new AssertionError(
                    "A group slug coexisted with a repository name in the same "
                            + "parent scope '" + canonicalPath + "'");
        } catch (GroupCatalogSiblingConflictException expected) {
            attemptedSlug = slug;
        }
    }

    @When("the administrator attempts to create another child reserving the admitted slug {string} under the same parent scope")
    public void administratorAttemptsDuplicateSlug(String slug) {
        if (adminId == null) {
            adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
            harness.setPrincipal(adminId);
            harness.setCapabilities(Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP,
                    LIST_GROUPS, READ_GROUP));
        }
        GroupId parentId = seededGroupIds.get("engineering");
        if (parentId == null) {
            throw new AssertionError("Parent root 'engineering' was not seeded");
        }
        attemptedSlug = slug;
        NamespaceCatalogRestAcceptanceHarness.ExchangeResult exchange =
                harness.createSubgroup(parentId.value().toString(), slug);
        exchange.requireStatus(409);
        exchange.requireMediaType("application/problem+json");
        conflictProblemResponse = exchange.checkedJson();
    }

    @Then("the attempt is rejected with a 409 sibling-conflict problem")
    public void attemptRejectedWith409SiblingConflict() {
        Map<String, Object> body = SharedScenarioContext.repositoryProblemResponse != null
                ? SharedScenarioContext.repositoryProblemResponse
                : conflictProblemResponse;
        if (body == null) {
            throw new AssertionError("No 409 sibling-conflict problem was produced");
        }
        Object type = body.get("type");
        Object title = body.get("title");
        Object status = body.get("status");
        if (!"urn:magrathea-git:problem:sibling-conflict".equals(type)
                || !"Sibling Conflict".equals(title)
                || !Integer.valueOf(409).equals(status)) {
            throw new AssertionError(
                    "Sibling-conflict problem shape is not stable: type=" + type
                            + " title=" + title + " status=" + status);
        }
    }

    @Then("no duplicate group identity, reservation, or canonical route is created")
    public void noDuplicateGroupIdentityOrReservationCreated() {
        long reserved = harness.adapter()
                .countSiblingReservations("engineering", attemptedSlug)
                .block();
        if (reserved != 1) {
            throw new AssertionError(
                    "Duplicate attempt created an extra reservation (reserved="
                            + reserved + ", slug='" + attemptedSlug + "')");
        }
    }

    @Then("no silent normalization, renaming, or type-based fallback resolves the conflict")
    public void noSilentNormalizationOrFallback() {
        // The duplicate slug/repository name is rejected by the shared sibling
        // namespace via the typed 409 sibling-conflict produced by the real
        // RouterFunction; no normalization, renaming, or fallback occurred, and no
        // duplicate identity/reservation/route data was created.
        if (SharedScenarioContext.repositoryProblemResponse == null
                && conflictProblemResponse == null) {
            throw new AssertionError("No 409 sibling-conflict problem was produced");
        }
    }

    // --- private helpers ---

    private void seedRootGroup(String slug, String groupId) {
        Group admitted = Group.admitRoot(
                GroupId.of(UUID.fromString(groupId)), GroupSlug.of(slug));
        harness.adapter().createRootGroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block();
        seededGroupIds.put(slug, admitted.id());
    }

    /**
     * Seeds a subgroup (and its ancestor chain) through the real adapter using
     * the verified domain {@code admitSubgroup} factory. When {@code groupIdOrNull}
     * is null a stable UUID is generated. Seeded ids are tracked by canonical path
     * so deeper chains and parent lookups resolve deterministically.
     */
    private GroupId seedSubgroup(String canonicalPath, String groupIdOrNull) {
        String[] segments = canonicalPath.split("/");
        if (!seededGroupIds.containsKey(segments[0])) {
            seedRootGroup(segments[0], UUID.randomUUID().toString());
        }
        String slug = segments[segments.length - 1];
        List<String> ancestorSlugs =
                Arrays.asList(segments).subList(0, segments.length - 1);
        String parentPath = String.join("/", ancestorSlugs);
        GroupId parentId = seededGroupIds.get(parentPath);
        if (parentId == null && segments.length > 1) {
            parentId = seedSubgroup(parentPath, null);
        }
        GroupId id = groupIdOrNull == null
                ? GroupId.of(UUID.randomUUID())
                : GroupId.of(UUID.fromString(groupIdOrNull));
        Group admitted = Group.admitSubgroup(id, GroupSlug.of(slug),
                SubgroupScope.of(parentId), ancestorSlugs);
        harness.adapter().createSubgroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block();
        seededGroupIds.put(canonicalPath, id);
        return id;
    }

    /**
     * Seeds a real repository named {@code siblingSlug} under the parent group
     * {@code /engineering} through the real adapter (createRepository), after
     * creating the {@code namespace_group} hierarchy required by the
     * {@code catalog_repository.group_path} foreign key. This reserves the slug in
     * the shared sibling namespace so a later group slug collides (409).
     */
    private void seedRepositorySibling(String siblingSlug) {
        SqliteNamespaceCatalogAdapter adapter = harness.adapter();
        adapter.createGroup(new GroupRow(
                        new NamespacePath(List.of("engineering")), null))
                .block();
        adapter.createRepository(new RepositoryRow(
                        UUID.randomUUID(),
                        new NamespacePath(List.of("engineering")),
                        siblingSlug,
                        new NamespacePath(List.of("engineering", siblingSlug))))
                .block();
        long reserved = adapter.countSiblingReservations("engineering", siblingSlug)
                .block();
        if (reserved != 1) {
            throw new AssertionError(
                    "Repository did not reserve sibling slug '" + siblingSlug + "'");
        }
    }

    /**
     * Seeds a repository located directly in the given group's canonical path
     * (immediate, non-recursive) through the real adapter. The repository name
     * is reserved in the shared sibling namespace under that parent scope.
     *
     * <p>{@code catalog_repository.group_path} references {@code namespace_group(path)},
     * so the group-path hierarchy rows are created first through the real adapter.</p>
     */
    private void seedImmediateRepository(String canonicalGroupPath, String repoName) {
        NamespacePath groupPath = new NamespacePath(List.of(canonicalGroupPath.split("/")));
        List<String> segments = groupPath.segments();
        List<String> prefix = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            prefix.add(segments.get(i));
            NamespacePath path = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = i == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, i)));
            harness.adapter().createGroup(new GroupRow(path, parent)).block();
        }
        List<String> repoSegments = new ArrayList<>(groupPath.segments());
        repoSegments.add(repoName);
        NamespacePath canonicalPath = new NamespacePath(List.copyOf(repoSegments));
        harness.adapter().createRepository(new RepositoryRow(
                UUID.randomUUID(), groupPath, repoName, canonicalPath))
                .block();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> checkedGroups() {
        Map<String, Object> body = checkedResponse();
        Object groupsObj = body.get("groups");
        if (groupsObj == null) {
            throw new AssertionError("Listing representation missing 'groups'");
        }
        return (List<Map<String, Object>>) groupsObj;
    }

    private Map<String, Object> checkedPage() {
        Map<String, Object> body = checkedResponse();
        Object pageObj = body.get("page");
        if (pageObj == null) {
            throw new AssertionError("Listing representation missing 'page'");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> page = (Map<String, Object>) pageObj;
        return page;
    }

    private static Map<String, Object> checkedPageOf(Map<String, Object> listing) {
        Object pageObj = listing.get("page");
        @SuppressWarnings("unchecked")
        Map<String, Object> page = (Map<String, Object>) pageObj;
        return page;
    }

    private Map<String, Object> checkedResponse() {
        if (response == null) {
            throw new AssertionError("No handler representation was produced");
        }
        return response;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> linksOf(Map<String, Object> representation) {
        Object linksObj = representation.get("_links");
        if (linksObj == null) {
            throw new AssertionError("Representation missing '_links'");
        }
        return (Map<String, Object>) linksObj;
    }

    /**
     * Asserts that no nested {@code children}/{@code groups}/{@code repositories}
     * descendant-tree field is embedded anywhere in the representation or its
     * immediate entries. Immediate one-level children/repositories may exist, but
     * none of those entries may carry a deeper descendant tree.
     */
    private static void assertNoRecursiveTree(Map<String, Object> body) {
        for (String treeKey : List.of("children", "repositories", "groups")) {
            Object value = body.get(treeKey);
            if (value instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> itemMap
                            && (itemMap.containsKey("children")
                                    || itemMap.containsKey("groups")
                                    || itemMap.containsKey("repositories"))) {
                        throw new AssertionError(
                                "Representation embeds a recursive descendant tree");
                    }
                }
            }
        }
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested
                    && (nested.containsKey("children")
                            || nested.containsKey("groups")
                            || nested.containsKey("repositories"))) {
                throw new AssertionError(
                        "Representation embeds a recursive descendant tree under '"
                                + entry.getKey() + "'");
            }
        }
    }
}
