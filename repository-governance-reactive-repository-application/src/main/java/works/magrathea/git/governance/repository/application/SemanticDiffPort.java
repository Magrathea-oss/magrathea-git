package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;

/**
 * Compares the current repository binding against a candidate profile and
 * returns a semantic diff for the Policy panel upgrade preview.
 *
 * <p>This port identifies changed protections (rules), preconditions (merge/lifecycle conditions),
 * lifecycle effects, and overall impact on current work. It does NOT activate the upgrade,
 * change any binding, or perform any mutation.</p>
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: this port extracts the
 * binding and candidate profile, delegates to the compiled policy comparison logic,
 * and returns the diff representation.</p>
 */
@FunctionalInterface
public interface SemanticDiffPort {

    /**
     * Compute a semantic diff between current binding and candidate profile.
     *
     * @param repositoryId        the stable repository UUID
     * @param currentFamily       the current binding family
     * @param currentVersion      the current binding version
     * @param currentSemanticHash the current binding semantic hash
     * @param candidateFamily     the candidate profile family
     * @param candidateVersion    the candidate profile version
     * @param candidateSemanticHash the candidate profile semantic hash
     * @return a {@code Mono} emitting the {@link UpgradeDiff} representation
     */
    Mono<UpgradeDiff> diff(
            String repositoryId,
            String currentFamily,
            String currentVersion,
            String currentSemanticHash,
            String candidateFamily,
            String candidateVersion,
            String candidateSemanticHash);

    /**
     * Immutable upgrade diff representation for the Policy panel.
     *
     * @param sourceVersion        the current binding version
     * @param sourceHash           the current binding semantic hash
     * @param candidateVersion     the candidate profile version
     * @param candidateHash        the candidate profile semantic hash
     * @param changedProtections   descriptions of changed allow/deny rules
     * @param changedPreconditions         descriptions of changed merge/lifecycle precondition conditions
     * @param lifecycleEffects     descriptions of changed lifecycle effects
     * @param impactOnCurrentWork  overall impact assessment
     */
    record UpgradeDiff(
            String sourceVersion,
            String sourceHash,
            String candidateVersion,
            String candidateHash,
            List<String> changedProtections,
            List<String> changedPreconditions,
            List<String> lifecycleEffects,
            String impactOnCurrentWork) {
    }
}
