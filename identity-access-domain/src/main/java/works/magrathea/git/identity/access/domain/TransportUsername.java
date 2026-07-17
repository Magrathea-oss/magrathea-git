package works.magrathea.git.identity.access.domain;

import java.util.Objects;

public record TransportUsername(String value) {

    public TransportUsername {
        Objects.requireNonNull(value, "value");
        if (!"git".equals(value)) {
            throw new IllegalArgumentException("Transport username must be exactly 'git'");
        }
    }

    public static TransportUsername git() {
        return new TransportUsername("git");
    }
}
