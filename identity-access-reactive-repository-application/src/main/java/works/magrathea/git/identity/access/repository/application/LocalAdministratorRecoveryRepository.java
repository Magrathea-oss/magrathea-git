package works.magrathea.git.identity.access.repository.application;

import java.util.Optional;
import reactor.core.publisher.Mono;

/** Crash-safe cross-store persistence port for offline local-administrator recovery. */
public interface LocalAdministratorRecoveryRepository {

    Mono<Optional<LocalAdministratorRecoveryIntent>> pendingRecovery();

    /** Returns current identity state only when at least one recovery is durably complete. */
    Mono<Optional<LocalAdministratorRecord>> completedRecovery();

    Mono<LocalAdministratorRecoveryIntent> prepare(String replacementCredentialPhc);

    Mono<Void> activateSigningKey(LocalAdministratorRecoveryIntent intent);

    Mono<LocalAdministratorRecord> complete(LocalAdministratorRecoveryIntent intent);
}
