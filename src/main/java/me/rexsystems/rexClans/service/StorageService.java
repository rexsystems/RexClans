package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.storage.ClanCodec;
import me.rexsystems.rexClans.storage.ClanStore;
import me.rexsystems.rexClans.storage.Database;

import java.io.File;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Every database call runs on one background thread, in order. Clans are turned into
 * JSON on the calling thread (a consistent snapshot), then written in the background.
 */
public final class StorageService {

    private final RexClans plugin;
    private final ExecutorService executor;
    private ClanStore store;

    public StorageService(RexClans plugin) {
        this.plugin = plugin;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "RexClans-Storage");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Opens the database and loads every clan. Blocks: called once while the plugin enables. */
    public List<Clan> open() throws Exception {
        Settings settings = plugin.settings();
        Database database;
        if (settings.storageType.equals("mysql") || settings.storageType.equals("mariadb")) {
            database = Database.mysql(settings.mysqlHost, settings.mysqlPort, settings.mysqlDatabase,
                    settings.mysqlUser, settings.mysqlPassword, settings.mysqlSsl, settings.mysqlParameters);
        } else {
            database = Database.sqlite(new File(plugin.getDataFolder(), "clans.db"));
        }
        ClanStore opened = new ClanStore(database, settings.tablePrefix, plugin.getLogger());
        return executor.submit(() -> {
            opened.init();
            List<Clan> clans = opened.loadAll();
            store = opened;
            return clans;
        }).get(30, TimeUnit.SECONDS);
    }

    public String backend() {
        return plugin.settings().storageType.equals("mysql") || plugin.settings().storageType.equals("mariadb")
                ? "MySQL" : "SQLite";
    }

    /** Queues a save of one clan now. */
    public void save(Clan clan) {
        if (store == null) {
            return;
        }
        clan.clearDirty();
        String json = ClanCodec.encode(clan);
        String id = clan.id().toString();
        String name = clan.name();
        executor.execute(() -> {
            try {
                store.save(id, name, json);
            } catch (SQLException failure) {
                clan.markDirty();
                plugin.getLogger().log(Level.WARNING, "Could not save clan " + name + "; will retry.", failure);
            }
        });
    }

    /** Saves every clan that changed since the last save. */
    public void saveDirty() {
        for (Clan clan : plugin.clans().all()) {
            if (clan.dirty()) {
                save(clan);
            }
        }
    }

    public void delete(Clan clan) {
        if (store == null) {
            return;
        }
        String id = clan.id().toString();
        executor.execute(() -> {
            try {
                store.delete(id);
            } catch (SQLException failure) {
                plugin.getLogger().log(Level.WARNING, "Could not delete clan " + clan.name() + " from storage.", failure);
            }
        });
    }

    /** Saves everything that changed and waits for the writes to finish. */
    public void shutdown() {
        try {
            saveDirty();
        } catch (RuntimeException failure) {
            plugin.getLogger().log(Level.WARNING, "Could not queue the final save.", failure);
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(20, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Saving clans took longer than 20 seconds; some changes may be lost.");
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        if (store != null) {
            store.close();
        }
    }
}
