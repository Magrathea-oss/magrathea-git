package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.List;
import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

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

    public void it_rejects_construction_when_any_required_fact_is_null() {
        RepositoryId repositoryId = new RepositoryId(
                UUID.fromString("b54f08f0-6a08-4484-bc2e-c200cb011dd5"));
        GroupId parentId = GroupId.of(
                UUID.fromString("b133f32c-7eca-40bf-ad97-29076af82287"));
        RepositoryName name = new RepositoryName("verified-readiness");
        RepositoryKind kind = RepositoryKind.VANILLA;

        record NullCase(
                RepositoryId repositoryId,
                GroupId parentId,
                RepositoryName name,
                RepositoryKind kind) { }

        List<NullCase> nullCases = List.of(
                new NullCase(null, parentId, name, kind),
                new NullCase(repositoryId, null, name, kind),
                new NullCase(repositoryId, parentId, null, kind),
                new NullCase(repositoryId, parentId, name, null));

        for (NullCase nullCase : nullCases) {
            shouldThrow(IllegalArgumentException.class)
                    .during(() -> new RepositoryReadinessVerification(
                            nullCase.repositoryId(),
                            nullCase.parentId(),
                            nullCase.name(),
                            nullCase.kind()));
        }
    }
}
