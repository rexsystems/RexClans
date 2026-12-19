package me.rexsystems.rexClans.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.clip.placeholderapi.expansion.Relational;
import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.Leaderboard;
import me.rexsystems.rexClans.logic.LevelTable;
import me.rexsystems.rexClans.logic.TimeFormat;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.Relation;
import me.rexsystems.rexClans.service.Format;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * %rexclans_...% placeholders, plus relational ones for TAB name colors:
 * %rel_rexclans_relation_color% is green for clan mates, aqua for allies and red for enemies.
 */
public final class ClanExpansion extends PlaceholderExpansion implements Relational {

    private final RexClans plugin;
    private final Map<String, String> colorCache = new ConcurrentHashMap<>();

    public ClanExpansion(RexClans plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rexclans";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    public void clearCache() {
        colorCache.clear();
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.startsWith("top_")) {
            return top(key.substring(4));
        }
        if (key.equals("total_clans")) {
            return String.valueOf(plugin.clans().count());
        }
        if (player == null) {
            return "";
        }
        Settings settings = plugin.settings();
        Clan clan = plugin.clans().clanOf(player.getUniqueId());
        if (key.equals("has_clan")) {
            return String.valueOf(clan != null);
        }
        if (key.equals("chat_mode")) {
            return plugin.chat().mode(player.getUniqueId()).name().toLowerCase(Locale.ROOT);
        }
        if (clan == null) {
            return switch (key) {
                case "tag_brackets", "tag_brackets_space", "role", "role_display", "war_enemy" -> "";
                case "level", "xp", "members", "members_online", "kills", "deaths", "player_kills", "player_deaths",
                     "war_wins", "war_losses", "allies", "enemies", "rank", "war_score", "war_enemy_score" -> "0";
                case "at_war" -> "false";
                default -> Format.legacy(settings.noClanText);
            };
        }
        ClanMember member = clan.member(player.getUniqueId());
        LevelTable levels = settings.levels;
        War war = plugin.wars().warOf(clan.id());
        return switch (key) {
            case "name" -> clan.name();
            case "tag" -> Format.legacy(plugin.format().tag(clan));
            case "tag_raw" -> plugin.format().tag(clan);
            case "tag_plain" -> plugin.format().plainTag(clan);
            case "tag_brackets" -> Format.legacy(plugin.format().bracketTag(clan));
            case "tag_brackets_space" -> Format.legacy(plugin.format().bracketTag(clan)) + " ";
            case "description" -> clan.description();
            case "motd" -> clan.motd();
            case "leader" -> {
                ClanMember leader = clan.member(clan.owner());
                yield leader == null ? "" : leader.name();
            }
            case "role" -> member == null ? "" : member.uuid().equals(clan.owner()) ? "leader" : member.role();
            case "role_display" -> Format.legacy(plugin.format().roleDisplay(clan, member));
            case "level" -> String.valueOf(plugin.clans().level(clan));
            case "max_level" -> String.valueOf(levels.maxLevel());
            case "xp" -> String.valueOf(clan.xp());
            case "xp_next" -> String.valueOf(levels.remaining(clan.xp()));
            case "xp_progress" -> String.valueOf((int) Math.floor(levels.progress(clan.xp()) * 100D));
            case "members" -> String.valueOf(clan.size());
            case "members_online" -> String.valueOf(plugin.clans().onlineCount(clan));
            case "max_members" -> String.valueOf(plugin.clans().maxMembers(clan));
            case "bank" -> settings.money(clan.bank());
            case "bank_raw" -> String.valueOf(clan.bank());
            case "kills" -> String.valueOf(clan.kills());
            case "deaths" -> String.valueOf(clan.deaths());
            case "kdr" -> String.format(Locale.US, "%.2f", clan.kdr());
            case "player_kills" -> member == null ? "0" : String.valueOf(member.kills());
            case "player_deaths" -> member == null ? "0" : String.valueOf(member.deaths());
            case "player_kdr" -> member == null ? "0.00" : String.format(Locale.US, "%.2f", member.kdr());
            case "war_wins" -> String.valueOf(clan.warWins());
            case "war_losses" -> String.valueOf(clan.warLosses());
            case "war_draws" -> String.valueOf(clan.warDraws());
            case "allies" -> String.valueOf(clan.allies().size());
            case "enemies" -> String.valueOf(clan.enemies().size());
            case "homes" -> String.valueOf(clan.homes().size());
            case "rank" -> String.valueOf(plugin.leaderboard().current().position(TopMetric.SCORE, clan.id()));
            case "at_war" -> String.valueOf(war != null);
            case "war_enemy" -> {
                Clan enemy = war == null ? null : plugin.clans().get(war.opponent(clan.id()));
                yield enemy == null ? "" : enemy.name();
            }
            case "war_score" -> war == null ? "0" : String.valueOf(war.score(clan.id()));
            case "war_enemy_score" -> war == null ? "0" : String.valueOf(war.score(war.opponent(clan.id())));
            case "war_time" -> {
                if (war == null) {
                    yield "";
                }
                long end = war.state() == War.State.PREPARING ? war.startsAt() : war.endsAt();
                yield TimeFormat.clock(Math.max(0L, (end - System.currentTimeMillis()) / 1000L));
            }
            default -> null;
        };
    }

    /** top_&lt;metric&gt;_&lt;position&gt;_&lt;name|tag|value|level&gt;, for example top_kills_1_name. */
    private String top(String rest) {
        String[] parts = rest.split("_");
        if (parts.length < 3) {
            return null;
        }
        TopMetric metric = TopMetric.parse(parts[0]);
        int position;
        try {
            position = Integer.parseInt(parts[1]);
        } catch (NumberFormatException ignored) {
            return null;
        }
        if (metric == null) {
            return null;
        }
        Leaderboard.Entry entry = plugin.leaderboard().current().at(metric, position);
        if (entry == null) {
            return parts[2].equals("value") ? "0" : plugin.settings().message("top-empty-slot");
        }
        Clan clan = plugin.clans().get(entry.clan().id());
        return switch (parts[2]) {
            case "name" -> entry.clan().name();
            case "tag" -> clan == null ? entry.clan().tag() : Format.legacy(plugin.format().tag(clan));
            case "value" -> plugin.actions().metricValue(metric, entry.value());
            case "level" -> String.valueOf(entry.clan().level());
            case "members" -> String.valueOf(entry.clan().members());
            default -> null;
        };
    }

    @Override
    public String onPlaceholderRequest(Player one, Player two, String identifier) {
        if (one == null || two == null) {
            return "";
        }
        Relation relation = plugin.clans().relation(one.getUniqueId(), two.getUniqueId());
        String key = identifier.toLowerCase(Locale.ROOT);
        return switch (key) {
            case "relation" -> relation.key();
            case "relation_color" -> color(plugin.settings().relationColors.get(relation));
            case "tag" -> {
                Clan clan = plugin.clans().clanOf(two);
                yield clan == null ? "" : color(plugin.settings().relationColors.get(relation)) + plugin.format().plainTag(clan);
            }
            default -> null;
        };
    }

    /** "&lt;green&gt;" becomes "§a", the form TAB and scoreboard plugins expect. */
    private String color(String miniMessage) {
        if (miniMessage == null || miniMessage.isEmpty()) {
            return "";
        }
        return colorCache.computeIfAbsent(miniMessage, value -> {
            String legacy = Format.legacy(value + "x");
            return legacy.endsWith("x") ? legacy.substring(0, legacy.length() - 1) : legacy;
        });
    }
}
