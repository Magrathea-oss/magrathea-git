package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;

/** Converts one existing stopped installation's Group grants to stable GroupId authority. */
@FunctionalInterface
public interface CurrentGroupPermissionGrantMigration {
    enum Outcome { MIGRATED, ALREADY_CURRENT }

    Mono<Outcome> migrate();
}
