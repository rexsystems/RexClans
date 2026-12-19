package me.rexsystems.rexClans.logic;

/**
 * Clan score for the default leaderboard. Each part is multiplied by its weight from
 * config, so servers can rank by what matters to them (PvP, money, wars or size).
 */
public record ScoreFormula(double level, double kills, double deaths, double warWins, double bankPer1000,
                           double members) {

    public double score(ClanSnapshot clan) {
        double value = clan.level() * level
                + clan.kills() * kills
                - clan.deaths() * deaths
                + clan.warWins() * warWins
                + (clan.bank() / 1000D) * bankPer1000
                + clan.members() * members;
        return Math.round(value * 10D) / 10D;
    }

    public double value(TopMetric metric, ClanSnapshot clan) {
        return switch (metric) {
            case SCORE -> score(clan);
            case LEVEL -> clan.level() + Math.min(0.999D, clan.xp() / 1.0E12D);
            case KILLS -> clan.kills();
            case KDR -> Math.round(clan.kdr() * 100D) / 100D;
            case BANK -> clan.bank();
            case MEMBERS -> clan.members();
            case WARS -> clan.warWins();
        };
    }
}
