package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Allies on the top rows, enemies below. Shift right click makes a clan neutral. */
public final class RelationsMenu extends Menu {

    private final Clan clan;

    public RelationsMenu(RexClans plugin, Player viewer, Clan clan) {
        super(plugin, viewer);
        this.clan = clan;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("relations", "<dark_gray>Allies and enemies");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        set(4, Items.of(settings.item("relations-allies"), null, "amount", String.valueOf(clan.allies().size()),
                "max", String.valueOf(plugin.clans().maxAllies(clan))));
        int slot = 9;
        for (UUID id : clan.allies()) {
            if (slot >= 27) {
                break;
            }
            place(slot++, id, "relation-ally");
        }
        set(31, Items.of(settings.item("relations-enemies"), null, "amount", String.valueOf(clan.enemies().size())));
        slot = 36;
        for (UUID id : clan.enemies()) {
            if (slot >= 45) {
                break;
            }
            place(slot++, id, "relation-enemy");
        }
        set(45, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        fill();
    }

    private void place(int slot, UUID id, String itemKey) {
        Clan other = plugin.clans().get(id);
        if (other == null) {
            return;
        }
        Settings settings = plugin.settings();
        Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(other));
        set(slot, Items.of(settings.item(itemKey), raw, "clan", other.name(),
                "level", String.valueOf(plugin.clans().level(other)), "members", String.valueOf(other.size()),
                "online", String.valueOf(plugin.clans().onlineCount(other))), (player, click) -> {
            if (click.isShiftClick() && click.isRightClick()) {
                plugin.actions().neutral(player, other.name());
                redraw();
            } else {
                close();
                plugin.actions().info(player, other);
            }
        });
    }
}
