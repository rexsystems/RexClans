package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired after a clan reaches a higher level. */
public final class ClanLevelUpEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan clan;
    private final int oldLevel;
    private final int newLevel;

    public ClanLevelUpEvent(Clan clan, int oldLevel, int newLevel) {
        this.clan = clan;
        this.oldLevel = oldLevel;
        this.newLevel = newLevel;
    }

    public Clan getClan() {
        return clan;
    }

    public int getOldLevel() {
        return oldLevel;
    }

    public int getNewLevel() {
        return newLevel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
