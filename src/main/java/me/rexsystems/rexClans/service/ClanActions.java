package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.api.event.ClanCreateEvent;
import me.rexsystems.rexClans.api.event.ClanDisbandEvent;
import me.rexsystems.rexClans.api.event.ClanMemberJoinEvent;
import me.rexsystems.rexClans.api.event.ClanMemberLeaveEvent;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.Leaderboard;
import me.rexsystems.rexClans.logic.RoleSpec;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.logic.TimeFormat;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.logic.UpgradeTier;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.model.Home;
import me.rexsystems.rexClans.model.JoinMode;
import me.rexsystems.rexClans.model.UpgradeType;
import me.rexsystems.rexClans.util.Messages;
import me.rexsystems.rexClans.util.SchedulerUtils;
import me.rexsystems.rexClans.util.Sounds;
import me.rexsystems.rexClans.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Everything a player can do to a clan, with every check and message in one place.
 * Commands and menus both call these methods, so the rules are the same everywhere.
 */
public final class ClanActions {

    private record Confirm(String action, UUID target, long until) {
    }

    private static final int PAGE_SIZE = 8;

    private final RexClans plugin;
    private final Map<UUID, Confirm> confirms = new ConcurrentHashMap<>();

    public ClanActions(RexClans plugin) {
        this.plugin = plugin;
    }

    private Settings settings() {
        return plugin.settings();
    }

    private Messages msg() {
        return plugin.messages();
    }

    private ClanService clans() {
        return plugin.clans();
    }

    private Messages.Raw tagRaw(Clan clan) {
        return Messages.raw().put("tag", plugin.format().tag(clan)).put("tag_brackets", plugin.format().bracketTag(clan));
    }

    // ---- common checks ----

    /** The player's clan, or null after telling them they have none. */
    public Clan requireClan(Player player) {
        Clan clan = clans().clanOf(player);
        if (clan == null) {
            msg().send(player, "not-in-clan");
        }
        return clan;
    }

    /** The player's member entry when they hold the permission, otherwise null after a message. */
    public ClanMember require(Player player, Clan clan, ClanPermission permission) {
        ClanMember member = clan.member(player.getUniqueId());
        if (member == null) {
            msg().send(player, "not-in-clan");
            return null;
        }
        if (!settings().roles.has(clan, member, permission)) {
            msg().send(player, "no-clan-permission", "permission", permission.key());
            return null;
        }
        return member;
    }

    public boolean requireLeader(Player player, Clan clan) {
        if (!player.getUniqueId().equals(clan.owner())) {
            msg().send(player, "leader-only");
            return false;
        }
        return true;
    }

    private boolean confirm(Player player, String action, UUID target, String messageKey, Messages.Raw raw,
                            String... pairs) {
        long now = System.currentTimeMillis();
        Confirm pending = confirms.get(player.getUniqueId());
        if (pending != null && pending.action().equals(action) && pending.until() >= now
                && (target == null || target.equals(pending.target()))) {
            confirms.remove(player.getUniqueId());
            return true;
        }
        confirms.put(player.getUniqueId(), new Confirm(action, target, now + settings().confirmSeconds * 1000L));
        String[] all = new String[pairs.length + 2];
        System.arraycopy(pairs, 0, all, 0, pairs.length);
        all[pairs.length] = "seconds";
        all[pairs.length + 1] = String.valueOf(settings().confirmSeconds);
        msg().send(player, messageKey, raw, all);
        return false;
    }

    private boolean charge(Player player, double cost) {
        if (cost <= 0D) {
            return true;
        }
        if (!plugin.vault().enabled()) {
            msg().send(player, "no-economy");
            return false;
        }
        if (!plugin.vault().has(player, cost) || !plugin.vault().withdraw(player, cost)) {
            msg().send(player, "not-enough-money", "amount", settings().money(cost));
            return false;
        }
        return true;
    }

    private boolean nameOk(Player player, String name) {
        TagRules.Result result = settings().nameRules.check(name, false);
        if (result != TagRules.Result.OK) {
            sendRuleError(player, "name", result, settings().nameRules);
            return false;
        }
        if (clans().nameTaken(name)) {
            msg().send(player, "name-taken", "name", name);
            return false;
        }
        return true;
    }

    private boolean tagOk(Player player, String tag, Clan except) {
        boolean colors = player.hasPermission("rexclans.tag.color");
        TagRules.Result result = settings().tagRules.check(tag, colors);
        if (result != TagRules.Result.OK) {
            sendRuleError(player, "tag", result, settings().tagRules);
            return false;
        }
        if (clans().tagTaken(tag, except)) {
            msg().send(player, "tag-taken", "tag", TagRules.plain(tag));
            return false;
        }
        return true;
    }

    private void sendRuleError(Player player, String what, TagRules.Result result, TagRules rules) {
        String key = switch (result) {
            case TOO_SHORT -> "rule-too-short";
            case TOO_LONG -> "rule-too-long";
            case INVALID_CHARACTERS -> "rule-invalid-characters";
            case FORMATTING_NOT_ALLOWED -> "rule-no-colors";
            case BAD_FORMATTING -> "rule-bad-colors";
            case BANNED_WORD -> "rule-banned-word";
            case OK -> null;
        };
        if (key != null) {
            msg().send(player, key, "what", settings().message("word-" + what), "min", String.valueOf(rules.minLength()),
                    "max", String.valueOf(rules.maxLength()));
        }
    }

    // ---- create and disband ----

    public void create(Player player, String name, String tag) {
        if (!player.hasPermission("rexclans.create")) {
            msg().send(player, "no-permission");
            return;
        }
        if (clans().clanOf(player) != null) {
            msg().send(player, "already-in-clan");
            return;
        }
        long cooldown = clans().rejoinSecondsLeft(player.getUniqueId());
        if (cooldown > 0 && !player.hasPermission("rexclans.bypass.cooldown")) {
            msg().send(player, "rejoin-cooldown", "time", TimeFormat.seconds(cooldown));
            return;
        }
        if (!nameOk(player, name) || !tagOk(player, tag, null)) {
            return;
        }
        ClanCreateEvent event = new ClanCreateEvent(player, name, tag);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        double cost = settings().createCost;
        if (!player.hasPermission("rexclans.bypass.cost") && !charge(player, cost)) {
            return;
        }
        Clan clan = clans().create(UUID.randomUUID(), name, tag, player, System.currentTimeMillis());
        if (clan == null) {
            if (!player.hasPermission("rexclans.bypass.cost")) {
                plugin.vault().deposit(player, cost);
            }
            msg().send(player, "name-taken", "name", name);
            return;
        }
        plugin.storage().save(clan);
        msg().send(player, "created", tagRaw(clan), "clan", clan.name());
        Sounds.play(player, settings(), "create");
        if (settings().broadcastCreate) {
            msg().broadcast("created-broadcast", tagRaw(clan), "clan", clan.name(), "player", player.getName());
        }
    }

    public void disband(Player player, boolean confirmed) {
        Clan clan = requireClan(player);
        if (clan == null || !requireLeader(player, clan)) {
            return;
        }
        if (!confirmed) {
            confirms.remove(player.getUniqueId());
            confirm(player, "disband", clan.id(), "confirm-disband", tagRaw(clan), "clan", clan.name());
            return;
        }
        if (!confirm(player, "disband", clan.id(), "confirm-disband", tagRaw(clan), "clan", clan.name())) {
            return;
        }
        if (SchedulerUtils.isFolia() && plugin.chests().inUse(clan)) {
            msg().send(player, "chest-busy");
            return;
        }
        String name = clan.name();
        Messages.Raw raw = tagRaw(clan);
        disbandCore(clan, player, player.getName());
        msg().send(player, "disbanded", raw, "clan", name);
        if (settings().broadcastDisband) {
            msg().broadcast("disbanded-broadcast", raw, "clan", name, "player", player.getName());
        }
    }

    /**
     * Ends wars, pays the bank out, empties the chest, removes the clan and deletes it.
     * {@code leader} (when online) receives the bank and the chest items; otherwise the
     * items are written to a recovery file.
     */
    public void disbandCore(Clan clan, Player leader, String byWhom) {
        plugin.wars().clanRemoved(clan);
        List<Player> online = clans().online(clan);
        double bank;
        synchronized (clan) {
            bank = clan.bank() + clan.escrow();
            clan.bank(0D);
            clan.escrow(0D);
        }
        List<ItemStack> items = plugin.chests().empty(clan);
        if (leader != null && leader.isOnline()) {
            if (bank > 0D && settings().disbandRefundBank) {
                plugin.vault().deposit(leader, bank);
            }
            if (!items.isEmpty()) {
                Location location = leader.getLocation();
                Map<Integer, ItemStack> left = leader.getInventory().addItem(items.toArray(new ItemStack[0]));
                for (ItemStack item : left.values()) {
                    leader.getWorld().dropItemNaturally(location, item);
                }
            }
        } else if (!items.isEmpty() || bank > 0D) {
            saveRecovery(clan, items, bank, byWhom);
        }
        Bukkit.getPluginManager().callEvent(new ClanDisbandEvent(clan, byWhom));
        clans().remove(clan);
        plugin.storage().delete(clan);
        for (Player member : online) {
            plugin.chat().forget(member.getUniqueId());
            if (leader == null || !member.equals(leader)) {
                msg().send(member, "disbanded-member", tagRaw(clan), "clan", clan.name());
            }
        }
    }

    private void saveRecovery(Clan clan, List<ItemStack> items, double bank, String byWhom) {
        File folder = new File(plugin.getDataFolder(), "recovered");
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Could not create the recovered folder.");
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
        File file = new File(folder, clan.name() + "-" + stamp + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("clan", clan.name());
        yaml.set("id", clan.id().toString());
        yaml.set("leader", clan.owner().toString());
        yaml.set("disbanded-by", byWhom);
        yaml.set("bank", bank);
        yaml.set("items", items);
        try {
            yaml.save(file);
            plugin.getLogger().info("Saved the bank and chest of disbanded clan " + clan.name() + " to " + file.getName());
        } catch (IOException failure) {
            plugin.getLogger().warning("Could not save " + file.getName() + ": " + failure.getMessage());
        }
    }

    // ---- joining and leaving ----

    public void invite(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.INVITE) == null) {
            return;
        }
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            msg().send(player, "player-offline", "player", targetName);
            return;
        }
        if (target.equals(player)) {
            msg().send(player, "invite-self");
            return;
        }
        if (clans().clanOf(target) != null) {
            msg().send(player, "target-in-clan", "player", target.getName());
            return;
        }
        if (clan.size() >= clans().maxMembers(clan)) {
            msg().send(player, "clan-full", "max", String.valueOf(clans().maxMembers(clan)));
            return;
        }
        long now = System.currentTimeMillis();
        if (clans().joinRequests.consume(target.getUniqueId(), clan.id(), now)) {
            // they already asked to join: inviting them accepts the request
            join(target, clan, true);
            return;
        }
        clans().invites.add(clan.id(), target.getUniqueId(), now, settings().inviteExpireSeconds * 1000L);
        msg().send(player, "invite-sent", "player", target.getName());
        msg().send(target, "invite-received", tagRaw(clan), "clan", clan.name(), "player", player.getName(),
                "seconds", String.valueOf(settings().inviteExpireSeconds));
        Sounds.play(target, settings(), "invite");
    }

    public void uninvite(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.INVITE) == null) {
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(targetName);
        if (target == null || !clans().invites.consume(clan.id(), target.getUniqueId(), System.currentTimeMillis())) {
            msg().send(player, "no-invite-for", "player", targetName);
            return;
        }
        msg().send(player, "invite-cancelled", "player", targetName);
    }

    /** /clan join: accepts an invite, joins an open clan or sends a join request. */
    public void joinCommand(Player player, String clanName) {
        if (clans().clanOf(player) != null) {
            msg().send(player, "already-in-clan");
            return;
        }
        Clan clan = clans().find(clanName);
        if (clan == null) {
            msg().send(player, "clan-not-found", "clan", clanName);
            return;
        }
        long now = System.currentTimeMillis();
        boolean invited = clans().invites.has(clan.id(), player.getUniqueId(), now);
        if (invited || clan.joinMode() == JoinMode.OPEN || player.hasPermission("rexclans.bypass.join")) {
            join(player, clan, invited);
            return;
        }
        if (clan.joinMode() == JoinMode.REQUEST) {
            if (clans().joinRequests.has(player.getUniqueId(), clan.id(), now)) {
                msg().send(player, "request-already", "clan", clan.name());
                return;
            }
            long cooldown = clans().rejoinSecondsLeft(player.getUniqueId());
            if (cooldown > 0 && !player.hasPermission("rexclans.bypass.cooldown")) {
                msg().send(player, "rejoin-cooldown", "time", TimeFormat.seconds(cooldown));
                return;
            }
            clans().joinRequests.add(player.getUniqueId(), clan.id(), now, settings().requestExpireSeconds * 1000L);
            msg().send(player, "request-sent", tagRaw(clan), "clan", clan.name());
            for (Player officer : clans().online(clan)) {
                if (settings().roles.has(clan, clan.member(officer.getUniqueId()), ClanPermission.INVITE)) {
                    msg().send(officer, "request-received", "player", player.getName());
                    Sounds.play(officer, settings(), "invite");
                }
            }
            return;
        }
        msg().send(player, "invite-only", "clan", clan.name());
    }

    /** Adds the player after the final checks. {@code invited} skips nothing but the message. */
    public boolean join(Player player, Clan clan, boolean invited) {
        if (clans().clanOf(player) != null) {
            msg().send(player, "already-in-clan");
            return false;
        }
        long cooldown = clans().rejoinSecondsLeft(player.getUniqueId());
        if (cooldown > 0 && !player.hasPermission("rexclans.bypass.cooldown")) {
            msg().send(player, "rejoin-cooldown", "time", TimeFormat.seconds(cooldown));
            return false;
        }
        if (clan.size() >= clans().maxMembers(clan)) {
            msg().send(player, "clan-full", "max", String.valueOf(clans().maxMembers(clan)));
            return false;
        }
        ClanMemberJoinEvent event = new ClanMemberJoinEvent(clan, player);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        if (!clans().addMember(clan, player.getUniqueId(), player.getName(), settings().roles.defaultRole(),
                System.currentTimeMillis())) {
            msg().send(player, "already-in-clan");
            return false;
        }
        plugin.storage().save(clan);
        msg().send(clans().online(clan), "member-joined", tagRaw(clan), "player", player.getName(), "clan", clan.name());
        Sounds.play(player, settings(), "join");
        if (!clan.motd().isBlank()) {
            msg().send(player, "motd", "motd", clan.motd());
        }
        return true;
    }

    public void denyInvite(Player player, String clanName) {
        Clan clan = clans().find(clanName);
        if (clan == null || !clans().invites.consume(clan.id(), player.getUniqueId(), System.currentTimeMillis())) {
            msg().send(player, "no-invite", "clan", clanName);
            return;
        }
        msg().send(player, "invite-denied", "clan", clan.name());
        for (Player officer : clans().online(clan)) {
            if (settings().roles.has(clan, clan.member(officer.getUniqueId()), ClanPermission.INVITE)) {
                msg().send(officer, "invite-denied-other", "player", player.getName());
            }
        }
    }

    public void requests(Player player) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.INVITE) == null) {
            return;
        }
        List<UUID> list = clans().joinRequests.to(clan.id(), System.currentTimeMillis());
        if (list.isEmpty()) {
            msg().send(player, "requests-none");
            return;
        }
        msg().send(player, "requests-header", "amount", String.valueOf(list.size()));
        for (UUID uuid : list) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(uuid);
            String name = target.getName() == null ? uuid.toString() : target.getName();
            msg().send(player, "requests-line", "player", name);
        }
    }

    public void acceptRequest(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.INVITE) == null) {
            return;
        }
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            msg().send(player, "player-offline", "player", targetName);
            return;
        }
        if (!clans().joinRequests.consume(target.getUniqueId(), clan.id(), System.currentTimeMillis())) {
            msg().send(player, "no-request", "player", target.getName());
            return;
        }
        join(target, clan, true);
    }

    public void denyRequest(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.INVITE) == null) {
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(targetName);
        if (target == null || !clans().joinRequests.consume(target.getUniqueId(), clan.id(), System.currentTimeMillis())) {
            msg().send(player, "no-request", "player", targetName);
            return;
        }
        msg().send(player, "request-denied", "player", targetName);
        Player online = target.getPlayer();
        if (online != null) {
            msg().send(online, "request-denied-other", "clan", clan.name());
        }
    }

    public void leave(Player player, boolean confirmed) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        if (player.getUniqueId().equals(clan.owner())) {
            msg().send(player, clan.size() <= 1 ? "leader-leave-alone" : "leader-leave");
            return;
        }
        if (!confirmed) {
            confirms.remove(player.getUniqueId());
            confirm(player, "leave", clan.id(), "confirm-leave", tagRaw(clan), "clan", clan.name());
            return;
        }
        if (!confirm(player, "leave", clan.id(), "confirm-leave", tagRaw(clan), "clan", clan.name())) {
            return;
        }
        Bukkit.getPluginManager().callEvent(new ClanMemberLeaveEvent(clan, player.getUniqueId(), player.getName(),
                ClanMemberLeaveEvent.Reason.LEFT));
        clans().removeMember(clan, player.getUniqueId(), true);
        plugin.chests().closeFor(player, clan);
        plugin.chat().forget(player.getUniqueId());
        plugin.storage().save(clan);
        msg().send(player, "left", tagRaw(clan), "clan", clan.name());
        msg().send(clans().online(clan), "member-left", tagRaw(clan), "player", player.getName());
    }

    public void kick(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        ClanMember actor = require(player, clan, ClanPermission.KICK);
        if (actor == null) {
            return;
        }
        ClanMember target = clan.memberByName(targetName);
        if (target == null) {
            msg().send(player, "not-a-member", "player", targetName);
            return;
        }
        if (target.uuid().equals(player.getUniqueId())) {
            msg().send(player, "kick-self");
            return;
        }
        if (!settings().roles.outranks(clan, actor, target)) {
            msg().send(player, "rank-too-low", "player", target.name());
            return;
        }
        Bukkit.getPluginManager().callEvent(new ClanMemberLeaveEvent(clan, target.uuid(), target.name(),
                ClanMemberLeaveEvent.Reason.KICKED));
        clans().removeMember(clan, target.uuid(), true);
        plugin.storage().save(clan);
        msg().send(clans().online(clan), "member-kicked", tagRaw(clan), "player", target.name(), "by", player.getName());
        Player online = Bukkit.getPlayer(target.uuid());
        if (online != null) {
            plugin.chests().closeFor(online, clan);
            plugin.chat().forget(online.getUniqueId());
            msg().send(online, "kicked", tagRaw(clan), "clan", clan.name(), "by", player.getName());
        }
    }

    public void promote(Player player, String targetName) {
        changeRank(player, targetName, true);
    }

    public void demote(Player player, String targetName) {
        changeRank(player, targetName, false);
    }

    private void changeRank(Player player, String targetName, boolean up) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        ClanMember actor = require(player, clan, up ? ClanPermission.PROMOTE : ClanPermission.DEMOTE);
        if (actor == null) {
            return;
        }
        ClanMember target = clan.memberByName(targetName);
        if (target == null) {
            msg().send(player, "not-a-member", "player", targetName);
            return;
        }
        RoleTable roles = settings().roles;
        if (!roles.outranks(clan, actor, target)) {
            msg().send(player, "rank-too-low", "player", target.name());
            return;
        }
        RoleSpec next = up ? roles.above(target.role()) : roles.below(target.role());
        if (next == null) {
            msg().send(player, up ? "promote-max" : "demote-min", "player", target.name());
            return;
        }
        boolean actorIsLeader = actor.uuid().equals(clan.owner());
        if (up && !actorIsLeader && next.weight() >= roles.weight(actor.role())) {
            msg().send(player, "promote-above-self");
            return;
        }
        target.role(next.id());
        clan.markDirty();
        Messages.Raw raw = tagRaw(clan).put("role", next.display());
        msg().send(clans().online(clan), up ? "promoted" : "demoted", raw, "player", target.name(), "by", player.getName());
    }

    public void transfer(Player player, String targetName, boolean confirmed) {
        Clan clan = requireClan(player);
        if (clan == null || !requireLeader(player, clan)) {
            return;
        }
        ClanMember target = clan.memberByName(targetName);
        if (target == null) {
            msg().send(player, "not-a-member", "player", targetName);
            return;
        }
        if (target.uuid().equals(player.getUniqueId())) {
            msg().send(player, "transfer-self");
            return;
        }
        if (!confirmed) {
            confirms.remove(player.getUniqueId());
            confirm(player, "transfer", target.uuid(), "confirm-transfer", tagRaw(clan), "player", target.name());
            return;
        }
        if (!confirm(player, "transfer", target.uuid(), "confirm-transfer", tagRaw(clan), "player", target.name())) {
            return;
        }
        transferCore(clan, target);
        msg().send(clans().online(clan), "transferred", tagRaw(clan), "player", target.name(), "old", player.getName());
    }

    public void transferCore(Clan clan, ClanMember target) {
        RoleTable roles = settings().roles;
        ClanMember old = clan.member(clan.owner());
        if (old != null) {
            RoleSpec below = roles.below(RoleTable.LEADER);
            old.role(below == null ? roles.defaultRole() : below.id());
        }
        target.role(RoleTable.LEADER);
        clan.owner(target.uuid());
        plugin.storage().save(clan);
    }

    // ---- settings ----

    public void rename(Player player, String newName) {
        Clan clan = requireClan(player);
        if (clan == null || !requireLeader(player, clan)) {
            return;
        }
        if (newName.equalsIgnoreCase(clan.name())) {
            if (!newName.equals(clan.name()) && settings().nameRules.check(newName, false) == TagRules.Result.OK) {
                clans().rename(clan, newName);
                msg().send(clans().online(clan), "renamed", tagRaw(clan), "clan", newName);
            }
            return;
        }
        if (!nameOk(player, newName) || !charge(player, player.hasPermission("rexclans.bypass.cost") ? 0D : settings().renameCost)) {
            return;
        }
        clans().rename(clan, newName);
        plugin.storage().save(clan);
        msg().send(clans().online(clan), "renamed", tagRaw(clan), "clan", newName);
    }

    public void tag(Player player, String newTag) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        if (!tagOk(player, newTag, clan)) {
            return;
        }
        if (!charge(player, player.hasPermission("rexclans.bypass.cost") ? 0D : settings().tagChangeCost)) {
            return;
        }
        clans().retag(clan, newTag);
        plugin.storage().save(clan);
        msg().send(clans().online(clan), "tag-changed", tagRaw(clan), "player", player.getName());
    }

    public void description(Player player, String text) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        String value = clean(text);
        if (value.length() > settings().descriptionMax) {
            msg().send(player, "text-too-long", "max", String.valueOf(settings().descriptionMax));
            return;
        }
        clan.description(value);
        msg().send(player, "description-set", "description", value);
    }

    public void motd(Player player, String text) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        String value = text == null || text.equalsIgnoreCase("clear") ? "" : clean(text);
        if (value.length() > settings().motdMax) {
            msg().send(player, "text-too-long", "max", String.valueOf(settings().motdMax));
            return;
        }
        clan.motd(value);
        if (value.isEmpty()) {
            msg().send(player, "motd-cleared");
        } else {
            msg().send(clans().online(clan), "motd-set", null, "player", player.getName(), "motd", value);
        }
    }

    private static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('§', ' ').replaceAll("\\s+", " ").trim();
    }

    public void joinMode(Player player, String mode) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        JoinMode parsed = JoinMode.parse(mode, null);
        if (parsed == null) {
            msg().send(player, "mode-usage");
            return;
        }
        clan.joinMode(parsed);
        msg().send(clans().online(clan), "mode-set", null, "mode", settings().message("mode-" + parsed.key()),
                "player", player.getName());
    }

    public void cycleJoinMode(Player player) {
        Clan clan = clans().clanOf(player);
        if (clan == null) {
            return;
        }
        JoinMode next = JoinMode.values()[(clan.joinMode().ordinal() + 1) % JoinMode.values().length];
        joinMode(player, next.key());
    }

    public void friendlyFire(Player player, Boolean value) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        if (!settings().allowFriendlyFireToggle) {
            msg().send(player, "ff-locked");
            return;
        }
        boolean next = value == null ? !clan.friendlyFire() : value;
        clan.friendlyFire(next);
        msg().send(clans().online(clan), next ? "ff-on" : "ff-off", null, "player", player.getName());
    }

    public void allyFriendlyFire(Player player, Boolean value) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETTINGS) == null) {
            return;
        }
        boolean next = value == null ? !clan.allyFriendlyFire() : value;
        clan.allyFriendlyFire(next);
        msg().send(clans().online(clan), next ? "ally-ff-on" : "ally-ff-off", null, "player", player.getName());
    }

    public void setPermission(Player player, String role, ClanPermission permission, boolean allowed) {
        Clan clan = requireClan(player);
        if (clan == null || !requireLeader(player, clan)) {
            return;
        }
        RoleTable roles = settings().roles;
        if (!roles.exists(role) || role.equalsIgnoreCase(RoleTable.LEADER)) {
            msg().send(player, "role-not-found", "role", role);
            return;
        }
        RoleSpec spec = roles.get(role);
        Set<ClanPermission> current = EnumSet.noneOf(ClanPermission.class);
        current.addAll(roles.permissions(clan, spec.id()));
        if (allowed) {
            current.add(permission);
        } else {
            current.remove(permission);
        }
        clan.roleOverride(spec.id(), current.equals(spec.permissions()) ? null : current);
        msg().send(player, allowed ? "permission-granted" : "permission-removed",
                Messages.raw().put("role", spec.display()), "permission", permission.key());
    }

    public void resetPermissions(Player player) {
        Clan clan = requireClan(player);
        if (clan == null || !requireLeader(player, clan)) {
            return;
        }
        for (RoleSpec spec : settings().roles.ordered()) {
            if (clan.roleOverride(spec.id()) != null) {
                clan.roleOverride(spec.id(), null);
            }
        }
        msg().send(player, "permissions-reset");
    }

    // ---- bank ----

    public void bank(Player player) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        double limit = clans().bankLimit(clan);
        msg().send(player, "bank-balance", tagRaw(clan), "balance", settings().money(clan.bank()),
                "limit", limit <= 0D ? settings().message("unlimited") : settings().money(limit),
                "escrow", settings().money(clan.escrow()));
    }

    public void deposit(Player player, String amountText) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        ClanMember member = require(player, clan, ClanPermission.DEPOSIT);
        if (member == null) {
            return;
        }
        if (!plugin.vault().enabled()) {
            msg().send(player, "no-economy");
            return;
        }
        double amount = amountText.equalsIgnoreCase("all")
                ? Clan.round(Math.floor(plugin.vault().balance(player) * 100D) / 100D)
                : me.rexsystems.rexClans.logic.Money.parse(amountText);
        if (amount <= 0D) {
            msg().send(player, "invalid-amount", "input", amountText);
            return;
        }
        if (amount < settings().minDeposit) {
            msg().send(player, "deposit-min", "amount", settings().money(settings().minDeposit));
            return;
        }
        double limit = clans().bankLimit(clan);
        synchronized (clan) {
            if (limit > 0D && clan.bank() + amount > limit) {
                double room = Math.max(0D, limit - clan.bank());
                msg().send(player, "bank-full", "limit", settings().money(limit), "room", settings().money(room));
                return;
            }
            if (!plugin.vault().has(player, amount) || !plugin.vault().withdraw(player, amount)) {
                msg().send(player, "not-enough-money", "amount", settings().money(amount));
                return;
            }
            clan.bank(clan.bank() + amount);
            member.deposited(member.deposited() + amount);
            clan.log(new BankEntry(System.currentTimeMillis(), player.getName(), "deposit", amount, clan.bank()));
        }
        msg().send(clans().online(clan), "deposited", null, "player", player.getName(), "amount", settings().money(amount),
                "balance", settings().money(clan.bank()));
        Sounds.play(player, settings(), "bank");
    }

    public void withdraw(Player player, String amountText) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        ClanMember member = require(player, clan, ClanPermission.WITHDRAW);
        if (member == null) {
            return;
        }
        if (!plugin.vault().enabled()) {
            msg().send(player, "no-economy");
            return;
        }
        double amount = amountText.equalsIgnoreCase("all") ? clan.bank() : me.rexsystems.rexClans.logic.Money.parse(amountText);
        if (amount <= 0D) {
            msg().send(player, "invalid-amount", "input", amountText);
            return;
        }
        synchronized (clan) {
            if (clan.bank() < amount) {
                msg().send(player, "bank-not-enough", "balance", settings().money(clan.bank()));
                return;
            }
            clan.bank(clan.bank() - amount);
            if (!plugin.vault().deposit(player, amount)) {
                clan.bank(clan.bank() + amount);
                msg().send(player, "no-economy");
                return;
            }
            member.deposited(member.deposited() - amount);
            clan.log(new BankEntry(System.currentTimeMillis(), player.getName(), "withdraw", -amount, clan.bank()));
        }
        msg().send(clans().online(clan), "withdrew", null, "player", player.getName(), "amount", settings().money(amount),
                "balance", settings().money(clan.bank()));
        Sounds.play(player, settings(), "bank");
    }

    public void bankLog(Player player) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        List<BankEntry> log = clan.bankLog();
        if (log.isEmpty()) {
            msg().send(player, "bank-log-empty");
            return;
        }
        msg().send(player, "bank-log-header");
        SimpleDateFormat format = new SimpleDateFormat(settings().dateTimeFormat);
        for (BankEntry entry : log.subList(0, Math.min(10, log.size()))) {
            String type = settings().message("bank-type-" + entry.type());
            msg().send(player, entry.amount() >= 0 ? "bank-log-in" : "bank-log-out",
                    Messages.raw().put("type", type.startsWith("<red>Missing") ? entry.type() : type),
                    "time", format.format(new Date(entry.time())), "player", entry.actor(),
                    "amount", settings().money(Math.abs(entry.amount())), "balance", settings().money(entry.balanceAfter()));
        }
    }

    // ---- homes and chest ----

    public void setHome(Player player, String name) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETHOME) == null) {
            return;
        }
        String homeName = name == null || name.isBlank() ? "home" : name.toLowerCase(Locale.ROOT);
        if (!homeName.matches("[a-z0-9_-]{1,16}")) {
            msg().send(player, "home-bad-name");
            return;
        }
        if (settings().homeDisabledWorlds.contains(player.getWorld().getName().toLowerCase(Locale.ROOT))) {
            msg().send(player, "home-world-disabled");
            return;
        }
        int max = clans().maxHomes(clan);
        if (clan.home(homeName) == null && clan.homes().size() >= max) {
            msg().send(player, max <= 1 && clan.homes().size() == 1 ? "home-limit-one" : "home-limit",
                    "max", String.valueOf(max), "home", clan.homes().keySet().iterator().next());
            return;
        }
        Location location = player.getLocation();
        clan.putHome(new Home(homeName, location.getWorld().getName(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), System.currentTimeMillis(), player.getName()));
        msg().send(clans().online(clan), "home-set", null, "home", homeName, "player", player.getName());
    }

    public void delHome(Player player, String name) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.SETHOME) == null) {
            return;
        }
        String homeName = name == null || name.isBlank() ? "home" : name;
        if (clan.removeHome(homeName) == null) {
            msg().send(player, "home-not-found", "home", homeName);
            return;
        }
        msg().send(player, "home-deleted", "home", homeName);
    }

    public void home(Player player, String name) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.HOME) == null) {
            return;
        }
        if (clan.homes().isEmpty()) {
            msg().send(player, "home-none");
            return;
        }
        Home home;
        if (name == null || name.isBlank()) {
            home = clan.home("home");
            if (home == null) {
                home = clan.homes().values().stream().min(Comparator.comparingLong(Home::createdAt)).orElse(null);
            }
        } else {
            home = clan.home(name);
        }
        if (home == null) {
            msg().send(player, "home-not-found", "home", name == null ? "home" : name);
            return;
        }
        plugin.homes().teleport(player, home, player.hasPermission("rexclans.bypass.home"));
    }

    public void homes(Player player) {
        Clan clan = requireClan(player);
        if (clan == null) {
            return;
        }
        if (clan.homes().isEmpty()) {
            msg().send(player, "home-none");
            return;
        }
        msg().send(player, "homes-header", "amount", String.valueOf(clan.homes().size()),
                "max", String.valueOf(clans().maxHomes(clan)));
        for (Home home : clan.homes().values()) {
            msg().send(player, "homes-line", "home", home.name(), "world", home.world(),
                    "x", String.valueOf((int) Math.floor(home.x())), "y", String.valueOf((int) Math.floor(home.y())),
                    "z", String.valueOf((int) Math.floor(home.z())));
        }
    }

    public void chest(Player player) {
        if (!settings().chestEnabled) {
            msg().send(player, "chest-disabled");
            return;
        }
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.CHEST) == null) {
            return;
        }
        plugin.chests().open(player, clan);
    }

    // ---- relations ----

    public void ally(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.RELATIONS) == null) {
            return;
        }
        Clan target = clans().find(targetName);
        if (target == null) {
            msg().send(player, "clan-not-found", "clan", targetName);
            return;
        }
        if (target.id().equals(clan.id())) {
            msg().send(player, "relation-self");
            return;
        }
        if (clan.isAlly(target.id())) {
            msg().send(player, "already-allies", "clan", target.name());
            return;
        }
        if (plugin.wars().atWar(clan.id(), target.id())) {
            msg().send(player, "ally-at-war", "clan", target.name());
            return;
        }
        if (clan.allies().size() >= clans().maxAllies(clan)) {
            msg().send(player, "ally-limit", "max", String.valueOf(clans().maxAllies(clan)));
            return;
        }
        long now = System.currentTimeMillis();
        if (clans().allyRequests.consume(target.id(), clan.id(), now)) {
            if (target.allies().size() >= clans().maxAllies(target)) {
                msg().send(player, "ally-limit-other", "clan", target.name());
                return;
            }
            clan.addAlly(target.id());
            target.addAlly(clan.id());
            target.removeEnemy(clan.id());
            Messages.Raw raw = tagRaw(clan).put("other_tag", plugin.format().tag(target));
            msg().send(clans().online(clan), "allied", raw, "clan", target.name());
            msg().send(clans().online(target), "allied", Messages.raw().put("other_tag", plugin.format().tag(clan)),
                    "clan", clan.name());
            return;
        }
        if (clans().allyRequests.has(clan.id(), target.id(), now)) {
            msg().send(player, "ally-request-already", "clan", target.name());
            return;
        }
        clans().allyRequests.add(clan.id(), target.id(), now, settings().allyRequestSeconds * 1000L);
        msg().send(player, "ally-request-sent", "clan", target.name());
        for (Player officer : clans().online(target)) {
            if (settings().roles.has(target, target.member(officer.getUniqueId()), ClanPermission.RELATIONS)) {
                msg().send(officer, "ally-request-received", tagRaw(clan), "clan", clan.name(),
                        "seconds", String.valueOf(settings().allyRequestSeconds));
                Sounds.play(officer, settings(), "invite");
            }
        }
    }

    public void unally(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.RELATIONS) == null) {
            return;
        }
        Clan target = clans().find(targetName);
        if (target == null || !clan.isAlly(target.id())) {
            msg().send(player, "not-allies", "clan", targetName);
            return;
        }
        clan.removeAlly(target.id());
        target.removeAlly(clan.id());
        msg().send(clans().online(clan), "unallied", null, "clan", target.name());
        msg().send(clans().online(target), "unallied", null, "clan", clan.name());
    }

    public void enemy(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.RELATIONS) == null) {
            return;
        }
        Clan target = clans().find(targetName);
        if (target == null) {
            msg().send(player, "clan-not-found", "clan", targetName);
            return;
        }
        if (target.id().equals(clan.id())) {
            msg().send(player, "relation-self");
            return;
        }
        if (clan.isEnemy(target.id())) {
            msg().send(player, "already-enemies", "clan", target.name());
            return;
        }
        boolean wasAlly = clan.isAlly(target.id());
        clan.addEnemy(target.id());
        if (wasAlly) {
            target.removeAlly(clan.id());
        }
        msg().send(clans().online(clan), "enemy-set", null, "clan", target.name());
        msg().send(clans().online(target), "enemy-declared", tagRaw(clan), "clan", clan.name());
    }

    public void neutral(Player player, String targetName) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.RELATIONS) == null) {
            return;
        }
        Clan target = clans().find(targetName);
        if (target == null) {
            msg().send(player, "clan-not-found", "clan", targetName);
            return;
        }
        boolean changed = clan.removeEnemy(target.id());
        if (clan.removeAlly(target.id())) {
            target.removeAlly(clan.id());
            changed = true;
        }
        if (!changed) {
            msg().send(player, "already-neutral", "clan", target.name());
            return;
        }
        msg().send(clans().online(clan), "neutral-set", null, "clan", target.name());
    }

    // ---- upgrades ----

    public void upgrade(Player player, UpgradeType type) {
        Clan clan = requireClan(player);
        if (clan == null || require(player, clan, ClanPermission.UPGRADE) == null) {
            return;
        }
        if (type == UpgradeType.CHEST && !settings().chestEnabled) {
            msg().send(player, "chest-disabled");
            return;
        }
        String display = settings().upgradeInfo.get(type).display();
        int tier = clan.upgrade(type);
        UpgradeTier next = settings().upgrades.next(type, tier);
        if (next == null) {
            msg().send(player, "upgrade-max", Messages.raw().put("upgrade", display));
            return;
        }
        int level = clans().level(clan);
        if (level < next.requiredLevel()) {
            msg().send(player, "upgrade-level", Messages.raw().put("upgrade", display),
                    "level", String.valueOf(next.requiredLevel()));
            return;
        }
        if (type == UpgradeType.CHEST && plugin.chests().inUse(clan) && SchedulerUtils.isFolia()) {
            msg().send(player, "chest-busy");
            return;
        }
        synchronized (clan) {
            if (clan.bank() < next.cost()) {
                msg().send(player, "upgrade-money", Messages.raw().put("upgrade", display),
                        "cost", settings().money(next.cost()), "balance", settings().money(clan.bank()));
                return;
            }
            if (type == UpgradeType.CHEST) {
                plugin.chests().closeAll(clan);
            }
            clan.bank(clan.bank() - next.cost());
            if (next.cost() > 0D) {
                clan.log(new BankEntry(System.currentTimeMillis(), player.getName(), "upgrade", -next.cost(), clan.bank()));
            }
            clan.upgrade(type, tier + 1);
        }
        plugin.storage().save(clan);
        msg().send(clans().online(clan), "upgraded", Messages.raw().put("upgrade", display), "player", player.getName(),
                "value", formatUpgradeValue(type, next.value()), "tier", String.valueOf(tier + 1));
        Sounds.play(player, settings(), "upgrade");
    }

    public String formatUpgradeValue(UpgradeType type, double value) {
        return switch (type) {
            case BANK -> value <= 0D ? settings().message("unlimited") : settings().money(value);
            case XP_BOOST -> "+" + me.rexsystems.rexClans.logic.Money.format(value, false) + "%";
            case CHEST -> (int) value + " " + settings().message("word-rows");
            default -> String.valueOf((int) value);
        };
    }

    // ---- information ----

    public void info(CommandSender sender, Clan clan) {
        Settings settings = settings();
        ClanMember leader = clan.member(clan.owner());
        List<String> online = new ArrayList<>();
        List<String> offline = new ArrayList<>();
        RoleTable roles = settings.roles;
        List<ClanMember> members = new ArrayList<>(clan.members());
        members.sort(Comparator.comparingInt((ClanMember member) -> member.uuid().equals(clan.owner())
                ? Integer.MAX_VALUE : roles.weight(member.role())).reversed().thenComparing(ClanMember::name,
                String.CASE_INSENSITIVE_ORDER));
        for (ClanMember member : members) {
            Player player = Bukkit.getPlayer(member.uuid());
            if (player != null && (!(sender instanceof Player viewer) || viewer.canSee(player))) {
                online.add(TextParser.escapeValue(member.name()));
            } else {
                offline.add(TextParser.escapeValue(member.name()));
            }
        }
        String separator = settings.message("info-member-separator");
        String memberList = (online.isEmpty() ? "" : settings.message("info-online-color") + String.join(separator, online))
                + (online.isEmpty() || offline.isEmpty() ? "" : separator)
                + (offline.isEmpty() ? "" : settings.message("info-offline-color") + String.join(separator, offline));
        int level = clans().level(clan);
        long remaining = settings.levels.remaining(clan.xp());
        Leaderboard board = plugin.leaderboard().current();
        int rank = board.position(TopMetric.SCORE, clan.id());
        War war = plugin.wars().warOf(clan.id());
        String warText = settings.message("info-no-war");
        if (war != null) {
            Clan enemy = clans().get(war.opponent(clan.id()));
            warText = settings.message("info-war").replace("{enemy}", enemy == null ? "?" : TextParser.escapeValue(enemy.name()))
                    .replace("{score}", war.score(clan.id()) + " - " + war.score(war.opponent(clan.id())));
        }
        Messages.Raw raw = tagRaw(clan)
                .put("members_list", memberList.isEmpty() ? "-" : memberList)
                .put("allies", names(clan.allies()))
                .put("enemies", names(clan.enemies()))
                .put("mode", settings.message("mode-" + clan.joinMode().key()))
                .put("war", warText)
                .put("leader_role", roles.get(RoleTable.LEADER).display());
        msg().send(sender, "info", raw,
                "clan", clan.name(),
                "description", clan.description().isBlank() ? "-" : clan.description(),
                "leader", leader == null ? "?" : leader.name(),
                "level", String.valueOf(level),
                "max_level", String.valueOf(settings.levels.maxLevel()),
                "xp", String.valueOf(clan.xp()),
                "xp_next", remaining <= 0 ? "-" : String.valueOf(remaining),
                "members", String.valueOf(clan.size()),
                "max_members", String.valueOf(clans().maxMembers(clan)),
                "online", String.valueOf(online.size()),
                "bank", settings.money(clan.bank()),
                "kills", String.valueOf(clan.kills()),
                "deaths", String.valueOf(clan.deaths()),
                "kdr", String.format(Locale.US, "%.2f", clan.kdr()),
                "war_wins", String.valueOf(clan.warWins()),
                "war_losses", String.valueOf(clan.warLosses()),
                "war_draws", String.valueOf(clan.warDraws()),
                "rank", rank <= 0 ? "-" : String.valueOf(rank),
                "created", new SimpleDateFormat(settings.dateFormat).format(new Date(clan.createdAt())));
    }

    private String names(Set<UUID> ids) {
        List<String> list = new ArrayList<>();
        for (UUID id : ids) {
            Clan other = clans().get(id);
            if (other != null) {
                list.add(plugin.format().tag(other) + " " + TextParser.escapeValue(other.name()));
            }
        }
        return list.isEmpty() ? "-" : String.join("<gray>, ", list);
    }

    public void list(CommandSender sender, int page) {
        List<Leaderboard.Entry> entries = plugin.leaderboard().current().top(TopMetric.SCORE);
        List<Clan> sorted = new ArrayList<>();
        for (Leaderboard.Entry entry : entries) {
            Clan clan = clans().get(entry.clan().id());
            if (clan != null) {
                sorted.add(clan);
            }
        }
        for (Clan clan : clans().all()) {
            if (!sorted.contains(clan)) {
                sorted.add(clan);
            }
        }
        if (sorted.isEmpty()) {
            msg().send(sender, "list-empty");
            return;
        }
        int pages = (sorted.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int current = Math.max(1, Math.min(page, pages));
        msg().send(sender, "list-header", "page", String.valueOf(current), "pages", String.valueOf(pages),
                "amount", String.valueOf(sorted.size()));
        for (int i = (current - 1) * PAGE_SIZE; i < Math.min(sorted.size(), current * PAGE_SIZE); i++) {
            Clan clan = sorted.get(i);
            msg().send(sender, "list-line", tagRaw(clan).put("mode", settings().message("mode-" + clan.joinMode().key())),
                    "position", String.valueOf(i + 1), "clan", clan.name(),
                    "level", String.valueOf(clans().level(clan)), "members", String.valueOf(clan.size()),
                    "online", String.valueOf(clans().onlineCount(clan)));
        }
        if (current < pages) {
            msg().send(sender, "list-next", "page", String.valueOf(current + 1));
        }
    }

    public void top(CommandSender sender, TopMetric metric) {
        List<Leaderboard.Entry> entries = plugin.leaderboard().current().top(metric);
        if (entries.isEmpty()) {
            msg().send(sender, "list-empty");
            return;
        }
        msg().send(sender, "top-header", Messages.raw().put("metric", settings().message("metric-" + metric.key())));
        for (Leaderboard.Entry entry : entries.subList(0, Math.min(10, entries.size()))) {
            Clan clan = clans().get(entry.clan().id());
            if (clan == null) {
                continue;
            }
            msg().send(sender, "top-line", tagRaw(clan), "position", String.valueOf(entry.position()),
                    "clan", clan.name(), "value", metricValue(metric, entry.value()));
        }
    }

    public String metricValue(TopMetric metric, double value) {
        return switch (metric) {
            case BANK -> settings().money(value);
            case KDR -> String.format(Locale.US, "%.2f", value);
            case SCORE -> me.rexsystems.rexClans.logic.Money.format(value, false);
            default -> String.valueOf((long) Math.floor(value));
        };
    }

    public void forget(UUID player) {
        confirms.remove(player);
    }
}
