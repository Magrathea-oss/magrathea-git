package works.magrathea.git.namespace.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;
import works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogCreationResult;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * REQ-NS-004: the creator of a group receives repository-creation authority in it.
 *
 * <p>The composition mirrors production: the namespace catalog REST surface is
 * authorized by the group-capability port, while online VANILLA Repository
 * creation is authorized only by the stable-identity current-grant ACL
 * ({@link CurrentStableGroupRepositoryCreationAuthorizationAcl}) over real
 * file-backed SQLite current state. ADR-0018 authorizes the creator grant; the
 * ACL keeps its no-fallback point query, so a group that the principal did not
 * create must still resolve no authority.</p>
 */
public final class GroupCreatorGrantSteps {

    private static final String CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    private static final String CREATE_SUBGROUP = "CREATE_SUBGROUP";
    private static final String CREATE_REPOSITORY = "CREATE_REPOSITORY";

    private static final Map<String, String> PRINCIPALS = Map.of(
            "creator", "11111111-1111-4111-8111-111111111111",
            "observer", "22222222-2222-4222-8222-222222222222");

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private GroupCatalogService catalog;
    private CurrentStableGroupRepositoryCreationAuthorizationAcl creationAcl;

    /** Aliases the group-capability port currently authorizes for group creation. */
    private final Set<String> groupCreatingAliases = new java.util.HashSet<>();
    private final Map<String, GroupId> groupsBySlug = new HashMap<>();

    @Before("@REQ-NS-004")
    public void startCatalog() throws IOException {
        database = Files.createTempFile("req-ns-004-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        adapter.initialize().block();
        groupCreatingAliases.clear();
        groupsBySlug.clear();
        GroupCatalogAuthorizationPort groupSurface =
                (principalId, groupId) -> Mono.just(
                        PRINCIPALS.get("creator").equals(principalId)
                                && groupCreatingAliases.contains("creator")
                                ? Set.of(CREATE_ROOT_GROUP, CREATE_SUBGROUP)
                                : Set.<String>of());
        catalog = new GroupCatalogService(adapter, adapter, groupSurface, adapter, adapter);
        creationAcl = new CurrentStableGroupRepositoryCreationAuthorizationAcl(adapter);
    }

    @After("@REQ-NS-004")
    public void stopCatalog() throws IOException {
        if (adapter != null) {
            adapter.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    @Given("the namespace catalog holds the pre-existing root group {string} admitted without a creator principal")
    public void seedGroupWithoutCreator(String slug) {
        Group admitted = catalog.createRootGroup(GroupSlug.of(slug)).block();
        groupsBySlug.put(slug, admitted.id());
    }

    @Given("the principal {string} may create root groups and subgroups")
    public void principalMayCreateGroups(String alias) {
        groupCreatingAliases.add(alias);
    }

    @Given("the principal {string} may not create root groups or subgroups")
    public void principalMayNotCreateGroups(String alias) {
        groupCreatingAliases.remove(alias);
    }

    @Given("{string} holds no REPOSITORY_CREATE current group permission grant on {string}")
    public void principalHoldsNoCurrentGrant(String alias, String slug) {
        requireNoGrant(alias, slug);
    }

    @When("{string} creates root group {string} and then creates the subgroup {string} below it")
    public void creatorCreatesRootGroupAndSubgroup(String alias, String rootSlug,
            String subgroupSlug) {
        GroupCatalogCreationResult root = catalog.createRootGroup(
                principal(alias), GroupSlug.of(rootSlug)).block();
        if (root == null) {
            throw new AssertionError("authorized root-group creation emitted no result");
        }
        groupsBySlug.put(rootSlug, root.group().id());
        GroupCatalogCreationResult subgroup = catalog.createSubgroup(
                principal(alias), root.group().id(), GroupSlug.of(subgroupSlug)).block();
        if (subgroup == null) {
            throw new AssertionError("authorized subgroup creation emitted no result");
        }
        groupsBySlug.put(subgroupSlug, subgroup.group().id());
    }

    @Then("{string} holds the REPOSITORY_CREATE current group permission grant on {string} and on {string}")
    public void creatorHoldsCurrentGrantOnBoth(String alias, String firstSlug,
            String secondSlug) {
        requireGrant(alias, firstSlug);
        requireGrant(alias, secondSlug);
    }

    @Then("the stable-identity creation authorization resolves CREATE_REPOSITORY for {string} on {string} and on {string}")
    public void creationAuthorizationResolvesForBoth(String alias, String firstSlug,
            String secondSlug) {
        requireCapability(alias, firstSlug);
        requireCapability(alias, secondSlug);
    }

    @Then("no other principal resolves CREATE_REPOSITORY on {string} or on {string}")
    public void noOtherPrincipalResolvesCreation(String firstSlug, String secondSlug) {
        String observer = principal("observer");
        requireNoCapability(observer, firstSlug);
        requireNoCapability(observer, secondSlug);
    }

    @Then("{string} still holds no CREATE_REPOSITORY authority on {string}")
    public void stillNoCreationAuthority(String alias, String slug) {
        requireNoCapability(principal(alias), slug);
    }

    private String principal(String alias) {
        String value = PRINCIPALS.get(alias);
        if (value == null) {
            throw new AssertionError("Unknown principal alias: " + alias);
        }
        return value;
    }

    private GroupId group(String slug) {
        GroupId id = groupsBySlug.get(slug);
        if (id == null) {
            throw new AssertionError("No group recorded for slug '" + slug + "'");
        }
        return id;
    }

    private void requireGrant(String alias, String slug) {
        Object grant = adapter.findCurrentGroupPermission(
                principal(alias), group(slug), RepositoryPermission.REPOSITORY_CREATE)
                .block();
        if (grant == null) {
            throw new AssertionError("expected REPOSITORY_CREATE current group grant for '"
                    + alias + "' on '" + slug + "' but the point query was empty");
        }
    }

    private void requireNoGrant(String alias, String slug) {
        Object grant = adapter.findCurrentGroupPermission(
                principal(alias), group(slug), RepositoryPermission.REPOSITORY_CREATE)
                .block();
        if (grant != null) {
            throw new AssertionError("unexpected REPOSITORY_CREATE current group grant for '"
                    + alias + "' on '" + slug + "'");
        }
    }

    private void requireCapability(String alias, String slug) {
        Set<String> capabilities = creationAcl.resolveCurrentPrincipalCapabilities(
                principal(alias), group(slug)).block();
        if (capabilities == null || !capabilities.contains(CREATE_REPOSITORY)) {
            throw new AssertionError("stable-identity creation authorization did not resolve "
                    + CREATE_REPOSITORY + " for '" + alias + "' on '" + slug + "': "
                    + capabilities);
        }
    }

    private void requireNoCapability(String principal, String slug) {
        Set<String> capabilities = creationAcl.resolveCurrentPrincipalCapabilities(
                principal, group(slug)).block();
        if (capabilities != null && capabilities.contains(CREATE_REPOSITORY)) {
            throw new AssertionError("stable-identity creation authorization widened "
                    + CREATE_REPOSITORY + " for principal " + principal + " on '" + slug + "'");
        }
    }
}
