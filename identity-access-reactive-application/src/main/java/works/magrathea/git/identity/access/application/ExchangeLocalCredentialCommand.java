package works.magrathea.git.identity.access.application;

import java.util.Arrays;
import java.util.Objects;
import works.magrathea.git.identity.access.domain.DirectRemoteIpAddress;

/** Owned mutable-secret command for one local credential exchange. */
public final class ExchangeLocalCredentialCommand implements AutoCloseable {

    private final DirectRemoteIpAddress directRemoteIpAddress;
    private final String username;
    private final char[] secret;

    public ExchangeLocalCredentialCommand(
            DirectRemoteIpAddress directRemoteIpAddress, String username, char[] secret) {
        this.directRemoteIpAddress = Objects.requireNonNull(
                directRemoteIpAddress, "directRemoteIpAddress");
        this.username = Objects.requireNonNull(username, "username");
        this.secret = Objects.requireNonNull(secret, "secret").clone();
    }

    public DirectRemoteIpAddress directRemoteIpAddress() {
        return directRemoteIpAddress;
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
