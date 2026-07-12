package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Flux;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public interface NamespaceCatalogQueryRepository {
    Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath);
}
