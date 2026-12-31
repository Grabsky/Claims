/*
 * Claims (https://github.com/Grabsky/Claims)
 *
 * Copyright (C) 2024  Grabsky <michal.czopek.foss@proton.me>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License v3 as published by
 * the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License v3 for more details.
 */
package cloud.grabsky.claims.panel.templates;

import cloud.grabsky.bedrock.components.Message;
import cloud.grabsky.bedrock.helpers.ItemBuilder;
import cloud.grabsky.claims.claims.Claim;
import cloud.grabsky.claims.configuration.PluginConfig;
import cloud.grabsky.claims.configuration.PluginItems;
import cloud.grabsky.claims.configuration.PluginLocale;
import cloud.grabsky.claims.panel.ClaimPanel;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static cloud.grabsky.bedrock.helpers.Conditions.requirePresent;
import static net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText;

public enum BrowseCategories implements Consumer<ClaimPanel> {
    /* SINGLETON */ INSTANCE;

    private static final String PERMISSION_BYPASS_UPGRADE_COST = "claims.bypass.ignore_upgrade_cost";

    @Override
    public void accept(final ClaimPanel cPanel) {
        // Returning in case there is no Claim object associated with this ClaimPanel.
        if (cPanel.getClaim() == null) {
            cPanel.close();
            return;
        }
        // Changing (client-side) title of the inventory to render custom resource-pack texture on top of it.
        cPanel.updateTitle(PluginConfig.INTERFACE_TITLES_BROWSE_CATEGORIES);
        // "Rendering" the inventory contents.
        this.render(cPanel.getClaim(), cPanel);
    }

    private void render(final Claim claim, final ClaimPanel cPanel) {
        cPanel.clear();
        // ...
        final Player viewer = cPanel.getViewer();
        // Setting menu items
        cPanel.setItem(11, PluginItems.INTERFACE_CATEGORIES_BROWSE_TELEPORTS, (event) -> cPanel.applyClaimTemplate(new BrowseWaypoints(), true));
        cPanel.setItem(13, new ItemBuilder(PluginItems.INTERFACE_CATEGORIES_BROWSE_MEMBERS).setSkullTexture(viewer).build(), (event) -> cPanel.applyClaimTemplate(BrowseMembers.INSTANCE, true));
        // Button: FLAGS
        cPanel.setItem(15, PluginItems.INTERFACE_CATEGORIES_BROWSE_FLAGS, event -> cPanel.applyClaimTemplate(BrowseFlags.INSTANCE, true));
        // Button: SET HOME
        cPanel.setItem(30, PluginItems.INTERFACE_FUNCTIONAL_ICON_SET_HOME, (event) -> {
            cPanel.close();
            // Getting player's location.
            final Location location = viewer.getLocation();
            // Setting home and sending a message dependent on result.
            Message.of(cPanel.getClaim().setHome(location) == true ? PluginLocale.UI_SET_HOME_SUCCESS : PluginLocale.UI_SET_HOME_FAILURE).send(viewer);
        });
        // Button: UPGRADE
        final Claim.Type type = claim.getType();
        // Getting the upgrade button and cost before rendering the slot.
        final ItemStack upgradeButton = type.getUpgradeButton().clone();
        final @Nullable ItemStack[] upgradeCost =
                (type.isUpgradeable() == true && viewer.hasPermission(PERMISSION_BYPASS_UPGRADE_COST) == false)
                        ? type.getUpgradeCost() : null;
        setUpgradeStatus(upgradeButton, viewer, type, upgradeCost);
        // ...
        cPanel.setItem(32, upgradeButton, (event) -> {
            // Returning if claim is already on the max level.
            if (type.isUpgradeable() == false) {
                // Closing the inventory.
                cPanel.close();
                // Sending error message to the viewer.
                Message.of(PluginLocale.UI_UPGRADE_FAILURE_NOT_UPGRADEABLE).send(viewer);
            }
            // Otherwise, checking if player has items required to upgrade the claim.
            else if (viewer.hasPermission(PERMISSION_BYPASS_UPGRADE_COST) == true || hasUpgradeCost(viewer, upgradeCost) == true) {
                // Trying to upgrade the claim.
                if (cPanel.getManager().upgradeClaim(claim) == true) {
                    // Removing the upgrade cost after a successful upgrade unless the player has bypass permission.
                    if (viewer.hasPermission(PERMISSION_BYPASS_UPGRADE_COST) == false && upgradeCost != null)
                        viewer.getInventory().removeItem(Arrays.stream(upgradeCost).map(ItemStack::clone).toArray(ItemStack[]::new));
                    // Playing the upgrade sound if configured.
                    if (PluginConfig.CLAIMS_SETTINGS_UI_UPGRADE_SOUND != null)
                        viewer.playSound(PluginConfig.CLAIMS_SETTINGS_UI_UPGRADE_SOUND);
                    // Sending success message to the viewer.
                    Message.of(PluginLocale.UI_UPGRADE_SUCCESS)
                            .placeholder("size", claim.getType().getRadius() * 2 + 1)
                            .send(viewer);
                    // Refreshing the view.
                    this.render(claim, cPanel);
                } else {
                    // Closing the inventory.
                    cPanel.close();
                    // Sending error message to the viewer.
                    Message.of(PluginLocale.UI_UPGRADE_FAILURE_UNAVAILABLE_BLOCK).send(viewer);
                }
            }
        });

        // ...
        cPanel.setItem(49, PluginItems.INTERFACE_NAVIGATION_RETURN, (event) -> viewer.closeInventory());
    }

    private static void setUpgradeStatus(final @NotNull ItemStack item, final @NotNull Player player, final @NotNull Claim.Type type, final @Nullable ItemStack[] upgradeCost) {
        final Component statusComponent = (type.isUpgradeable() == true)
                ? (player.hasPermission(PERMISSION_BYPASS_UPGRADE_COST) == true || hasUpgradeCost(player, upgradeCost) == true)
                        ? PluginLocale.UPGRADE_ICON_UPGRADE_READY
                        : PluginLocale.UPGRADE_ICON_UPGRADE_MISSING_ITEMS
                : PluginLocale.UPGRADE_ICON_UPGRADE_NOT_UPGRADEABLE;
        // ...
        item.editMeta(meta -> {
            final List<Component> newLore = requirePresent(item.lore(), new ArrayList<Component>()).stream().map(line -> {
                if (plainText().serialize(line).equals("[UPGRADE_STATUS]") == false)
                    return line;
                // ...
                return statusComponent.decoration(TextDecoration.ITALIC, false);
            }).toList();
            // ...
            meta.lore(newLore);
        });
    }

    private static boolean hasUpgradeCost(final @NotNull Player player, final @Nullable ItemStack[] upgradeCost) {
        // Returning false if the upgrade cost is empty or not set.
        if (upgradeCost == null || upgradeCost.length == 0)
            return false;
        final ItemStack[] contents = player.getInventory().getStorageContents();
        final int[] available = new int[contents.length];
        for (int slot = 0; slot < contents.length; slot++) {
            if (contents[slot] != null)
                available[slot] = contents[slot].getAmount();
        }
        // Counting each stack only once across all matching cost entries.
        for (final ItemStack cost : upgradeCost) {
            int remaining = cost.getAmount();
            for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
                if (available[slot] > 0 && contents[slot].isSimilar(cost) == true) {
                    final int used = Math.min(available[slot], remaining);
                    available[slot] -= used;
                    remaining -= used;
                }
            }
            if (remaining > 0)
                return false;
        }
        return true;
    }

}
