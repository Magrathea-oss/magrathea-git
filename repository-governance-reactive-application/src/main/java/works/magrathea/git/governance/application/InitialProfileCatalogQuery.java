package works.magrathea.git.governance.application;

import java.util.Objects;

/** REQ-GOV-002 query issued while a principal is creating a repository. */
public record InitialProfileCatalogQuery(String principal) {

    public InitialProfileCatalogQuery {
        Objects.requireNonNull(principal, "principal");
        if (principal.isBlank()) {
            throw new IllegalArgumentException("principal must not be blank");
        }
    }
}
