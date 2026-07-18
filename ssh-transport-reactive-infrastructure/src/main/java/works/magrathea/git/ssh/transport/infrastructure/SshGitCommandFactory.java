package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.util.Objects;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.command.Command;
import org.apache.sshd.server.command.CommandFactory;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshGitServiceRequest;

/**
 * Command factory that strictly parses and validates requests before creating
 * asynchronous {@link SshGitServicesCommand} instances. Resolution and authorization
 * occur only after the command starts on its configured scheduler.
 * <p>
 * Unrecognized commands, shell requests, and unsafe paths are rejected
 * without executing any Git service.
 */
public final class SshGitCommandFactory implements CommandFactory {

    private final AuthorizeSshGitServiceUseCase authorizationUseCase;
    private final SshGitProtocolPort protocolPort;
    private final Scheduler requestScheduler;

    public SshGitCommandFactory(
            AuthorizeSshGitServiceUseCase authorizationUseCase,
            SshGitProtocolPort protocolPort,
            Scheduler requestScheduler) {
        this.authorizationUseCase = Objects.requireNonNull(
                authorizationUseCase, "authorizationUseCase");
        this.protocolPort = Objects.requireNonNull(protocolPort, "protocolPort");
        this.requestScheduler = Objects.requireNonNull(
                requestScheduler, "requestScheduler");
    }

    @Override
    public Command createCommand(ChannelSession channel, String command) throws IOException {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(channel, "channel");

        String principal = MagratheaPublickeyAuthenticator.authenticatedPrincipal(
                channel.getSession());
        if (principal == null || principal.isBlank()) {
            return createRejectionCommand();
        }

        SshGitServiceRequest request;
        try {
            request = SshGitServiceRequest.parseExact(command).orElse(null);
        } catch (IllegalArgumentException unsafePath) {
            return createRejectionCommand();
        }
        if (request == null) {
            return createRejectionCommand();
        }

        return new SshGitServicesCommand(
                principal,
                request,
                authorizationUseCase,
                protocolPort,
                requestScheduler);
    }

    private Command createRejectionCommand() {
        return new SshRequestRejectionCommand();
    }
}
