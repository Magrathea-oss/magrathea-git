package works.magrathea.git.acceptance.reqweb003;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.sql.DriverManager;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

final class InternalReadFailure {
    private InternalReadFailure() {}

    static void withMissingReviews(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "pull_request", observe);
    }

    static void withMissingAssignments(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "pull_request_reviewer_assignment", observe);
    }

    static void withMissingApprovals(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "pull_request_approval", observe);
    }

    static void withMissingReplies(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "review_thread_reply", observe);
    }

    static void withMissingLineAnchors(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "pull_request_line_anchor", observe);
    }

    static void withMissingRepositoryGrants(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "current_repository_permission_grant", observe);
    }

    static void withMissingNamespaceGroups(String jdbc, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        withMissingTable(jdbc, "namespace_group_catalog", observe);
    }

    private static void withMissingTable(String jdbc, String table, Consumer<ListAppender<ILoggingEvent>> observe) throws Exception {
        var logger = (Logger) LoggerFactory.getLogger("works.magrathea.git.web.experience.adapter.InternalFailureRecord");
        var records = new ListAppender<ILoggingEvent>();
        records.start();
        logger.addAppender(records);
        try (var connection = DriverManager.getConnection(jdbc); var sql = connection.createStatement()) {
            sql.execute("ALTER TABLE " + table + " RENAME TO unavailable_review_page_fixture");
            try {
                observe.accept(records);
            } finally {
                sql.execute("ALTER TABLE unavailable_review_page_fixture RENAME TO " + table);
            }
        } finally {
            logger.detachAppender(records);
            records.stop();
        }
    }

    static void requireLoggedReference(ReqWeb003CdpBrowser browser, String referenceNode, ListAppender<ILoggingEvent> records) {
        var reference = browser.evaluate(referenceNode + "?.textContent");
        if (!(reference instanceof String value) || !value.matches("urn:uuid:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
            throw new AssertionError("The failed read must show an opaque operator reference");
        }
        long matches = records.list.stream().map(ILoggingEvent::getFormattedMessage)
                .filter(message -> message.startsWith("Sanitized internal problem instance=" + reference + " failure="))
                .count();
        if (matches != 1) throw new AssertionError("The operator reference must match one server record for the failed read");
    }
}
