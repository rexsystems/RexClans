package me.rexsystems.rexClans.command;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.api.event.ClanMemberLeaveEvent;
import me.rexsystems.rexClans.logic.Money;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.UpgradeType;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /clanadmin. Also the hook for other plugins' reward commands, for example a KOTH
 * reward "clanadmin xp giveplayer {player} 500" gives XP to the winner's clan.
 */
public final class ClanAdminCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("reload", "info", "disband", "setleader", "rename",
            "settag", "kick", "join", "bank", "xp", "level", "upgrade", "chest", "spy", "war", "save");

    private final RexClans plugin;

    public ClanAdminCommand(RexClans plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (!sender.hasPermission("rexclans.admin")) {
            msg().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            msg().send(sender, "admin-help");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                plugin.reload();
                msg().send(sender, "reloaded");
            }
            case "save" -> {
                plugin.chests().snapshot();
                plugin.storage().saveDirty();
                msg().send(sender, "admin-saved");
            }
            case "spy" -> {
                if (!(sender instanceof Player player)) {
                    msg().send(sender, "players-only");
                    return true;
                }
                msg().send(player, plugin.chat().toggleSpy(player.getUniqueId()) ? "spy-on" : "spy-off");
            }
            case "info" -> withClan(sender, args, 1, clan -> plugin.actions().info(sender, clan));
            case "disband" -> withClan(sender, args, 1, clan -> {
                String name = clan.name();
                plugin.actions().disbandCore(clan, null, sender.getName());
                msg().send(sender, "admin-disbanded", "clan", name);
            });
            case "setleader" -> withClan(sender, args, 1, clan -> {
                if (args.length < 3) {
                    usage(sender, "/clanadmin setleader <clan> <player>");
                    return;
                }
                ClanMember member = clan.memberByName(args[2]);
                if (member == null) {
                    msg().send(sender, "not-a-member", "player", args[2]);
                    return;
                }
                plugin.actions().transferCore(clan, member);
                msg().send(sender, "admin-leader-set", "clan", clan.name(), "player", member.name());
            });
            case "rename" -> withClan(sender, args, 1, clan -> {
                if (args.length < 3) {
                    usage(sender, "/clanadmin rename <clan> <name>");
                    return;
                }
                if (plugin.settings().nameRules.check(args[2], false) != TagRules.Result.OK) {
                    msg().send(sender, "admin-bad-value", "value", args[2]);
                    return;
                }
                if (plugin.clans().nameTaken(args[2]) && !args[2].equalsIgnoreCase(clan.name())) {
                    msg().send(sender, "name-taken", "name", args[2]);
                    return;
                }
                plugin.clans().rename(clan, args[2]);
                plugin.storage().save(clan);
                msg().send(sender, "admin-renamed", "clan", args[2]);
            });
            case "settag" -> withClan(sender, args, 1, clan -> {
                if (args.length < 3) {
                    usage(sender, "/clanadmin settag <clan> <tag>");
                    return;
                }
                if (plugin.settings().tagRules.check(args[2], true) != TagRules.Result.OK) {
                    msg().send(sender, "admin-bad-value", "value", args[2]);
                    return;
                }
                if (plugin.clans().tagTaken(args[2], clan)) {
                    msg().send(sender, "tag-taken", "tag", TagRules.plain(args[2]));
                    return;
                }
                plugin.clans().retag(clan, args[2]);
                plugin.storage().save(clan);
                msg().send(sender, "admin-tag-set", Messages.raw().put("tag", plugin.format().tag(clan)), "clan", clan.name());
            });
            case "kick" -> {
                if (args.length < 2) {
                    usage(sender, "/clanadmin kick <player>");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
                Clan clan = target == null ? null : plugin.clans().clanOf(target.getUniqueId());
                if (clan == null) {
                    msg().send(sender, "admin-player-no-clan", "player", args[1]);
                    return true;
                }
                if (target.getUniqueId().equals(clan.owner())) {
                    msg().send(sender, "admin-kick-leader");
                    return true;
                }
                Bukkit.getPluginManager().callEvent(new ClanMemberLeaveEvent(clan, target.getUniqueId(), args[1],
                        ClanMemberLeaveEvent.Reason.ADMIN));
                plugin.clans().removeMember(clan, target.getUniqueId(), false);
                if (target.getPlayer() != null) {
                    plugin.chests().closeFor(target.getPlayer(), clan);
                    plugin.chat().forget(target.getUniqueId());
                }
                plugin.storage().save(clan);
                msg().send(sender, "admin-kicked", "player", args[1], "clan", clan.name());
            }
            case "join" -> {
                if (args.length < 3) {
                    usage(sender, "/clanadmin join <player> <clan>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Clan clan = plugin.clans().find(args[2]);
                if (target == null) {
                    msg().send(sender, "player-offline", "player", args[1]);
                    return true;
                }
                if (clan == null) {
                    msg().send(sender, "clan-not-found", "clan", args[2]);
                    return true;
                }
                if (plugin.clans().clanOf(target) != null) {
                    msg().send(sender, "target-in-clan", "player", target.getName());
                    return true;
                }
                plugin.clans().clearRejoinCooldown(target.getUniqueId());
                if (plugin.clans().addMember(clan, target.getUniqueId(), target.getName(),
                        plugin.settings().roles.defaultRole(), System.currentTimeMillis())) {
                    plugin.storage().save(clan);
                    msg().send(sender, "admin-joined", "player", target.getName(), "clan", clan.name());
                    msg().send(plugin.clans().online(clan), "member-joined",
                            Messages.raw().put("tag", plugin.format().tag(clan)), "player", target.getName(), "clan", clan.name());
                }
            }
            case "bank" -> bank(sender, args);
            case "xp" -> xp(sender, args);
            case "level" -> {
                if (args.length < 4 || !args[1].equalsIgnoreCase("set")) {
                    usage(sender, "/clanadmin level set <clan> <level>");
                    return true;
                }
                withClan(sender, args, 2, clan -> {
                    int level = Math.max(1, Math.min(parseInt(args[3]), plugin.settings().levels.maxLevel()));
                    plugin.xp().set(clan, plugin.settings().levels.xpFor(level));
                    msg().send(sender, "admin-level-set", "clan", clan.name(), "level", String.valueOf(level));
                });
            }
            case "upgrade" -> withClan(sender, args, 1, clan -> {
                if (args.length < 4) {
                    usage(sender, "/clanadmin upgrade <clan> <type> <tier>");
                    return;
                }
                UpgradeType type = UpgradeType.parse(args[2]);
                if (type == null) {
                    msg().send(sender, "admin-bad-value", "value", args[2]);
                    return;
                }
                int tier = Math.max(0, Math.min(parseInt(args[3]), plugin.settings().upgrades.maxTier(type)));
                if (type == UpgradeType.CHEST) {
                    plugin.chests().closeAll(clan);
                }
                clan.upgrade(type, tier);
                plugin.storage().save(clan);
                msg().send(sender, "admin-upgrade-set", "clan", clan.name(), "upgrade", type.key(),
                        "tier", String.valueOf(tier));
            });
            case "chest" -> {
                if (!(sender instanceof Player player)) {
                    msg().send(sender, "players-only");
                    return true;
                }
                withClan(sender, args, 1, clan -> plugin.chests().open(player, clan));
            }
            case "war" -> {
                if (args.length < 3 || !args[1].equalsIgnoreCase("cancel")) {
                    usage(sender, "/clanadmin war cancel <clan>");
                    return true;
                }
                withClan(sender, args, 2, clan -> {
                    War war = plugin.wars().warOf(clan.id());
                    if (war == null) {
                        msg().send(sender, "war-none");
                        return;
                    }
                    plugin.wars().cancel(war, "admin");
                    msg().send(sender, "admin-war-cancelled", "clan", clan.name());
                });
            }
            default -> msg().send(sender, "admin-help");
        }
        return true;
    }

    private void bank(CommandSender sender, String[] args) {
        if (args.length < 4) {
            usage(sender, "/clanadmin bank <give|take|set> <clan> <amount>");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        double amount = args[3].equals("0") ? 0D : Money.parse(args[3]);
        if (amount < 0D) {
            msg().send(sender, "invalid-amount", "input", args[3]);
            return;
        }
        withClan(sender, args, 2, clan -> {
            synchronized (clan) {
                double before = clan.bank();
                switch (action) {
                    case "give", "add" -> clan.bank(before + amount);
                    case "take", "remove" -> clan.bank(before - amount);
                    case "set" -> clan.bank(amount);
                    default -> {
                        usage(sender, "/clanadmin bank <give|take|set> <clan> <amount>");
                        return;
                    }
                }
                clan.log(new BankEntry(System.currentTimeMillis(), sender.getName(), "admin", clan.bank() - before, clan.bank()));
            }
            plugin.storage().save(clan);
            msg().send(sender, "admin-bank", "clan", clan.name(), "balance", plugin.settings().money(clan.bank()));
        });
    }

    private void xp(CommandSender sender, String[] args) {
        if (args.length < 4) {
            usage(sender, "/clanadmin xp <give|giveplayer|take|set> <clan|player> <amount>");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        long amount;
        try {
            amount = Long.parseLong(args[3]);
        } catch (NumberFormatException ignored) {
            msg().send(sender, "invalid-amount", "input", args[3]);
            return;
        }
        if (amount < 0L) {
            msg().send(sender, "invalid-amount", "input", args[3]);
            return;
        }
        if (action.equals("giveplayer")) {
            OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[2]);
            Clan clan = target == null ? null : plugin.clans().clanOf(target.getUniqueId());
            if (clan == null) {
                // Not an error for reward commands: a winner without a clan simply gets nothing.
                msg().send(sender, "admin-player-no-clan", "player", args[2]);
                return;
            }
            plugin.xp().add(clan, amount, false);
            msg().send(sender, "admin-xp", "clan", clan.name(), "xp", String.valueOf(clan.xp()));
            return;
        }
        withClan(sender, args, 2, clan -> {
            switch (action) {
                case "give", "add" -> plugin.xp().add(clan, amount, false);
                case "take", "remove" -> plugin.xp().set(clan, Math.max(0L, clan.xp() - amount));
                case "set" -> plugin.xp().set(clan, amount);
                default -> {
                    usage(sender, "/clanadmin xp <give|giveplayer|take|set> <clan|player> <amount>");
                    return;
                }
            }
            msg().send(sender, "admin-xp", "clan", clan.name(), "xp", String.valueOf(clan.xp()));
        });
    }

    private void withClan(CommandSender sender, String[] args, int index, java.util.function.Consumer<Clan> action) {
        if (args.length <= index) {
            usage(sender, "/clanadmin " + args[0] + " <clan>");
            return;
        }
        Clan clan = plugin.clans().find(args[index]);
        if (clan == null) {
            msg().send(sender, "clan-not-found", "clan", args[index]);
            return;
        }
        action.accept(clan);
    }

    private void usage(CommandSender sender, String usage) {
        msg().send(sender, "usage", "usage", usage);
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
                                      @NotNull String[] args) {
        if (!sender.hasPermission("rexclans.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return ClanCommand.filter(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        List<String> clans = new ArrayList<>();
        for (Clan clan : plugin.clans().all()) {
            clans.add(clan.name());
        }
        if (args.length == 2) {
            return switch (sub) {
                case "info", "disband", "setleader", "rename", "settag", "upgrade", "chest" -> ClanCommand.filter(clans, args[1]);
                case "bank" -> ClanCommand.filter(List.of("give", "take", "set"), args[1]);
                case "xp" -> ClanCommand.filter(List.of("give", "giveplayer", "take", "set"), args[1]);
                case "level" -> ClanCommand.filter(List.of("set"), args[1]);
                case "war" -> ClanCommand.filter(List.of("cancel"), args[1]);
                case "kick", "join" -> null;
                default -> List.of();
            };
        }
        if (args.length == 3) {
            return switch (sub) {
                case "bank", "level", "war", "join" -> ClanCommand.filter(clans, args[2]);
                case "xp" -> args[1].equalsIgnoreCase("giveplayer") ? null : ClanCommand.filter(clans, args[2]);
                case "upgrade" -> {
                    List<String> types = new ArrayList<>();
                    for (UpgradeType type : UpgradeType.values()) {
                        types.add(type.key());
                    }
                    yield ClanCommand.filter(types, args[2]);
                }
                case "setleader" -> {
                    Clan clan = plugin.clans().find(args[1]);
                    List<String> names = new ArrayList<>();
                    if (clan != null) {
                        for (ClanMember member : clan.members()) {
                            if (!member.role().equals(RoleTable.LEADER)) {
                                names.add(member.name());
                            }
                        }
                    }
                    yield ClanCommand.filter(names, args[2]);
                }
                default -> List.of();
            };
        }
        return List.of();
    }
}
