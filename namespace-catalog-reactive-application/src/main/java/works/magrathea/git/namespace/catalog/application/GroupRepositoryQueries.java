package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Flux;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public interface GroupRepositoryQueries {
    Flux<RepositoryListItem> listRepositories(NamespacePath groupPath);
}
