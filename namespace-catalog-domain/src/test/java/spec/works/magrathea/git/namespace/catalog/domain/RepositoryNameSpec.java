package spec.works.magrathea.git.namespace.catalog.domain;

public class RepositoryNameSpec extends RepositoryNameSpecSupport {
    public void it_admits_and_preserves_a_compatible_repository_name_exactly() {
        String suppliedName = "road-runner_1.0";

        shouldBeARecord();
        beConstructedWith(suppliedName);
        value().shouldReturn(suppliedName);
    }
}
