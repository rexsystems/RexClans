package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.LevelTable;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.entity.Player;

import java.util.Locale;

/** The clan's home screen, opened with /clan. */
public final class MainMenu extends Menu {

    private final Clan clan;

    public MainMenu(RexClans plugin, Player viewer, Clan clan) {
        super(plugin, viewer);
        this.clan = clan;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("main", "<dark_gray>Clan {clan}").replace("{clan}", clan.name());
    }

    @Override
    protected int rows() {
        return 5;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        if (plugin.clans().get(clan.id()) == null) {
            close();
            return;
        }
        ClanMember self = clan.member(viewer.getUniqueId());
        LevelTable levels = settings.levels;
        int level = plugin.clans().level(clan);
        int percent = (int) Math.floor(levels.progress(clan.xp()) * 100D);
        int rank = plugin.leaderboard().current().position(TopMetric.SCORE, clan.id());
        War war = plugin.wars().warOf(clan.id());
        Messages.Raw raw = Messages.raw()
                .put("tag", plugin.format().tag(clan))
                .put("role", plugin.format().roleDisplay(clan, self))
                .put("bar", bar(levels.progress(clan.xp())));
        String[] pairs = {
                "clan", clan.name(),
                "description", clan.description().isBlank() ? "-" : clan.description(),
                "level", String.valueOf(level),
                "xp", String.valueOf(clan.xp()),
                "xp_next", String.valueOf(levels.remaining(clan.xp())),
                "percent", String.valueOf(percent),
                "members", String.valueOf(clan.size()),
                "max_members", String.valueOf(plugin.clans().maxMembers(clan)),
                "online", String.valueOf(plugin.clans().onlineCount(clan)),
                "bank", settings.money(clan.bank()),
                "kills", String.valueOf(clan.kills()),
                "deaths", String.valueOf(clan.deaths()),
                "kdr", String.format(Locale.US, "%.2f", clan.kdr()),
                "rank", rank <= 0 ? "-" : String.valueOf(rank),
                "homes", String.valueOf(clan.homes().size()),
                "max_homes", String.valueOf(plugin.clans().maxHomes(clan)),
                "allies", String.valueOf(clan.allies().size()),
                "enemies", String.valueOf(clan.enemies().size()),
                "war_wins", String.valueOf(clan.warWins()),
                "war_losses", String.valueOf(clan.warLosses()),
                "war", war == null ? settings.message("info-no-war-plain")
                        : name(war.opponent(clan.id())) + " " + war.score(clan.id()) + "-" + war.score(war.opponent(clan.id())),
                "mode", plainMode()
        };

        set(4, Items.glow(Items.of(settings.item("main-info"), raw, pairs), true));
        set(19, Items.of(settings.item("main-members"), raw, pairs), (player, click) -> new MembersMenu(plugin, player, clan, 0).open());
        set(20, Items.of(settings.item("main-bank"), raw, pairs), (player, click) -> {
            close();
            plugin.actions().bank(player);
            plugin.actions().bankLog(player);
        });
        set(21, Items.of(settings.item("main-upgrades"), raw, pairs), (player, click) -> new UpgradesMenu(plugin, player, clan).open());
        set(22, Items.of(settings.item("main-homes"), raw, pairs), (player, click) -> new HomesMenu(plugin, player, clan).open());
        if (settings.chestEnabled) {
            set(23, Items.of(settings.item("main-chest"), raw, pairs), (player, click) -> plugin.actions().chest(player));
        }
        set(24, Items.of(settings.item("main-relations"), raw, pairs), (player, click) -> new RelationsMenu(plugin, player, clan).open());
        set(25, Items.of(settings.item("main-top"), raw, pairs), (player, click) -> new TopMenu(plugin, player, TopMetric.SCORE).open());
        if (settings.warsEnabled) {
            set(29, Items.of(settings.item("main-war"), raw, pairs), (player, click) -> {
                close();
                player.performCommand("clan war status");
            });
        }
        if (self != null && plugin.settings().roles.has(clan, self, ClanPermission.SETTINGS)) {
            set(30, Items.of(settings.item("main-settings"), raw, pairs), (player, click) -> new SettingsMenu(plugin, player, clan).open());
        }
        if (viewer.getUniqueId().equals(clan.owner())) {
            set(31, Items.of(settings.item("main-permissions"), raw, pairs), (player, click) -> new PermissionsMenu(plugin, player, clan, null).open());
            set(33, Items.of(settings.item("main-disband"), raw, pairs), (player, click) -> {
                close();
                plugin.actions().disband(player, false);
            });
        } else {
            set(33, Items.of(settings.item("main-leave"), raw, pairs), (player, click) -> {
                close();
                plugin.actions().leave(player, false);
            });
        }
        fill();
    }

    private String plainMode() {
        return me.rexsystems.rexClans.service.Format.plain(plugin.settings().message("mode-" + clan.joinMode().key()));
    }

    private String name(java.util.UUID id) {
        Clan other = plugin.clans().get(id);
        return other == null ? "?" : other.name();
    }

    static String bar(double progress) {
        int filled = (int) Math.round(Math.max(0D, Math.min(1D, progress)) * 20D);
        return "<green>" + "|".repeat(filled) + "<dark_gray>" + "|".repeat(20 - filled);
    }
}
