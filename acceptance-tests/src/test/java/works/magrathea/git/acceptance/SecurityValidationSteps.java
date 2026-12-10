package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import works.magrathea.git.bootstrap.ListenerTransportValidator;
import works.magrathea.git.bootstrap.OidcPreBindValidator;
import works.magrathea.git.bootstrap.SecurityModeValidator;
import works.magrathea.git.bootstrap.SecurityValidationConfiguration;
import works.magrathea.git.bootstrap.SecurityValidationResult;

public final class SecurityValidationSteps {

    private Path tempDirectory;
    private String mode;
    private String listenerAddress;
    private String tlsVersion;
    private String issuer;
    private String audience;
    private String metadataUri;
    private boolean hasExternalIssuerConfig;
    private boolean hasLocalLoginConfig;
    private boolean tlsMaterialReadable;
    private boolean tlsMaterialOwnerOnly;
    private boolean tlsMaterialSymlink;
    private SecurityValidationResult validationResult;
    private boolean listenerBound;
    private SecurityModeValidator modeValidator;
    private ListenerTransportValidator transportValidator;
    private OidcPreBindValidator oidcValidator;
    private SecurityValidationConfiguration config;
    private SecurityStartupValidationAcceptanceHarness startupHarness;

    @Before("@REQ-SEC-001")
    public void prepare() throws IOException {
        tempDirectory = Files.createTempDirectory("req-sec-001-");
        mode = null;
        listenerAddress = null;
        tlsVersion = null;
        issuer = null;
        audience = null;
        metadataUri = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
        validationResult = null;
        listenerBound = false;
        modeValidator = new SecurityModeValidator();
        transportValidator = new ListenerTransportValidator();
        oidcValidator = new OidcPreBindValidator();
        config = new SecurityValidationConfiguration();
    }

    @After("@REQ-SEC-001")
    public void cleanup() throws IOException {
        if (startupHarness != null) {
            startupHarness.close();
            startupHarness = null;
        }
        if (tempDirectory != null) {
            try (var paths = Files.walk(tempDirectory)) {
                paths.sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException ignored) {
                            }
                        });
            }
        }
    }

    // -------------------------------------------------------------------------
    // Given: configuration variants (12 examples)
    // -------------------------------------------------------------------------

    @Given("the installation has exact \"LOCAL\" mode and cleartext bound only to \"127.0.0.1\" with complete owner-only local state")
    public void exactLocalCleartextLoopback() {
        mode = "LOCAL";
        listenerAddress = "127.0.0.1";
        tlsVersion = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has exact \"LOCAL\" mode, complete owner-only local state, and direct TLS 1.2 on \"192.0.2.10\"")
    public void exactLocalTls12NonLoopback() {
        mode = "LOCAL";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.2";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has exact \"OIDC\" mode, valid issuer and audience, and direct TLS 1.3 on \"192.0.2.10\"")
    public void exactOidcTls13NonLoopback() {
        mode = "OIDC";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.3";
        issuer = "https://oidc.example.test";
        audience = "magrathea-git";
        metadataUri = "https://oidc.example.test/.well-known/openid-configuration";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has mode \"NONE\"")
    public void modeNone() {
        mode = "NONE";
        listenerAddress = null;
        tlsVersion = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has mode \"local\"")
    public void modeLowercaseLocal() {
        mode = "local";
        listenerAddress = null;
        tlsVersion = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has \"LOCAL\" mode with external issuer or JWKS configuration")
    public void localModeWithExternalIssuer() {
        mode = "LOCAL";
        listenerAddress = null;
        tlsVersion = null;
        hasExternalIssuerConfig = true;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has \"OIDC\" mode with local login or signing-token configuration")
    public void oidcModeWithLocalLogin() {
        mode = "OIDC";
        listenerAddress = null;
        tlsVersion = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = true;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has either mode with cleartext on non-loopback address \"192.0.2.10\"")
    public void eitherModeCleartextNonLoopback() {
        mode = "LOCAL";
        listenerAddress = "192.0.2.10";
        tlsVersion = null;
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has either mode with direct TLS 1.1 on non-loopback address \"192.0.2.10\"")
    public void eitherModeTls11NonLoopback() {
        mode = "LOCAL";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.1";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has either mode with unreadable TLS material on non-loopback address \"192.0.2.10\"")
    public void eitherModeUnreadableTlsMaterial() {
        mode = "LOCAL";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.2";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = false;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    @Given("the installation has \"LOCAL\" mode with a symlinked private key or permissions broader than owner-only")
    public void localModeSymlinkedKey() {
        mode = "LOCAL";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.2";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = false;
        tlsMaterialSymlink = true;
    }

    @Given("the installation has \"OIDC\" mode with a non-HTTPS issuer, empty audience, or issuer metadata inconsistent with the configured issuer")
    public void oidcModeInvalidMetadata() {
        mode = "OIDC";
        listenerAddress = "192.0.2.10";
        tlsVersion = "1.3";
        issuer = "http://insecure.example.test";
        audience = "";
        metadataUri = "https://insecure.example.test/.well-known/openid-configuration";
        hasExternalIssuerConfig = false;
        hasLocalLoginConfig = false;
        tlsMaterialReadable = true;
        tlsMaterialOwnerOnly = true;
        tlsMaterialSymlink = false;
    }

    // -------------------------------------------------------------------------
    // When
    // -------------------------------------------------------------------------

    @When("startup validates security mode, installation state, and listener transport")
    public void validateSecurityConfiguration() {
        validationResult = config.validate(
                mode, listenerAddress, tlsVersion,
                issuer, audience, metadataUri,
                hasExternalIssuerConfig, hasLocalLoginConfig,
                tlsMaterialReadable, tlsMaterialOwnerOnly, tlsMaterialSymlink);
        listenerBound = validationResult instanceof SecurityValidationResult.Success;
    }

    @Given("the production HTTP runtime is configured for a cleartext all-interface bind with no enabled security mode")
    public void productionRuntimeIsUnsecuredAndCleartext() throws IOException {
        startupHarness = new SecurityStartupValidationAcceptanceHarness();
        startupHarness.prepareUnsecuredCleartextAllInterfaceRuntime();
    }

    @When("the production HTTP application starts")
    public void productionApplicationStarts() {
        startupHarness.startProductionApplication();
    }

    // -------------------------------------------------------------------------
    // Then
    // -------------------------------------------------------------------------

    @Then("startup fails with the aggregated security validation failure")
    public void startupFailsWithAggregatedSecurityValidationFailure() {
        startupHarness.requireAggregatedSecurityValidationFailure();
    }

    @Then("the configured HTTP port remains unbound")
    public void configuredHttpPortRemainsUnbound() throws IOException {
        startupHarness.requireHttpPortUnbound();
    }

    @Then("startup succeeds after all validation")
    public void startupSucceeds() {
        if (validationResult instanceof SecurityValidationResult.Failure failure) {
            throw new AssertionError("Expected startup success but got failure: "
                    + String.join(", ", failure.errors()));
        }
    }

    @Then("startup fails closed")
    public void startupFailsClosed() {
        if (validationResult instanceof SecurityValidationResult.Success) {
            throw new AssertionError("Expected startup failure closed but validation succeeded");
        }
    }

    @Then("the loopback listener is bound")
    public void loopbackListenerBound() {
        if (!listenerBound) {
            throw new AssertionError("Expected loopback listener bound");
        }
    }

    @Then("the TLS listener is bound")
    public void tlsListenerBound() {
        if (!listenerBound) {
            throw new AssertionError("Expected TLS listener bound");
        }
    }

    @Then("no listener is bound")
    public void noListenerBound() {
        if (listenerBound) {
            throw new AssertionError("Expected no listener bound but one was bound");
        }
    }

    @Then("no disabled-security, mixed-trust, or forwarded-header fallback is available")
    public void noDisabledSecurityMixedTrustForwardedHeaderFallback() {
        if (modeValidator.hasDisabledSecurityFallback()) {
            throw new AssertionError("Disabled-security fallback must not be available");
        }
        if (modeValidator.hasMixedTrustRoot()) {
            throw new AssertionError("Mixed-trust fallback must not be available");
        }
        if (modeValidator.hasForwardedHeaderFallback()) {
            throw new AssertionError("Forwarded-header fallback must not be available");
        }
    }
}
