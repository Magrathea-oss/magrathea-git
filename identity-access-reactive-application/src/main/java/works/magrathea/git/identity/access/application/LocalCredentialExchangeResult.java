package works.magrathea.git.identity.access.application;

/** Sanitized outcomes exposed by the local credential-exchange use case. */
public sealed interface LocalCredentialExchangeResult
        permits LocalCredentialExchangeResult.Authenticated,
                LocalCredentialExchangeResult.Rejected,
                LocalCredentialExchangeResult.RateLimited {

    record Authenticated(String accessToken) implements LocalCredentialExchangeResult {
        public Authenticated {
            if (accessToken == null || accessToken.isBlank()) {
                throw new IllegalArgumentException("An access token is required");
            }
        }
    }

    record Rejected() implements LocalCredentialExchangeResult {
    }

    record RateLimited(long retryAfterSeconds) implements LocalCredentialExchangeResult {
        public RateLimited {
            if (retryAfterSeconds <= 0) {
                throw new IllegalArgumentException("Retry delay must be positive");
            }
        }
    }
}
