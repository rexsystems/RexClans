package me.rexsystems.rexClans.api;

import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.Relation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

/**
 * Read access to RexClans for other plugins. Get it with
 * {@code Bukkit.getServicesManager().load(RexClansAPI.class)}.
 */
public interface RexClansAPI {

    @Nullable Clan getClan(UUID player);

    @Nullable Clan getClanByName(String name);

    Collection<Clan> getClans();

    /** How two players relate: MEMBER, ALLY, ENEMY, WAR, NEUTRAL or NONE. */
    Relation getRelation(UUID playerA, UUID playerB);

    /** True when friendly fire protection would stop {@code attacker} from hurting {@code victim}. */
    boolean isProtected(UUID attacker, UUID victim);

    int getLevel(Clan clan);

    /** Adds clan XP, for example from a quest or event plugin. */
    void addXp(Clan clan, long amount);

    boolean isAtWar(Clan clan);
}
