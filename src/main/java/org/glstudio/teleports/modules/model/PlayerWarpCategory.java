package org.glstudio.teleports.modules.model;

/**
 * A category of player warps, from the {@code categories} section of {@code player-warps.yml}.
 *
 * @param customModelData the model the icon is drawn with in menus, or {@code 0} for none
 */
public record PlayerWarpCategory(String id, String displayName, String icon, int slot, String description,
                                 int customModelData) {
}
