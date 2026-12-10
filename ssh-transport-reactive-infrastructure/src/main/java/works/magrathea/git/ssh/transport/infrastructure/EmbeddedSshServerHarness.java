package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.List;
import java.util.Map;
import org.apache.sshd.common.channel.Channel;
import org.apache.sshd.common.channel.ChannelFactory;
import org.apache.sshd.common.channel.PtyMode;
import org.apache.sshd.common.channel.RequestHandler;
import org.apache.sshd.common.kex.BuiltinDHFactories;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.common.session.Session;
import org.apache.sshd.server.ServerBuilder;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.auth.password.PasswordAuthenticator;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.channel.ChannelSessionFactory;
import org.apache.sshd.server.command.CommandFactory;

public final class EmbeddedSshServerHarness implements AutoCloseable {

    private final SshServer server;
    private final int port;

    public EmbeddedSshServerHarness(MagratheaPublickeyAuthenticator authenticator) {
        this(authenticator, 0, null);
    }

    public EmbeddedSshServerHarness(
            MagratheaPublickeyAuthenticator authenticator,
            CommandFactory commandFactory) {
        this(authenticator, 0, commandFactory);
    }

    public EmbeddedSshServerHarness(
            MagratheaPublickeyAuthenticator authenticator, int port) {
        this(authenticator, port, null);
    }

    public EmbeddedSshServerHarness(
            MagratheaPublickeyAuthenticator authenticator,
            int port,
            CommandFactory commandFactory) {
        this.server = SshServer.setUpDefaultServer();
        this.server.setHost("127.0.0.1");
        this.server.setPort(port);
        // Keep command and identity acceptance focused on application behavior. The production server negotiates its own key exchange.
        this.server.setKeyExchangeFactories(List.of(ServerBuilder.DH2KEX.apply(BuiltinDHFactories.dhg14_256)));
        this.server.setKeyPairProvider(generateHostKeyPair());
        this.server.setPublickeyAuthenticator(authenticator);
        this.server.setPasswordAuthenticator(rejectAllPassword());
        this.server.setUserAuthFactoriesNames("publickey");
        if (commandFactory != null) {
            this.server.setCommandFactory(commandFactory);
            this.server.setShellFactory(channel -> new SshRequestRejectionCommand());
            this.server.setChannelFactories(List.of(new NoPtyChannelSessionFactory()));
        }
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

    private static final class NoPtyChannelSessionFactory implements ChannelFactory {

        @Override
        public String getName() {
            return ChannelSessionFactory.INSTANCE.getName();
        }

        @Override
        public Channel createChannel(Session session) throws IOException {
            return new NoPtyChannelSession();
        }
    }

    private static final class NoPtyChannelSession extends ChannelSession {

        @Override
        protected RequestHandler.Result handlePtyReqParsed(
                String terminalType,
                int columns,
                int lines,
                int width,
                int height,
                Map<PtyMode, Integer> modes) {
            return RequestHandler.Result.ReplyFailure;
        }
    }
}
