package spec.works.magrathea.git.namespace.catalog.domain;

import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessMismatch;

public class RepositoryReadinessMismatchSpec extends RepositoryReadinessMismatchSpecSupport {
    public void it_is_the_typed_failure_for_a_repository_readiness_facts_mismatch() {
        shouldExtend(java.lang.RuntimeException.class);
        beConstructedWith();
        shouldHaveType(RepositoryReadinessMismatch.class);
        shouldEqual(
                subject().getMessage(),
                "Repository readiness verification does not match admitted repository facts");
    }
}
