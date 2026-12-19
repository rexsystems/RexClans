package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.RoleSpec;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

/**
 * The leader picks a role, then turns each clan permission on or off for it. Changes
 * apply to this clan only; other clans keep the defaults from config.
 */
public final class PermissionsMenu extends Menu {

    private final Clan clan;
    private final String role;

    public PermissionsMenu(RexClans plugin, Player viewer, Clan clan, String role) {
        super(plugin, viewer);
        this.clan = clan;
        this.role = role;
    }

    @Override
    protected String title() {
        Settings settings = plugin.settings();
        if (role == null) {
            return settings.menuTitle("permissions", "<dark_gray>Role permissions");
        }
        return settings.menuTitle("permissions-role", "<dark_gray>Permissions: {role}")
                .replace("{role}", me.rexsystems.rexClans.service.Format.plain(settings.roles.get(role).display()));
    }

    @Override
    protected int rows() {
        return role == null ? 3 : 4;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        if (!viewer.getUniqueId().equals(clan.owner())) {
            close();
            return;
        }
        if (role == null) {
            drawRoles(settings);
        } else {
            drawPermissions(settings);
        }
        fill();
    }

    private void drawRoles(Settings settings) {
        List<RoleSpec> roles = settings.roles.ordered();
        int slot = 10;
        for (int i = roles.size() - 1; i >= 0 && slot <= 16; i--) {
            RoleSpec spec = roles.get(i);
            if (spec.id().equals(RoleTable.LEADER)) {
                continue;
            }
            boolean custom = clan.roleOverride(spec.id()) != null;
            Messages.Raw raw = Messages.raw().put("role", spec.display())
                    .put("custom", settings.message(custom ? "menu-custom" : "menu-default"));
            set(slot++, Items.of(settings.item("perm-role"), raw, "amount",
                    String.valueOf(settings.roles.permissions(clan, spec.id()).size())),
                    (player, click) -> new PermissionsMenu(plugin, player, clan, spec.id()).open());
        }
        set(18, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        set(26, Items.of(settings.item("perm-reset"), null), (player, click) -> {
            if (click.isShiftClick()) {
                plugin.actions().resetPermissions(player);
                redraw();
            }
        });
    }

    private void drawPermissions(Settings settings) {
        Set<ClanPermission> current = settings.roles.permissions(clan, role);
        int slot = 0;
        for (ClanPermission permission : ClanPermission.values()) {
            boolean on = current.contains(permission);
            Messages.Raw raw = Messages.raw().put("description", permission.description());
            set(slot++, Items.of(on ? Material.LIME_DYE : Material.GRAY_DYE,
                    settings.item(on ? "perm-on" : "perm-off"), raw, "permission", permission.key()), (player, click) -> {
                plugin.actions().setPermission(player, role, permission, !on);
                redraw();
            });
        }
        set(27, Items.of(settings.item("back"), null), (player, click) -> new PermissionsMenu(plugin, player, clan, null).open());
    }
}
