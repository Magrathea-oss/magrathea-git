package works.magrathea.git.reqsqlite014.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogPage;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * REQ-SQLITE-014: the runtime admits the authoritative namespace catalog
 * database owner-only.
 *
 * <p>The deployed failure this requirement closes is observational: a directory
 * whose catalog database was created by the runtime holds the file `rw-r--r--`,
 * while {@code OwnerOnlySshGitRuntimeLayout.validateTree} walks the whole
 * installation tree and refuses to start the Git listener on any broader mode.
 * Each admission here builds a fresh adapter instance, which is what a service
 * restart does, so convergence is proven across the boundary the deployment
 * actually crosses.</p>
 *
 * <p>The exact current authorization query is deliberately passive: it admits no
 * schema and changes no permissions. It is asserted as such so the read-only
 * authorization seam stays free of any storage-layout side effect.</p>
 */
public final class SqliteCatalogOwnerOnlyLayoutSteps {

    private static final String DATABASE_FILENAME = "namespace-catalog.sqlite";
    private static final Set<PosixFilePermission> OWNER_FILE = Set.of(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    private Path directory;
    private SqliteNamespaceCatalogAdapter adapter;
    private GroupId createdGroupId;

    @Before("@REQ-SQLITE-014")
    public void startInstallation() throws IOException {
        directory = Files.createTempDirectory("req-sqlite-014-");
        adapter = null;
        createdGroupId = null;
    }

    @After("@REQ-SQLITE-014")
    public void stopInstallation() throws IOException {
        if (adapter != null) {
            adapter.close();
            adapter = null;
        }
        if (directory != null) {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.toList().reversed()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    @Given("an installation data directory {string} holding no namespace catalog database")
    public void installationWithoutCatalog(String alias) {
        requireDatabaseAbsent();
    }

    @When("the namespace catalog adapter admits its authoritative schema in that directory")
    public void admitSchema() {
        // A fresh adapter instance models a restarted service, which is the
        // boundary the deployment crosses when the broader mode is observed.
        if (adapter != null) {
            adapter.close();
        }
        adapter = new SqliteNamespaceCatalogAdapter(databaseUrl(), 1, 8);
        adapter.initialize().block();
    }

    @Then("the namespace catalog database file is a regular file readable and writable only by its owner")
    public void databaseIsOwnerOnly() throws IOException {
        PosixFileAttributes attributes = Files.readAttributes(
                databaseFile(), PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) {
            throw new AssertionError("namespace catalog database is not a regular file: owner="
                    + attributes.owner() + " permissions="
                    + PosixFilePermissions.toString(attributes.permissions()));
        }
        if (!attributes.permissions().equals(OWNER_FILE)) {
            throw new AssertionError("expected owner-only namespace catalog database but was "
                    + PosixFilePermissions.toString(attributes.permissions()));
        }
    }

    @When("the adapter creates root group {string} and reads it back through the catalog query")
    public void createRootGroupAndReadBack(String slug) {
        GroupSlug groupSlug = GroupSlug.of(slug);
        NamespaceGroupRow row = new NamespaceGroupRow(
                GroupId.of(UUID.randomUUID()), groupSlug,
                new InstallationRootScope(), GroupRoute.forRootSlug(groupSlug));
        NamespaceGroupRow persisted = adapter.createRootGroup(row).block();
        if (persisted == null) {
            throw new AssertionError("authorized root-group creation emitted no row");
        }
        createdGroupId = persisted.id();
        adapter.findRootGroups(10).block();
    }

    @Then("the read-back reports exactly the root group {string}")
    public void readBackReportsExactly(String slug) {
        requireExactlyOneRootGroup(slug);
    }

    @Given("the namespace catalog database in that directory has permissions {string}")
    public void broadenDatabasePermissions(String mode) throws IOException {
        Files.setPosixFilePermissions(databaseFile(), PosixFilePermissions.fromString(mode));
    }

    @And("root group {string} is still readable through the catalog query")
    public void rootGroupStillReadable(String slug) {
        requireExactlyOneRootGroup(slug);
    }

    @And("the exact current authorization query never admits a schema or changes database permissions")
    public void authorizationQueryIsPassive() throws IOException {
        if (createdGroupId == null) {
            throw new AssertionError("no created group is available for the point query");
        }
        Set<PosixFilePermission> broadened = PosixFilePermissions.fromString("rw-r--r--");
        Files.setPosixFilePermissions(databaseFile(), broadened);
        Object grant = adapter.findCurrentGroupPermission(
                "11111111-1111-4111-8111-111111111111", createdGroupId,
                RepositoryPermission.REPOSITORY_CREATE).block();
        PosixFileAttributes attributes = Files.readAttributes(
                databaseFile(), PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (grant != null) {
            throw new AssertionError("the point query fabricated a current group grant: " + grant);
        }
        if (!attributes.permissions().equals(broadened)) {
            throw new AssertionError("the exact current authorization query changed database "
                    + "permissions from rw-r--r-- to "
                    + PosixFilePermissions.toString(attributes.permissions()));
        }
    }

    private void requireExactlyOneRootGroup(String slug) {
        NamespaceGroupCatalogPage page = adapter.findRootGroups(10).block();
        if (page == null) {
            throw new AssertionError("the catalog query emitted no page");
        }
        long matches = page.groups().stream()
                .filter(group -> group.slug().value().equals(slug)).count();
        if (matches != 1 || page.groups().size() != 1) {
            throw new AssertionError("expected exactly one root group '" + slug + "' but saw "
                    + page.groups().size() + " rows with " + matches + " matches");
        }
    }

    private void requireDatabaseAbsent() {
        if (Files.exists(databaseFile(), LinkOption.NOFOLLOW_LINKS)) {
            throw new AssertionError("the installation data directory must start without a "
                    + "namespace catalog database");
        }
    }

    private Path databaseFile() {
        return directory.resolve(DATABASE_FILENAME);
    }

    private String databaseUrl() {
        return "jdbc:sqlite:" + databaseFile();
    }
}
