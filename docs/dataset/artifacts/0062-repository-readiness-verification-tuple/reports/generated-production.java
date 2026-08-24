package works.magrathea.git.namespace.catalog.domain;

public record RepositoryReadinessVerification(RepositoryId repositoryId, GroupId parentId, RepositoryName name, RepositoryKind kind) { }
