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
package cloud.grabsky.claims.event;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

import org.jetbrains.annotations.NotNull;

/**
 * Called after player has been successfully teleported to a random location.
 */
public final class RandomTeleportEvent extends PlayerEvent {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Location from;
    private final Location to;

    public RandomTeleportEvent(final @NotNull Player player, final @NotNull Location from, final @NotNull Location to) {
        super(player);
        this.from = from.clone();
        this.to = to.clone();
    }

    /**
     * Returns copy of the {@link Location} player was teleported from.
     */
    public @NotNull Location getFrom() {
        return from.clone();
    }

    /**
     * Returns copy of the {@link Location} player was teleported to.
     */
    public @NotNull Location getTo() {
        return to.clone();
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

}
