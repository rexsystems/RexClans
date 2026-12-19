package me.rexsystems.rexClans.storage;

import me.rexsystems.rexClans.model.Clan;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads and writes clans. Each clan is one row holding its JSON, so adding features
 * never needs a schema change. Call these methods from the storage thread only.
 */
public final class ClanStore {

    private final Database database;
    private final String table;
    private final Logger logger;

    public ClanStore(Database database, String tablePrefix, Logger logger) {
        this.database = database;
        String prefix = tablePrefix == null ? "" : tablePrefix.replaceAll("[^A-Za-z0-9_]", "");
        this.table = prefix + "clans";
        this.logger = logger;
    }

    public void init() throws SQLException {
        String dataType = database.dialect() == Database.Dialect.MYSQL ? "LONGTEXT" : "TEXT";
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS " + table + " ("
                    + "id VARCHAR(36) NOT NULL PRIMARY KEY, "
                    + "name VARCHAR(64) NOT NULL, "
                    + "data " + dataType + " NOT NULL, "
                    + "updated BIGINT NOT NULL)");
        }
    }

    public List<Clan> loadAll() throws SQLException {
        List<Clan> clans = new ArrayList<>();
        try (Statement statement = database.connection().createStatement();
             ResultSet result = statement.executeQuery("SELECT id, data FROM " + table)) {
            while (result.next()) {
                String id = result.getString("id");
                try {
                    clans.add(ClanCodec.decode(result.getString("data")));
                } catch (RuntimeException failure) {
                    logger.log(Level.SEVERE, "Skipping clan " + id + ": its saved data could not be read", failure);
                }
            }
        }
        return clans;
    }

    public void save(String id, String name, String json) throws SQLException {
        Connection connection = database.connection();
        String sql = database.dialect() == Database.Dialect.MYSQL
                ? "INSERT INTO " + table + " (id, name, data, updated) VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE name = VALUES(name), data = VALUES(data), updated = VALUES(updated)"
                : "INSERT INTO " + table + " (id, name, data, updated) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT(id) DO UPDATE SET name = excluded.name, data = excluded.data, updated = excluded.updated";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            statement.setString(2, name);
            statement.setString(3, json);
            statement.setLong(4, System.currentTimeMillis());
            statement.executeUpdate();
        }
    }

    public void delete(String id) throws SQLException {
        try (PreparedStatement statement = database.connection()
                .prepareStatement("DELETE FROM " + table + " WHERE id = ?")) {
            statement.setString(1, id);
            statement.executeUpdate();
        }
    }

    public void close() {
        database.close();
    }
}
