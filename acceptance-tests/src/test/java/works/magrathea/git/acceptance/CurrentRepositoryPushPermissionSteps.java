package works.magrathea.git.acceptance;

import io.cucumber.java.en.Given;
import java.util.Objects;

/** Shared glue for the current repository-push permission phrase. */
public final class CurrentRepositoryPushPermissionSteps {

    private static final ThreadLocal<PermissionGrant> ACTIVE_GRANT = new ThreadLocal<>();

    static void install(PermissionGrant grant) {
        ACTIVE_GRANT.set(Objects.requireNonNull(grant, "grant"));
    }

    static void clear() {
        ACTIVE_GRANT.remove();
    }

    @Given("principal {string} currently has repository-scoped {string} for {string}")
    public void principalHasRepositoryScopedPermission(
            String principal, String permission, String repositoryLabel) {
        PermissionGrant grant = ACTIVE_GRANT.get();
        if (grant == null) {
            throw new AssertionError("No governed-push permission fixture is active");
        }
        grant.accept(principal, permission, repositoryLabel);
    }

    @FunctionalInterface
    interface PermissionGrant {
        void accept(String principal, String permission, String repositoryLabel);
    }
}
