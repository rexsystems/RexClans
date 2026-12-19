package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired before a player joins a clan. Cancel it to keep them out. */
public final class ClanMemberJoinEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan clan;
    private final Player player;
    private boolean cancelled;

    public ClanMemberJoinEvent(Clan clan, Player player) {
        this.clan = clan;
        this.player = player;
    }

    public Clan getClan() {
        return clan;
    }

    public Player getPlayer() {
        return player;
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
