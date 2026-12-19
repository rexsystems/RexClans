package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.Leaderboard;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Top clans for a metric, with a row of buttons to switch metric. */
public final class TopMenu extends Menu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private static final Material[] RANK_ICONS = {Material.GOLD_BLOCK, Material.IRON_BLOCK, Material.COPPER_BLOCK};

    private final TopMetric metric;

    public TopMenu(RexClans plugin, Player viewer, TopMetric metric) {
        super(plugin, viewer);
        this.metric = metric;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("top", "<dark_gray>Top clans: {metric}")
                .replace("{metric}", me.rexsystems.rexClans.service.Format.plain(
                        plugin.settings().message("metric-" + metric.key())));
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        List<Leaderboard.Entry> entries = plugin.leaderboard().current().top(metric);
        for (int i = 0; i < SLOTS.length && i < entries.size(); i++) {
            Leaderboard.Entry entry = entries.get(i);
            Clan clan = plugin.clans().get(entry.clan().id());
            if (clan == null) {
                continue;
            }
            Material icon = i < RANK_ICONS.length ? RANK_ICONS[i] : Material.WHITE_BANNER;
            Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(clan));
            set(SLOTS[i], Items.of(icon, settings.item("top-clan"), raw,
                    "position", String.valueOf(entry.position()), "clan", clan.name(),
                    "value", plugin.actions().metricValue(metric, entry.value()),
                    "level", String.valueOf(plugin.clans().level(clan)),
                    "members", String.valueOf(clan.size()), "kills", String.valueOf(clan.kills())), (player, click) -> {
                close();
                plugin.actions().info(player, clan);
            });
        }
        int slot = 46;
        for (TopMetric option : TopMetric.values()) {
            Messages.Raw raw = Messages.raw().put("metric", settings.message("metric-" + option.key()));
            Settings.ItemSpec spec = settings.item(option == metric ? "top-metric-selected" : "top-metric");
            set(slot++, Items.glow(Items.of(spec, raw), option == metric),
                    (player, click) -> new TopMenu(plugin, player, option).open());
        }
        fill();
    }
}
