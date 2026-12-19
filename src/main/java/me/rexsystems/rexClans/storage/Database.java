package me.rexsystems.rexClans.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * One JDBC connection, used only from the storage thread. SQLite needs no pool and a
 * single writer keeps MySQL writes in order, so a pool would add nothing.
 */
public final class Database {

    public enum Dialect {
        SQLITE,
        MYSQL
    }

    private final Dialect dialect;
    private final String url;
    private final Properties properties = new Properties();
    private Connection connection;

    private Database(Dialect dialect, String url) {
        this.dialect = dialect;
        this.url = url;
    }

    public static Database sqlite(File file) {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        return new Database(Dialect.SQLITE, "jdbc:sqlite:" + file.getAbsolutePath());
    }

    public static Database mysql(String host, int port, String database, String user, String password,
                                 boolean ssl, String extraParameters) {
        String params = "useSSL=" + ssl + "&allowPublicKeyRetrieval=true&characterEncoding=utf8&useUnicode=true";
        if (extraParameters != null && !extraParameters.isBlank()) {
            params += "&" + extraParameters.replaceFirst("^[?&]", "");
        }
        Database db = new Database(Dialect.MYSQL, "jdbc:mysql://" + host + ":" + port + "/" + database + "?" + params);
        db.properties.setProperty("user", user == null ? "" : user);
        db.properties.setProperty("password", password == null ? "" : password);
        return db;
    }

    public Dialect dialect() {
        return dialect;
    }

    public synchronized Connection connection() throws SQLException {
        if (connection != null) {
            try {
                if (!connection.isClosed() && (dialect == Dialect.SQLITE || connection.isValid(2))) {
                    return connection;
                }
            } catch (SQLException ignored) {
            }
            closeQuietly();
        }
        if (dialect == Dialect.SQLITE) {
            loadDriver("org.sqlite.JDBC");
            connection = DriverManager.getConnection(url);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA synchronous=NORMAL");
                statement.execute("PRAGMA busy_timeout=5000");
            }
        } else {
            if (!loadDriver("com.mysql.cj.jdbc.Driver")) {
                loadDriver("com.mysql.jdbc.Driver");
            }
            connection = DriverManager.getConnection(url, properties);
        }
        return connection;
    }

    public synchronized void close() {
        closeQuietly();
    }

    private void closeQuietly() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }

    private static boolean loadDriver(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }
}
