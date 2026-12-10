package works.magrathea.git.web.experience.adapter;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.AttachmentContent;
import works.magrathea.git.git.repository.application.FileAttachment;

/** HTTP representation of authorized attachment bytes, with one range per request. */
final class AttachmentHttp {
    private static final MediaType GIT_DIFF = MediaType.parseMediaType("text/x-diff");
    private static final Pattern SINGLE_RANGE = Pattern.compile("(?i:bytes)=([0-9]*)-([0-9]*)");
    private static final ByteWindow UNSATISFIED = new ByteWindow(0, 0);

    private AttachmentHttp() {}

    static Mono<ServerResponse> gitPatch(String name, byte[] bytes) {
        return ServerResponse.ok().contentType(GIT_DIFF)
                .cacheControl(CacheControl.noStore())
                .contentLength(bytes.length)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "same-origin")
                .bodyValue(bytes);
    }

    static Mono<ServerResponse> response(FileAttachment attachment) {
        String validator = "\"git-blob-" + attachment.blobId() + "\"";
        String path = attachment.path();
        String name = path.substring(path.lastIndexOf('/') + 1).replaceAll("[\\p{Cc}\\p{Cf}]", "_");
        return response(name, MediaType.APPLICATION_OCTET_STREAM, validator, attachment.byteLength(), attachment::read);
    }

    static Mono<ServerResponse> response(String name, MediaType type, String validator, long size, AttachmentContent contents) {
        return ServerResponse.ok()
                .eTag(validator)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .build((exchange, writer) -> write(exchange, name, type, validator, size, contents)
                        .onErrorResume(failure -> failedResponse(exchange, writer, failure)));
    }

    static Mono<Void> failedResponse(ServerWebExchange exchange, ServerResponse.Context writer, Throwable failure) {
        var response = exchange.getResponse();
        if (response.isCommitted()) return Mono.error(failure);
        for (String header : List.of(HttpHeaders.CONTENT_LENGTH, HttpHeaders.CONTENT_TYPE,
                HttpHeaders.CONTENT_DISPOSITION, HttpHeaders.CONTENT_RANGE, HttpHeaders.ACCEPT_RANGES, HttpHeaders.ETAG)) {
            response.getHeaders().remove(header);
        }
        return RepositoryBrowsingRestHandler.attachmentProblemResponse(exchange.getRequest().getMethod(), failure)
                .flatMap(problem -> problem.writeTo(exchange, writer));
    }

    private static Mono<Void> write(ServerWebExchange exchange, String name, MediaType type, String validator,
            long size, AttachmentContent contents) {
        var response = exchange.getResponse();
        var headers = response.getHeaders();
        ByteWindow range = requestedRange(exchange.getRequest().getMethod(), exchange.getRequest().getHeaders(), validator, size);
        if (range == UNSATISFIED) {
            response.setStatusCode(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
            headers.set(HttpHeaders.CONTENT_RANGE, "bytes */" + size);
            headers.setContentLength(0);
            return response.setComplete();
        }
        headers.setContentDisposition(ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build());
        headers.setContentType(type);

        long offset = range == null ? 0 : range.offset();
        long length = range == null ? size : range.length();
        headers.setContentLength(length);
        if (range != null) {
            response.setStatusCode(HttpStatus.PARTIAL_CONTENT);
            headers.set(HttpHeaders.CONTENT_RANGE, "bytes " + offset + "-" + (offset + length - 1) + "/" + size);
        }
        if (HttpMethod.HEAD.equals(exchange.getRequest().getMethod()) || length == 0) {
            return response.setComplete();
        }
        return response.writeWith(contents.read(offset, length).map(response.bufferFactory()::wrap));
    }

    private static ByteWindow requestedRange(HttpMethod method, HttpHeaders headers, String validator, long size) {
        List<String> ranges = headers.get(HttpHeaders.RANGE);
        if (!HttpMethod.GET.equals(method) || ranges == null || ranges.isEmpty()) return null;
        List<String> condition = headers.get(HttpHeaders.IF_RANGE);
        if (condition != null && !condition.equals(List.of(validator))) return null;

        String field = ranges.getFirst().trim();
        if (!field.regionMatches(true, 0, "bytes=", 0, 6)) return null;
        var match = SINGLE_RANGE.matcher(field);
        if (ranges.size() != 1 || !match.matches() || size == 0) return UNSATISFIED;

        String first = match.group(1);
        String last = match.group(2);
        if (first.isEmpty()) {
            if (last.isEmpty()) return UNSATISFIED;
            long length = Math.min(number(last), size);
            return length == 0 ? UNSATISFIED : new ByteWindow(size - length, length);
        }
        long offset = number(first);
        long end = last.isEmpty() ? size - 1 : Math.min(number(last), size - 1);
        return offset > end ? UNSATISFIED : new ByteWindow(offset, end - offset + 1);
    }

    private static long number(String digits) {
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException overflow) {
            return Long.MAX_VALUE;
        }
    }

    private record ByteWindow(long offset, long length) {}
}
