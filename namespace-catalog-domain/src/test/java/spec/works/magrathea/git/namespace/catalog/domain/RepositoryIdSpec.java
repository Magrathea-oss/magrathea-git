package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

public class RepositoryIdSpec extends RepositoryIdSpecSupport {
    public void it_retains_the_uuid_supplied_by_the_caller() {
        UUID suppliedUuid = UUID.fromString("4a61c13f-8be8-4f32-8615-cae92700f84d");

        shouldBeARecord();
        beConstructedWith(suppliedUuid);
        value().shouldReturn(suppliedUuid);
    }
}
