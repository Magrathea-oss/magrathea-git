package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

public class RepositoryReadinessVerificationSpec extends RepositoryReadinessVerificationSpecSupport {
    public void it_preserves_the_complete_supplied_readiness_decision() {
        RepositoryId repositoryId = new RepositoryId(
                UUID.fromString("f6e8f831-a1ec-4b0c-b9df-3eedf10c56b5"));
        GroupId parentId = GroupId.of(
                UUID.fromString("870fa859-3315-4a21-8ca2-1fe5778aaaf6"));
        RepositoryName name = new RepositoryName("release-readiness");
        RepositoryKind kind = RepositoryKind.GOVERNED;

        shouldBeARecord();
        beConstructedWith(repositoryId, parentId, name, kind);
        repositoryId().shouldReturn(repositoryId);
        parentId().shouldReturn(parentId);
        name().shouldReturn(name);
        kind().shouldReturn(kind);
    }
}
