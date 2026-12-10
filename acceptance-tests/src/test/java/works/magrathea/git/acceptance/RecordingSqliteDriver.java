package works.magrathea.git.acceptance;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

/** Test-only JDBC proxy that records SQL effects made through one fixture URL. */
final class RecordingSqliteDriver implements Driver, AutoCloseable {

    private static final String PREFIX = "jdbc:req-web-022:";

    private final Driver delegate;
    private final String directUrl;
    private final List<JdbcOperation> operations = new ArrayList<>();
    private long connectionSequence;

    private RecordingSqliteDriver(Driver delegate, String directUrl) {
        this.delegate = delegate;
        this.directUrl = directUrl;
    }

    static RecordingSqliteDriver register(String directUrl) throws Exception {
        Driver sqlite = (Driver) Class.forName("org.sqlite.JDBC")
                .getConstructor()
                .newInstance();
        RecordingSqliteDriver recording =
                new RecordingSqliteDriver(sqlite, directUrl);
        DriverManager.registerDriver(recording);
        return recording;
    }

    String recordingUrl() {
        return PREFIX + directUrl;
    }

    synchronized void reset() {
        operations.clear();
    }

    synchronized JdbcRecording snapshot() {
        return new JdbcRecording(List.copyOf(operations));
    }

    @Override
    public Connection connect(String url, Properties info) throws SQLException {
        if (!acceptsURL(url)) {
            return null;
        }
        Connection connection = delegate.connect(directUrl, info);
        if (connection == null) {
            throw new SQLException("SQLite delegate did not accept the fixture URL");
        }
        long connectionId;
        synchronized (this) {
            connectionId = ++connectionSequence;
            operations.add(new JdbcOperation(
                    connectionId, JdbcOperationKind.CONNECTION_OPEN, null));
        }
        return proxyConnection(connection, connectionId);
    }

    @Override
    public boolean acceptsURL(String url) {
        return url != null && url.startsWith(PREFIX);
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
            throws SQLException {
        return delegate.getPropertyInfo(directUrl, info);
    }

    @Override
    public int getMajorVersion() {
        return delegate.getMajorVersion();
    }

    @Override
    public int getMinorVersion() {
        return delegate.getMinorVersion();
    }

    @Override
    public boolean jdbcCompliant() {
        return delegate.jdbcCompliant();
    }

    @Override
    public Logger getParentLogger() {
        return Logger.getLogger(RecordingSqliteDriver.class.getName());
    }

    private Connection proxyConnection(Connection delegateConnection, long connectionId) {
        InvocationHandler handler = (proxy, method, arguments) -> {
            String name = method.getName();
            if (name.equals("prepareStatement")
                    && arguments != null
                    && arguments.length > 0
                    && arguments[0] instanceof String sql) {
                PreparedStatement prepared = (PreparedStatement) invoke(
                        delegateConnection, method, arguments);
                return proxyStatement(
                        prepared, PreparedStatement.class, connectionId, sql);
            }
            if (name.equals("createStatement")) {
                Statement statement = (Statement) invoke(
                        delegateConnection, method, arguments);
                return proxyStatement(statement, Statement.class, connectionId, null);
            }
            if (name.equals("setAutoCommit")
                    && arguments != null
                    && arguments.length == 1
                    && Boolean.FALSE.equals(arguments[0])) {
                record(connectionId, JdbcOperationKind.TRANSACTION_BEGIN, null);
            } else if (name.equals("commit")) {
                record(connectionId, JdbcOperationKind.COMMIT, null);
            } else if (name.equals("rollback")) {
                record(connectionId, JdbcOperationKind.ROLLBACK, null);
            } else if (name.equals("close")) {
                record(connectionId, JdbcOperationKind.CONNECTION_CLOSE, null);
            }
            return invoke(delegateConnection, method, arguments);
        };
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[] {Connection.class},
                handler);
    }

    private Object proxyStatement(
            Statement delegateStatement,
            Class<?> contract,
            long connectionId,
            String preparedSql) {
        InvocationHandler handler = (proxy, method, arguments) -> {
            String name = method.getName();
            if (name.startsWith("execute")
                    && !name.equals("executeBatch")
                    && !name.equals("executeLargeBatch")) {
                String sql = preparedSql;
                if (sql == null
                        && arguments != null
                        && arguments.length > 0
                        && arguments[0] instanceof String suppliedSql) {
                    sql = suppliedSql;
                }
                if (sql != null) {
                    record(connectionId, classify(sql), sql);
                }
            }
            return invoke(delegateStatement, method, arguments);
        };
        return Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class<?>[] {contract},
                handler);
    }

    private synchronized void record(
            long connectionId, JdbcOperationKind kind, String sql) {
        operations.add(new JdbcOperation(connectionId, kind, sql));
    }

    private static JdbcOperationKind classify(String sql) {
        String normalized = sql.stripLeading().toUpperCase();
        if (normalized.equals("BEGIN IMMEDIATE")) {
            return JdbcOperationKind.TRANSACTION_BEGIN;
        }
        if (normalized.equals("COMMIT")) {
            return JdbcOperationKind.COMMIT;
        }
        if (normalized.equals("ROLLBACK")) {
            return JdbcOperationKind.ROLLBACK;
        }
        if (normalized.startsWith("SELECT") || normalized.startsWith("WITH")) {
            return JdbcOperationKind.READ;
        }
        if (normalized.startsWith("INSERT")) {
            return JdbcOperationKind.INSERT;
        }
        if (normalized.startsWith("UPDATE")) {
            return JdbcOperationKind.UPDATE;
        }
        if (normalized.startsWith("DELETE")) {
            return JdbcOperationKind.DELETE;
        }
        if (normalized.startsWith("CREATE")
                || normalized.startsWith("ALTER")
                || normalized.startsWith("DROP")) {
            return JdbcOperationKind.DDL;
        }
        return JdbcOperationKind.OTHER;
    }

    private static Object invoke(Object target, Method method, Object[] arguments)
            throws Throwable {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }

    @Override
    public void close() throws SQLException {
        DriverManager.deregisterDriver(this);
    }

    enum JdbcOperationKind {
        CONNECTION_OPEN,
        TRANSACTION_BEGIN,
        READ,
        INSERT,
        UPDATE,
        DELETE,
        DDL,
        OTHER,
        COMMIT,
        ROLLBACK,
        CONNECTION_CLOSE
    }

    record JdbcOperation(long connectionId, JdbcOperationKind kind, String sql) {
    }

    record JdbcRecording(List<JdbcOperation> operations) {

        JdbcRecording {
            operations = List.copyOf(operations);
        }

        long count(JdbcOperationKind kind) {
            return operations.stream()
                    .filter(operation -> operation.kind() == kind)
                    .count();
        }

        List<JdbcOperation> dml() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.INSERT
                            || operation.kind() == JdbcOperationKind.UPDATE
                            || operation.kind() == JdbcOperationKind.DELETE)
                    .toList();
        }
    }
}
