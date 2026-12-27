package org.glstudio.teleports.modules.menu.playerwarp;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.modules.menu.Menu;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.utils.CC;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.menu.MenuItems;
import org.glstudio.teleports.modules.model.PlayerWarp;
import org.glstudio.teleports.modules.model.PlayerWarpCategory;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Doubles as the "browse by category" screen and, when {@code assignTarget} is set, the
 * "choose a category for this warp" screen opened from {@link PlayerWarpManageMenu}.
 */
public class PlayerWarpCategoryMenu extends Menu {
    private final GTeleports plugin;
    private final PlayerWarp assignTarget;

    /**
     * Creates the menu.
     */
    public PlayerWarpCategoryMenu(GTeleports plugin, Player viewer, PlayerWarp assignTarget) {
        super(plugin.getMenuManager(), viewer,
                CC.t(new MenuConfig(plugin.getConfigManager().getPlayerWarpsCategoriesMenu().of(viewer)).string("title." + (assignTarget == null ? "browse" : "assign"), "&8Categories")),
                new MenuConfig(plugin.getConfigManager().getPlayerWarpsCategoriesMenu().of(viewer)).integer("size", 27));
        setFiller(new MenuConfig(plugin.getConfigManager().getPlayerWarpsCategoriesMenu().of(viewer)).filler());
        this.plugin = plugin;
        this.assignTarget = assignTarget;
    }

    @Override
    protected void render() {
        clear();
        for (Map.Entry<Integer, Button> entry : getButtons(viewer).entrySet()) {
            place(entry.getKey(), entry.getValue());
        }
    }

    private Map<Integer, Button> getButtons(Player viewer) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getPlayerWarpsCategoriesMenu().of(viewer));
        Map<Integer, Button> buttons = new HashMap<>();

        List<Integer> slots = cfg.intList("content-slots");
        List<PlayerWarpCategory> categories = plugin.getPlayerWarpCategoryRegistry().all();

        if (assignTarget != null) {
            int noneSlot = cfg.slot("items.none");
            if (noneSlot >= 0) {
                buttons.put(noneSlot, cfg.builder("items.none")
                        .onClickSimple(() -> assign(viewer, null))
                        .build());
            }
        }

        int index = 0;
        for (PlayerWarpCategory category : categories) {
            if (index >= slots.size()) {
                break;
            }

            int slot = slots.get(index++);
            // %plain_name% and %upper_name% drop the display name's colours, so the menu file can style the name.
            String plainName = CC.strip(category.displayName());
            Object[] placeholders = {"%name%", category.displayName(), "%plain_name%", plainName,
                    "%upper_name%", plainName.toUpperCase(Locale.ROOT), "%description%", category.description()};

            Material material = ButtonBuilder.parseMaterial(category.icon(), Material.PAPER,
                    "player-warps.yml categories." + category.id());

            ButtonBuilder builder = cfg.builder("items.category").material(material);
            if (category.customModelData() > 0) {
                builder.customModelData(category.customModelData());
            }
            builder.name(MenuItems.apply(cfg.name("items.category", "%name%"), placeholders));
            builder.lore(MenuItems.apply(cfg.lore("items.category"), placeholders));

            builder.onClickSimple(assignTarget == null
                    ? () -> new PlayerWarpListMenu(plugin, viewer, PlayerWarpListMenu.Mode.CATEGORY,
                            category.id()).open()
                    : () -> assign(viewer, category.id()));

            buttons.put(slot, builder.build());
        }

        cfg.put(buttons, "items.back", () -> {
            if (assignTarget != null) {
                new PlayerWarpManageMenu(plugin, viewer, assignTarget).open();
            } else {
                new PlayerWarpMainMenu(plugin, viewer).open();
            }
        });
        cfg.put(buttons, "items.close", viewer::closeInventory);

        cfg.putExtras(buttons, "extra");

        return buttons;
    }

    private void assign(Player viewer, String categoryId) {
        Futures.log(plugin.getPlayerWarpManager().setCategory(viewer, assignTarget.getName(), categoryId)
                .thenCompose(ignored -> plugin.getPlayerWarpManager().getWarp(assignTarget.getId()))
                .thenAccept(fresh -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    new PlayerWarpManageMenu(plugin, viewer, fresh == null ? assignTarget : fresh).open();
                })), "PlayerWarpCategoryMenu#assign");
    }
}
