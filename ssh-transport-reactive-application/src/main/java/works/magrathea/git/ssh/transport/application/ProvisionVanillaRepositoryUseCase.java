package works.magrathea.git.ssh.transport.application;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.HostedRepositoryProvisioningPort;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogConflictException;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogEntry;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogPort;

/**
 * {@code REQ-REPO-004} stopped-service vanilla repository provisioning orchestration.
 *
 * <p>The namespace exact-result claim is durable before accepted-key and hosted-Git completion,
 * so an exact replay can finish a prior partial operation. This is ordered recovery, not a claim
 * of atomicity across SQLite databases and Git storage. No governance profile, binding, or
 * repository-governance port participates in this use case.</p>
 */
public final class ProvisionVanillaRepositoryUseCase {

    private final VanillaRepositoryProvisioningCatalogPort catalog;
    private final VanillaWriterKeyPort acceptedKeys;
    private final HostedRepositoryProvisioningPort hostedRepositories;

    public ProvisionVanillaRepositoryUseCase(
            VanillaRepositoryProvisioningCatalogPort catalog,
            VanillaWriterKeyPort acceptedKeys,
            HostedRepositoryProvisioningPort hostedRepositories) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.acceptedKeys = Objects.requireNonNull(acceptedKeys, "acceptedKeys");
        this.hostedRepositories = Objects.requireNonNull(
                hostedRepositories, "hostedRepositories");
    }

    public Mono<VanillaRepositoryProvisioningResult> provision(
            ProvisionVanillaRepositoryCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> {
            var fingerprint = command.publicKey().fingerprint();
            return Mono.zip(
                            optional(catalog.findByCanonicalPath(command.canonicalPath())),
                            optional(acceptedKeys.find(fingerprint)))
                    .flatMap(existing -> provisionAfterConflictPreflight(
                            command,
                            fingerprint.hex(),
                            existing.getT1(),
                            existing.getT2()));
        });
    }

    private Mono<VanillaRepositoryProvisioningResult> provisionAfterConflictPreflight(
            ProvisionVanillaRepositoryCommand command,
            String fingerprint,
            Optional<VanillaRepositoryProvisioningCatalogEntry> existingCatalog,
            Optional<AcceptedSshPublicKey> existingKey) {
        existingCatalog.ifPresent(entry -> requireExactCatalogInput(
                entry, command.canonicalPath(), command.principalId(), fingerprint));
        existingKey.ifPresent(key -> requireExactActiveKey(key, command));

        UUID proposedRepositoryId = existingCatalog
                .map(VanillaRepositoryProvisioningCatalogEntry::repositoryId)
                .orElseGet(UUID::randomUUID);
        var requestedClaim = new VanillaRepositoryProvisioningCatalogEntry(
                proposedRepositoryId,
                command.canonicalPath(),
                command.principalId(),
                fingerprint);

        return catalog.claim(requestedClaim)
                .onErrorMap(
                        VanillaRepositoryProvisioningCatalogConflictException.class,
                        VanillaRepositoryProvisioningConflictException::new)
                .flatMap(claimed -> {
                    requireExactCatalogInput(
                            claimed,
                            command.canonicalPath(),
                            command.principalId(),
                            fingerprint);
                    Mono<AcceptedSshPublicKey> keyCompletion = existingKey
                            .map(Mono::just)
                            .orElseGet(() -> acceptedKeys.registerActive(
                                    command.publicKey(),
                                    command.publicKey().fingerprint(),
                                    command.principalId()));
                    return keyCompletion
                            .doOnNext(key -> requireExactActiveKey(key, command))
                            .then(hostedRepositories.provision(claimed.repositoryId()))
                            .map(hosted -> {
                                if (!hosted.repositoryId().equals(claimed.repositoryId())) {
                                    throw new IllegalStateException(
                                            "Hosted provisioning returned a different identity");
                                }
                                return new VanillaRepositoryProvisioningResult(
                                        claimed.repositoryId(),
                                        claimed.canonicalPath(),
                                        claimed.principalId());
                            });
                });
    }

    private static void requireExactCatalogInput(
            VanillaRepositoryProvisioningCatalogEntry existing,
            String canonicalPath,
            String principalId,
            String fingerprint) {
        if (!existing.canonicalPath().equals(canonicalPath)
                || !existing.principalId().equals(principalId)
                || !existing.keyFingerprint().equals(fingerprint)) {
            throw new VanillaRepositoryProvisioningConflictException();
        }
    }

    private static void requireExactActiveKey(
            AcceptedSshPublicKey existing,
            ProvisionVanillaRepositoryCommand command) {
        if (!existing.active()
                || !existing.principalId().equals(command.principalId())
                || !existing.key().algorithm().equals(command.publicKey().algorithm())
                || !Arrays.equals(
                        existing.key().keyBytes(), command.publicKey().keyBytes())) {
            throw new VanillaRepositoryProvisioningConflictException();
        }
    }

    private static <T> Mono<Optional<T>> optional(Mono<T> source) {
        return source.map(Optional::of).defaultIfEmpty(Optional.empty());
    }
}
