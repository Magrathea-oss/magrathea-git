package works.magrathea.git.web.experience.adapter;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import reactor.core.publisher.Mono;

/**
 * WebFlux {@link RestControllerAdvice} that maps HTTP-level and application
 * exceptions to RFC 9457 {@code application/problem+json} responses.
 *
 * <p>Each handler delegates to {@link ProblemBuilder} and returns a
 * {@link ResponseEntity} carrying the problem body and the appropriate
 * HTTP status. No stack trace, path, hash, token, key material,
 * account-existence detail, rejected secret, or internal authorization
 * reasoning is exposed.</p>
 */
@Order(0)
@RestControllerAdvice(basePackages = "works.magrathea.git.web.experience.adapter")
public final class RestApiExceptionHandler {

    private static final String MALFORMED_JSON_TYPE =
            "urn:magrathea-git:problem:malformed-json";
    private static final String INVALID_REQUEST_SHAPE_TYPE =
            "urn:magrathea-git:problem:invalid-request-shape";
    private static final String RESOURCE_NOT_FOUND_TYPE =
            "urn:magrathea-git:problem:resource-not-found";
    private static final String STALE_STATE_TYPE =
            "urn:magrathea-git:problem:stale-state";

    /**
     * Handles {@link HttpMessageNotReadableException} and similar JSON
     * decoding failures. Returns 400 with {@code malformed-json} problem type.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleJsonParse(
            HttpMessageNotReadableException ex) {
        Map<String, Object> body = new ProblemBuilder()
                .type(MALFORMED_JSON_TYPE)
                .title("Malformed JSON")
                .status(HttpStatus.BAD_REQUEST.value())
                .detail("The request body is not valid JSON.")
                .build();
        return Mono.just(ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body));
    }

    /**
     * Handles {@link ConstraintViolationException} from Jakarta Validation.
     * Returns 400 with {@code invalid-request-shape} problem type and an
     * {@code errors[{pointer, code, message}]} extension.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleConstraintViolation(
            ConstraintViolationException ex) {
        ProblemBuilder builder = new ProblemBuilder()
                .type(INVALID_REQUEST_SHAPE_TYPE)
                .title("Invalid Request Shape")
                .status(HttpStatus.BAD_REQUEST.value())
                .detail("The request body does not match the expected schema.");
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String pointer = violation.getPropertyPath() != null
                    ? violation.getPropertyPath().toString() : "body";
            String code = violation.getMessageTemplate() != null
                    ? violation.getMessageTemplate() : "constraint-violation";
            String message = violation.getMessage();
            builder.error(pointer, code, message);
        }
        Map<String, Object> body = builder.build();
        return Mono.just(ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body));
    }

    /**
     * Handles {@link ResourceNotFoundException}.
     * Returns 404 with {@code resource-not-found} problem type.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleResourceNotFound(
            ResourceNotFoundException ex) {
        Map<String, Object> body = new ProblemBuilder()
                .type(RESOURCE_NOT_FOUND_TYPE)
                .title("Resource Not Found")
                .status(HttpStatus.NOT_FOUND.value())
                .detail("The requested resource does not exist or is not readable.")
                .build();
        return Mono.just(ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body));
    }

    /**
     * Handles {@link StaleStateException}.
     * Returns 409 with {@code stale-state} problem type and no private state.
     */
    @ExceptionHandler(StaleStateException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleStaleState(
            StaleStateException ex) {
        Map<String, Object> body = new ProblemBuilder()
                .type(STALE_STATE_TYPE)
                .title("Stale State")
                .status(HttpStatus.CONFLICT.value())
                .detail("The resource has been modified by another request.")
                .build();
        return Mono.just(ResponseEntity
                .status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body));
    }
}
