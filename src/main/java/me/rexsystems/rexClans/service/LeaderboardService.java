package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.ClanSnapshot;
import me.rexsystems.rexClans.logic.Leaderboard;
import me.rexsystems.rexClans.model.Clan;

import java.util.ArrayList;
import java.util.List;

/** Rebuilds the leaderboards on a timer so placeholders and menus never sort on demand. */
public final class LeaderboardService {

    private final RexClans plugin;
    private volatile Leaderboard current = Leaderboard.empty();

    public LeaderboardService(RexClans plugin) {
        this.plugin = plugin;
    }

    public Leaderboard current() {
        return current;
    }

    public void rebuild() {
        List<ClanSnapshot> snapshots = new ArrayList<>();
        for (Clan clan : plugin.clans().all()) {
            snapshots.add(snapshot(clan));
        }
        current = new Leaderboard(snapshots, plugin.settings().score);
    }

    public ClanSnapshot snapshot(Clan clan) {
        return new ClanSnapshot(clan.id(), clan.name(), clan.tag(), plugin.clans().level(clan), clan.xp(),
                clan.kills(), clan.deaths(), clan.bank(), clan.size(), clan.warWins(), clan.warLosses());
    }
}
