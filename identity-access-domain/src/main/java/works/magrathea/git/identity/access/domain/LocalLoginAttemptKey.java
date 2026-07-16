package works.magrathea.git.identity.access.domain;

public record LocalLoginAttemptKey(
        DirectRemoteIpAddress directRemoteIpAddress, String username) {}
