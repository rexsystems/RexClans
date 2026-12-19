package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Every member, highest rank first. Clicking a member opens the manage screen. */
public final class MembersMenu extends Menu {

    private static final int PER_PAGE = 36;

    private final Clan clan;
    private final int page;

    public MembersMenu(RexClans plugin, Player viewer, Clan clan, int page) {
        super(plugin, viewer);
        this.clan = clan;
        this.page = page;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("members", "<dark_gray>Members").replace("{clan}", clan.name());
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        RoleTable roles = settings.roles;
        List<ClanMember> members = new ArrayList<>(clan.members());
        members.sort(Comparator.comparingInt((ClanMember member) -> member.uuid().equals(clan.owner())
                        ? Integer.MAX_VALUE : roles.weight(member.role())).reversed()
                .thenComparing(member -> Bukkit.getPlayer(member.uuid()) == null)
                .thenComparing(ClanMember::name, String.CASE_INSENSITIVE_ORDER));
        int pages = Math.max(1, (members.size() + PER_PAGE - 1) / PER_PAGE);
        int current = Math.max(0, Math.min(page, pages - 1));
        SimpleDateFormat format = new SimpleDateFormat(settings.dateFormat);
        ClanMember self = clan.member(viewer.getUniqueId());
        for (int i = 0; i < PER_PAGE; i++) {
            int index = current * PER_PAGE + i;
            if (index >= members.size()) {
                break;
            }
            ClanMember member = members.get(index);
            boolean online = Bukkit.getPlayer(member.uuid()) != null;
            Messages.Raw raw = Messages.raw().put("role", plugin.format().roleDisplay(clan, member))
                    .put("status", settings.message(online ? "menu-online" : "menu-offline"))
                    .put("manage", self != null && roles.outranks(clan, self, member)
                            ? settings.message("menu-click-manage") : "");
            set(i, Items.decorate(Items.head(member.uuid(), member.name()), settings.item("member"), raw,
                    "player", member.name(),
                    "kills", String.valueOf(member.kills()),
                    "deaths", String.valueOf(member.deaths()),
                    "kdr", String.format(Locale.US, "%.2f", member.kdr()),
                    "deposited", settings.money(Math.max(0D, member.deposited())),
                    "joined", format.format(new Date(member.joinedAt())),
                    "last_seen", online ? "-" : format.format(new Date(member.lastSeen()))),
                    (player, click) -> {
                        ClanMember actor = clan.member(player.getUniqueId());
                        if (actor != null && roles.outranks(clan, actor, member) && clan.isMember(member.uuid())) {
                            new MemberMenu(plugin, player, clan, member.uuid(), current).open();
                        }
                    });
        }
        set(45, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        if (current > 0) {
            set(48, Items.of(settings.item("previous-page"), null), (player, click) ->
                    new MembersMenu(plugin, player, clan, current - 1).open());
        }
        if (current + 1 < pages) {
            set(50, Items.of(settings.item("next-page"), null), (player, click) ->
                    new MembersMenu(plugin, player, clan, current + 1).open());
        }
        fill();
    }
}
