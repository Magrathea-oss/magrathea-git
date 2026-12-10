package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationInspection.Key;

/** Releases one exact compatibility key only when the current catalog has no ownership witness. */
public interface SiblingReservationRelease {
    Mono<Outcome> release(Key key);

    enum Outcome {
        RELEASED,
        ABSENT,
        CLAIMED
    }
}
