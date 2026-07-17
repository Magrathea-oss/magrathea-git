package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.SocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;
import works.magrathea.git.identity.access.repository.application.SshPublicKeyRepository;
import works.magrathea.git.ssh.transport.application.SshPublicKeyAuthenticationService;
import works.magrathea.git.ssh.transport.infrastructure.EmbeddedSshServerHarness;
import works.magrathea.git.ssh.transport.infrastructure.MagratheaPublickeyAuthenticator;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.client.future.ConnectFuture;

public final class SshPublicKeyIdentitySteps {

    private Path database;
    private SshPublicKeyRepository repository;
    private SshPublicKeyAuthenticationService service;
    private MagratheaPublickeyAuthenticator authenticator;
    private EmbeddedSshServerHarness harness;
    private KeyPair clientKeyPair;
    private String authenticatedPrincipal;
    private Throwable connectionError;

    @Before(
            "@REQ-SSH-ID-001 or @REQ-SSH-ID-002 or @REQ-SSH-ID-003 or @REQ-SSH-ID-004")
    public void startSshEnvironment() throws Exception {
        database = Files.createTempFile("req-ssh-id-", ".sqlite");
        clientKeyPair = generateRsaKeyPair();
        repository = new SqliteSshPublicKeyRepository("jdbc:sqlite:" + database, 1, 16);
        repository.initialize().block();
        service = new SshPublicKeyAuthenticationService(repository);
        authenticator = new MagratheaPublickeyAuthenticator(service);
        harness = new EmbeddedSshServerHarness(authenticator);
    }

    @After(
            "@REQ-SSH-ID-001 or @REQ-SSH-ID-002 or @REQ-SSH-ID-003 or @REQ-SSH-ID-004")
    public void stopSshEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
        if (repository != null) {
            repository.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    @Given("an active SSH public key belongs to principal {string}")
    public void activeSshPublicKeyBelongsToPrincipal(String principal) {
        SshPublicKey key = new SshPublicKey("ssh-rsa", clientKeyPair.getPublic().getEncoded());
        SshPublicKeyFingerprint fingerprint = key.fingerprint();
        repository.save(key, fingerprint, principal, true).block();
    }

    @Given("the presented SSH public key is {string}")
    public void presentedSshPublicKeyIs(String keyState) {
        SshPublicKey key = new SshPublicKey("ssh-rsa", clientKeyPair.getPublic().getEncoded());
        SshPublicKeyFingerprint fingerprint = key.fingerprint();
        if ("unknown".equals(keyState)) {
            // Key is not inserted; database remains empty
        } else if ("revoked".equals(keyState)) {
            repository.save(key, fingerprint, "revoked-principal", false).block();
        } else {
            throw new IllegalArgumentException("Unknown key state: " + keyState);
        }
    }

    @Given("the presented SSH public key is {word}")
    public void presentedSshPublicKeyIsWord(String keyState) {
        presentedSshPublicKeyIs(keyState);
    }

    @When("a client proves possession of that key while connecting as {string}")
    public void clientProvesPossessionWhileConnectingAs(String username) {
        try {
            connectWithPublicKey(username);
            authenticatedPrincipal = authenticator.lastAuthenticatedPrincipal();
            connectionError = null;
        } catch (Throwable error) {
            connectionError = error;
            authenticatedPrincipal = null;
        }
    }

    @When("a client connects as {string} using public-key authentication")
    public void clientConnectsAsUsingPublicKey(String username) {
        clientProvesPossessionWhileConnectingAs(username);
    }

    @When("a client connects as {string} using {string}")
    public void clientConnectsAsUsing(String username, String authMethod) {
        if ("password".equals(authMethod)) {
            try {
                connectWithPassword(username);
                authenticatedPrincipal = authenticator.lastAuthenticatedPrincipal();
                connectionError = null;
            } catch (Throwable error) {
                connectionError = error;
                authenticatedPrincipal = null;
            }
        } else if ("none".equals(authMethod)) {
            try {
                connectWithNone(username);
                authenticatedPrincipal = authenticator.lastAuthenticatedPrincipal();
                connectionError = null;
            } catch (Throwable error) {
                connectionError = error;
                authenticatedPrincipal = null;
            }
        } else {
            throw new IllegalArgumentException("Unknown auth method: " + authMethod);
        }
    }

    @When("a client connects as {string} using {word}")
    public void clientConnectsAsUsingWord(String username, String authMethod) {
        clientConnectsAsUsing(username, authMethod);
    }

    @Then("SSH authentication is rejected")
    public void sshAuthenticationIsRejected() {
        if (connectionError == null) {
            throw new AssertionError("Expected authentication rejection but connection succeeded");
        }
    }

    @Then("the SSH session is authenticated as principal {string}")
    public void sshSessionIsAuthenticatedAsPrincipal(String expectedPrincipal) {
        if (!expectedPrincipal.equals(authenticatedPrincipal)) {
            throw new AssertionError(
                    "Expected principal <" + expectedPrincipal + "> but was <" + authenticatedPrincipal + ">");
        }
    }

    @Then("{string} is retained only as the transport username")
    public void retainedOnlyAsTransportUsername(String username) {
        if ("git".equals(authenticatedPrincipal)) {
            throw new AssertionError(
                    "Transport username was incorrectly used as principal");
        }
    }

    @Then("no repository is resolved")
    public void noRepositoryIsResolved() {
        if (authenticatedPrincipal != null) {
            throw new AssertionError(
                    "Expected no repository resolution but authentication succeeded as <"
                            + authenticatedPrincipal + ">");
        }
    }

    private static KeyPair generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private void connectWithPublicKey(String username) throws Exception {
        SshClient client = SshClient.setUpDefaultClient();
        client.start();
        client.setServerKeyVerifier((session, remoteAddress, serverKey) -> true);
        ConnectFuture connect = client.connect(username, "127.0.0.1", harness.port());
        try (ClientSession session = connect.verify(5, java.util.concurrent.TimeUnit.SECONDS).getClientSession()) {
            session.addPublicKeyIdentity(clientKeyPair);
            session.auth().verify(5, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            client.close();
        }
    }

    private void connectWithPassword(String username) throws Exception {
        SshClient client = SshClient.setUpDefaultClient();
        client.start();
        client.setServerKeyVerifier((session, remoteAddress, serverKey) -> true);
        client.addPasswordIdentity("password");
        ConnectFuture connect = client.connect(username, "127.0.0.1", harness.port());
        try (ClientSession session = connect.verify(5, java.util.concurrent.TimeUnit.SECONDS).getClientSession()) {
            session.auth().verify(5, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            client.close();
        }
    }

    private void connectWithNone(String username) throws Exception {
        SshClient client = SshClient.setUpDefaultClient();
        client.start();
        client.setServerKeyVerifier((session, remoteAddress, serverKey) -> true);
        ConnectFuture connect = client.connect(username, "127.0.0.1", harness.port());
        try (ClientSession session = connect.verify(5, java.util.concurrent.TimeUnit.SECONDS).getClientSession()) {
            session.auth().verify(5, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            client.close();
        }
    }
}
