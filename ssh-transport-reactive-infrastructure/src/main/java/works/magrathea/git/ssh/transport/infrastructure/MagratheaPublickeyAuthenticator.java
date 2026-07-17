package works.magrathea.git.ssh.transport.infrastructure;

import java.security.PublicKey;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.sshd.server.auth.AsyncAuthException;
import org.apache.sshd.server.auth.pubkey.PublickeyAuthenticator;
import org.apache.sshd.server.session.ServerSession;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.ssh.transport.application.SshPublicKeyAuthenticationService;

public final class MagratheaPublickeyAuthenticator implements PublickeyAuthenticator {

    private final SshPublicKeyAuthenticationService service;
    private final AtomicReference<String> lastPrincipal;

    public MagratheaPublickeyAuthenticator(SshPublicKeyAuthenticationService service) {
        this.service = Objects.requireNonNull(service, "service");
        this.lastPrincipal = new AtomicReference<>();
    }

    @Override
    public boolean authenticate(
            String username, PublicKey key, ServerSession session)
            throws AsyncAuthException {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(session, "session");
        try {
            SshPublicKey sshKey = SshPublicKey.from(key);
            String principal = service.authenticate(sshKey, username).block();
            if (principal != null) {
                lastPrincipal.set(principal);
                session.setUsername(principal);
                return true;
            }
            lastPrincipal.set(null);
            return false;
        } catch (Exception failure) {
            lastPrincipal.set(null);
            return false;
        }
    }

    public String lastAuthenticatedPrincipal() {
        return lastPrincipal.get();
    }
}
