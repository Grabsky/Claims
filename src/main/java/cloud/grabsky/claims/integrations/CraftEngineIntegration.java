/*
 * Claims (https://github.com/Grabsky/Claims)
 *
 * Copyright (C) 2026  Grabsky <michal.czopek.foss@proton.me>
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
package cloud.grabsky.claims.integrations;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.atomic.AtomicBoolean;

import org.jetbrains.annotations.NotNull;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CraftEngineIntegration {

    private static final long READY_TIMEOUT_TICKS = 100L;

    /**
     * Runs {@code callback} once CraftEngine is fully loaded or {@code onTimeout} if that does not happen in time.
     */
    public static void whenReady(final @NotNull Plugin plugin, final @NotNull Runnable callback, final @NotNull Runnable onTimeout) {
        if (BukkitCraftEngine.instance().isFullyLoaded()) {
            callback.run();
            return;
        }
        final AtomicBoolean isReady = new AtomicBoolean(false);
        final Listener listener = new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onCraftEngineReload(final CraftEngineReloadEvent event) {
                isReady.set(true);
                HandlerList.unregisterAll(this);
                Bukkit.getScheduler().runTask(plugin, callback);
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        // Making sure a failed CraftEngine load does not go unnoticed.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (isReady.get() == true)
                return;
            HandlerList.unregisterAll(listener);
            onTimeout.run();
        }, READY_TIMEOUT_TICKS);
    }

    public static boolean isBlockDefined(final @NotNull String id) {
        return isEnabled() && CraftEngineBlocks.byId(Key.of(id)) != null;
    }

    public static boolean isCustomBlock(final @NotNull Block block) {
        return isEnabled() && CraftEngineBlocks.isCustomBlock(block);
    }

    public static void removeCustomBlock(final @NotNull Block block) {
        if (isEnabled())
            CraftEngineBlocks.remove(block);
    }

    public static boolean matchesBlock(final @NotNull Block block, final @NotNull String id) {
        return isEnabled() && matchesBlock(block, Key.of(id));
    }

    public static boolean placeBlock(final @NotNull Location location, final @NotNull String id) {
        if (isEnabled() == false)
            return false;
        final Key key = Key.of(id);
        // Treating a block with the requested ID as already placed.
        return matchesBlock(location.getBlock(), key) || CraftEngineBlocks.place(location, key, false);
    }

    private static boolean matchesBlock(final @NotNull Block block, final @NotNull Key key) {
        final var state = CraftEngineBlocks.getCustomBlockState(block);
        return state != null && state.owner().value().id().equals(key);
    }

    private static boolean isEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("CraftEngine");
    }

}
