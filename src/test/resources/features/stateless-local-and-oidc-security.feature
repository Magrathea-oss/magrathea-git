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
    And its HAL links advertise one non-templated "urn:magrathea-git:rel:local-credential-exchange" relation at the configured public origin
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

  @REQ-AUTH-004 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Admit an external principal only through a completely validated exact access-token binding
    Given "OIDC" mode trusts exact issuer "https://id.example.test" and audience "magrathea-api"
    And its allowed asymmetric algorithms are "RS256,ES256", maximum access-token lifetime is 60 minutes, and clock skew is 30 seconds
    And HTTPS issuer metadata and issuer-owned keys are consistent with that configured issuer
    And exact case-sensitive binding ("https://id.example.test", "Alice-42") maps to immutable local principal "d3a4414b-62bc-4682-81c0-760020315215"
    When a bearer token has <token variation>
    Then the request is <outcome>
    And admission requires a signed RFC 9068 access token of exact type "at+jwt" or "application/at+jwt"
    And admission requires "iss", "sub", "aud", "exp", "client_id", "iat", and "jti", the expected audience, an allowed asymmetric algorithm and issuer-owned key, a non-expired token, no future "iat" beyond skew, and lifetime within the configured maximum
    And identity lookup compares the decoded "iss" and "sub" as exact case-sensitive Unicode scalar sequences without URI or Unicode normalization
    And no principal is linked or provisioned from "sub" alone, username, email, display name, group, role, scope, or entitlement
    And an invalid token fails closed with a generic 401 while an unmapped or inactive valid pair receives the same generic 403 as no global API admission
    And an unknown "kid" permits only a bounded refresh from the configured issuer metadata and key location
    And a token-provided "jku" or "x5u" key URL is never followed

    Examples:
      | token variation                                                                                               | outcome                                                             |
      | every required access-token field valid and exact ("iss", "sub") equal to the configured binding             | admitted as principal "d3a4414b-62bc-4682-81c0-760020315215"        |
      | a valid signature but "sub" "alice-42" differing only by case                                                 | rejected with the generic 403                                       |
      | a valid signature but issuer "https://ID.example.test" differing only by case                                 | rejected with the generic 401                                       |
      | a valid signature but the wrong audience                                                                      | rejected with the generic 401                                       |
      | a valid signature but a missing "jti"                                                                         | rejected with the generic 401                                       |
      | an expired token or a token whose "iat" is in the future beyond clock skew                                   | rejected with the generic 401                                       |
      | a valid signature but lifetime beyond the configured maximum                                                  | rejected with the generic 401                                       |
      | an unsigned token, unconfigured algorithm, or key not owned by the configured issuer                         | rejected with the generic 401                                       |
      | an ID token whose signature, issuer, and audience would otherwise validate                                    | rejected with the generic 401                                       |
      | an unknown "kid" whose bounded configured-issuer key refresh cannot produce a current verifiable issuer key  | rejected with the generic 401                                       |

  @REQ-AUTH-005 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Recover the existing local administrator offline and invalidate every old token
    Given the "LOCAL" service is stopped and the installation data directory is exclusively locked
    And local administrator principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" has an outstanding valid access token
    When the OS-local operator performs recovery with a replacement secret
    Then the credential is replaced for the same immutable administrator principal
    And no second administrator or network recovery path is created
    And a new signing key and opaque key version are atomically activated
    And every previous private and public verification key is removed
    And a durable recovery audit marker is recorded without secret or key material
    And the outstanding old access token fails authentication
    And the administrator must authenticate with the replacement credential to obtain a new token

  @REQ-SEC-001 @functional-requirement @non-functional-requirement @not-implemented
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

  @REQ-REACTIVE-001 @non-functional-requirement @not-implemented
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
