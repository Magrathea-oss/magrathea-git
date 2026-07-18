package works.magrathea.git.ssh.transport.infrastructure;

import java.security.PublicKey;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.sshd.common.AttributeRepository;
import org.apache.sshd.server.auth.AsyncAuthException;
import org.apache.sshd.server.auth.pubkey.PublickeyAuthenticator;
import org.apache.sshd.server.session.ServerSession;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.ssh.transport.application.SshPublicKeyAuthenticationService;

public final class MagratheaPublickeyAuthenticator implements PublickeyAuthenticator {

    private static final AttributeRepository.AttributeKey<String> PRINCIPAL =
            new AttributeRepository.AttributeKey<>();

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
                session.setAttribute(PRINCIPAL, principal);
                return true;
            }
            lastPrincipal.set(null);
            session.removeAttribute(PRINCIPAL);
            return false;
        } catch (Exception failure) {
            lastPrincipal.set(null);
            session.removeAttribute(PRINCIPAL);
            return false;
        }
    }

    public String lastAuthenticatedPrincipal() {
        return lastPrincipal.get();
    }

    /** Returns the application principal established for this authenticated SSH session. */
    public static String authenticatedPrincipal(ServerSession session) {
        Objects.requireNonNull(session, "session");
        return session.getAttribute(PRINCIPAL);
    }
}
