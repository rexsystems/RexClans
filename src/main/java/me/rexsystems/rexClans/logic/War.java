package me.rexsystems.rexClans.logic;

import java.util.UUID;

/**
 * A war between two clans. Kills between their members score points. In KILLS mode the
 * first clan to reach the target wins, or the leader when time runs out. In TIMED mode
 * the clan with more kills when time runs out wins.
 */
public final class War {

    public enum Mode {
        KILLS,
        TIMED
    }

    public enum State {
        PREPARING,
        ACTIVE,
        ENDED
    }

    /** How a war ended. {@code winner} is null for a draw or a cancelled war. */
    public record Outcome(UUID winner, UUID loser, boolean draw, boolean cancelled, String reason) {
    }

    private final UUID id;
    private final UUID clanA;
    private final UUID clanB;
    private final Mode mode;
    private final int killTarget;
    private final long startsAt;
    private final long endsAt;
    private final double wager;
    private int scoreA;
    private int scoreB;
    private State state = State.PREPARING;

    public War(UUID id, UUID clanA, UUID clanB, Mode mode, int killTarget, long startsAt, long endsAt, double wager) {
        this.id = id;
        this.clanA = clanA;
        this.clanB = clanB;
        this.mode = mode;
        this.killTarget = Math.max(1, killTarget);
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.wager = Math.max(0D, wager);
    }

    public UUID id() {
        return id;
    }

    public UUID clanA() {
        return clanA;
    }

    public UUID clanB() {
        return clanB;
    }

    public Mode mode() {
        return mode;
    }

    public int killTarget() {
        return killTarget;
    }

    public long startsAt() {
        return startsAt;
    }

    public long endsAt() {
        return endsAt;
    }

    public double wager() {
        return wager;
    }

    public synchronized int scoreA() {
        return scoreA;
    }

    public synchronized int scoreB() {
        return scoreB;
    }

    public synchronized State state() {
        return state;
    }

    public boolean involves(UUID clan) {
        return clanA.equals(clan) || clanB.equals(clan);
    }

    public UUID opponent(UUID clan) {
        return clanA.equals(clan) ? clanB : clanA;
    }

    public synchronized int score(UUID clan) {
        return clanA.equals(clan) ? scoreA : clanB.equals(clan) ? scoreB : 0;
    }

    /** Moves PREPARING to ACTIVE once the start time passes. Returns true on the change. */
    public synchronized boolean tryStart(long now) {
        if (state == State.PREPARING && now >= startsAt) {
            state = State.ACTIVE;
            return true;
        }
        return false;
    }

    /** Counts a kill by a member of {@code clan}. Only active wars count. */
    public synchronized boolean addKill(UUID clan) {
        if (state != State.ACTIVE) {
            return false;
        }
        if (clanA.equals(clan)) {
            scoreA++;
            return true;
        }
        if (clanB.equals(clan)) {
            scoreB++;
            return true;
        }
        return false;
    }

    /** The outcome if the war should end now, otherwise null. Ending marks the war ENDED. */
    public synchronized Outcome check(long now) {
        if (state == State.ENDED) {
            return null;
        }
        if (state == State.ACTIVE && mode == Mode.KILLS) {
            if (scoreA >= killTarget) {
                return end(clanA, "target");
            }
            if (scoreB >= killTarget) {
                return end(clanB, "target");
            }
        }
        if (now >= endsAt) {
            if (scoreA == scoreB) {
                state = State.ENDED;
                return new Outcome(null, null, true, false, "time");
            }
            return end(scoreA > scoreB ? clanA : clanB, "time");
        }
        return null;
    }

    public synchronized Outcome surrender(UUID clan) {
        if (state == State.ENDED || !involves(clan)) {
            return null;
        }
        return end(opponent(clan), "surrender");
    }

    public synchronized Outcome forfeit(UUID clan, String reason) {
        if (state == State.ENDED || !involves(clan)) {
            return null;
        }
        return end(opponent(clan), reason);
    }

    public synchronized Outcome cancel(String reason) {
        if (state == State.ENDED) {
            return null;
        }
        state = State.ENDED;
        return new Outcome(null, null, false, true, reason);
    }

    private Outcome end(UUID winner, String reason) {
        state = State.ENDED;
        return new Outcome(winner, opponent(winner), false, false, reason);
    }
}
