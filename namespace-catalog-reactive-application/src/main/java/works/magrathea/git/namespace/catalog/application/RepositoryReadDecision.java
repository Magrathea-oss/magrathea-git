package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Closed current Repository-read ACL result.
 *
 * <p>An allowed result carries exactly one internal positive-grant basis. The basis is evidence
 * only: callers may branch on allowed versus denied but must never reuse provenance as another
 * authorization key or expose it in a representation.</p>
 */
public sealed interface RepositoryReadDecision
        permits RepositoryReadDecision.Allowed, RepositoryReadDecision.Denied {

    /** Positive decision with exactly one direct or inherited current-grant basis. */
    record Allowed(GrantBasis basis) implements RepositoryReadDecision {
        public Allowed {
            Objects.requireNonNull(basis, "basis");
        }
    }

    /** Negative decision; no authorization provenance exists. */
    record Denied() implements RepositoryReadDecision {
    }

    /** Closed internal provenance for an allowed decision. */
    sealed interface GrantBasis
            permits DirectRepositoryGrant, InheritedGroupGrant {
    }

    /** The principal holds the current direct grant for the stable RepositoryId. */
    record DirectRepositoryGrant() implements GrantBasis {
    }

    /** The nearest current inherited grant is anchored at this stable GroupId. */
    record InheritedGroupGrant(GroupId groupId) implements GrantBasis {
        public InheritedGroupGrant {
            Objects.requireNonNull(groupId, "groupId");
        }
    }
}
