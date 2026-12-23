package org.glstudio.teleports.modules.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.glstudio.nexus.modules.menu.button.ButtonBuilder;
import org.glstudio.nexus.modules.menu.config.MenuConfig;
import org.glstudio.nexus.modules.menu.extra.ConfirmMenu;
import org.glstudio.teleports.GTeleports;
import org.jetbrains.annotations.Nullable;

/**
 * Opens the confirmations whose layout and texts live in a section of a menu file.
 */
public final class Confirms {

    private Confirms() {
    }

    /**
     * Opens the confirmation of {@code section} in {@code config}, or of the whole file when it is
     * {@code ""}. Closing it counts as cancelling.
     *
     * @param plugin          the plugin
     * @param viewer          who confirms
     * @param config          the menu file
     * @param section         the section, or {@code ""} for a file that is a confirmation
     * @param displayMaterial the material of the display item, such as the warp's icon, or {@code null}
     *                        for the one of the file
     * @param pairs           the placeholders of the texts
     * @param onConfirm       run on confirm
     * @param onCancel        run on cancel or close
     */
    public static void open(GTeleports plugin, Player viewer, MenuConfig config, String section,
                            @Nullable Material displayMaterial, Object[] pairs, Runnable onConfirm, Runnable onCancel) {
        ConfirmMenu.Builder builder = ConfirmMenu.fromConfig(plugin.getMenuManager(), viewer, config, section, pairs)
                .onConfirm(onConfirm)
                .onCancel(onCancel);
        String display = (section.isEmpty() ? "" : section + ".") + "items.display";
        if (config.has(display) && displayMaterial != null) {
            ButtonBuilder item = config.builder(display, pairs);
            item.material(displayMaterial);
            builder.display(item.toItemStack());
        }
        builder.open();
    }
}
