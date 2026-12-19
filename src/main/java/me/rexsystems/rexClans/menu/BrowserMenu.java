package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.Leaderboard;
import me.rexsystems.rexClans.logic.TopMetric;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.JoinMode;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** For players without a clan: clans that take members, best first, plus how to create one. */
public final class BrowserMenu extends Menu {

    private static final int PER_PAGE = 36;

    private final int page;

    public BrowserMenu(RexClans plugin, Player viewer, int page) {
        super(plugin, viewer);
        this.page = page;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("browser", "<dark_gray>Find a clan");
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        List<Clan> clans = new ArrayList<>();
        for (Leaderboard.Entry entry : plugin.leaderboard().current().top(TopMetric.SCORE)) {
            Clan clan = plugin.clans().get(entry.clan().id());
            if (clan != null && clan.joinMode() != JoinMode.INVITE) {
                clans.add(clan);
            }
        }
        for (Clan clan : plugin.clans().all()) {
            if (clan.joinMode() != JoinMode.INVITE && !clans.contains(clan)) {
                clans.add(clan);
            }
        }
        int pages = Math.max(1, (clans.size() + PER_PAGE - 1) / PER_PAGE);
        int current = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < PER_PAGE; i++) {
            int index = current * PER_PAGE + i;
            if (index >= clans.size()) {
                break;
            }
            Clan clan = clans.get(index);
            Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(clan))
                    .put("mode", settings.message("mode-" + clan.joinMode().key()))
                    .put("action", settings.message(clan.joinMode() == JoinMode.OPEN ? "menu-click-join" : "menu-click-request"));
            boolean full = clan.size() >= plugin.clans().maxMembers(clan);
            set(i, Items.of(full ? Material.GRAY_BANNER : Material.LIME_BANNER, settings.item("browser-clan"), raw,
                    "clan", clan.name(), "level", String.valueOf(plugin.clans().level(clan)),
                    "members", String.valueOf(clan.size()), "max_members", String.valueOf(plugin.clans().maxMembers(clan)),
                    "online", String.valueOf(plugin.clans().onlineCount(clan)),
                    "description", clan.description().isBlank() ? "-" : clan.description()), (player, click) -> {
                close();
                if (click.isRightClick()) {
                    plugin.actions().info(player, clan);
                } else {
                    plugin.actions().joinCommand(player, clan.name());
                }
            });
        }
        if (clans.isEmpty()) {
            set(22, Items.of(settings.item("browser-empty"), null));
        }
        set(49, Items.of(settings.item("browser-create"), null, "cost", settings.money(settings.createCost)));
        if (current > 0) {
            set(48, Items.of(settings.item("previous-page"), null), (player, click) -> new BrowserMenu(plugin, player, current - 1).open());
        }
        if (current + 1 < pages) {
            set(50, Items.of(settings.item("next-page"), null), (player, click) -> new BrowserMenu(plugin, player, current + 1).open());
        }
        set(53, Items.of(settings.item("main-top"), null, "rank", "-"), (player, click) -> new TopMenu(plugin, player, TopMetric.SCORE).open());
        fill();
    }
}
