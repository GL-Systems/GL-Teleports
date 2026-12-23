package org.glstudio.teleports.modules.command.home;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.glstudio.nexus.modules.command.Command;
import org.glstudio.nexus.modules.command.CommandManager;
import org.glstudio.teleports.GTeleports;
import org.glstudio.teleports.modules.menu.HomesMenu;
import org.glstudio.teleports.modules.menu.HomesSelectMenu;

import java.util.List;

/**
 * The {@code /homes} command.
 */
public class HomesCommand extends Command {
    private final GTeleports plugin;

    /**
     * Creates the command.
     */
    public HomesCommand(CommandManager manager, String name, String permission, GTeleports plugin) {
        super(manager, name, permission);
        this.plugin = plugin;
    }

    @Override
    public List<String> aliases() {
        return List.of("homemenu");
    }

    @Override
    public List<String> usage() {
        return List.of(plugin.getMessages().raw("usage.homes"));
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessages().send(sender, "errors.player-only");
            return;
        }

        if (!plugin.getSettings().getBoolean("menus.enabled", true)) {
            plugin.getServer().dispatchCommand(player, "listhomes");
            return;
        }

        // Without sharing there is nothing to choose between, so the player's own homes open directly.
        if (plugin.getHomeShareManager().isEnabled()) {
            new HomesSelectMenu(plugin, player).open();
        } else {
            new HomesMenu(plugin, player).open();
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}
