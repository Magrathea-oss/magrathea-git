package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;

/** Admits legacy Group identities and converts their exact current grants as one catalog operation. */
@FunctionalInterface
public interface LegacyGroupMigration {
    record Result(int groupsAssigned, boolean grantsMigrated) {}

    Mono<Result> migrate();
}
