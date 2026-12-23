package org.glstudio.teleports.modules.database;

import lombok.Getter;
import org.glstudio.nexus.storage.DatabaseSettings;
import org.glstudio.nexus.storage.StorageDefaults;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.database.impl.*;

import java.util.concurrent.TimeUnit;

/**
 * Picks the storage backend from {@code database.yml} and opens and closes it.
 */
public class DatabaseManager {
    private static final long STARTUP_TIMEOUT_SECONDS = 30L;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 10L;

    private final GTeleports plugin;
    @Getter
    private DatabaseProvider provider;

    /** GL-Teleports' names: the goldenteleports database, and data/database.db or data/database for files. */
    private static final StorageDefaults DEFAULTS = new StorageDefaults("GL-Teleports", "goldenteleports", "database", "");

    /**
     * Creates the manager.
     */
    public DatabaseManager(GTeleports plugin) {
        this.plugin = plugin;
    }

    /**
     * Connects and prepares the storage.
     */
    public void initialize() {
        DatabaseType type = DatabaseType.fromString(
                plugin.getConfigManager().getDatabaseConfig().getString("type", "yaml")
        );

        LoggerUtils.logInfo("Initializing database with type: " + type.getName());

        switch (type) {
            case YAML -> provider = new YamlProvider(plugin);
            case SQLITE -> provider = new SQLiteProvider(plugin);
            case H2 -> provider = new H2Provider(plugin);
            case MYSQL, MARIADB -> provider = new MySQLProvider(plugin);
            case MONGO -> provider = new MongoProvider(plugin);
        }

        provider.initialize().orTimeout(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS).join();
        LoggerUtils.logSuccess("Database initialized successfully!");
    }

    /**
     * Shuts this down.
     */
    public void shutdown() {
        if (provider != null) {
            LoggerUtils.logInfo("Shutting down database...");
            try {
                provider.shutdown().get(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                LoggerUtils.logWarn("The database did not close cleanly: " + e.getMessage());
            }
            LoggerUtils.logSuccess("Database shut down successfully!");
        }
    }

    /**
     * Reads the connection settings of {@code database.yml}.
     *
     * @param plugin the plugin
     * @return the settings
     */
    public static DatabaseSettings settings(GTeleports plugin) {
        return DatabaseSettings.read(plugin.getConfigManager().getDatabaseConfig().resolved(), DEFAULTS);
    }
}
