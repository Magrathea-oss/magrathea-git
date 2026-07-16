package works.magrathea.git.identity.access.application;

import reactor.core.publisher.Mono;

/** Exact-profile credential verification, including the timing-safe unknown-user path. */
public interface LocalCredentialVerificationPort {

    Mono<Boolean> verify(char[] presentedSecret, String credentialPhc);

    Mono<Boolean> verifyAgainstDummyCredential(char[] presentedSecret);
}
