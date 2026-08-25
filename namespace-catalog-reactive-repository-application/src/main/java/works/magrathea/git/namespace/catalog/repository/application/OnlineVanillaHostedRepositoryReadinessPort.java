package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/**
 * Namespace-owned Git anti-corruption port for {@code REQ-REPO-005}.
 *
 * <p>The request carries only the stable {@link RepositoryId}. A successful result is a closed,
 * trusted verification of the exact empty hosted-storage shape needed before catalog readiness.
 * Namespace routes, principals, grants, and governance facts cannot cross this signature.</p>
 */
@FunctionalInterface
public interface OnlineVanillaHostedRepositoryReadinessPort {

    Mono<Verification> provisionAndVerifyEmpty(RepositoryId repositoryId);

    /** Trusted, closed verification facts returned across the Namespace-owned ACL. */
    record Verification(
            RepositoryId repositoryId,
            StorageAddress storageAddress,
            PathSafety pathSafety,
            RepositoryShape repositoryShape,
            String symbolicHeadTarget,
            TenantContent tenantRefs,
            TenantContent tenantObjects) {

        public Verification {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(storageAddress, "storageAddress");
            Objects.requireNonNull(pathSafety, "pathSafety");
            Objects.requireNonNull(repositoryShape, "repositoryShape");
            Objects.requireNonNull(symbolicHeadTarget, "symbolicHeadTarget");
            Objects.requireNonNull(tenantRefs, "tenantRefs");
            Objects.requireNonNull(tenantObjects, "tenantObjects");
            if (storageAddress
                            != StorageAddress.URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY
                    || pathSafety != PathSafety.NON_SYMBOLIC_LINK
                    || repositoryShape != RepositoryShape.BARE_FORMAT_1_REFTABLE
                    || !"refs/heads/main".equals(symbolicHeadTarget)
                    || tenantRefs != TenantContent.EMPTY
                    || tenantObjects != TenantContent.EMPTY) {
                throw new IllegalArgumentException(
                        "Hosted Repository readiness verification is incomplete");
            }
        }
    }

    enum StorageAddress {
        URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY
    }

    enum PathSafety {
        NON_SYMBOLIC_LINK
    }

    enum RepositoryShape {
        BARE_FORMAT_1_REFTABLE
    }

    enum TenantContent {
        EMPTY
    }
}
