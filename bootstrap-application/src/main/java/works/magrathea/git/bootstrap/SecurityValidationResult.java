package works.magrathea.git.bootstrap;

import java.util.List;

/**
 * Typed outcome from a security startup validator.
 *
 * <p>A {@link Success} means the validator passed; a {@link Failure} carries
 * human-readable error messages describing what failed.
 */
public sealed interface SecurityValidationResult
        permits SecurityValidationResult.Success, SecurityValidationResult.Failure {

    /** Successful validation — no errors. */
    record Success() implements SecurityValidationResult {
    }

    /** Failed validation with one or more error messages. */
    record Failure(List<String> errors) implements SecurityValidationResult {

        public Failure {
            if (errors == null || errors.isEmpty()) {
                throw new IllegalArgumentException("Failure must have at least one error");
            }
        }
    }
}
