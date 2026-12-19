package me.rexsystems.rexClans.command;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.Money;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.menu.BrowserMenu;
import me.rexsystems.rexClans.menu.MainMenu;
import me.rexsystems.rexClans.menu.MembersMenu;
import me.rexsystems.rexClans.menu.PermissionsMenu;
import me.rexsystems.rexClans.menu.TopMenu;
import me.rexsystems.rexClans.menu.UpgradesMenu;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.model.UpgradeType;
import me.rexsystems.rexClans.service.ChatService;
import me.rexsystems.rexClans.service.ClanActions;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /clan and every subcommand. */
public final class ClanCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("help", "create", "disband", "leave", "info", "list", "top",
            "menu", "members", "invite", "uninvite", "join", "deny", "requests", "kick", "promote", "demote", "transfer",
            "rename", "tag", "desc", "motd", "mode", "ff", "allyff", "bank", "deposit", "withdraw", "sethome",
            "delhome", "home", "homes", "chest", "ally", "unally", "enemy", "neutral", "war", "upgrade", "upgrades",
            "perms", "chat");

    private final RexClans plugin;

    public ClanCommand(RexClans plugin) {
        this.plugin = plugin;
    }

    private ClanActions actions() {
        return plugin.actions();
    }

    private Messages msg() {
        return plugin.messages();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (!sender.hasPermission("rexclans.use")) {
            msg().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                openMenu(player);
            } else {
                msg().send(sender, "help");
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help", "?" -> {
                msg().send(sender, "help");
                return true;
            }
            case "info", "who", "show" -> {
                info(sender, args);
                return true;
            }
            case "list" -> {
                actions().list(sender, args.length > 1 ? parseInt(args[1], 1) : 1);
                return true;
            }
            case "top", "leaderboard" -> {
                TopMetric metric = args.length > 1 ? TopMetric.parse(args[1]) : TopMetric.SCORE;
                if (metric == null) {
                    msg().send(sender, "top-usage");
                    return true;
                }
                if (sender instanceof Player player && args.length == 1) {
                    new TopMenu(plugin, player, metric).open();
                } else {
                    actions().top(sender, metric);
                }
                return true;
            }
            default -> {
            }
        }
        if (!(sender instanceof Player player)) {
            msg().send(sender, "players-only");
            return true;
        }
        String rest = args.length > 1 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "";
        switch (sub) {
            case "create" -> {
                if (args.length < 3) {
                    msg().send(player, "usage", "usage", "/clan create <name> <tag>");
                } else {
                    actions().create(player, args[1], args[2]);
                }
            }
            case "disband" -> actions().disband(player, args.length > 1 && args[1].equalsIgnoreCase("confirm"));
            case "leave" -> actions().leave(player, args.length > 1 && args[1].equalsIgnoreCase("confirm"));
            case "menu", "gui" -> openMenu(player);
            case "members" -> {
                Clan clan = actions().requireClan(player);
                if (clan != null) {
                    new MembersMenu(plugin, player, clan, 0).open();
                }
            }
            case "invite" -> needArg(player, args, "/clan invite <player>", () -> actions().invite(player, args[1]));
            case "uninvite" -> needArg(player, args, "/clan uninvite <player>", () -> actions().uninvite(player, args[1]));
            case "join", "accept" -> {
                if (args.length < 2) {
                    List<UUID> invites = plugin.clans().invites.to(player.getUniqueId(), System.currentTimeMillis());
                    if (invites.size() == 1 && plugin.clans().get(invites.get(0)) != null) {
                        actions().joinCommand(player, plugin.clans().get(invites.get(0)).name());
                    } else if (plugin.clans().clanOf(player) == null) {
                        new BrowserMenu(plugin, player, 0).open();
                    } else {
                        msg().send(player, "usage", "usage", "/clan join <clan>");
                    }
                } else {
                    actions().joinCommand(player, args[1]);
                }
            }
            case "deny", "decline" -> needArg(player, args, "/clan deny <clan>", () -> actions().denyInvite(player, args[1]));
            case "requests" -> {
                if (args.length >= 3 && args[1].equalsIgnoreCase("accept")) {
                    actions().acceptRequest(player, args[2]);
                } else if (args.length >= 3 && args[1].equalsIgnoreCase("deny")) {
                    actions().denyRequest(player, args[2]);
                } else {
                    actions().requests(player);
                }
            }
            case "kick" -> needArg(player, args, "/clan kick <player>", () -> actions().kick(player, args[1]));
            case "promote" -> needArg(player, args, "/clan promote <player>", () -> actions().promote(player, args[1]));
            case "demote" -> needArg(player, args, "/clan demote <player>", () -> actions().demote(player, args[1]));
            case "transfer", "setleader" -> needArg(player, args, "/clan transfer <player>",
                    () -> actions().transfer(player, args[1], args.length > 2 && args[2].equalsIgnoreCase("confirm")));
            case "rename" -> needArg(player, args, "/clan rename <name>", () -> actions().rename(player, args[1]));
            case "tag" -> needArg(player, args, "/clan tag <tag>", () -> actions().tag(player, args[1]));
            case "desc", "description" -> needArg(player, args, "/clan desc <text>", () -> actions().description(player, rest));
            case "motd" -> needArg(player, args, "/clan motd <text|clear>", () -> actions().motd(player, rest));
            case "mode" -> needArg(player, args, "/clan mode <invite|request|open>", () -> actions().joinMode(player, args[1]));
            case "ff", "friendlyfire" -> actions().friendlyFire(player, args.length > 1 ? onOff(args[1]) : null);
            case "allyff" -> actions().allyFriendlyFire(player, args.length > 1 ? onOff(args[1]) : null);
            case "bank" -> bank(player, args);
            case "deposit", "d" -> needArg(player, args, "/clan deposit <amount|all>", () -> actions().deposit(player, args[1]));
            case "withdraw", "w" -> needArg(player, args, "/clan withdraw <amount|all>", () -> actions().withdraw(player, args[1]));
            case "sethome" -> actions().setHome(player, args.length > 1 ? args[1] : null);
            case "delhome" -> actions().delHome(player, args.length > 1 ? args[1] : null);
            case "home" -> actions().home(player, args.length > 1 ? args[1] : null);
            case "homes" -> actions().homes(player);
            case "chest", "vault" -> actions().chest(player);
            case "ally" -> needArg(player, args, "/clan ally <clan>", () -> actions().ally(player, args[1]));
            case "unally" -> needArg(player, args, "/clan unally <clan>", () -> actions().unally(player, args[1]));
            case "enemy", "rival" -> needArg(player, args, "/clan enemy <clan>", () -> actions().enemy(player, args[1]));
            case "neutral" -> needArg(player, args, "/clan neutral <clan>", () -> actions().neutral(player, args[1]));
            case "war" -> war(player, args);
            case "upgrade", "upgrades" -> {
                Clan clan = actions().requireClan(player);
                if (clan == null) {
                    return true;
                }
                if (args.length < 2) {
                    new UpgradesMenu(plugin, player, clan).open();
                    return true;
                }
                UpgradeType type = UpgradeType.parse(args[1]);
                if (type == null) {
                    msg().send(player, "upgrade-unknown", "types", upgradeNames());
                } else {
                    actions().upgrade(player, type);
                }
            }
            case "perms", "permissions" -> {
                Clan clan = actions().requireClan(player);
                if (clan != null && actions().requireLeader(player, clan)) {
                    new PermissionsMenu(plugin, player, clan, null).open();
                }
            }
            case "chat", "c" -> chat(player, args);
            default -> msg().send(player, "unknown-subcommand");
        }
        return true;
    }

    private void openMenu(Player player) {
        Clan clan = plugin.clans().clanOf(player);
        if (clan == null) {
            new BrowserMenu(plugin, player, 0).open();
        } else {
            new MainMenu(plugin, player, clan).open();
        }
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            if (!(sender instanceof Player player)) {
                msg().send(sender, "usage", "usage", "/clan info <clan|player>");
                return;
            }
            Clan clan = actions().requireClan(player);
            if (clan != null) {
                actions().info(sender, clan);
            }
            return;
        }
        Clan clan = plugin.clans().find(args[1]);
        if (clan == null) {
            OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target != null) {
                clan = plugin.clans().clanOf(target.getUniqueId());
            }
        }
        if (clan == null) {
            msg().send(sender, "clan-not-found", "clan", args[1]);
            return;
        }
        actions().info(sender, clan);
    }

    private void bank(Player player, String[] args) {
        if (args.length < 2) {
            actions().bank(player);
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "deposit", "d", "add" -> {
                if (args.length < 3) {
                    msg().send(player, "usage", "usage", "/clan bank deposit <amount|all>");
                } else {
                    actions().deposit(player, args[2]);
                }
            }
            case "withdraw", "w", "take" -> {
                if (args.length < 3) {
                    msg().send(player, "usage", "usage", "/clan bank withdraw <amount|all>");
                } else {
                    actions().withdraw(player, args[2]);
                }
            }
            case "log", "history" -> actions().bankLog(player);
            default -> actions().bank(player);
        }
    }

    private void war(Player player, String[] args) {
        Clan clan = actions().requireClan(player);
        if (clan == null) {
            return;
        }
        String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "status";
        if (action.equals("status")) {
            warStatus(player, clan);
            return;
        }
        if (actions().require(player, clan, ClanPermission.WAR) == null) {
            return;
        }
        switch (action) {
            case "declare", "start", "challenge" -> {
                if (args.length < 3) {
                    msg().send(player, "usage", "usage", "/clan war declare <clan> [wager]");
                    return;
                }
                Clan target = plugin.clans().find(args[2]);
                if (target == null) {
                    msg().send(player, "clan-not-found", "clan", args[2]);
                    return;
                }
                double wager = 0D;
                if (args.length > 3) {
                    wager = Money.parse(args[3]);
                    if (wager <= 0D) {
                        msg().send(player, "invalid-amount", "input", args[3]);
                        return;
                    }
                }
                plugin.wars().declare(player, clan, target, wager);
            }
            case "accept" -> warTarget(player, clan, args, true);
            case "deny", "decline" -> warTarget(player, clan, args, false);
            case "surrender", "forfeit" -> plugin.wars().surrender(player, clan);
            default -> msg().send(player, "usage", "usage", "/clan war <declare|accept|deny|surrender|status>");
        }
    }

    private void warTarget(Player player, Clan clan, String[] args, boolean accept) {
        Clan from;
        if (args.length < 3) {
            List<UUID> incoming = plugin.wars().incoming(clan.id());
            if (incoming.size() != 1) {
                msg().send(player, "usage", "usage", "/clan war " + (accept ? "accept" : "deny") + " <clan>");
                return;
            }
            from = plugin.clans().get(incoming.get(0));
        } else {
            from = plugin.clans().find(args[2]);
        }
        if (from == null) {
            msg().send(player, "clan-not-found", "clan", args.length > 2 ? args[2] : "?");
            return;
        }
        if (accept) {
            plugin.wars().accept(player, clan, from);
        } else {
            plugin.wars().deny(player, clan, from);
        }
    }

    private void warStatus(Player player, Clan clan) {
        War war = plugin.wars().warOf(clan.id());
        if (war == null) {
            List<UUID> incoming = plugin.wars().incoming(clan.id());
            if (incoming.isEmpty()) {
                msg().send(player, "war-none");
            } else {
                for (UUID id : incoming) {
                    Clan from = plugin.clans().get(id);
                    if (from != null) {
                        msg().send(player, "war-pending", "clan", from.name());
                    }
                }
            }
            return;
        }
        Clan enemy = plugin.clans().get(war.opponent(clan.id()));
        long end = war.state() == War.State.PREPARING ? war.startsAt() : war.endsAt();
        msg().send(player, war.state() == War.State.PREPARING ? "war-status-preparing" : "war-status",
                "enemy", enemy == null ? "?" : enemy.name(),
                "score", String.valueOf(war.score(clan.id())),
                "enemy_score", String.valueOf(war.score(war.opponent(clan.id()))),
                "target", String.valueOf(war.killTarget()),
                "time", me.rexsystems.rexClans.logic.TimeFormat.clock(Math.max(0L, (end - System.currentTimeMillis()) / 1000L)),
                "wager", plugin.settings().money(war.wager()));
    }

    private void chat(Player player, String[] args) {
        if (actions().requireClan(player) == null) {
            return;
        }
        ChatService.Channel current = plugin.chat().mode(player.getUniqueId());
        ChatService.Channel next;
        if (args.length > 1) {
            next = switch (args[1].toLowerCase(Locale.ROOT)) {
                case "clan", "c" -> ChatService.Channel.CLAN;
                case "ally", "a" -> ChatService.Channel.ALLY;
                default -> ChatService.Channel.PUBLIC;
            };
        } else {
            next = switch (current) {
                case PUBLIC -> ChatService.Channel.CLAN;
                case CLAN -> ChatService.Channel.ALLY;
                case ALLY -> ChatService.Channel.PUBLIC;
            };
        }
        plugin.chat().mode(player.getUniqueId(), next);
        msg().send(player, "chat-mode-" + next.name().toLowerCase(Locale.ROOT));
    }

    private void needArg(Player player, String[] args, String usage, Runnable action) {
        if (args.length < 2) {
            msg().send(player, "usage", "usage", usage);
            return;
        }
        action.run();
    }

    private static Boolean onOff(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "on", "true", "enable", "yes" -> true;
            case "off", "false", "disable", "no" -> false;
            default -> null;
        };
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static String upgradeNames() {
        List<String> names = new ArrayList<>();
        for (UpgradeType type : UpgradeType.values()) {
            names.add(type.key());
        }
        return String.join(", ", names);
    }

    // ---- tab completion ----

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
                                      @NotNull String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        Clan own = sender instanceof Player player ? plugin.clans().clanOf(player) : null;
        if (args.length == 2) {
            return switch (sub) {
                case "invite" -> filter(onlineWithoutClan(), args[1]);
                case "kick", "promote", "demote", "transfer", "setleader" -> filter(memberNames(own, sender), args[1]);
                case "info", "who", "show", "join", "accept", "deny", "ally", "unally", "enemy", "neutral" ->
                        filter(clanNames(), args[1]);
                case "top", "leaderboard" -> filter(metrics(), args[1]);
                case "mode" -> filter(List.of("invite", "request", "open"), args[1]);
                case "ff", "allyff" -> filter(List.of("on", "off"), args[1]);
                case "bank" -> filter(List.of("deposit", "withdraw", "log"), args[1]);
                case "deposit", "withdraw" -> filter(List.of("all", "100", "1000", "10k"), args[1]);
                case "home", "delhome" -> own == null ? List.of() : filter(new ArrayList<>(own.homes().keySet()), args[1]);
                case "war" -> filter(List.of("declare", "accept", "deny", "surrender", "status"), args[1]);
                case "upgrade", "upgrades" -> filter(upgradeList(), args[1]);
                case "chat", "c" -> filter(List.of("clan", "ally", "public"), args[1]);
                case "requests" -> filter(List.of("accept", "deny"), args[1]);
                case "disband", "leave" -> filter(List.of("confirm"), args[1]);
                case "motd" -> filter(List.of("clear"), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if (sub.equals("war") && List.of("declare", "accept", "deny").contains(args[1].toLowerCase(Locale.ROOT))) {
                return filter(clanNames(), args[2]);
            }
            if (sub.equals("requests") && own != null) {
                List<String> names = new ArrayList<>();
                for (UUID id : plugin.clans().joinRequests.to(own.id(), System.currentTimeMillis())) {
                    String name = Bukkit.getOfflinePlayer(id).getName();
                    if (name != null) {
                        names.add(name);
                    }
                }
                return filter(names, args[2]);
            }
            if (sub.equals("bank")) {
                return filter(List.of("all", "100", "1000", "10k"), args[2]);
            }
        }
        return List.of();
    }

    static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }

    private List<String> clanNames() {
        List<String> names = new ArrayList<>();
        for (Clan clan : plugin.clans().all()) {
            names.add(clan.name());
        }
        return names;
    }

    private List<String> onlineWithoutClan() {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.clans().clanOf(player) == null) {
                names.add(player.getName());
            }
        }
        return names;
    }

    private static List<String> memberNames(Clan clan, CommandSender sender) {
        List<String> names = new ArrayList<>();
        if (clan == null) {
            return names;
        }
        for (ClanMember member : clan.members()) {
            if (!(sender instanceof Player player) || !member.uuid().equals(player.getUniqueId())) {
                names.add(member.name());
            }
        }
        return names;
    }

    private static List<String> metrics() {
        List<String> names = new ArrayList<>();
        for (TopMetric metric : TopMetric.values()) {
            names.add(metric.key());
        }
        return names;
    }

    private static List<String> upgradeList() {
        List<String> names = new ArrayList<>();
        for (UpgradeType type : UpgradeType.values()) {
            names.add(type.key());
        }
        return names;
    }
}
