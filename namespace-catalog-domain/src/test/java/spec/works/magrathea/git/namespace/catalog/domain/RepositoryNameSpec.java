package spec.works.magrathea.git.namespace.catalog.domain;

import works.magrathea.git.namespace.catalog.domain.RepositoryName;

public class RepositoryNameSpec extends RepositoryNameSpecSupport {
    public void it_admits_and_preserves_a_compatible_repository_name_exactly() {
        String suppliedName = "road-runner_1.0";

        shouldBeARecord();
        beConstructedWith(suppliedName);
        value().shouldReturn(suppliedName);
    }

    public void it_rejects_names_outside_the_compatibility_grammar() {
        String[] rejectedNames = {
                null,
                "",
                ".hidden",
                "owner/repository",
                "road runner",
                "a".repeat(101)
        };

        for (String rejectedName : rejectedNames) {
            shouldThrow(IllegalArgumentException.class)
                    .during(() -> new RepositoryName(rejectedName));
        }
    }
}
