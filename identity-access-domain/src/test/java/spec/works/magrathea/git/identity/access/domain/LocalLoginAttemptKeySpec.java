package spec.works.magrathea.git.identity.access.domain;

import works.magrathea.git.identity.access.domain.DirectRemoteIpAddress;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;

public class LocalLoginAttemptKeySpec extends LocalLoginAttemptKeySpecSupport {
    public void it_uses_canonical_direct_address_and_exact_username_as_pair_identity() {
        DirectRemoteIpAddress compressedAddress =
                new DirectRemoteIpAddress("2001:db8::44");
        DirectRemoteIpAddress expandedAddress =
                new DirectRemoteIpAddress("2001:0db8:0:0:0:0:0:44");

        LocalLoginAttemptKey compressedPair =
                new LocalLoginAttemptKey(compressedAddress, "local.admin");
        LocalLoginAttemptKey equivalentPair =
                new LocalLoginAttemptKey(expandedAddress, "local.admin");
        LocalLoginAttemptKey caseDistinctPair =
                new LocalLoginAttemptKey(compressedAddress, "LOCAL.ADMIN");

        shouldBeARecord();
        shouldEqual(equivalentPair, compressedPair);
        shouldNotEqual(caseDistinctPair, compressedPair);
    }
}
