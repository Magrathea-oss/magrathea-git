package works.magrathea.git.governance.repository.application;

import java.util.List;
import reactor.core.publisher.Mono;

/**
 * Queries the binding history and policy decision audit for a repository's Policy panel.
 *
 * <p>Returns binding entries showing family, version, semantic hash, binding revision,
 * actor, reason, and outcome. Policy decisions show the applicable profile identity and
 * relevant old and new object IDs without secrets or pack content.
 * Rollback is presented as a new explicit same-family binding revision rather than
 * history mutation.</p>
 */
@FunctionalInterface
public interface PolicyHistoryPort {

    /**
     * Query the policy history for a repository.
     *
     * @param repositoryId the stable repository UUID
     * @return a {@code Mono} emitting the {@link PolicyHistory} representation
     */
    Mono<PolicyHistory> history(String repositoryId);

    /**
     * Immutable policy history representation for the Policy panel.
     *
     * @param bindingEntries    the list of binding history entries
     * @param policyDecisions   the list of policy decision audit entries
     */
    record PolicyHistory(
            List<BindingEntry> bindingEntries,
            List<PolicyDecision> policyDecisions) {
    }

    /**
     * A binding history entry.
     *
     * @param family         the profile family
     * @param version        the profile version
     * @param semanticHash   the semantic hash
     * @param bindingRevision the binding revision number
     * @param actor          the principal who performed the binding
     * @param reason         the reason for the binding
     * @param outcome        the outcome (e.g. "CREATED", "UPGRADED", "ROLLBACK")
     */
    record BindingEntry(
            String family,
            String version,
            String semanticHash,
            long bindingRevision,
            String actor,
            String reason,
            String outcome) {
    }

    /**
     * A policy decision audit entry.
     *
     * @param profileFamily    the applicable profile family
     * @param profileVersion   the applicable profile version
     * @param profileHash      the applicable profile semantic hash
     * @param oldObjectId      the relevant old object ID (may be null/empty)
     * @param newObjectId      the relevant new object ID (may be null/empty)
     * @param actor            the principal who made the decision
     * @param timestamp        the decision timestamp
     */
    record PolicyDecision(
            String profileFamily,
            String profileVersion,
            String profileHash,
            String oldObjectId,
            String newObjectId,
            String actor,
            String timestamp) {
    }
}
