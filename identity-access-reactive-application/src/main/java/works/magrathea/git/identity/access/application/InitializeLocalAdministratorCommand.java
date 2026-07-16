package works.magrathea.git.identity.access.application;

import java.util.Arrays;
import java.util.Objects;

/** Mutable-secret application command; close overwrites the owned secret copy. */
public final class InitializeLocalAdministratorCommand implements AutoCloseable {

    private final String username;
    private final char[] secret;

    public InitializeLocalAdministratorCommand(String username, char[] secret) {
        this.username = Objects.requireNonNull(username, "username");
        this.secret = Objects.requireNonNull(secret, "secret").clone();
    }

    public String username() {
        return username;
    }

    char[] secret() {
        return secret;
    }

    @Override
    public void close() {
        Arrays.fill(secret, '\0');
    }
}
