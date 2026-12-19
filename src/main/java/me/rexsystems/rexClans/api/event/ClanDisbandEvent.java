package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired just before a clan is removed. */
public final class ClanDisbandEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan clan;
    private final String disbandedBy;

    public ClanDisbandEvent(Clan clan, String disbandedBy) {
        this.clan = clan;
        this.disbandedBy = disbandedBy;
    }

    public Clan getClan() {
        return clan;
    }

    public String getDisbandedBy() {
        return disbandedBy;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
