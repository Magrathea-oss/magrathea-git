package works.magrathea.git.web.experience.adapter;

import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.util.CollectionUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.SourceArchive;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;

/** Writes the HTTP representation within the authorized archive's staging lifetime. */
record SourceArchiveHttp(StableRepositoryBrowsingUseCases browsing, String principal, UUID repositoryId,
        String commitId, String treePath, SourceArchive.Format format) implements ServerResponse {

    @Override
    public HttpStatus statusCode() {
        return HttpStatus.OK;
    }

    @Override
    public HttpHeaders headers() {
        return HttpHeaders.EMPTY;
    }

    @Override
    public MultiValueMap<String, ResponseCookie> cookies() {
        return CollectionUtils.toMultiValueMap(java.util.Map.of());
    }

    @Override
    public Mono<Void> writeTo(ServerWebExchange exchange, Context writer) {
        return browsing.withSourceArchive(principal, repositoryId, commitId, treePath, format, content -> {
            var archive = content.snapshot();
            String canonicalPath = content.canonicalPath();
            String name = canonicalPath.substring(canonicalPath.lastIndexOf('/') + 1);
            String suffix = treePath.isEmpty() ? "" : "-" + treePath.substring(treePath.lastIndexOf('/') + 1);
            String label = (name + suffix).replaceAll("[^\\p{L}\\p{N}._ -]", "_");
            String filename = label + "-" + archive.commitId().substring(0, 12) + archive.format().extension();
            MediaType mediaType = switch (archive.format()) {
                case ZIP -> new MediaType("application", "zip");
                case TAR_GZ -> new MediaType("application", "gzip");
            };
            return AttachmentHttp.response(filename, mediaType, "\"sha256-" + archive.sha256() + "\"",
                    archive.byteLength(), archive::read).flatMap(response -> response.writeTo(exchange, writer));
        }).onErrorResume(failure -> AttachmentHttp.failedResponse(exchange, writer, failure));
    }
}
