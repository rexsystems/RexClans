package me.rexsystems.rexClans.logic;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarTest {

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @Test
    void killsBeforeStartDoNotCount() {
        War war = new War(UUID.randomUUID(), a, b, War.Mode.KILLS, 2, 100, 1000, 0);
        assertFalse(war.addKill(a));
        assertTrue(war.tryStart(100));
        assertTrue(war.addKill(a));
        assertNull(war.check(200));
        war.addKill(a);
        War.Outcome outcome = war.check(200);
        assertNotNull(outcome);
        assertEquals(a, outcome.winner());
        assertEquals(b, outcome.loser());
        assertEquals(War.State.ENDED, war.state());
        assertNull(war.check(300));
    }

    @Test
    void timedWarPicksLeaderOrDraw() {
        War war = new War(UUID.randomUUID(), a, b, War.Mode.TIMED, 1, 0, 500, 0);
        war.tryStart(0);
        war.addKill(b);
        war.addKill(b);
        war.addKill(a);
        assertNull(war.check(100));
        assertEquals(b, war.check(500).winner());

        War draw = new War(UUID.randomUUID(), a, b, War.Mode.TIMED, 1, 0, 500, 0);
        draw.tryStart(0);
        War.Outcome outcome = draw.check(600);
        assertTrue(outcome.draw());
        assertNull(outcome.winner());
    }

    @Test
    void surrenderAndCancel() {
        War war = new War(UUID.randomUUID(), a, b, War.Mode.KILLS, 10, 0, 500, 100);
        assertEquals(b, war.surrender(a).winner());
        assertNull(war.surrender(b));

        War other = new War(UUID.randomUUID(), a, b, War.Mode.KILLS, 10, 0, 500, 100);
        assertTrue(other.cancel("shutdown").cancelled());
        assertEquals(b, other.opponent(a));
    }
}
