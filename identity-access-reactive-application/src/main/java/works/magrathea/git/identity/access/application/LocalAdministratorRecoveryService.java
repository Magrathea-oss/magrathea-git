package works.magrathea.git.identity.access.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryIntent;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryRejectedException;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryRepository;

/** Application orchestration for crash-safe offline local-administrator recovery. */
public final class LocalAdministratorRecoveryService
        implements RecoverLocalAdministratorUseCase {

    private final LocalCredentialHashingPort credentialHashing;
    private final LocalCredentialVerificationPort credentialVerification;
    private final LocalAdministratorRecoveryRepository repository;
    private final LocalAdministratorRecoveryFailpoint failpoint;

    public LocalAdministratorRecoveryService(
            LocalCredentialHashingPort credentialHashing,
            LocalCredentialVerificationPort credentialVerification,
            LocalAdministratorRecoveryRepository repository,
            LocalAdministratorRecoveryFailpoint failpoint) {
        this.credentialHashing = Objects.requireNonNull(
                credentialHashing, "credentialHashing");
        this.credentialVerification = Objects.requireNonNull(
                credentialVerification, "credentialVerification");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.failpoint = Objects.requireNonNull(failpoint, "failpoint");
    }

    /** Executes, resumes, or recognizes a committed REQ-AUTH-005 operation. */
    @Override
    public Mono<LocalAdministratorRecoveryResult> recover(
            RecoverLocalAdministratorCommand command) {
        Objects.requireNonNull(command, "command");
        return repository.pendingRecovery()
                .flatMap(pending -> pending
                        .<Mono<LocalAdministratorRecoveryResult>>map(intent ->
                                requireSameReplacementSecret(command, intent)
                                        .flatMap(this::finish))
                        .orElseGet(() -> recoverWithoutPendingIntent(command)))
                .doFinally(ignored -> command.close());
    }

    private Mono<LocalAdministratorRecoveryResult> recoverWithoutPendingIntent(
            RecoverLocalAdministratorCommand command) {
        return repository.completedRecovery()
                .flatMap(completed -> completed
                        .<Mono<LocalAdministratorRecoveryResult>>map(record ->
                                credentialVerification.verify(
                                                command.replacementSecret(),
                                                record.credentialPhc())
                                        .flatMap(matches -> matches
                                                ? Mono.just(new LocalAdministratorRecoveryResult(
                                                        record.principalId(), record.username()))
                                                : begin(command)))
                        .orElseGet(() -> begin(command)));
    }

    private Mono<LocalAdministratorRecoveryResult> begin(
            RecoverLocalAdministratorCommand command) {
        return credentialHashing.hash(command.replacementSecret())
                .flatMap(repository::prepare)
                .flatMap(this::finish);
    }

    private Mono<LocalAdministratorRecoveryResult> finish(
            LocalAdministratorRecoveryIntent intent) {
        return repository.activateSigningKey(intent)
                .then(Mono.fromRunnable(failpoint::afterSigningKeyActivation))
                .then(repository.complete(intent))
                .map(stored -> new LocalAdministratorRecoveryResult(
                        stored.principalId(), stored.username()));
    }

    private Mono<LocalAdministratorRecoveryIntent> requireSameReplacementSecret(
            RecoverLocalAdministratorCommand command,
            LocalAdministratorRecoveryIntent intent) {
        return credentialVerification.verify(
                        command.replacementSecret(), intent.replacementCredentialPhc())
                .flatMap(matches -> matches
                        ? Mono.just(intent)
                        : Mono.error(new LocalAdministratorRecoveryRejectedException()));
    }
}
