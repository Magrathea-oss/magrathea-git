package works.magrathea.git.identity.access.domain;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

public record DirectRemoteIpAddress(String canonicalKey) {

    public DirectRemoteIpAddress {
        canonicalKey = canonicalizeIpLiteral(canonicalKey);
    }

    private static String canonicalizeIpLiteral(String text) {
        if (text != null && text.indexOf(':') >= 0) {
            return canonicalizeIpv6Literal(text);
        }
        return canonicalizeIpv4Literal(text);
    }

    private static String canonicalizeIpv4Literal(String text) {
        if (text == null
                || !text.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}")) {
            throw new IllegalArgumentException("A direct remote IPv4 address is required.");
        }

        for (String octet : text.split("\\.")) {
            if (Integer.parseInt(octet) > 255) {
                throw new IllegalArgumentException("A direct remote IPv4 address is required.");
            }
        }
        return text;
    }

    private static String canonicalizeIpv6Literal(String text) {
        if (text == null || text.indexOf(':') < 0) {
            throw new IllegalArgumentException("A direct remote IPv6 address is required.");
        }

        try {
            InetAddress parsed = InetAddress.getByName(text);
            if (!(parsed instanceof Inet6Address)) {
                throw new IllegalArgumentException("A direct remote IPv6 address is required.");
            }
            return compress(parsed.getAddress());
        } catch (UnknownHostException invalidAddress) {
            throw new IllegalArgumentException(
                    "A direct remote IPv6 address is required.", invalidAddress);
        }
    }

    private static String compress(byte[] address) {
        int[] groups = new int[8];
        for (int index = 0; index < groups.length; index++) {
            groups[index] =
                    Byte.toUnsignedInt(address[index * 2]) << 8
                            | Byte.toUnsignedInt(address[index * 2 + 1]);
        }

        int longestStart = -1;
        int longestLength = 1;
        for (int start = 0; start < groups.length; ) {
            if (groups[start] != 0) {
                start++;
                continue;
            }
            int end = start;
            while (end < groups.length && groups[end] == 0) {
                end++;
            }
            if (end - start > longestLength) {
                longestStart = start;
                longestLength = end - start;
            }
            start = end;
        }

        StringBuilder canonical = new StringBuilder();
        for (int index = 0; index < groups.length; index++) {
            if (index == longestStart) {
                canonical.append("::");
                index += longestLength - 1;
            } else {
                if (index > 0 && index != longestStart + longestLength) {
                    canonical.append(':');
                }
                canonical.append(Integer.toHexString(groups[index]));
            }
        }
        return canonical.toString();
    }
}
