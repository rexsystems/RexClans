package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired when a war is accepted. The fighting starts after the preparation time. */
public final class ClanWarStartEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan challenger;
    private final Clan defender;
    private final double wager;

    public ClanWarStartEvent(Clan challenger, Clan defender, double wager) {
        this.challenger = challenger;
        this.defender = defender;
        this.wager = wager;
    }

    public Clan getChallenger() {
        return challenger;
    }

    public Clan getDefender() {
        return defender;
    }

    public double getWager() {
        return wager;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
