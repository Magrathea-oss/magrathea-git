package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.RepositoryId;

public class RepositoryIdSpec extends RepositoryIdSpecSupport {
    public void it_retains_the_uuid_supplied_by_the_caller() {
        UUID suppliedUuid = UUID.fromString("4a61c13f-8be8-4f32-8615-cae92700f84d");

        shouldBeARecord();
        beConstructedWith(suppliedUuid);
        value().shouldReturn(suppliedUuid);
    }

    public void it_rejects_a_null_uuid() {
        shouldThrow(IllegalArgumentException.class)
                .during(() -> new RepositoryId(null));
    }
}
