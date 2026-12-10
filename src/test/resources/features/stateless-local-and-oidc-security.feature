@UC-STATELESS-API-SECURITY
Business Need: Protect each installation with one explicit stateless authentication trust root
  A local installation has one offline-enrolled administrator, while an OIDC installation trusts one configured issuer.
  Both modes resolve immutable local principal identity and leave current authorization to the server.

  @REQ-AUTH-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Initialize exactly one local administrator through the offline OS-local boundary
    Given a fresh installation is configured for "LOCAL" mode
    And the service is stopped and the owner-only installation data directory is exclusively locked
    And no local administrator or conflicting initialization state exists
    When the OS-local operator supplies username "local.admin" and a valid secret through a TTY or stdin secret channel
    Then initialization creates exactly one immutable local-administrator principal ID and one case-sensitive login binding
    And no default, emergency, or second network account exists
    And the secret appears in no command argument, environment variable, URL, log, or response
    And no HTTP bootstrap, self-registration, or online initialization endpoint exists
    When the operator repeats initialization for the same installation
    Then initialization fails closed without changing the existing principal or credential

  @REQ-AUTH-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discover and exchange a local credential under the durable stateless login policy
    Given "LOCAL" mode is configured with public origin "https://git.example.test"
    And installation "8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1" has local administrator principal "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And username "local.admin" has a valid secret stored only as an Argon2id v19 PHC credential with a random 16-byte salt, 32-byte output, "m=65536", "t=3", and "p=1"
    When an anonymous client makes a real HTTP GET request to "/api"
    Then the successful response has media type "application/hal+json"
    And its HAL links contain self and one non-templated "urn:magrathea-git:rel:local-credential-exchange" relation at the configured public origin
    And the client can obtain the exchange target without constructing or already knowing its path
    When the client follows that exact target with a real HTTP POST whose media type is "application/json"
    And the JSON object contains string members "username" and "secret" carrying "local.admin" and that exact valid secret
    Then the secret and rejected secret values appear in no persisted value, log, token, or response
    And the response contains one bearer access token with header "alg=ES256", "typ=magrathea-local-access+jwt", and an opaque random key-version "kid"
    And the token claim "iss" is "urn:magrathea-git:installation:8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1"
    And the token claim "sub" is "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And the token claim "aud" is "urn:magrathea-git:api:8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1"
    And "iat" is an integer, "nbf" equals "iat", and "exp" is exactly 15 minutes after "iat"
    And "jti" is random with at least 128 bits of entropy
    And the token contains no role or permission grant
    And the successful HTTP response has media type "application/hal+json" and represents the credential-exchange result as HAL
    When two actual JSON exchanges from direct remote IP address "192.0.2.40" supply the same wrong password in the "secret" member, one for "local.admin" and one for unknown username "missing.admin"
    Then both actual HTTP responses are indistinguishable generic 401 responses in status, headers, media type, body shape, and body content
    And the known username is checked by an Argon2id verification against its stored PHC credential
    And the unknown username triggers a dummy Argon2id verification with the same accepted cost profile
    When five wrong-password exchanges for exact case-sensitive username "local.admin" arrive within a rolling 15-minute window from direct remote addresses "2001:db8::44" and "2001:0db8:0:0:0:0:0:44", which identify the same canonical IP address
    And every exchange carries different spoofed "Forwarded" and "X-Forwarded-For" client addresses
    Then all five responses are generic 401 responses and consume the allowance for the one exact pair ("2001:db8::44", "local.admin")
    And failures for username "LOCAL.ADMIN" or canonical direct remote IP address "2001:db8::45" are counted only for their independent exact pairs
    When the durable limiter store is closed, all in-memory limiter state is discarded, and the store is independently reopened before another exchange for ("2001:db8::44", "local.admin")
    Then the sixth and every later attempt for that pair receives the same generic 429 response until the oldest counted failure leaves the rolling window
    And each generic 429 has a "Retry-After" header denoting the remaining delay until that oldest failure leaves the window
    And neither reopening the store nor changing a forwarded address resets or partitions the direct-address pair
    When exact pair ("192.0.2.60", "local.admin") has four counted failures and then supplies the valid credential before reaching its limit
    Then authentication succeeds and durably clears only the failures for pair ("192.0.2.60", "local.admin")
    And neither the valid nor a rejected secret is copied from the inbound JSON into a URI, HTTP header, HAL link, persisted value, log, token, or response
    And the exchange creates or accepts no "HttpSession", authentication cookie, refresh token, or server-side bearer-token session
    And the installation exposes no OAuth authorization, token, browser-login, callback, or OpenID Provider endpoint

  @REQ-AUTH-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Apply local bearer admission at the exact "/api" credential-presentation boundary
    Given "LOCAL" mode is configured for installation "8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1"
    And its immutable local administrator principal is "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And the local access-token profile requires exactly header member set "{alg,typ,kid}" and no other header member, with a trusted ES256 signature under the current opaque "kid" and exact type "magrathea-local-access+jwt"
    And it requires exactly claim member set "{iss,sub,aud,iat,nbf,exp,jti}" and no other claim member, with the exact installation issuer, administrator subject, and installation API audience
    And "jti" is a canonical unpadded base64url value that decodes to at least 16 bytes, while issuance randomness remains REQ-AUTH-002 behavior
    And "iat" and "nbf" may not be more than the configured 30 seconds in the future, "nbf" equals "iat", "exp" is exactly 15 minutes after "iat", and the token contains no role or permission grant
    And "LOCAL" mode has no persistent security context from a prior request
    And an anonymous real production WebFlux HTTP GET request to "/api" with no Authorization header, "access_token" query parameter, or "access_token" cookie remains REQ-AUTH-002 discovery behavior and does not invoke this credential-presentation boundary
    When a real production WebFlux HTTP GET request to "/api" presents <credential> through <carrier>
    Then that credential presentation invokes local bearer admission rather than anonymous discovery
    And the request is <outcome>
    And only an admitted bearer resolves immutable local principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" before current server authorization
    And a rejected request fails closed with a generic 401 and a standards-compliant "WWW-Authenticate" challenge
    And no "HttpSession", authentication cookie, refresh token, query token, server bearer-token session, or alternate authentication path is created or accepted

    Examples:
      | credential                                                                                                                                      | carrier                            | outcome                             |
      | a current valid access token                                                                                                                    | the Authorization Bearer header    | admitted for current authorization  |
      | an access token expired beyond the configured 30-second skew                                                                                    | the Authorization Bearer header    | rejected before principal admission |
      | a token with a different issuer, another or additional installation audience, or a different or malformed administrator subject                | the Authorization Bearer header    | rejected before principal admission |
      | a token whose type is not "magrathea-local-access+jwt"                                                                                          | the Authorization Bearer header    | rejected before principal admission |
      | a valid access token                                                                                                                            | the "access_token" query parameter | rejected before principal admission |
      | a valid access token                                                                                                                            | the "access_token" cookie          | rejected before principal admission |
      | a token with an untrusted signature, a non-current or unknown "kid", or ES384 as an unconfigured algorithm                                    | the Authorization Bearer header    | rejected before principal admission |
      | a token missing any member of the exact required claim set                                                                                      | the Authorization Bearer header    | rejected before principal admission |
      | a token whose "jti" is malformed base64url or canonically decodes to fewer than 16 bytes                                                       | the Authorization Bearer header    | rejected before principal admission |
      | a token whose "iat" or "nbf" exceeds the 30-second future skew, whose "nbf" differs from "iat", or whose lifetime is not exactly 15 minutes | the Authorization Bearer header    | rejected before principal admission |
      | a token carrying a role, permission, or scope grant                                                                                             | the Authorization Bearer header    | rejected before principal admission |
      | a token containing an arbitrary extra header member or claim member                                                                             | the Authorization Bearer header    | rejected before principal admission |

  @REQ-AUTH-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Admit an external principal only through a completely validated exact access-token binding
    Given "OIDC" mode trusts exact issuer "https://id.example.test" and audience "magrathea-api"
    And its allowed asymmetric algorithms are "RS256,ES256", maximum access-token lifetime is 60 minutes, and clock skew is 30 seconds
    And a real HTTPS issuer endpoint presents a certificate accepted by the configured trust store, serves metadata whose exact "issuer" is "https://id.example.test", and identifies its HTTPS issuer-owned JWKS location
    And the production issuer client limits each metadata or JWKS exchange to a 2-second connect, a 3-second response, and a 256-KiB decoded body
    And metadata and JWKS cache entries expire no later than 15 minutes, stale entries are not used after expiry, and an unknown "kid" can cause at most one refresh per request and one refresh per issuer in 10 seconds
    And every metadata and JWKS value used by this outline is acquired by the production client through those real trusted HTTPS exchanges; test-only direct key or decoder injection is not evidence
    And current durable binding ("https://id.example.test", "Ålice-42" using U+00C5) is active and maps to immutable local principal "d3a4414b-62bc-4682-81c0-760020315215"
    And current durable binding ("https://id.example.test", "Dormant-7") exists but is inactive
    When for <case group>, each token described by <token variation> is sent as "Authorization: Bearer <compact-token>" on a real live-socket HTTP GET to "/api" through the production WebFlux listener
    Then <outcome>
    And only a signed RFC 9068 access token with exact "typ" value "at+jwt" or "application/at+jwt" is eligible for admission
    And eligible claims include present "iss", "sub", "aud", "exp", "client_id", "iat", and "jti" values, with "client_id" and "jti" each a nonempty string
    And eligibility requires the exact issuer and expected audience, an allowed asymmetric algorithm and a currently verifiable key from the configured issuer JWKS, "iat" no more than 30 seconds in the future, and a positive "exp" minus "iat" no greater than 60 minutes
    And a token is expired only when the validation instant is more than 30 seconds after "exp"
    And only after token validation, the decoded exact ("iss", "sub") pair resolves through the current durable binding store to an active immutable local principal before current server authorization
    And binding lookup compares exact case-sensitive Unicode scalar sequences without case folding, URI normalization, or Unicode normalization
    And no principal, binding, or grant is linked, provisioned, or inferred from "sub" alone, username, email, display name, group, role, scope, or entitlement
    And "OIDC" mode creates no LOCAL password, bootstrap, or signing-token route; session or cookie security context; OAuth client login; or authority derived from token claims
    And every invalid token fails closed with the same generic 401 and standards-compliant "WWW-Authenticate" challenge, while every valid token with an unmapped or inactive exact pair receives the same generic 403 as no global API admission
    And any unknown "kid" refresh uses only the bounded configured-issuer metadata and JWKS location, and a token-provided "jku" or "x5u" trap endpoint is never contacted

    Examples:
      | case group            | token variation                                                                                                                                                                                                                              | outcome                                                                                                                                                                           |
      | accepted profiles     | five otherwise valid allowed tokens with the exact active binding, all required claims, nonempty "client_id" and "jti", and a 60-minute lifetime: four have exact ("alg", "typ") pairs ("RS256", "at+jwt"), ("RS256", "application/at+jwt"), ("ES256", "at+jwt"), and ("ES256", "application/at+jwt"), while a fifth has an allowed pair and is expired by no more than the 30-second skew | all five requests are admitted as principal "d3a4414b-62bc-4682-81c0-760020315215" and only then proceed to current authorization                                                 |
      | exact binding         | valid tokens using "ålice-42" with U+00E5, canonically equivalent "Ålice-42" with U+0041 U+030A, an unmapped subject carrying username, email, group, role, scope, and entitlement claims, or inactive subject "Dormant-7"                       | every request receives the generic 403, no alternate pair resolves, and no principal, binding, or grant is created or changed                                                     |
      | exact issuer          | an otherwise valid token whose "iss" is "https://ID.example.test", differs by a trailing slash, or is URI-equivalent without being the exact configured sequence                                                                           | every request receives the generic 401 before binding resolution                                                                                                                  |
      | required token data   | otherwise valid tokens with the wrong audience, any one required claim absent, an empty "client_id", or an empty "jti"                                                                                                                      | every request receives the generic 401 before binding resolution                                                                                                                  |
      | temporal bounds       | otherwise valid tokens expired more than 30 seconds beyond skew, with "iat" more than 30 seconds in the future, with nonpositive lifetime, or with lifetime greater than 60 minutes                                                           | every request receives the generic 401 before binding resolution                                                                                                                  |
      | signature and profile | unsigned tokens, tokens using an algorithm other than RS256 or ES256, tokens signed by an issuer-owned RSA key below 2048 bits, tokens not verifiable by a current configured-issuer key, or an ID token whose signature, issuer, and audience would otherwise validate | every request receives the generic 401 before binding resolution                                                                                                                  |
      | controlled key refresh | an otherwise valid token with an unknown "kid" and attacker-controlled "jku" and "x5u", where the cached configured JWKS and its refresh both omit that key                                                                              | the request receives the generic 401 after exactly one bounded real HTTPS refresh of the configured issuer JWKS, with zero requests to either token-provided trap endpoint         |

  @REQ-AUTH-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Manage an independent reviewer's exact external identity from the installation owner command
    Given an owner-only installation and a trusted HTTPS issuer for two external reviewers
    When the owner enables the first reviewer's exact issuer and subject twice through the local command
    Then both results identify the same generated principal and only the matching signed token is admitted
    When the owner disables the first binding and repeats the operation
    Then the same unexpired token is denied and disabling an unknown pair creates no binding
    When the owner restores the first binding and enables the second reviewer
    Then each signed token resolves to its own stable principal without granting review permission
    And an installation lock held by another operation prevents a binding change
    And owner commands preserve assigned legacy identities and reject malformed stored principal IDs atomically

  @REQ-AUTH-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the one local administrator offline and invalidate every predecessor credential and token
    Given the "LOCAL" service for owner-only, no-symlink data directory "/var/lib/magrathea-git" is stopped
    And exactly one local administrator has immutable principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d", exact case-sensitive username "local.admin", and a PHC credential for the old secret
    And that administrator has an outstanding otherwise-valid access token signed under the current predecessor "kid"
    When the OS-local operator runs one of the packaged production dispatch paths: exact command "local-admin recover --data-dir /var/lib/magrathea-git" for TTY secret entry, or exact command "local-admin recover --data-dir /var/lib/magrathea-git --secret-stdin" for stdin secret entry
    And supplies the replacement secret only through the selected TTY or stdin secret channel
    Then the operation proceeds only while the service is stopped and itself acquires and holds an exclusive owner-only, no-symlink installation lock for its complete execution
    And the replacement secret is never accepted from or copied into a command argument, environment variable, network request, log, response, or raw persisted value
    And administrator and login records remain cardinality one with the same immutable principal ID and exact username, and their only changed field is the PHC credential
    And the old PHC credential is replaced by one fresh Argon2id v19 PHC credential for the replacement secret with a random 16-byte salt, 32-byte output, "m=65536", "t=3", and "p=1"
    And one freshly generated P-256 key pair usable only for ES256 and one freshly generated opaque random current "kid" atomically replace the owner-only no-symlink signing material
    And the new current "kid" differs from the predecessor "kid"
    And no predecessor private-key material, predecessor public verification key or file, key-history entry, or temporary replacement artifact remains in the installation
    And exactly one durable recovery audit marker is committed with exact field set "{event_id,event_type,principal_id,occurred_at}", a new UUID "event_id", exact "event_type=LOCAL_ADMINISTRATOR_RECOVERED", principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d", and an RFC 3339 UTC "occurred_at" ending in "Z"
    And the audit marker contains no old or replacement secret, PHC credential, private key, public key, or "kid"
    And no default, emergency, second administrator, network recovery path, or password-reset path is created
    When an otherwise equivalent recovery execution is interrupted after its new signing key is activated but before its replacement credential and audit marker are committed
    Then the incomplete installation fails closed before listener bind and cannot start until the same stopped-service OS-local recovery operation completes it
    When a fresh production "LOCAL" runtime starts from the successfully recovered installation and receives the outstanding old token in an Authorization Bearer header on a real live-socket HTTP GET to "/api"
    Then the response is the generic 401 with a standards-compliant "WWW-Authenticate" challenge and no indication that recovery or key replacement occurred
    When a client discovers the local credential-exchange target through a real live-socket HTTP GET to "/api"
    And makes real live-socket JSON POST exchanges to that exact target with username "local.admin", first using the old secret and then the replacement secret
    Then the old credential receives the generic 401
    And the replacement credential succeeds and returns a bearer access token whose header uses ES256 and the new current opaque "kid"
    And production functional and annotated HTTP route mappings contain no recovery or password-reset route
    And method-appropriate live HTTP probes of recovery and password-reset candidate surfaces are indistinguishable from an unmapped control and leave the principal, credential, signing material, and audit marker unchanged

  @REQ-AUTH-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Expose the repository-detail route only to an authenticated principal
    Given "LOCAL" mode is configured for installation "8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1"
    And its immutable local administrator principal is "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And the local access-token profile requires exactly header member set "{alg,typ,kid}" and no other header member, with a trusted ES256 signature under the current opaque "kid" and exact type "magrathea-local-access+jwt"
    And it requires exactly claim member set "{iss,sub,aud,iat,nbf,exp,jti}" and no other claim member, with the exact installation issuer, administrator subject, and installation API audience
    And "jti" is a canonical unpadded base64url value that decodes to at least 16 bytes, while issuance randomness remains REQ-AUTH-002 behavior
    And "iat" and "nbf" may not be more than the configured 30 seconds in the future, "nbf" equals "iat", "exp" is exactly 15 minutes after "iat", and the token contains no role or permission grant
    And "LOCAL" mode has no persistent security context from a prior request
    When an anonymous real production WebFlux HTTP GET request to "/api/repositories/11111111-2222-3333-4444-555555555555" for the repository-detail route is sent
    Then that repository-detail route requires authentication and returns the generic 401 bearer challenge
    When the admitted local administrator requests that repository-detail route with a current valid bearer
    Then the repository-detail route is authenticated-and-exposed and reaches the repository handler rather than the deny-all boundary

  @REQ-SEC-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Validate one security mode and its network trust boundary before listener bind
    Given the installation has <configuration>
    When startup validates security mode, installation state, and listener transport
    Then startup <startup outcome>
    And <listener outcome>
    And no disabled-security, mixed-trust, or forwarded-header fallback is available

    Examples:
      | configuration                                                                                                     | startup outcome                                  | listener outcome                              |
      | exact "LOCAL" mode and cleartext bound only to "127.0.0.1" with complete owner-only local state                   | succeeds after all validation                    | the loopback listener is bound                |
      | exact "LOCAL" mode, complete owner-only local state, and direct TLS 1.2 on "192.0.2.10"                            | succeeds after all validation                    | the TLS listener is bound                     |
      | exact "OIDC" mode, valid issuer and audience, and direct TLS 1.3 on "192.0.2.10"                                 | succeeds after all validation                    | the TLS listener is bound                     |
      | mode "NONE"                                                                                                      | fails closed                                     | no listener is bound                          |
      | mode "local"                                                                                                     | fails closed                                     | no listener is bound                          |
      | "LOCAL" mode with external issuer or JWKS configuration                                                          | fails closed                                     | no listener is bound                          |
      | "OIDC" mode with local login or signing-token configuration                                                       | fails closed                                     | no listener is bound                          |
      | either mode with cleartext on non-loopback address "192.0.2.10"                                                   | fails closed                                     | no listener is bound                          |
      | either mode with direct TLS 1.1 on non-loopback address "192.0.2.10"                                              | fails closed                                     | no listener is bound                          |
      | either mode with unreadable TLS material on non-loopback address "192.0.2.10"                                    | fails closed                                     | no listener is bound                          |
      | "LOCAL" mode with a symlinked private key or permissions broader than owner-only                                  | fails closed                                     | no listener is bound                          |
      | "OIDC" mode with a non-HTTPS issuer, empty audience, or issuer metadata inconsistent with the configured issuer  | fails closed                                     | no listener is bound                          |

  @REQ-SEC-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Production startup rejects missing security mode before binding the HTTP listener
    Given the production HTTP runtime is configured for a cleartext all-interface bind with no enabled security mode
    When the production HTTP application starts
    Then startup fails with the aggregated security validation failure
    And the configured HTTP port remains unbound

  @REQ-REACTIVE-001 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Keep the reactive event loop available while sensitive blocking work is held
    Given a protected request begins <held work>
    And that work is paused on its dedicated bounded executor before completion
    When an independent heartbeat is scheduled on the same reactive event loop that accepted the request
    Then the heartbeat completes before the held work is released
    And the held work runs only on the dedicated bounded executor
    And bounded queue exhaustion produces a controlled overload outcome rather than blocking the event loop
    And releasing the held work allows the original operation to complete safely

    Examples:
      | held work                                                |
      | Argon2id credential verification                         |
      | installation signing-key generation                      |
      | owner-only atomic signing-key file replacement           |
