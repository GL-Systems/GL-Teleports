package org.glstudio.teleports.common.config;

import org.bukkit.configuration.ConfigurationSection;
import org.glstudio.nexus.modules.menu.config.MenuMigrations;
import org.glstudio.nexus.storage.DatabaseMigrations;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.ConfigMigrator;
import org.glstudio.teleports.core.ConfigManager;

/**
 * Upgrades the server's files when their layout changes, keeping every value the server set.
 */
public final class ConfigMigrations {

    private ConfigMigrations() {
    }

    /**
     * Runs the pending steps of every file. Called before the version check.
     *
     * @param configs the plugin's files
     */
    public static void apply(ConfigManager configs) {
        // 2: database.yml in the layout every GL plugin reads with Nexus: use-ssl, and one Mongo URI whose
        // users authenticate against the plugin's database, as they did.
        ConfigMigrator.of(configs.getDatabaseConfig()).step(2, file -> {
            if (file.isSet("mongo.host") && file.isSet("mongo.database") && !file.isSet("mongo.auth.database")) {
                file.set("mongo.auth.database", file.getString("mongo.database"));
            }
            DatabaseMigrations.fromFlatLayout(file);
        }).migrate(2);

        // 2: menus have a filler (servers whose menus had none keep their look with "filler: none"), and the
        // confirmations are sections in the common confirm layout, with the slots and items they had.
        for (ConfigFile menu : configs.all()) {
            if (!isMenu(menu)) continue;
            // getFileName() is the path inside the plugin folder ("menus/x.yml"); the cases are bare names.
            String name = menu.getFile().getName();
            ConfigMigrator.of(menu).step(2, file -> {
                switch (name) {
                    case "teleports-homes.yml" -> confirm(file, "confirm", "confirm");
                    case "player-warps-transfer.yml" -> confirm(file, "items.confirm", "confirm");
                    case "player-warps-list.yml" -> confirm(file, "items.confirm-sponsor", "confirm-sponsor");
                    default -> {
                    }
                }
                MenuMigrations.keepWithoutFiller(file);
            }).migrate(2);
        }
    }

    /** Moves an old confirmation (title, accept, accept-lore, cancel) from {@code from} to the section {@code to}. */
    private static void confirm(ConfigurationSection file, String from, String to) {
        ConfigurationSection old = file.getConfigurationSection(from);
        if (old == null || !old.isSet("accept") && !old.isSet("cancel") && !old.isSet("accept-lore")) return;
        Object title = old.get("title");
        Object accept = old.get("accept");
        Object acceptLore = old.get("accept-lore");
        Object cancel = old.get("cancel");
        file.set(from, null);
        if (title != null) file.set(to + ".title", title);
        if (accept != null) {
            file.set(to + ".items.confirm.slot", 11);
            file.set(to + ".items.confirm.material", "LIME_CONCRETE");
            file.set(to + ".items.confirm.name", accept);
        }
        if (acceptLore != null) file.set(to + ".items.confirm.lore", acceptLore);
        if (cancel != null) {
            file.set(to + ".items.cancel.slot", 15);
            file.set(to + ".items.cancel.material", "RED_CONCRETE");
            file.set(to + ".items.cancel.name", cancel);
        }
    }

    private static boolean isMenu(ConfigFile file) {
        return file.getFile() != null && file.getFile().getParentFile() != null
                && file.getFile().getParentFile().getName().equals("menus");
    }
}
