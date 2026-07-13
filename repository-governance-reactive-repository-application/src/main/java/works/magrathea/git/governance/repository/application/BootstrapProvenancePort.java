package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable application-storage port for idempotency, bootstrap evidence, and writability. */
public interface BootstrapProvenancePort {
    Mono<BootstrapProvenance> find(String repositoryId, String idempotencyKey);

    /** Fails unless durable repository metadata is still bootstrap-pending. */
    Mono<Void> requirePending(String repositoryId);

    /** Atomically stores verified provenance and changes pending metadata to writable. */
    Mono<BootstrapProvenance> recordVerifiedAndActivate(BootstrapProvenance provenance);

    /** Stores failure evidence without changing the repository's pending write state. */
    Mono<BootstrapProvenance> recordFailure(BootstrapProvenance provenance);
}
