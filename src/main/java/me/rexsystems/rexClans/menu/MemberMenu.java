package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Promote, demote, kick or hand leadership to one member. */
public final class MemberMenu extends Menu {

    private final Clan clan;
    private final UUID target;
    private final int returnPage;

    public MemberMenu(RexClans plugin, Player viewer, Clan clan, UUID target, int returnPage) {
        super(plugin, viewer);
        this.clan = clan;
        this.target = target;
        this.returnPage = returnPage;
    }

    @Override
    protected String title() {
        ClanMember member = clan.member(target);
        return plugin.settings().menuTitle("member", "<dark_gray>Manage {player}")
                .replace("{player}", member == null ? "?" : member.name());
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        ClanMember member = clan.member(target);
        ClanMember self = clan.member(viewer.getUniqueId());
        if (member == null || self == null) {
            new MembersMenu(plugin, viewer, clan, returnPage).open();
            return;
        }
        Messages.Raw raw = Messages.raw().put("role", plugin.format().roleDisplay(clan, member));
        String name = member.name();
        set(4, Items.decorate(Items.head(member.uuid(), name), settings.item("member-header"), raw, "player", name));
        if (settings.roles.has(clan, self, ClanPermission.PROMOTE)) {
            set(10, Items.of(settings.item("member-promote"), raw, "player", name), (player, click) -> {
                plugin.actions().promote(player, name);
                redraw();
            });
        }
        if (settings.roles.has(clan, self, ClanPermission.DEMOTE)) {
            set(12, Items.of(settings.item("member-demote"), raw, "player", name), (player, click) -> {
                plugin.actions().demote(player, name);
                redraw();
            });
        }
        if (settings.roles.has(clan, self, ClanPermission.KICK)) {
            set(14, Items.of(settings.item("member-kick"), raw, "player", name), (player, click) -> {
                if (click.isShiftClick()) {
                    plugin.actions().kick(player, name);
                    new MembersMenu(plugin, player, clan, returnPage).open();
                }
            });
        }
        if (viewer.getUniqueId().equals(clan.owner())) {
            set(16, Items.of(settings.item("member-transfer"), raw, "player", name), (player, click) -> {
                close();
                plugin.actions().transfer(player, name, false);
            });
        }
        set(18, Items.of(settings.item("back"), null), (player, click) -> new MembersMenu(plugin, player, clan, returnPage).open());
        fill();
    }
}
