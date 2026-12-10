package works.magrathea.git.git.repository.application;

import java.util.regex.Pattern;

/** Immutable continuation for a bounded reference query over one captured ref state. */
public record RefSearchCursor(int pageIndex, String generation) {
    private static final int MAX_PAGE_INDEX = HostedRefLimits.hostedRefLimitsV1().maximumTotalRefs() - 1;
    private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern TOKEN = Pattern.compile("v1-(0|[1-9][0-9]{0,3})-([0-9a-f]{64})");

    public RefSearchCursor {
        if (pageIndex < 0 || pageIndex > MAX_PAGE_INDEX || generation == null || !DIGEST.matcher(generation).matches()) {
            throw new IllegalArgumentException("Invalid ref search cursor");
        }
    }

    public static RefSearchCursor parse(String token) {
        var match = TOKEN.matcher(token);
        if (!match.matches()) throw new IllegalArgumentException("Invalid ref search cursor");
        return new RefSearchCursor(Integer.parseInt(match.group(1)), match.group(2));
    }

    public String encode() {
        return "v1-" + pageIndex + "-" + generation;
    }
}
