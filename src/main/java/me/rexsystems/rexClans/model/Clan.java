package me.rexsystems.rexClans.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * A clan. Collections are concurrent so placeholders and async chat can read them
 * while the main or region threads change them. Operations that touch several
 * fields at once (bank transfers, joins) synchronize on the clan in the services.
 */
public final class Clan {

    public static final int BANK_LOG_SIZE = 50;

    private final UUID id;
    private volatile String name;
    private volatile String tag;
    private volatile String description = "";
    private volatile String motd = "";
    private final long createdAt;
    private volatile UUID owner;

    private final Map<UUID, ClanMember> members = new ConcurrentHashMap<>();
    private final Set<UUID> allies = new CopyOnWriteArraySet<>();
    private final Set<UUID> enemies = new CopyOnWriteArraySet<>();
    private final Map<String, Home> homes = new ConcurrentHashMap<>();
    private final Map<String, Set<ClanPermission>> roleOverrides = new ConcurrentHashMap<>();
    private final Map<UpgradeType, Integer> upgrades = Collections.synchronizedMap(new EnumMap<>(UpgradeType.class));
    private final Deque<BankEntry> bankLog = new ArrayDeque<>();
    private final Map<Integer, String> chest = new ConcurrentHashMap<>();

    private volatile double bank;
    private volatile double escrow;
    private volatile long xp;
    private volatile int rewardedLevel = 1;
    private volatile JoinMode joinMode = JoinMode.INVITE;
    private volatile boolean friendlyFire;
    private volatile boolean allyFriendlyFire;
    private volatile int kills;
    private volatile int deaths;
    private volatile int warWins;
    private volatile int warLosses;
    private volatile int warDraws;
    private volatile boolean dirty;

    public Clan(UUID id, String name, String tag, UUID owner, long createdAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.owner = owner;
        this.createdAt = createdAt;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
        markDirty();
    }

    public String nameKey() {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Raw tag as typed, may hold MiniMessage colors. */
    public String tag() {
        return tag;
    }

    public void tag(String tag) {
        this.tag = tag;
        markDirty();
    }

    public String description() {
        return description;
    }

    public void description(String description) {
        this.description = description == null ? "" : description;
        markDirty();
    }

    public String motd() {
        return motd;
    }

    public void motd(String motd) {
        this.motd = motd == null ? "" : motd;
        markDirty();
    }

    public long createdAt() {
        return createdAt;
    }

    public UUID owner() {
        return owner;
    }

    public void owner(UUID owner) {
        this.owner = owner;
        markDirty();
    }

    // ---- members ----

    public Collection<ClanMember> members() {
        return Collections.unmodifiableCollection(members.values());
    }

    public ClanMember member(UUID uuid) {
        return uuid == null ? null : members.get(uuid);
    }

    public boolean isMember(UUID uuid) {
        return uuid != null && members.containsKey(uuid);
    }

    public int size() {
        return members.size();
    }

    public void addMember(ClanMember member) {
        members.put(member.uuid(), member);
        markDirty();
    }

    public ClanMember removeMember(UUID uuid) {
        ClanMember removed = members.remove(uuid);
        if (removed != null) {
            markDirty();
        }
        return removed;
    }

    public ClanMember memberByName(String name) {
        if (name == null) {
            return null;
        }
        for (ClanMember member : members.values()) {
            if (member.name().equalsIgnoreCase(name)) {
                return member;
            }
        }
        return null;
    }

    // ---- relations ----

    public Set<UUID> allies() {
        return Collections.unmodifiableSet(allies);
    }

    public Set<UUID> enemies() {
        return Collections.unmodifiableSet(enemies);
    }

    public boolean addAlly(UUID clan) {
        boolean changed = allies.add(clan);
        enemies.remove(clan);
        markDirty();
        return changed;
    }

    public boolean removeAlly(UUID clan) {
        boolean changed = allies.remove(clan);
        if (changed) {
            markDirty();
        }
        return changed;
    }

    public boolean addEnemy(UUID clan) {
        boolean changed = enemies.add(clan);
        allies.remove(clan);
        markDirty();
        return changed;
    }

    public boolean removeEnemy(UUID clan) {
        boolean changed = enemies.remove(clan);
        if (changed) {
            markDirty();
        }
        return changed;
    }

    public boolean isAlly(UUID clan) {
        return clan != null && allies.contains(clan);
    }

    public boolean isEnemy(UUID clan) {
        return clan != null && enemies.contains(clan);
    }

    // ---- homes ----

    public Map<String, Home> homes() {
        return Collections.unmodifiableMap(homes);
    }

    public Home home(String name) {
        return name == null ? null : homes.get(name.toLowerCase(Locale.ROOT));
    }

    public void putHome(Home home) {
        homes.put(home.name().toLowerCase(Locale.ROOT), home);
        markDirty();
    }

    public Home removeHome(String name) {
        Home removed = name == null ? null : homes.remove(name.toLowerCase(Locale.ROOT));
        if (removed != null) {
            markDirty();
        }
        return removed;
    }

    // ---- permissions ----

    /** Custom permissions for a role in this clan, or null when the clan uses the defaults from config. */
    public Set<ClanPermission> roleOverride(String role) {
        Set<ClanPermission> set = roleOverrides.get(role);
        return set == null ? null : Collections.unmodifiableSet(set);
    }

    public Map<String, Set<ClanPermission>> roleOverrides() {
        return Collections.unmodifiableMap(roleOverrides);
    }

    public void roleOverride(String role, Set<ClanPermission> permissions) {
        if (permissions == null) {
            roleOverrides.remove(role);
        } else {
            Set<ClanPermission> copy = permissions.isEmpty()
                    ? EnumSet.noneOf(ClanPermission.class) : EnumSet.copyOf(permissions);
            roleOverrides.put(role, Collections.synchronizedSet(copy));
        }
        markDirty();
    }

    // ---- upgrades ----

    public int upgrade(UpgradeType type) {
        Integer tier = upgrades.get(type);
        return tier == null ? 0 : tier;
    }

    public void upgrade(UpgradeType type, int tier) {
        upgrades.put(type, Math.max(0, tier));
        markDirty();
    }

    public Map<UpgradeType, Integer> upgrades() {
        // new EnumMap<>(Map) refuses an empty map that is not an EnumMap, so copy by hand
        Map<UpgradeType, Integer> copy = new EnumMap<>(UpgradeType.class);
        synchronized (upgrades) {
            copy.putAll(upgrades);
        }
        return copy;
    }

    // ---- bank ----

    public double bank() {
        return bank;
    }

    public void bank(double bank) {
        this.bank = Math.max(0D, round(bank));
        markDirty();
    }

    public double escrow() {
        return escrow;
    }

    public void escrow(double escrow) {
        this.escrow = Math.max(0D, round(escrow));
        markDirty();
    }

    public void log(BankEntry entry) {
        synchronized (bankLog) {
            bankLog.addFirst(entry);
            while (bankLog.size() > BANK_LOG_SIZE) {
                bankLog.removeLast();
            }
        }
        markDirty();
    }

    public List<BankEntry> bankLog() {
        synchronized (bankLog) {
            return new ArrayList<>(bankLog);
        }
    }

    // ---- chest ----

    /** Slot to serialized item (base64). */
    public Map<Integer, String> chest() {
        return Collections.unmodifiableMap(chest);
    }

    public void chest(Map<Integer, String> contents) {
        chest.clear();
        if (contents != null) {
            for (Map.Entry<Integer, String> entry : contents.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                    chest.put(entry.getKey(), entry.getValue());
                }
            }
        }
        markDirty();
    }

    // ---- progress and stats ----

    public long xp() {
        return xp;
    }

    public void xp(long xp) {
        this.xp = Math.max(0L, xp);
        markDirty();
    }

    public int rewardedLevel() {
        return rewardedLevel;
    }

    public void rewardedLevel(int rewardedLevel) {
        this.rewardedLevel = Math.max(1, rewardedLevel);
        markDirty();
    }

    public JoinMode joinMode() {
        return joinMode;
    }

    public void joinMode(JoinMode joinMode) {
        this.joinMode = joinMode == null ? JoinMode.INVITE : joinMode;
        markDirty();
    }

    public boolean friendlyFire() {
        return friendlyFire;
    }

    public void friendlyFire(boolean friendlyFire) {
        this.friendlyFire = friendlyFire;
        markDirty();
    }

    public boolean allyFriendlyFire() {
        return allyFriendlyFire;
    }

    public void allyFriendlyFire(boolean allyFriendlyFire) {
        this.allyFriendlyFire = allyFriendlyFire;
        markDirty();
    }

    public int kills() {
        return kills;
    }

    public void kills(int kills) {
        this.kills = Math.max(0, kills);
        markDirty();
    }

    public int deaths() {
        return deaths;
    }

    public void deaths(int deaths) {
        this.deaths = Math.max(0, deaths);
        markDirty();
    }

    public double kdr() {
        return deaths == 0 ? kills : (double) kills / deaths;
    }

    public int warWins() {
        return warWins;
    }

    public void warWins(int warWins) {
        this.warWins = Math.max(0, warWins);
        markDirty();
    }

    public int warLosses() {
        return warLosses;
    }

    public void warLosses(int warLosses) {
        this.warLosses = Math.max(0, warLosses);
        markDirty();
    }

    public int warDraws() {
        return warDraws;
    }

    public void warDraws(int warDraws) {
        this.warDraws = Math.max(0, warDraws);
        markDirty();
    }

    // ---- persistence state ----

    public boolean dirty() {
        return dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void clearDirty() {
        this.dirty = false;
    }

    public static double round(double value) {
        return Math.round(value * 100D) / 100D;
    }
}
