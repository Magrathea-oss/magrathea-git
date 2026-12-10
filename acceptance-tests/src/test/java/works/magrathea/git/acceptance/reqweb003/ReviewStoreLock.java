package works.magrathea.git.acceptance.reqweb003;

import java.sql.DriverManager;

final class ReviewStoreLock {
    private ReviewStoreLock() {}

    static void duringExclusiveRead(String jdbc, Read read) throws Exception {
        duringTransaction(jdbc, "BEGIN EXCLUSIVE", read);
    }

    static void duringWriteReservation(String jdbc, Read read) throws Exception {
        duringTransaction(jdbc, "BEGIN IMMEDIATE", read);
    }

    private static void duringTransaction(String jdbc, String begin, Read read) throws Exception {
        try (var connection = DriverManager.getConnection(jdbc); var statement = connection.createStatement()) {
            try (var mode = statement.executeQuery("PRAGMA journal_mode=DELETE")) {
                if (!mode.next() || !mode.getString(1).equalsIgnoreCase("delete")) {
                    throw new AssertionError("An exclusive read lock requires a rollback journal");
                }
            }
            statement.execute(begin);
            try {
                read.check();
            } finally {
                statement.execute("ROLLBACK");
            }
        }
    }

    @FunctionalInterface
    interface Read {
        void check() throws Exception;
    }
}
