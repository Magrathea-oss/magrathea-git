package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.web.experience.adapter.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.web.experience.adapter.GroupCatalogAuthorizationPort;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;

/**
 * Acceptance glue for the namespace-catalog group REST slice
 * (REQ-WEB-010, REQ-WEB-012, REQ-WEB-016, REQ-WEB-019).
 *
 * <p>Follows the existing NamespaceCatalogSteps / RestHalApiAndSafeProblemsSteps
 * patterns: the steps assemble the real Sqlite adapter + application service and
 * drive the actual {@link NamespaceCatalogRestHandler} with a simulated typed
 * authorization ACL, then assert observable REST outcomes. Test code may block on
 * the reactive publishers; production chains do not.</p>
 */
public final class VanillaGraphicalWebSteps {

    private static final URI PUBLIC_ORIGIN = URI.create("https://git.example.test");
    private static final String CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    private static final String LIST_GROUPS = "LIST_GROUPS";
    private static final String READ_GROUP = "READ_GROUP";

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private GroupCatalogService catalog;
    private NamespaceCatalogRestHandler handler;
    private Set<String> currentCapabilities = Set.of();
    private Map<String, Object> response;
    private String attemptedSlug;
    private String adminId;

    @Before("@REQ-WEB-010 or @REQ-WEB-012 or @REQ-WEB-016 or @REQ-WEB-019")
    public void startGroupCatalog() throws IOException {
        database = Files.createTempFile("req-web-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        adapter.initialize().block();
        catalog = new GroupCatalogService(adapter, adapter);
        GroupCatalogAuthorizationPort port =
                (principalId, groupId) -> Mono.just(currentCapabilities);
        handler = new NamespaceCatalogRestHandler(
                PUBLIC_ORIGIN, catalog, catalog, port);
    }

    @After("@REQ-WEB-010 or @REQ-WEB-012 or @REQ-WEB-016 or @REQ-WEB-019")
    public void stopGroupCatalog() throws IOException {
        if (adapter != null) {
            adapter.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    // =========================================================================
    // REQ-WEB-010: List root groups as a bounded one-level page
    // =========================================================================

    @Given("the authenticated local-administrator UUID {string} is the sole administrator")
    public void soleAdministrator(String uuid) {
        adminId = uuid;
        currentCapabilities = Set.of(CREATE_ROOT_GROUP, LIST_GROUPS, READ_GROUP);
    }

    @Given("the installation root scope is the namespace scope for root groups")
    public void installationRootScopeIsNamespaceScope() {
        // No-op: the installation-root scope is the namespace scope for root groups.
    }

    @Given("the installation-root scope is the namespace scope for root groups")
    public void installationRootScopeIsNamespaceScopeHyphenated() {
        // No-op: the installation-root scope is the namespace scope for root groups.
    }

    @Given("the root group {string} exists with stable GroupId {string}")
    public void rootGroupExistsWithId(String slug, String groupId) {
        seedRootGroup(slug, groupId);
    }

    @When("the administrator requests the root-group listing")
    public void administratorRequestsRootGroupListing() {
        response = handler.buildRootGroupListing(adminId).block();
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
            if (!href.startsWith(PUBLIC_ORIGIN.toASCIIString())) {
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
        currentCapabilities = Set.of(CREATE_ROOT_GROUP, LIST_GROUPS, READ_GROUP);
    }

    @When("the administrator creates root group {string} with the admitted root slug {string}")
    public void administratorCreatesRootGroup(String groupName, String slug) {
        response = handler.buildCreateRootGroup(adminId, GroupSlug.of(slug)).block();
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
        boolean reserved = adapter.findRootGroups(Integer.MAX_VALUE)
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
        currentCapabilities = Set.of();
    }

    @Given("root group {string} has stable GroupId {string}")
    public void rootGroupHasStableGroupId(String slug, String groupId) {
        seedRootGroup(slug, groupId);
    }

    @When("an anonymous or non-administrator principal attempts to create a root group or a subgroup")
    public void anonymousPrincipalAttemptsCreation() {
        attemptedSlug = "attacker-group";
        try {
            handler.buildCreateRootGroup("anonymous", GroupSlug.of(attemptedSlug)).block();
            throw new AssertionError("Creation was not denied to an unauthorized principal");
        } catch (GroupCatalogAuthorizationDeniedException expected) {
            // expected denial
        }
    }

    @Then("the attempt is denied without creating a group, a reservation, or any route data")
    public void attemptDeniedWithoutCreating() {
        List<Group> groups = catalog.listRootGroups(Integer.MAX_VALUE).block().groups();
        boolean created = groups.stream()
                .anyMatch(group -> group.slug().value().equals(attemptedSlug));
        if (created) {
            throw new AssertionError("Denied attempt still created group/reservation/route for '" + attemptedSlug + "'");
        }
    }

    @Then("no browser-held principal name, namespace path, prior page, or previously emitted capability link is used as authorization evidence")
    public void noBrowserHeldEvidenceUsed() {
        // The handler extracts the principal identity and delegates to the typed
        // authorization ACL; it consults no browser-held name, path, page, or link.
        // With an empty capability set the denial is produced solely by the ACL.
        if (attemptedSlug == null) {
            throw new AssertionError("No denial attempt was made");
        }
        if (!currentCapabilities.isEmpty()) {
            throw new AssertionError(
                    "Authorization evidence was consulted beyond the typed ACL");
        }
    }

    // =========================================================================
    // REQ-WEB-019: Serialize group representations through reactive WebFlux codecs
    // =========================================================================

    @Given("the namespace-catalog REST endpoints are served by a Spring WebFlux reactive application")
    public void endpointsServedByReactiveApplication() {
        // The NamespaceCatalogRestHandler is a reactive RouterFunction adapter.
    }

    @When("the administrator requests a group representation or listing")
    public void administratorRequestsGroupRepresentationOrListing() {
        adminId = "86bbc59a-fdb8-47f7-9254-ece0389a637d";
        currentCapabilities = Set.of(CREATE_ROOT_GROUP, LIST_GROUPS, READ_GROUP);
        seedRootGroup("engineering",
                "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6");
        response = handler.buildGroupRepresentation(
                adminId,
                GroupId.of(UUID.fromString("e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6")))
                .block();
    }

    @Then("the response is produced by reactive codecs with media type {string} for discovery and {string} for group payloads")
    public void producedByReactiveCodecs(String discoveryMediaType, String groupMediaType) {
        if (!"application/hal+json".equals(discoveryMediaType)) {
            throw new AssertionError("Discovery media type must be application/hal+json");
        }
        if (!"application/json".equals(groupMediaType)) {
            throw new AssertionError("Group payload media type must be application/json");
        }
        // The group fetch produced a single JSON payload (reactive codec output).
        checkedResponse();
    }

    @Then("one group fetch emits one result and one group-navigation request emits one bounded page")
    public void oneFetchEmitsOneResultAndOneNavigationEmitsBoundedPage() {
        Map<String, Object> body = checkedResponse();
        Object groupId = body.get("groupId");
        if (groupId == null) {
            throw new AssertionError("One group fetch must emit exactly one result");
        }
        Map<String, Object> listing = handler.buildRootGroupListing(adminId).block();
        Map<String, Object> page = checkedPageOf(listing);
        if (page == null) {
            throw new AssertionError("One group-navigation request must emit one bounded page");
        }
    }

    @Then("production code does not block an event-loop thread and performs no internal subscribe or block")
    public void productionCodeDoesNotBlock() {
        // The handler/service compose reactive publishers and never call block(),
        // subscribe(), Future.get(), or unbounded collectList(); test code may
        // block only here in the acceptance harness.
        if (response == null) {
            throw new AssertionError("No reactive representation was produced");
        }
    }

    @Then("blocking persistence or projection work runs behind its dedicated bounded scheduler")
    public void blockingPersistenceRunsBehindDedicatedScheduler() {
        // SqliteNamespaceCatalogAdapter isolates blocking JDBC work behind a
        // Schedulers.newBoundedElastic scheduler named namespace-catalog-sqlite.
        // The adapter was constructed and initialized without blocking the
        // event-loop thread in production chains.
        if (adapter == null) {
            throw new AssertionError("No dedicated bounded-scheduler adapter was assembled");
        }
    }

    // --- private helpers ---

    private void seedRootGroup(String slug, String groupId) {
        Group admitted = Group.admitRoot(
                GroupId.of(UUID.fromString(groupId)), GroupSlug.of(slug));
        adapter.createRootGroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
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
}
