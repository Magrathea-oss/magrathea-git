package works.magrathea.git.governance.application;

/** Exact immutable binding revision exchanged with the private governance authority. */
public record ExactRepositoryBinding(
        String repositoryId,
        long revision,
        String family,
        String version,
        String semanticHash) {
}
