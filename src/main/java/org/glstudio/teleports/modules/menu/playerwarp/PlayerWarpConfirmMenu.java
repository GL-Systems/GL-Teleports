package org.glstudio.teleports.modules.menu.playerwarp;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.menu.Confirms;
import org.glstudio.teleports.modules.model.PlayerWarp;
import org.glstudio.teleports.modules.model.PlayerWarpCategory;

/**
 * Asks to confirm paying to enter a warp.
 */
public final class PlayerWarpConfirmMenu {
    private PlayerWarpConfirmMenu() {
    }

    /**
     * Asks a player to confirm paying to enter a warp.
     */
    public static void open(GTeleports plugin, Player viewer, PlayerWarp warp, double cost, Runnable onConfirm) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getPlayerWarpsConfirmMenu().of(viewer));

        PlayerWarpCategory category = plugin.getPlayerWarpCategoryRegistry().get(warp.getCategoryId());
        Object[] placeholders = {
                "%name%", warp.getName(),
                "%owner%", warp.getOwnerName() == null ? "?" : warp.getOwnerName(),
                "%world%", warp.getWorld() == null ? "?" : warp.getWorld(),
                "%category%", category == null ? "-" : category.displayName(),
                "%cost%", plugin.getEconomyManager().formatCost(cost),
                "%balance%", plugin.getEconomyManager().formatCost(
                        plugin.getEconomyManager().getBalance(viewer))
        };

        Material icon = warp.getIcon() == null ? null
                : ButtonBuilder.parseMaterial(warp.getIcon(), Material.GRASS_BLOCK, "player warp confirm");
        Confirms.open(plugin, viewer, cfg, "", icon, placeholders, onConfirm, viewer::closeInventory);
    }
}
