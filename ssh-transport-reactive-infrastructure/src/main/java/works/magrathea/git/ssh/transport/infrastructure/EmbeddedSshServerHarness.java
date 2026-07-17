package works.magrathea.git.ssh.transport.infrastructure;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Objects;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.auth.password.PasswordAuthenticator;

public final class EmbeddedSshServerHarness implements AutoCloseable {

    private final SshServer server;
    private final int port;

    public EmbeddedSshServerHarness(MagratheaPublickeyAuthenticator authenticator) {
        this(authenticator, 0);
    }

    public EmbeddedSshServerHarness(
            MagratheaPublickeyAuthenticator authenticator, int port) {
        this.server = SshServer.setUpDefaultServer();
        this.server.setHost("127.0.0.1");
        this.server.setPort(port);
        this.server.setKeyPairProvider(generateHostKeyPair());
        this.server.setPublickeyAuthenticator(authenticator);
        this.server.setPasswordAuthenticator(rejectAllPassword());
        this.server.setUserAuthFactoriesNames("publickey");
        try {
            this.server.start();
            this.port = this.server.getPort();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to start embedded SSH server", e);
        }
    }

    public int port() {
        return port;
    }

    @Override
    public void close() {
        try {
            server.stop();
        } catch (Exception e) {
            // ignore
        }
    }

    private static KeyPairProvider generateHostKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair hostKey = generator.generateKeyPair();
            return KeyPairProvider.wrap(hostKey);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate host key pair", e);
        }
    }

    private static PasswordAuthenticator rejectAllPassword() {
        return (username, password, session) -> false;
    }
}
