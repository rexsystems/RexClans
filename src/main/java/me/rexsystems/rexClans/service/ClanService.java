package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.ExpiringRequests;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.Relation;
import me.rexsystems.rexClans.model.UpgradeType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds every clan in memory with lookups by id, name, tag and player. All changes to
 * which clan a player belongs to go through here so the indexes never drift.
 */
public final class ClanService {

    private final RexClans plugin;
    private final Map<UUID, Clan> byId = new ConcurrentHashMap<>();
    private final Map<String, UUID> byName = new ConcurrentHashMap<>();
    private final Map<String, UUID> byTag = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> playerClan = new ConcurrentHashMap<>();
    private final Map<UUID, Long> rejoinCooldown = new ConcurrentHashMap<>();
    private final Object lock = new Object();

    /** Clan id to player id. */
    public final ExpiringRequests invites = new ExpiringRequests();
    /** Player id to clan id. */
    public final ExpiringRequests joinRequests = new ExpiringRequests();
    /** Clan id to clan id. */
    public final ExpiringRequests allyRequests = new ExpiringRequests();

    public ClanService(RexClans plugin) {
        this.plugin = plugin;
    }

    // ---- loading ----

    public void load(Collection<Clan> clans) {
        synchronized (lock) {
            byId.clear();
            byName.clear();
            byTag.clear();
            playerClan.clear();
            for (Clan clan : clans) {
                if (byName.containsKey(clan.nameKey())) {
                    plugin.getLogger().warning("Two clans are named " + clan.name() + "; loading only the first.");
                    continue;
                }
                byId.put(clan.id(), clan);
                byName.put(clan.nameKey(), clan.id());
                byTag.putIfAbsent(tagKey(clan.tag()), clan.id());
                for (ClanMember member : clan.members()) {
                    UUID previous = playerClan.putIfAbsent(member.uuid(), clan.id());
                    if (previous != null) {
                        plugin.getLogger().warning(member.name() + " was in two clans; keeping them in "
                                + byId.get(previous).name() + ".");
                        clan.removeMember(member.uuid());
                    }
                }
                if (clan.member(clan.owner()) == null) {
                    repairOwner(clan);
                }
            }
            // relations pointing at clans that no longer exist
            for (Clan clan : byId.values()) {
                for (UUID ally : List.copyOf(clan.allies())) {
                    if (!byId.containsKey(ally)) {
                        clan.removeAlly(ally);
                    }
                }
                for (UUID enemy : List.copyOf(clan.enemies())) {
                    if (!byId.containsKey(enemy)) {
                        clan.removeEnemy(enemy);
                    }
                }
            }
        }
    }

    private void repairOwner(Clan clan) {
        RoleTable roles = plugin.settings().roles;
        ClanMember best = null;
        for (ClanMember member : clan.members()) {
            if (best == null || roles.weight(member.role()) > roles.weight(best.role())) {
                best = member;
            }
        }
        if (best != null) {
            best.role(RoleTable.LEADER);
            clan.owner(best.uuid());
            plugin.getLogger().warning("Clan " + clan.name() + " had no leader; " + best.name() + " is the leader now.");
        }
    }

    // ---- lookups ----

    public Collection<Clan> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int count() {
        return byId.size();
    }

    public Clan get(UUID id) {
        return id == null ? null : byId.get(id);
    }

    public Clan clanOf(UUID player) {
        UUID id = player == null ? null : playerClan.get(player);
        return id == null ? null : byId.get(id);
    }

    public Clan clanOf(Player player) {
        return player == null ? null : clanOf(player.getUniqueId());
    }

    public ClanMember memberOf(UUID player) {
        Clan clan = clanOf(player);
        return clan == null ? null : clan.member(player);
    }

    public Clan byName(String name) {
        if (name == null) {
            return null;
        }
        UUID id = byName.get(name.toLowerCase(Locale.ROOT));
        return id == null ? null : byId.get(id);
    }

    public Clan byTag(String tag) {
        UUID id = tag == null ? null : byTag.get(tagKey(tag));
        return id == null ? null : byId.get(id);
    }

    /** Name first, then tag. */
    public Clan find(String input) {
        Clan clan = byName(input);
        return clan != null ? clan : byTag(input);
    }

    public boolean nameTaken(String name) {
        return byName.containsKey(name.toLowerCase(Locale.ROOT));
    }

    public boolean tagTaken(String tag, Clan except) {
        UUID id = byTag.get(tagKey(tag));
        return id != null && (except == null || !id.equals(except.id()));
    }

    public static String tagKey(String tag) {
        return TagRules.plain(tag).toLowerCase(Locale.ROOT);
    }

    public List<Player> online(Clan clan) {
        List<Player> list = new ArrayList<>();
        if (clan == null) {
            return list;
        }
        for (ClanMember member : clan.members()) {
            Player player = Bukkit.getPlayer(member.uuid());
            if (player != null && player.isOnline()) {
                list.add(player);
            }
        }
        return list;
    }

    public int onlineCount(Clan clan) {
        int count = 0;
        if (clan == null) {
            return 0;
        }
        for (ClanMember member : clan.members()) {
            Player player = Bukkit.getPlayer(member.uuid());
            if (player != null && player.isOnline()) {
                count++;
            }
        }
        return count;
    }

    public int maxMembers(Clan clan) {
        return (int) plugin.settings().upgrades.value(UpgradeType.MEMBERS, clan.upgrade(UpgradeType.MEMBERS));
    }

    public int maxHomes(Clan clan) {
        return (int) plugin.settings().upgrades.value(UpgradeType.HOMES, clan.upgrade(UpgradeType.HOMES));
    }

    public int maxAllies(Clan clan) {
        return (int) plugin.settings().upgrades.value(UpgradeType.ALLIES, clan.upgrade(UpgradeType.ALLIES));
    }

    public int chestRows(Clan clan) {
        int rows = (int) plugin.settings().upgrades.value(UpgradeType.CHEST, clan.upgrade(UpgradeType.CHEST));
        return Math.max(1, Math.min(6, rows));
    }

    /** 0 means no limit. */
    public double bankLimit(Clan clan) {
        return plugin.settings().upgrades.value(UpgradeType.BANK, clan.upgrade(UpgradeType.BANK));
    }

    public double xpBoostPercent(Clan clan) {
        return plugin.settings().upgrades.value(UpgradeType.XP_BOOST, clan.upgrade(UpgradeType.XP_BOOST));
    }

    public int level(Clan clan) {
        return plugin.settings().levels.levelFor(clan.xp());
    }

    // ---- relations ----

    public Relation relation(UUID a, UUID b) {
        if (a == null || b == null) {
            return Relation.NONE;
        }
        if (a.equals(b)) {
            return Relation.SELF;
        }
        Clan clanA = clanOf(a);
        Clan clanB = clanOf(b);
        return relation(clanA, clanB);
    }

    public Relation relation(Clan clanA, Clan clanB) {
        if (clanA == null || clanB == null) {
            return Relation.NONE;
        }
        if (clanA.id().equals(clanB.id())) {
            return Relation.MEMBER;
        }
        if (plugin.wars() != null && plugin.wars().atWar(clanA.id(), clanB.id())) {
            return Relation.WAR;
        }
        if (clanA.isAlly(clanB.id())) {
            return Relation.ALLY;
        }
        if (clanA.isEnemy(clanB.id()) || clanB.isEnemy(clanA.id())) {
            return Relation.ENEMY;
        }
        return Relation.NEUTRAL;
    }

    // ---- membership changes ----

    public Clan create(UUID id, String name, String tag, Player owner, long now) {
        synchronized (lock) {
            if (nameTaken(name) || tagTaken(tag, null) || playerClan.containsKey(owner.getUniqueId())) {
                return null;
            }
            Clan clan = new Clan(id, name, tag, owner.getUniqueId(), now);
            clan.joinMode(plugin.settings().defaultJoinMode);
            clan.addMember(new ClanMember(owner.getUniqueId(), owner.getName(), RoleTable.LEADER, now));
            byId.put(clan.id(), clan);
            byName.put(clan.nameKey(), clan.id());
            byTag.put(tagKey(tag), clan.id());
            playerClan.put(owner.getUniqueId(), clan.id());
            return clan;
        }
    }

    /** Removes the clan from memory and from every other clan's relations. Storage is the caller's job. */
    public void remove(Clan clan) {
        synchronized (lock) {
            byId.remove(clan.id());
            byName.remove(clan.nameKey(), clan.id());
            byTag.remove(tagKey(clan.tag()), clan.id());
            for (ClanMember member : clan.members()) {
                playerClan.remove(member.uuid(), clan.id());
            }
            for (Clan other : byId.values()) {
                other.removeAlly(clan.id());
                other.removeEnemy(clan.id());
            }
            invites.forget(clan.id());
            joinRequests.forget(clan.id());
            allyRequests.forget(clan.id());
        }
    }

    public boolean addMember(Clan clan, UUID uuid, String name, String role, long now) {
        synchronized (lock) {
            if (playerClan.containsKey(uuid) || !byId.containsKey(clan.id())) {
                return false;
            }
            clan.addMember(new ClanMember(uuid, name, role, now));
            playerClan.put(uuid, clan.id());
            invites.remove(clan.id(), uuid);
            joinRequests.remove(uuid, clan.id());
            return true;
        }
    }

    public ClanMember removeMember(Clan clan, UUID uuid, boolean applyCooldown) {
        synchronized (lock) {
            ClanMember removed = clan.removeMember(uuid);
            if (removed != null) {
                playerClan.remove(uuid, clan.id());
                if (applyCooldown && plugin.settings().rejoinCooldownSeconds > 0) {
                    rejoinCooldown.put(uuid, System.currentTimeMillis()
                            + plugin.settings().rejoinCooldownSeconds * 1000L);
                }
            }
            return removed;
        }
    }

    public void rename(Clan clan, String newName) {
        synchronized (lock) {
            byName.remove(clan.nameKey(), clan.id());
            clan.name(newName);
            byName.put(clan.nameKey(), clan.id());
        }
    }

    public void retag(Clan clan, String newTag) {
        synchronized (lock) {
            byTag.remove(tagKey(clan.tag()), clan.id());
            clan.tag(newTag);
            byTag.put(tagKey(newTag), clan.id());
        }
    }

    /** Seconds left before the player may join a clan again, 0 when free. */
    public long rejoinSecondsLeft(UUID player) {
        Long until = rejoinCooldown.get(player);
        if (until == null) {
            return 0L;
        }
        long left = until - System.currentTimeMillis();
        if (left <= 0L) {
            rejoinCooldown.remove(player);
            return 0L;
        }
        return (left + 999L) / 1000L;
    }

    public void clearRejoinCooldown(UUID player) {
        rejoinCooldown.remove(player);
    }

    public void purge(long now) {
        invites.purge(now);
        joinRequests.purge(now);
        allyRequests.purge(now);
        rejoinCooldown.values().removeIf(until -> until <= now);
    }
}
