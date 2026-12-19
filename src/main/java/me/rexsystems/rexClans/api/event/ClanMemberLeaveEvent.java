package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Fired when a member leaves or is removed from a clan. */
public final class ClanMemberLeaveEvent extends Event {

    public enum Reason {
        LEFT,
        KICKED,
        ADMIN
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan clan;
    private final UUID player;
    private final String name;
    private final Reason reason;

    public ClanMemberLeaveEvent(Clan clan, UUID player, String name, Reason reason) {
        this.clan = clan;
        this.player = player;
        this.name = name;
        this.reason = reason;
    }

    public Clan getClan() {
        return clan;
    }

    public UUID getPlayerId() {
        return player;
    }

    public String getPlayerName() {
        return name;
    }

    public Reason getReason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
