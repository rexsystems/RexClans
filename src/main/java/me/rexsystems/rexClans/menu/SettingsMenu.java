package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.entity.Player;

/** Friendly fire, ally friendly fire and join mode toggles. */
public final class SettingsMenu extends Menu {

    private final Clan clan;

    public SettingsMenu(RexClans plugin, Player viewer, Clan clan) {
        super(plugin, viewer);
        this.clan = clan;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("settings", "<dark_gray>Clan settings");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        if (settings.allowFriendlyFireToggle) {
            set(10, Items.glow(Items.of(settings.item("settings-ff"), state(clan.friendlyFire())), clan.friendlyFire()),
                    (player, click) -> {
                        plugin.actions().friendlyFire(player, null);
                        redraw();
                    });
        }
        if (settings.protectAllies) {
            set(12, Items.glow(Items.of(settings.item("settings-ally-ff"), state(clan.allyFriendlyFire())),
                    clan.allyFriendlyFire()), (player, click) -> {
                plugin.actions().allyFriendlyFire(player, null);
                redraw();
            });
        }
        set(14, Items.of(settings.item("settings-mode"),
                Messages.raw().put("mode", settings.message("mode-" + clan.joinMode().key()))), (player, click) -> {
            plugin.actions().cycleJoinMode(player);
            redraw();
        });
        set(16, Items.of(settings.item("settings-text"), null));
        set(18, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        fill();
    }

    private Messages.Raw state(boolean on) {
        return Messages.raw().put("state", plugin.settings().message(on ? "menu-on" : "menu-off"));
    }
}
