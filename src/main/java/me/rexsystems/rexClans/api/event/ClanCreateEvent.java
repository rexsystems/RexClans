package me.rexsystems.rexClans.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired before a clan is created. Cancel it to stop the creation. */
public final class ClanCreateEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String name;
    private final String tag;
    private boolean cancelled;

    public ClanCreateEvent(Player player, String name, String tag) {
        this.player = player;
        this.name = name;
        this.tag = tag;
    }

    public Player getPlayer() {
        return player;
    }

    public String getName() {
        return name;
    }

    /** Raw tag, may hold MiniMessage colors. */
    public String getTag() {
        return tag;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
