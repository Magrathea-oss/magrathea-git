package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

/** The installation owner's authority to enroll or withdraw an exact external identity. */
public final class ManageExternalPrincipalBinding {
    public interface Bindings {
        /** Retain the assigned principal, using the candidate only for a previously unassigned pair. */
        Mono<UUID> enable(ExternalSubjectKey key, UUID candidate);
        Mono<Void> disable(ExternalSubjectKey key);
    }

    private final Bindings bindings;

    public ManageExternalPrincipalBinding(Bindings bindings) {
        this.bindings = Objects.requireNonNull(bindings);
    }

    public Mono<UUID> enable(ExternalSubjectKey key) {
        return Mono.defer(() -> bindings.enable(key, UUID.randomUUID()))
                .switchIfEmpty(Mono.error(new IllegalStateException("Missing bound principal")));
    }

    public Mono<Void> disable(ExternalSubjectKey key) {
        return bindings.disable(key);
    }
}
