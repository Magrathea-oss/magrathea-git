package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.List;

import works.magrathea.git.namespace.catalog.domain.RepositoryKind;

public class RepositoryKindSpec extends RepositoryKindSpecSupport {
    public void it_exposes_exactly_the_closed_v0_1_catalogue_in_declaration_order() {
        shouldBeAnEnum();
        shouldHaveConstant("VANILLA");
        shouldHaveConstant("GOVERNED");
        shouldEqual(
                List.of(RepositoryKind.values()),
                List.of(RepositoryKind.VANILLA, RepositoryKind.GOVERNED));
    }
}
