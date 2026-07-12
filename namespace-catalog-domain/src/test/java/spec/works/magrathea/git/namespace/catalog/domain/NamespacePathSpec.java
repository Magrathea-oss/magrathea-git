package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.List;

public class NamespacePathSpec extends NamespacePathSpecSupport {
    public void it_exposes_the_canonical_path_for_ordered_slug_segments() {
        List<String> segments = List.of("engineering", "platform", "security");

        shouldBeARecord();
        beConstructedWith(segments);
        segments().shouldReturn(segments);
        canonicalPath().shouldReturn("engineering/platform/security");
    }
}
