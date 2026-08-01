package spec.works.magrathea.git.repository.governance.domain.parity;

import works.magrathea.git.repository.governance.domain.parity.PublicPrimitive;

public class PublicPrimitiveSpec extends PublicPrimitiveSpecSupport {
    public void it_supports_lifecycle_start_primitive() {
        PublicPrimitive subject = new PublicPrimitive.LIFECYCLE_START("feature", "1.0");
        shouldEqual(subject instanceof PublicPrimitive.LIFECYCLE_START, true);
        shouldEqual(((PublicPrimitive.LIFECYCLE_START) subject).family(), "feature");
        shouldEqual(((PublicPrimitive.LIFECYCLE_START) subject).version(), "1.0");
    }

    public void it_supports_fixed_delete_abandonment_primitive() {
        PublicPrimitive subject = new PublicPrimitive.FIXED_DELETE_ABANDONMENT("feature", "1.0");
        shouldEqual(subject instanceof PublicPrimitive.FIXED_DELETE_ABANDONMENT, true);
        shouldEqual(((PublicPrimitive.FIXED_DELETE_ABANDONMENT) subject).family(), "feature");
        shouldEqual(((PublicPrimitive.FIXED_DELETE_ABANDONMENT) subject).version(), "1.0");
    }

    public void it_supports_cross_repository_integration_primitive() {
        PublicPrimitive subject = new PublicPrimitive.CROSS_REPOSITORY_INTEGRATION("feature", "1.0");
        shouldEqual(subject instanceof PublicPrimitive.CROSS_REPOSITORY_INTEGRATION, true);
        shouldEqual(((PublicPrimitive.CROSS_REPOSITORY_INTEGRATION) subject).family(), "feature");
        shouldEqual(((PublicPrimitive.CROSS_REPOSITORY_INTEGRATION) subject).version(), "1.0");
    }

    public void it_rejects_null_family_in_lifecycle_start() {
        shouldThrow(NullPointerException.class).during(() -> new PublicPrimitive.LIFECYCLE_START(null, "1.0"));
    }

    public void it_rejects_null_version_in_lifecycle_start() {
        shouldThrow(NullPointerException.class).during(() -> new PublicPrimitive.LIFECYCLE_START("feature", null));
    }
}
