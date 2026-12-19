package me.rexsystems.rexClans.logic;

import me.rexsystems.rexClans.model.UpgradeType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiscLogicTest {

    @Test
    void moneyParsesAndFormats() {
        assertEquals(1500D, Money.parse("1.5k"));
        assertEquals(2_000_000D, Money.parse("2m"));
        assertEquals(1000D, Money.parse("1,000"));
        assertEquals(-1D, Money.parse("-5"));
        assertEquals(-1D, Money.parse("abc"));
        assertEquals(-1D, Money.parse("NaN"));
        assertEquals("1,234.5", Money.format(1234.5D, false).replace(".50", ".5"));
        assertEquals("1.23k", Money.format(1234D, true));
        assertEquals("950", Money.format(950D, true));
        assertEquals("12.5M", Money.format(12_500_000D, true));
    }

    @Test
    void timeFormats() {
        assertEquals("1h 2m 5s", TimeFormat.seconds(3725));
        assertEquals("0s", TimeFormat.seconds(0));
        assertEquals("4:07", TimeFormat.clock(247));
        assertEquals("1:02:03", TimeFormat.clock(3723));
    }

    @Test
    void killTrackerLimitsFarming() {
        KillTracker tracker = new KillTracker(60_000L);
        UUID killer = UUID.randomUUID();
        UUID victim = UUID.randomUUID();
        assertTrue(tracker.reward(killer, victim, 0L));
        assertFalse(tracker.reward(killer, victim, 30_000L));
        assertTrue(tracker.reward(killer, UUID.randomUUID(), 30_000L));
        assertTrue(tracker.reward(killer, victim, 60_000L));
        assertFalse(tracker.reward(killer, killer, 0L));
        tracker.purge(1_000_000L);
        assertEquals(0, tracker.size());
    }

    @Test
    void requestsExpire() {
        ExpiringRequests requests = new ExpiringRequests();
        UUID clan = UUID.randomUUID();
        UUID player = UUID.randomUUID();
        requests.add(clan, player, 0L, 5_000L);
        assertTrue(requests.has(clan, player, 4_000L));
        assertEquals(List.of(clan), requests.to(player, 4_000L));
        assertFalse(requests.has(clan, player, 5_000L));
        requests.add(clan, player, 0L, 5_000L);
        assertTrue(requests.consume(clan, player, 1_000L));
        assertFalse(requests.consume(clan, player, 1_000L));
        requests.add(clan, player, 0L, 5_000L);
        requests.forget(clan);
        assertEquals(0, requests.size());
    }

    @Test
    void upgradesHaveTiers() {
        UpgradeTable table = new UpgradeTable(Map.of(UpgradeType.MEMBERS, List.of(
                new UpgradeTier(10, 0, 1), new UpgradeTier(15, 5000, 2), new UpgradeTier(20, 20000, 5))));
        assertEquals(2, table.maxTier(UpgradeType.MEMBERS));
        assertEquals(15D, table.value(UpgradeType.MEMBERS, 1));
        assertEquals(20D, table.value(UpgradeType.MEMBERS, 99));
        assertEquals(5000D, table.next(UpgradeType.MEMBERS, 0).cost());
        assertNull(table.next(UpgradeType.MEMBERS, 2));
        assertEquals(1D, table.value(UpgradeType.HOMES, 0));
        assertEquals(0, table.maxTier(UpgradeType.HOMES));
    }

    @Test
    void leaderboardSortsByMetric() {
        ClanSnapshot rich = new ClanSnapshot(UUID.randomUUID(), "Rich", "R", 2, 0, 1, 5, 1_000_000, 3, 0, 0);
        ClanSnapshot killers = new ClanSnapshot(UUID.randomUUID(), "Killers", "K", 5, 0, 100, 10, 0, 8, 4, 1);
        ScoreFormula formula = new ScoreFormula(10, 1, 0, 25, 1, 2);
        Leaderboard board = new Leaderboard(List.of(rich, killers), formula);
        assertEquals("Rich", board.at(TopMetric.BANK, 1).clan().name());
        assertEquals("Killers", board.at(TopMetric.KILLS, 1).clan().name());
        assertEquals(2, board.position(TopMetric.KILLS, rich.id()));
        assertEquals(10D, board.at(TopMetric.KDR, 1).value());
        assertNull(board.at(TopMetric.SCORE, 3));
        assertEquals(0, board.position(TopMetric.SCORE, UUID.randomUUID()));
        // rich: 20 + 1 + 0 + 1000 + 6 = 1027, killers: 50 + 100 + 100 + 0 + 16 = 266
        assertEquals(1027D, formula.score(rich));
        assertEquals("Rich", board.at(TopMetric.SCORE, 1).clan().name());
    }
}
