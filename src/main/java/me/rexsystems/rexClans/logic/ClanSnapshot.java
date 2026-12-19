package me.rexsystems.rexClans.logic;

import java.util.UUID;

/** The numbers a leaderboard needs, copied out of a clan so sorting needs no locks. */
public record ClanSnapshot(UUID id, String name, String tag, int level, long xp, int kills, int deaths,
                           double bank, int members, int warWins, int warLosses) {

    public double kdr() {
        return deaths == 0 ? kills : (double) kills / deaths;
    }
}
