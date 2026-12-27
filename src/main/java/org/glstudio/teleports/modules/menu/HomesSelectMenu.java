package org.glstudio.teleports.modules.menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.modules.menu.Menu;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.utils.CC;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.manager.HomeManager;

import java.util.HashMap;
import java.util.Map;

/**
 * The menu {@code /homes} opens: the player's own homes or the homes shared with them.
 */
public class HomesSelectMenu extends Menu {
    private final GTeleports plugin;

    private volatile int ownCount = -1;
    private volatile int sharedCount = -1;

    /**
     * Creates the menu. The counts shown on its buttons load in the background.
     *
     * @param plugin the plugin
     * @param viewer who opens it
     */
    public HomesSelectMenu(GTeleports plugin, Player viewer) {
        super(plugin.getMenuManager(), viewer,
                CC.t(config(plugin, viewer).string("title", "&8Homes")),
                config(plugin, viewer).integer("size", 27));
        setFiller(config(plugin, viewer).filler());
        this.plugin = plugin;
        setAutoRefresh(true);
        load();
    }

    private static MenuConfig config(GTeleports plugin, Player viewer) {
        return new MenuConfig(plugin.getConfigManager().getHomesSelectMenu().of(viewer));
    }

    private void load() {
        Futures.log(plugin.getHomeManager().getHomes(viewer.getUniqueId()).thenAccept(homes -> {
            ownCount = homes.size();
            Bukkit.getScheduler().runTask(plugin, this::update);
        }), "HomesSelectMenu#loadOwn");
        Futures.log(plugin.getHomeShareManager().incoming(viewer.getUniqueId()).thenAccept(shares -> {
            sharedCount = shares.size();
            Bukkit.getScheduler().runTask(plugin, this::update);
        }), "HomesSelectMenu#loadShared");
    }

    @Override
    protected boolean shouldRefresh() {
        return ownCount < 0 || sharedCount < 0;
    }

    @Override
    protected void render() {
        clear();
        MenuConfig cfg = config(plugin, viewer);
        Map<Integer, Button> buttons = new HashMap<>();

        int limit = plugin.getHomeManager().getHomeLimit(viewer);
        Object[] placeholders = {
                "%used%", ownCount < 0 ? "..." : ownCount,
                "%limit%", limit == HomeManager.UNLIMITED ? plugin.getMessages().raw(viewer, "placeholders.unlimited", "") : limit,
                "%count%", sharedCount < 0 ? "..." : sharedCount
        };

        put(buttons, cfg, "items.own", placeholders, () -> new HomesMenu(plugin, viewer).openLater());
        put(buttons, cfg, "items.shared", placeholders, () -> new SharedHomesMenu(plugin, viewer).openLater());
        put(buttons, cfg, "items.close", placeholders, viewer::closeInventory);
        cfg.putExtras(buttons, "extra");

        place(buttons);
    }

    private static void put(Map<Integer, Button> buttons, MenuConfig cfg, String path, Object[] placeholders,
                            Runnable onClick) {
        int slot = cfg.slot(path);
        if (slot < 0) {
            return;
        }
        ButtonBuilder builder = cfg.builder(path);
        builder.name(MenuItems.apply(cfg.name(path, ""), placeholders));
        builder.lore(MenuItems.apply(cfg.lore(path), placeholders));
        buttons.put(slot, builder.onClickSimple(onClick).build());
    }
}
