package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.List;

import works.magrathea.git.namespace.catalog.domain.RepositoryState;

public class RepositoryStateSpec extends RepositoryStateSpecSupport {
    public void it_exposes_exactly_the_catalog_lifecycle_in_order() {
        shouldBeAnEnum();
        shouldHaveConstant("RECOVERY_REQUIRED");
        shouldHaveConstant("READY");
        shouldEqual(
                List.of(RepositoryState.values()),
                List.of(RepositoryState.RECOVERY_REQUIRED, RepositoryState.READY));
    }
}
