package org.glstudio.teleports.modules.menu.playerwarp;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.modules.menu.Menu;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.modules.menu.extra.ConfirmMenu;
import org.glstudio.nexus.utils.CC;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.core.util.Permissions;
import org.glstudio.teleports.modules.menu.Confirms;
import org.glstudio.teleports.modules.menu.MenuItems;
import org.glstudio.teleports.modules.model.PlayerWarp;
import org.glstudio.teleports.modules.model.PlayerWarpCategory;

import java.util.HashMap;
import java.util.Map;

/**
 * Menu to change a warp.
 */
public class PlayerWarpManageMenu extends Menu {
    private final GTeleports plugin;
    private final PlayerWarp warp;

    /**
     * Creates the menu.
     */
    public PlayerWarpManageMenu(GTeleports plugin, Player viewer, PlayerWarp warp) {
        super(plugin.getMenuManager(), viewer,
                CC.t(MenuItems.apply(new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer)).string("title", "&8Manage: %name%"), "%name%", warp.getName())),
                new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer)).integer("size", 45));
        setFiller(new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer)).filler());
        this.plugin = plugin;
        this.warp = warp;
    }

    @Override
    protected void render() {
        clear();
        for (Map.Entry<Integer, Button> entry : getButtons(viewer).entrySet()) {
            place(entry.getKey(), entry.getValue());
        }
    }

    private Map<Integer, Button> getButtons(Player viewer) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer));
        Map<Integer, Button> buttons = new HashMap<>();

        Object[] placeholders = {
                "%name%", warp.getName(),
                "%description%", warp.getDescription() == null ? "-" : warp.getDescription(),
                "%icon%", warp.getIcon() == null ? "default" : warp.getIcon(),
                "%category%", categoryName(),
                "%cost%", warp.isFree() ? plugin.getMessages().raw(viewer, "placeholders.free", "")
                        : plugin.getEconomyManager().formatCost(warp.getCost()),
                "%lock-status%", warp.isLocked() ? "&clocked" : "&aunlocked",
                "%password-status%", warp.hasPassword() ? "&6set" : "&7none",
                "%whitelist-status%", warp.isWhitelistEnabled() ? "&eenabled" : "&7disabled"
        };

        put(buttons, cfg, "items.description", placeholders, event -> promptDescription(viewer));
        put(buttons, cfg, "items.icon", placeholders, event -> promptIcon(viewer));
        put(buttons, cfg, "items.category", placeholders,
                event -> new PlayerWarpCategoryMenu(plugin, viewer, warp).open());

        put(buttons, cfg, "items.cost", placeholders, event -> {
            if (event.getClick() == ClickType.RIGHT) {
                Futures.log(plugin.getPlayerWarpManager().setCost(viewer, warp.getName(), null)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#removeCost");
                return;
            }
            promptCost(viewer);
        });

        put(buttons, cfg, "items.lock", placeholders, event ->
                Futures.log(plugin.getPlayerWarpManager().setLocked(viewer, warp.getName(), !warp.isLocked())
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#lock"));

        put(buttons, cfg, "items.password", placeholders, event -> {
            if (event.getClick() == ClickType.RIGHT) {
                Futures.log(plugin.getPlayerWarpManager().removePassword(viewer, warp.getName())
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#removePassword");
                return;
            }
            promptPassword(viewer);
        });

        put(buttons, cfg, "items.whitelist", placeholders,
                event -> new PlayerWarpWhitelistMenu(plugin, viewer, warp).open());
        put(buttons, cfg, "items.bans", placeholders, event -> new PlayerWarpBansMenu(plugin, viewer, warp).open());

        if (viewer.hasPermission(Permissions.PLAYERWARP_ADMIN_MANAGERS)) {
            put(buttons, cfg, "items.managers", placeholders,
                    event -> new PlayerWarpManagersMenu(plugin, viewer, warp).open());
        }

        if (warp.isOwner(viewer.getUniqueId()) || viewer.hasPermission(Permissions.PLAYERWARP_ADMIN_REMOVEALL)) {
            put(buttons, cfg, "items.transfer", placeholders,
                    event -> new PlayerWarpTransferMenu(plugin, viewer, warp).open());
        }

        put(buttons, cfg, "items.rename", placeholders, event -> promptRename(viewer));
        put(buttons, cfg, "items.reset", placeholders, event -> confirmReset(viewer, placeholders));
        put(buttons, cfg, "items.delete", placeholders, event -> confirmDelete(viewer, placeholders));

        cfg.put(buttons, "items.back",
                () -> new PlayerWarpListMenu(plugin, viewer, PlayerWarpListMenu.Mode.MINE, null).open());
        cfg.put(buttons, "items.close", viewer::closeInventory);

        cfg.putExtras(buttons, "extra");

        return buttons;
    }

    private String categoryName() {
        PlayerWarpCategory category = plugin.getPlayerWarpCategoryRegistry().get(warp.getCategoryId());
        return category == null ? "-" : category.displayName();
    }

    private void put(Map<Integer, Button> buttons, MenuConfig cfg, String path, Object[] placeholders,
                     java.util.function.Consumer<org.bukkit.event.inventory.InventoryClickEvent> onClick) {
        int slot = cfg.slot(path);
        if (slot < 0) {
            return;
        }

        ButtonBuilder builder = cfg.builder(path);
        builder.name(MenuItems.apply(cfg.name(path, "&f?"), placeholders));
        builder.lore(MenuItems.apply(cfg.lore(path), placeholders));
        builder.onClick(onClick::accept);

        buttons.put(slot, builder.build());
    }

    private void reopen(Player viewer) {
        Futures.log(plugin.getPlayerWarpManager().getWarp(warp.getId()).thenAccept(fresh ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    if (fresh == null) {
                        viewer.closeInventory();
                        return;
                    }
                    new PlayerWarpManageMenu(plugin, viewer, fresh).open();
                })), "PlayerWarpManageMenu#reopen");
    }

    private void promptDescription(Player viewer) {
        viewer.closeInventory();
        plugin.getChatPrompts().request(viewer,
                MenuItems.prompt(plugin, viewer, "player-warp.prompts.description", "{name}", warp.getName()),
                text -> Futures.log(plugin.getPlayerWarpManager().setDescription(viewer, warp.getName(), text)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#desc"),
                () -> reopen(viewer));
    }

    private void promptIcon(Player viewer) {
        viewer.closeInventory();
        plugin.getChatPrompts().request(viewer,
                MenuItems.prompt(plugin, viewer, "player-warp.prompts.icon", "{name}", warp.getName()),
                text -> Futures.log(plugin.getPlayerWarpManager().setIcon(viewer, warp.getName(), text)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#icon"),
                () -> reopen(viewer));
    }

    private void promptCost(Player viewer) {
        viewer.closeInventory();
        plugin.getChatPrompts().request(viewer,
                MenuItems.prompt(plugin, viewer, "player-warp.prompts.cost", "{name}", warp.getName()), text -> {
            try {
                double cost = Double.parseDouble(text.trim());
                Futures.log(plugin.getPlayerWarpManager().setCost(viewer, warp.getName(), cost)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#cost");
            } catch (NumberFormatException e) {
                plugin.getMessages().send(viewer, "errors.invalid-amount", "{value}", text);
                reopen(viewer);
            }
        }, () -> reopen(viewer));
    }

    private void promptPassword(Player viewer) {
        viewer.closeInventory();
        plugin.getChatPrompts().request(viewer,
                MenuItems.prompt(plugin, viewer, "player-warp.prompts.password", "{name}", warp.getName()),
                text -> Futures.log(plugin.getPlayerWarpManager().setPassword(viewer, warp.getName(), text)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#password"),
                () -> reopen(viewer));
    }

    private void promptRename(Player viewer) {
        viewer.closeInventory();
        plugin.getChatPrompts().request(viewer,
                MenuItems.prompt(plugin, viewer, "player-warp.prompts.rename", "{name}", warp.getName()),
                text -> Futures.log(plugin.getPlayerWarpManager().renameWarp(viewer, warp.getName(), text)
                        .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#rename"),
                () -> reopen(viewer));
    }

    /**
     * Asks before moving the warp here. With an {@code items} section, {@code items.confirm-reset} is a whole dialog
     * like the other confirmations; otherwise only its texts are read, as before.
     */
    private void confirmReset(Player viewer, Object[] placeholders) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer));
        Runnable onConfirm = () -> Futures.log(plugin.getPlayerWarpManager().resetLocation(viewer, warp.getName())
                .thenRun(() -> reopen(viewer)), "PlayerWarpManageMenu#reset");
        if (cfg.has("items.confirm-reset.items")) {
            Confirms.open(plugin, viewer, cfg, "items.confirm-reset", null, placeholders, onConfirm, () -> reopen(viewer));
            return;
        }

        ConfirmMenu.confirm(plugin.getMenuManager(), viewer,
                MenuItems.apply(cfg.string("items.confirm-reset.title", "&8Move here?"), placeholders),
                new ButtonBuilder().material(Material.COMPASS).name(warp.getName()).build(),
                MenuItems.apply(cfg.string("items.confirm-reset.accept", "&a&lMOVE"), placeholders),
                MenuItems.apply(cfg.file().getStringList("items.confirm-reset.accept-lore"), placeholders),
                MenuItems.apply(cfg.string("items.confirm-reset.cancel", "&c&lCANCEL"), placeholders),
                ButtonBuilder.of(Material.GRAY_STAINED_GLASS_PANE).name(" ").toItemStack(),
                onConfirm,
                () -> reopen(viewer)
        );
    }

    /**
     * Asks before deleting the warp. With an {@code items} section, {@code items.confirm-delete} is a whole dialog
     * (title, size, filler, display, confirm, cancel, extra) like the other confirmations; otherwise only its texts
     * are read, as before.
     */
    private void confirmDelete(Player viewer, Object[] placeholders) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getPlayerWarpsManageMenu().of(viewer));
        Runnable onConfirm = () -> plugin.getPlayerWarpManager().removeWarp(viewer, warp.getName())
                .thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> viewer.closeInventory()));
        if (cfg.has("items.confirm-delete.items")) {
            Confirms.open(plugin, viewer, cfg, "items.confirm-delete", null, placeholders, onConfirm, () -> reopen(viewer));
            return;
        }

        ConfirmMenu.confirm(plugin.getMenuManager(), viewer,
                MenuItems.apply(cfg.string("items.confirm-delete.title", "&8Delete?"), placeholders),
                new ButtonBuilder().material(Material.GRASS_BLOCK).name(warp.getName()).build(),
                MenuItems.apply(cfg.string("items.confirm-delete.accept", "&c&lDELETE"), placeholders),
                MenuItems.apply(cfg.file().getStringList("items.confirm-delete.accept-lore"), placeholders),
                MenuItems.apply(cfg.string("items.confirm-delete.cancel", "&a&lKEEP IT"), placeholders),
                ButtonBuilder.of(Material.GRAY_STAINED_GLASS_PANE).name(" ").toItemStack(),
                onConfirm,
                () -> reopen(viewer)
        );
    }
}
