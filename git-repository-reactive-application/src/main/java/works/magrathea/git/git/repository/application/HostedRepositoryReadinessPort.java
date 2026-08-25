package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Git Repository Service port for bounded empty stable-ID-addressed provisioning verification. */
@FunctionalInterface
public interface HostedRepositoryReadinessPort {

    Mono<Verification> provisionAndVerifyEmpty(UUID repositoryId);

    /** Closed Git-owned verification facts; no Namespace route or authorization fact is present. */
    record Verification(
            UUID repositoryId,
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
                        "Hosted Repository verification is incomplete");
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
