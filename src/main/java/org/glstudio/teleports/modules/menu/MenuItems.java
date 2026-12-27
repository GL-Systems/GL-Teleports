package org.glstudio.teleports.modules.menu;

import org.bukkit.command.CommandSender;
import org.glstudio.nexus.modules.menu.placeholder.Placeholders;
import org.glstudio.nexus.utils.CC;
import org.glstudio.teleports.GTeleports;

import java.util.ArrayList;
import java.util.List;

/**
 * Fills the placeholders of menu texts and translates their colours.
 */
public final class MenuItems {

    private MenuItems() {
    }

    /**
     * Builds the text of a chat prompt, with its MiniMessage tags kept as they are.
     *
     * @param plugin       the owning plugin
     * @param viewer       who reads it, in their language
     * @param languageKey  the key in the language files
     * @param placeholders token and value pairs
     * @return the text, empty when the key is missing
     */
    public static String prompt(GTeleports plugin, CommandSender viewer, String languageKey, Object... placeholders) {
        String line = plugin.getMessages().raw(viewer, languageKey, null);
        // The prompt is put into the MiniMessage line player-warp.input.prompt; turning its colours
        // into section codes, as apply does, would break tags such as <#9ECBFF>.
        return line == null ? "" : Placeholders.apply(line, placeholders);
    }

    /**
     * Fills a line.
     *
     * @param line         the line
     * @param placeholders token and value pairs
     * @return the line, empty when there is none
     */
    public static String apply(String line, Object... placeholders) {
        return line == null ? "" : CC.t(Placeholders.apply(line, placeholders));
    }

    /**
     * Fills several lines.
     *
     * @param lines        the lines
     * @param placeholders token and value pairs
     * @return the lines
     */
    public static List<String> apply(List<String> lines, Object... placeholders) {
        List<String> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(apply(line, placeholders));
        }
        return result;
    }
}
