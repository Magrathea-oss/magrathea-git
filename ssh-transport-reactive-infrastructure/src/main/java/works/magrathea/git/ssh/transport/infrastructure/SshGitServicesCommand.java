package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.sshd.server.Environment;
import org.apache.sshd.server.ExitCallback;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.command.Command;
import org.eclipse.jgit.transport.GitProtocolConstants;
import reactor.core.Disposable;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshGitServiceRequest;

/**
 * Asynchronous SSH command that delegates resolution and authorization to the
 * application use case, then delegates protocol execution to an outbound port.
 */
public final class SshGitServicesCommand implements Command {

    private final String principalId;
    private final SshGitServiceRequest request;
    private final AuthorizeSshGitServiceUseCase authorizationUseCase;
    private final SshGitProtocolPort protocolPort;
    private final Scheduler requestScheduler;
    private final AtomicBoolean completed = new AtomicBoolean();
    private InputStream stdin;
    private OutputStream stdout;
    private OutputStream stderr;
    private ExitCallback exitCallback;
    private volatile Disposable execution;

    public SshGitServicesCommand(
            String principalId,
            SshGitServiceRequest request,
            AuthorizeSshGitServiceUseCase authorizationUseCase,
            SshGitProtocolPort protocolPort,
            Scheduler requestScheduler) {
        this.principalId = Objects.requireNonNull(principalId, "principalId");
        this.request = Objects.requireNonNull(request, "request");
        this.authorizationUseCase = Objects.requireNonNull(
                authorizationUseCase, "authorizationUseCase");
        this.protocolPort = Objects.requireNonNull(protocolPort, "protocolPort");
        this.requestScheduler = Objects.requireNonNull(requestScheduler, "requestScheduler");
    }

    @Override
    public void setInputStream(InputStream stdin) {
        this.stdin = stdin;
    }

    @Override
    public void setOutputStream(OutputStream stdout) {
        this.stdout = stdout;
    }

    @Override
    public void setErrorStream(OutputStream stderr) {
        this.stderr = stderr;
    }

    @Override
    public void setExitCallback(ExitCallback exitCallback) {
        this.exitCallback = exitCallback;
    }

    @Override
    public void start(ChannelSession channel, Environment environment) throws IOException {
        if (stdin == null || stdout == null || stderr == null || exitCallback == null) {
            throw new IOException("SSH channel streams are unavailable");
        }
        List<String> protocolParameters;
        try {
            protocolParameters = protocolParameters(environment);
        } catch (RuntimeException unsupportedProtocol) {
            reject(unsupportedProtocol);
            return;
        }
        execution = authorizationUseCase.authorize(principalId, request)
                .map(repositoryId -> new SshGitProtocolPort.Request(
                        request.command(),
                        principalId,
                        repositoryId,
                        stdin,
                        stdout,
                        stderr,
                        protocolParameters))
                .flatMap(protocolPort::execute)
                .subscribeOn(requestScheduler)
                .subscribe(ignored -> { }, this::reject, this::succeed);
    }

    @Override
    public void destroy(ChannelSession channel) {
        Disposable running = execution;
        if (running != null && !completed.get()) {
            running.dispose();
        }
    }

    private static List<String> protocolParameters(Environment environment) {
        Objects.requireNonNull(environment, "environment");
        String requested = Objects.requireNonNull(environment.getEnv(), "environment variables")
                .get(GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE);
        if (requested == null) {
            return List.of();
        }
        if (!GitProtocolConstants.VERSION_2_REQUEST.equals(requested)) {
            throw new IllegalArgumentException("Unsupported Git protocol parameters");
        }
        return List.of(requested);
    }

    private void succeed() {
        if (completed.compareAndSet(false, true)) {
            exitCallback.onExit(0);
        }
    }

    private void reject(Throwable failure) {
        if (!completed.compareAndSet(false, true)) {
            return;
        }
        try {
            stderr.write(SshRequestRejectionCommand.MESSAGE.getBytes(StandardCharsets.UTF_8));
            stderr.flush();
        } catch (IOException ignored) {
            // The status remains generic even when the peer already closed the error stream.
        }
        exitCallback.onExit(1);
    }
}
