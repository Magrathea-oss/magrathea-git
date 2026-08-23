package works.magrathea.git.namespace.catalog.domain;

public record RepositoryName(String value) {
    public RepositoryName {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")) {
            throw new IllegalArgumentException("Repository name does not match the compatibility grammar");
        }
    }
}
