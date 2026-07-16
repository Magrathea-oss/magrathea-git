package spec.works.magrathea.git.identity.access.domain;

import works.magrathea.git.identity.access.domain.DirectRemoteIpAddress;

public class DirectRemoteIpAddressSpec extends DirectRemoteIpAddressSpecSupport {
    public void it_uses_one_canonical_identity_for_equivalent_direct_ipv6_texts() {
        DirectRemoteIpAddress compressed = new DirectRemoteIpAddress("2001:db8::44");
        DirectRemoteIpAddress expanded =
                new DirectRemoteIpAddress("2001:0db8:0:0:0:0:0:44");

        shouldBeARecord();
        shouldEqual(compressed.canonicalKey(), "2001:db8::44");
        shouldEqual(expanded.canonicalKey(), compressed.canonicalKey());
        shouldEqual(expanded, compressed);
    }

    public void it_preserves_an_ordinary_direct_ipv4_literal_as_its_canonical_key() {
        DirectRemoteIpAddress address = new DirectRemoteIpAddress("192.0.2.40");

        shouldEqual(address.canonicalKey(), "192.0.2.40");
    }
}
