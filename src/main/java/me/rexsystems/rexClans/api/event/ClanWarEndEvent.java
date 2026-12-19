package me.rexsystems.rexClans.api.event;

import me.rexsystems.rexClans.model.Clan;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Fired after a war ends. The winner is null for a draw or a cancelled war. */
public final class ClanWarEndEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clan challenger;
    private final Clan defender;
    private final Clan winner;
    private final boolean draw;
    private final boolean cancelled;
    private final int challengerScore;
    private final int defenderScore;

    public ClanWarEndEvent(Clan challenger, Clan defender, Clan winner, boolean draw, boolean cancelled,
                           int challengerScore, int defenderScore) {
        this.challenger = challenger;
        this.defender = defender;
        this.winner = winner;
        this.draw = draw;
        this.cancelled = cancelled;
        this.challengerScore = challengerScore;
        this.defenderScore = defenderScore;
    }

    public @Nullable Clan getChallenger() {
        return challenger;
    }

    public @Nullable Clan getDefender() {
        return defender;
    }

    public @Nullable Clan getWinner() {
        return winner;
    }

    public boolean isDraw() {
        return draw;
    }

    public boolean isWarCancelled() {
        return cancelled;
    }

    public int getChallengerScore() {
        return challengerScore;
    }

    public int getDefenderScore() {
        return defenderScore;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
