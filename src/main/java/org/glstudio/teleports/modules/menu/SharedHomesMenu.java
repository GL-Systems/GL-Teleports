package org.glstudio.teleports.modules.menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.glstudio.nexus.concurrent.Futures;
import org.glstudio.nexus.modules.menu.button.Button;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.modules.menu.paginated.PaginatedMenu;
import org.glstudio.nexus.utils.CC;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.model.Home;
import org.glstudio.teleports.modules.model.HomeShare;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The homes other players have shared with the viewer through {@code /homeinvite}. A click travels to
 * one; a share whose home was deleted is left out.
 */
public class SharedHomesMenu extends PaginatedMenu<Button> {
    private record Entry(HomeShare share, Home home) {
    }

    private final GTeleports plugin;

    private volatile List<Entry> entries;

    /**
     * Creates the menu. The shares and their homes load in the background.
     *
     * @param plugin the plugin
     * @param viewer who opens it
     */
    public SharedHomesMenu(GTeleports plugin, Player viewer) {
        super(plugin.getMenuManager(), viewer,
                CC.t(config(plugin, viewer).string("title", "&8Shared Homes")),
                config(plugin, viewer).integer("size", 54));
        setFiller(config(plugin, viewer).filler());
        this.plugin = plugin;
        setAutoRefresh(true);
        load();
    }

    private static MenuConfig config(GTeleports plugin, Player viewer) {
        return new MenuConfig(plugin.getConfigManager().getSharedHomesMenu().of(viewer));
    }

    private void load() {
        Futures.log(plugin.getHomeShareManager().incoming(viewer.getUniqueId()).thenCompose(this::resolve)
                .thenAccept(loaded -> {
                    entries = loaded;
                    Bukkit.getScheduler().runTask(plugin, this::update);
                }), "SharedHomesMenu#load");
    }

    private CompletableFuture<List<Entry>> resolve(List<HomeShare> shares) {
        List<CompletableFuture<Entry>> resolved = new ArrayList<>(shares.size());
        for (HomeShare share : shares) {
            resolved.add(plugin.getHomeManager().getHome(share.owner(), share.home())
                    .thenApply(home -> home == null ? null : new Entry(share, home)));
        }

        return CompletableFuture.allOf(resolved.toArray(new CompletableFuture[0])).thenApply(ignored -> {
            List<Entry> found = new ArrayList<>(resolved.size());
            for (CompletableFuture<Entry> future : resolved) {
                Entry entry = future.join();
                if (entry != null) {
                    found.add(entry);
                }
            }
            found.sort(Comparator.comparing((Entry entry) -> ownerName(entry.share()), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(entry -> entry.home().getName(), String.CASE_INSENSITIVE_ORDER));
            return found;
        });
    }

    @Override
    protected boolean shouldRefresh() {
        return entries == null;
    }

    @Override
    protected List<Integer> getContentSlots() {
        List<Integer> configured = config(plugin, viewer).intList("content-slots");
        return configured.isEmpty() ? super.getContentSlots() : configured;
    }

    // The filler also covers the list slots without an entry, so the background stays whole.
    @Override
    protected Collection<Integer> fillerSkips() {
        return List.of();
    }

    @Override
    protected List<Button> getItems(Player viewer) {
        List<Entry> current = entries;
        if (current == null) {
            return List.of();
        }

        MenuConfig cfg = config(plugin, viewer);
        List<Button> items = new ArrayList<>(current.size());
        for (Entry entry : current) {
            items.add(entryButton(cfg, entry));
        }
        return items;
    }

    @Override
    protected Button toButton(Button item) {
        return item;
    }

    @Override
    protected Button getEmptyButton(Player viewer) {
        return config(plugin, viewer).builder(entries == null ? "items.loading" : "items.empty").build();
    }

    @Override
    protected Map<Integer, Button> getStaticButtons(Player viewer, int currentPage, int maxPage) {
        MenuConfig cfg = config(plugin, viewer);
        Map<Integer, Button> buttons = new HashMap<>(cfg.pageControls(this, "items.previous-page", "items.next-page"));

        cfg.put(buttons, "items.back", () -> new HomesSelectMenu(plugin, viewer).openLater());

        int infoSlot = cfg.slot("items.info");
        if (infoSlot >= 0) {
            Object[] placeholders = {"%count%", entries == null ? "..." : entries.size()};
            ButtonBuilder info = cfg.builder("items.info");
            info.name(MenuItems.apply(cfg.name("items.info", ""), placeholders));
            info.lore(MenuItems.apply(cfg.lore("items.info"), placeholders));
            buttons.put(infoSlot, info.build());
        }

        cfg.putExtras(buttons, "extra");
        return buttons;
    }

    private Button entryButton(MenuConfig cfg, Entry entry) {
        String path = "items.home";
        Home home = entry.home();
        String owner = ownerName(entry.share());

        Object[] placeholders = {
                "%name%", home.getName(),
                "%owner%", owner,
                "%expires%", plugin.getHomeShareManager().describeExpiry(viewer, entry.share()),
                "%world%", home.getWorld() == null ? "?" : home.getWorld(),
                "%server%", home.getServer() == null ? "?" : home.getServer(),
                "%x%", Math.round(home.getX()),
                "%y%", Math.round(home.getY()),
                "%z%", Math.round(home.getZ())
        };

        ButtonBuilder builder = cfg.builder(path);
        builder.material(HomesMenu.iconFor(cfg, home));
        builder.name(MenuItems.apply(cfg.name(path, "&a%name%"), placeholders));
        builder.lore(MenuItems.apply(cfg.lore(path), placeholders));
        builder.onClickSimple(() -> {
            viewer.closeInventory();
            plugin.getHomeManager().teleportToSharedHome(viewer, entry.share().owner(), owner, home.getName());
        });
        return builder.build();
    }

    private static String ownerName(HomeShare share) {
        String name = share.ownerName();
        return name == null || name.isBlank() ? share.owner().toString().substring(0, 8) : name;
    }
}
