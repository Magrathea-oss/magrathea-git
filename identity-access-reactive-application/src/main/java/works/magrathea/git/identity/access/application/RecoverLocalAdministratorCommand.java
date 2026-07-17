package works.magrathea.git.identity.access.application;

import java.util.Arrays;
import java.util.Objects;

/** Mutable-secret command for the stopped-service local-administrator recovery boundary. */
public final class RecoverLocalAdministratorCommand implements AutoCloseable {

    private final char[] replacementSecret;

    public RecoverLocalAdministratorCommand(char[] replacementSecret) {
        this.replacementSecret = Objects.requireNonNull(
                replacementSecret, "replacementSecret").clone();
    }

    char[] replacementSecret() {
        return replacementSecret;
    }

    @Override
    public void close() {
        Arrays.fill(replacementSecret, '\0');
    }
}
