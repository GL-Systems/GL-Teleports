package org.glstudio.teleports.modules.menu;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.modules.menu.paginated.PaginatedMenu;
import org.glstudio.nexus.utils.CC;
import org.glstudio.nexus.utils.DateFormats;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.manager.HomeManager;
import org.glstudio.teleports.modules.model.Home;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu with a player's homes. When home sharing is on it is reached from {@link HomesSelectMenu}, and its
 * back button returns there.
 */
public class HomesMenu extends PaginatedMenu<Button> {
    private final GTeleports plugin;
    private final DateTimeFormatter dateFormat;

    private volatile List<Home> homes;
    private volatile boolean loading = true;

    /**
     * Creates the menu.
     */
    public HomesMenu(GTeleports plugin, Player viewer) {
        super(plugin.getMenuManager(), viewer,
                CC.t(new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).string("title", "&8Your Homes")),
                new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).integer("size", 54));
        setFiller(new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).filler());
        this.plugin = plugin;
        this.dateFormat = DateFormats.of(new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).string("date-format", "dd/MM/yyyy"),
                "dd/MM/yyyy", ZoneId.systemDefault(), LoggerUtils::logWarn);
        setAutoRefresh(true);
        load();
    }

    private void load() {
        Futures.log(plugin.getHomeManager().getHomes(viewer.getUniqueId()).thenAccept(loaded -> {
            homes = loaded;
            loading = false;

            Bukkit.getScheduler().runTask(plugin, this::update);
        }), "HomesMenu#load");
    }

    @Override
    protected boolean shouldRefresh() {
        return loading;
    }

    @Override
    protected List<Integer> getContentSlots() {
        List<Integer> configured = new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).intList("content-slots");
        if (!configured.isEmpty()) {
            return configured;
        }

        List<Integer> fallback = new ArrayList<>();
        for (int slot = 0; slot < Math.max(0, getSize() - 9); slot++) {
            fallback.add(slot);
        }
        return fallback;
    }

    // The filler also covers the list slots without a home, so the background stays whole.
    @Override
    protected Collection<Integer> fillerSkips() {
        return List.of();
    }

    @Override
    protected List<Button> getItems(Player viewer) {
        List<Home> current = homes;
        if (current == null) {
            return List.of();
        }

        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer));
        List<Button> items = new ArrayList<>(current.size());

        for (Home home : current) {
            items.add(buildHomeButton(cfg, home));
        }

        return items;
    }

    @Override
    protected Button toButton(Button item) {
        return item;
    }

    @Override
    protected Button getEmptyButton(Player viewer) {
        return new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer)).builder(loading ? "items.loading" : "items.empty").build();
    }

    @Override
    protected Map<Integer, Button> getStaticButtons(Player viewer, int currentPage, int maxPage) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer));
        Map<Integer, Button> buttons = new HashMap<>();

        cfg.put(buttons, "items.close", viewer::closeInventory);

        int infoSlot = cfg.slot("items.info");
        if (infoSlot >= 0) {
            int used = homes == null ? 0 : homes.size();
            int limit = plugin.getHomeManager().getHomeLimit(viewer);
            String limitText = limit == HomeManager.UNLIMITED
                    ? plugin.getMessages().raw(viewer, "placeholders.unlimited", "") : String.valueOf(limit);

            ButtonBuilder info = cfg.builder("items.info");
            info.name(MenuItems.apply(cfg.name("items.info", "&eHomes"),
                    "%used%", used, "%limit%", limitText));
            info.lore(MenuItems.apply(cfg.lore("items.info"),
                    "%used%", used, "%limit%", limitText));
            buttons.put(infoSlot, info.build());
        }

        int previousSlot = cfg.slot("items.previous-page");
        if (previousSlot >= 0 && currentPage > 0) {
            buttons.put(previousSlot,
                    cfg.builder("items.previous-page").onClickSimple(this::previousPage).build());
        }

        int nextSlot = cfg.slot("items.next-page");
        if (nextSlot >= 0 && currentPage < maxPage) {
            buttons.put(nextSlot,
                    cfg.builder("items.next-page").onClickSimple(this::nextPage).build());
        }

        // Added last and only to a free slot: a file written before this button existed falls back to the
        // jar's slot, which may already hold one of its own buttons.
        int backSlot = cfg.slot("items.back");
        if (backSlot >= 0 && plugin.getHomeShareManager().isEnabled()) {
            buttons.putIfAbsent(backSlot, cfg.builder("items.back")
                    .onClickSimple(() -> new HomesSelectMenu(plugin, viewer).openLater()).build());
        }

        cfg.putExtras(buttons, "extra");
        return buttons;
    }

    private Button buildHomeButton(MenuConfig cfg, Home home) {
        String path = "items.home";

        Object[] placeholders = {
                "%name%", home.getName(),
                "%world%", home.getWorld() == null ? "?" : home.getWorld(),
                "%server%", home.getServer() == null ? "?" : home.getServer(),
                "%x%", Math.round(home.getX()),
                "%y%", Math.round(home.getY()),
                "%z%", Math.round(home.getZ()),
                "%date%", DateFormats.format(dateFormat, home.getCreatedAt())
        };

        ButtonBuilder builder = cfg.builder(path);
        builder.material(iconFor(cfg, home));
        builder.name(MenuItems.apply(cfg.name(path, "&a%name%"), placeholders));
        builder.lore(MenuItems.apply(cfg.lore(path), placeholders));

        builder.onClick(event -> {
            if (event.getClick() == ClickType.RIGHT) {
                confirmDelete(home);
                return;
            }

            viewer.closeInventory();
            plugin.getHomeManager().teleportToHome(viewer, home.getName());
        });

        return builder.build();
    }

    /**
     * Returns the icon of a home: the one of its world in {@code world-icons}, or {@code items.home.material}.
     *
     * @param cfg  the menu file
     * @param home the home
     * @return the material
     */
    static Material iconFor(MenuConfig cfg, Home home) {
        String world = home.getWorld() == null ? "" : home.getWorld().toLowerCase(java.util.Locale.ROOT);
        String override = cfg.file().getString("world-icons." + world, null);

        if (override != null) {
            return ButtonBuilder.parseMaterial(override, Material.GRASS_BLOCK, "world-icons." + world);
        }

        return ButtonBuilder.parseMaterial(
                cfg.string("items.home.material", "GRASS_BLOCK"),
                Material.GRASS_BLOCK, "items.home.material");
    }

    private void confirmDelete(Home home) {
        MenuConfig cfg = new MenuConfig(plugin.getConfigManager().getHomesMenu().of(viewer));

        Confirms.open(plugin, viewer, cfg, "confirm", iconFor(cfg, home), new Object[]{"%name%", home.getName()},
                () -> {
                    plugin.getHomeManager().deleteHome(viewer, home.getName())
                            .thenRun(() -> Bukkit.getScheduler().runTask(plugin,
                                    () -> new HomesMenu(plugin, viewer).open()));
                },
                () -> new HomesMenu(plugin, viewer).open());
    }
}
