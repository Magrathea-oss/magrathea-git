package works.magrathea.git.acceptance;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import works.magrathea.git.bootstrap.MagratheaGitApplication;

/** Exercises pre-bind security validation through the production Spring Boot application. */
final class SecurityStartupValidationAcceptanceHarness implements AutoCloseable {

    private int port;
    private ConfigurableApplicationContext context;
    private Throwable startupFailure;

    void prepareUnsecuredCleartextAllInterfaceRuntime() throws IOException {
        try (ServerSocket reservation = new ServerSocket()) {
            reservation.bind(new InetSocketAddress("127.0.0.1", 0));
            port = reservation.getLocalPort();
        }
    }

    void startProductionApplication() {
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setLogStartupInfo(false);
        application.setRegisterShutdownHook(false);
        List<String> arguments = new ArrayList<>(List.of(
                "--spring.main.web-application-type=reactive",
                "--spring.main.banner-mode=off",
                "--server.address=0.0.0.0",
                "--server.port=" + port,
                "--server.ssl.enabled=false",
                "--magrathea.local-authentication.enabled=false",
                "--magrathea.oidc-authentication.enabled=false"));
        try {
            context = application.run(arguments.toArray(String[]::new));
        } catch (RuntimeException failure) {
            startupFailure = failure;
        }
    }

    void requireAggregatedSecurityValidationFailure() {
        if (startupFailure == null) {
            throw new AssertionError(
                    "Expected production startup to reject the unsecured listener, but it started");
        }
        if (!hasMessage(startupFailure, "Security startup validation failed")) {
            throw new AssertionError(
                    "Expected the aggregated security validation failure, but startup failed for another reason",
                    startupFailure);
        }
    }

    void requireHttpPortUnbound() throws IOException {
        if (port == 0) {
            throw new AssertionError("The HTTP port was not prepared");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 250);
            throw new AssertionError(
                    "Production startup left the unsecured HTTP listener bound on port " + port);
        } catch (java.net.ConnectException expected) {
            // A refused connection is the expected proof that no listener owns this port.
        }
    }

    private static boolean hasMessage(Throwable failure, String expected) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getMessage() != null && current.getMessage().contains(expected)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        if (context != null) {
            context.close();
            context = null;
        }
    }
}
