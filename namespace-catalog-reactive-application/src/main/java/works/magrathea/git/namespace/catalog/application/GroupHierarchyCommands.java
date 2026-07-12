package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public interface GroupHierarchyCommands {
    Mono<Void> createHierarchy(NamespacePath groupPath);
}
