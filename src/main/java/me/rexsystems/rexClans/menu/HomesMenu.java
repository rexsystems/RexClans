package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.Home;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class HomesMenu extends Menu {

    private final Clan clan;

    public HomesMenu(RexClans plugin, Player viewer, Clan clan) {
        super(plugin, viewer);
        this.clan = clan;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("homes", "<dark_gray>Clan homes");
    }

    @Override
    protected int rows() {
        return 3;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        List<Home> homes = new ArrayList<>(clan.homes().values());
        homes.sort(Comparator.comparing(Home::name));
        int slot = 0;
        for (Home home : homes) {
            if (slot >= 18) {
                break;
            }
            set(slot++, Items.of(settings.item("home"), null, "home", home.name(), "world", home.world(),
                    "x", String.valueOf((int) Math.floor(home.x())), "y", String.valueOf((int) Math.floor(home.y())),
                    "z", String.valueOf((int) Math.floor(home.z())), "by", home.createdBy()), (player, click) -> {
                close();
                if (click.isShiftClick() && click.isRightClick()) {
                    plugin.actions().delHome(player, home.name());
                } else {
                    plugin.actions().home(player, home.name());
                }
            });
        }
        if (homes.isEmpty()) {
            set(4, Items.of(settings.item("homes-empty"), null));
        }
        set(18, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        fill();
    }
}
