package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;

/** Drives the shipped development UI after both independent reviewers approved the same pair. */
public final class ProtectedReviewConfirmation {
    private ProtectedReviewConfirmation() {}

    public static void confirm(URI page) throws Exception {
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(1440, 900, false);
            browser.navigate(page.toString());
            browser.waitForText("2 of 2 required approvals");
            browser.waitForText("Review requirements met");
            browser.waitForText("build · Success");
            browser.waitForText("security · Success");
            browser.keyboardActivate("document.querySelector('[data-merge-request]')", "Review the merge");
            browser.waitForText("Confirm merge");
            browser.keyboardActivate("document.querySelector('[data-cancel-merge]')", "Cancel merge");

            browser.setViewport(390, 844, true);
            browser.physicalClick("document.querySelector('[data-merge-request]')", "Review the merge on mobile");
            browser.waitForText("Confirm merge");
            if (!Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth"))) {
                throw new AssertionError("Merge confirmation exceeds the mobile viewport");
            }
            browser.physicalClick("document.querySelector('[data-confirm-merge]')", "Confirm merge");
            browser.waitForText("Status: MERGED");
            browser.reload();
            browser.waitForText("No further approvals are needed for this merged pull request.");
        }
    }
}
