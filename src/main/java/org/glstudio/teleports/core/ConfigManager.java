package org.glstudio.teleports.core;

import lombok.Getter;
import org.glstudio.nexus.modules.lang.Languages;
import org.glstudio.nexus.modules.lang.LocalizedFile;
import org.glstudio.nexus.utils.ConfigFile;
import org.glstudio.nexus.utils.ConfigSet;
import org.glstudio.teleports.GTeleports;

/**
 * Holds every file of the plugin.
 *
 * <p>The messages ({@code lang/lang_<code>.yml}) and the menus have one copy per language: {@code lang} in
 * {@code config.yml} picks one for everybody, or {@code player} lets each player read their own. The menus sit
 * in {@code menus/} with one language and in {@code menus/<code>/} with {@code lang: player}.
 */
@Getter
public class ConfigManager extends ConfigSet {
    private final ConfigFile mainConfig, databaseConfig;
    private final Languages languages;
    private final LocalizedFile languageConfig;

    private final LocalizedFile homesMenu;
    private final LocalizedFile homesSelectMenu;
    private final LocalizedFile sharedHomesMenu;

    private final ConfigFile playerWarpsConfig;

    private final LocalizedFile playerWarpsMainMenu;
    private final LocalizedFile playerWarpsListMenu;
    private final LocalizedFile playerWarpsInfoMenu;
    private final LocalizedFile playerWarpsConfirmMenu;
    private final LocalizedFile playerWarpsManageMenu;
    private final LocalizedFile playerWarpsCategoriesMenu;
    private final LocalizedFile playerWarpsRatingMenu;
    private final LocalizedFile playerWarpsWhitelistMenu;
    private final LocalizedFile playerWarpsBansMenu;
    private final LocalizedFile playerWarpsManagersMenu;
    private final LocalizedFile playerWarpsTransferMenu;
    private final LocalizedFile playerWarpsAdminMenu;

    /**
     * Creates the manager.
     */
    public ConfigManager(GTeleports plugin) {
        this.mainConfig = track(new ConfigFile(plugin, "config.yml"));
        this.languages = track(Languages.of(plugin, mainConfig));
        this.languageConfig = track(LocalizedFile.messages(plugin, languages));
        this.databaseConfig = track(new ConfigFile(plugin, "database.yml"));

        this.homesMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "teleports-homes.yml"));
        this.homesSelectMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "teleports-homes-select.yml"));
        this.sharedHomesMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "teleports-homes-shared.yml"));

        this.playerWarpsConfig = track(new ConfigFile(plugin, "player-warps.yml"));

        this.playerWarpsMainMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-main.yml"));
        this.playerWarpsListMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-list.yml"));
        this.playerWarpsInfoMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-info.yml"));
        this.playerWarpsConfirmMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-confirm.yml"));
        this.playerWarpsManageMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-manage.yml"));
        this.playerWarpsCategoriesMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-categories.yml"));
        this.playerWarpsRatingMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-rating.yml"));
        this.playerWarpsWhitelistMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-whitelist.yml"));
        this.playerWarpsBansMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-bans.yml"));
        this.playerWarpsManagersMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-managers.yml"));
        this.playerWarpsTransferMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-transfer.yml"));
        this.playerWarpsAdminMenu = track(LocalizedFile.inFolder(plugin, languages, "menus", "player-warps-admin.yml"));
    }
}
