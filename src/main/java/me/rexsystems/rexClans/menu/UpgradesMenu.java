package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.UpgradeTier;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.UpgradeType;
import me.rexsystems.rexClans.util.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Every upgrade with its current value, the next tier, its cost and the level it needs. */
public final class UpgradesMenu extends Menu {

    private static final int[] SLOTS = {10, 11, 12, 14, 15, 16};

    private final Clan clan;

    public UpgradesMenu(RexClans plugin, Player viewer, Clan clan) {
        super(plugin, viewer);
        this.clan = clan;
    }

    @Override
    protected String title() {
        return plugin.settings().menuTitle("upgrades", "<dark_gray>Clan upgrades");
    }

    @Override
    protected int rows() {
        return 4;
    }

    @Override
    protected void draw() {
        Settings settings = plugin.settings();
        int index = 0;
        int level = plugin.clans().level(clan);
        for (UpgradeType type : UpgradeType.values()) {
            if (type == UpgradeType.CHEST && !settings.chestEnabled) {
                continue;
            }
            if (index >= SLOTS.length) {
                break;
            }
            Settings.UpgradeInfo info = settings.upgradeInfo.get(type);
            int tier = clan.upgrade(type);
            UpgradeTier next = settings.upgrades.next(type, tier);
            String current = plugin.actions().formatUpgradeValue(type, settings.upgrades.value(type, tier));
            Messages.Raw raw = Messages.raw().put("upgrade", info.display()).put("description", info.description());
            Settings.ItemSpec spec;
            String[] pairs;
            if (next == null) {
                spec = settings.item("upgrade-maxed");
                pairs = new String[]{"current", current, "tier", String.valueOf(tier),
                        "max_tier", String.valueOf(settings.upgrades.maxTier(type))};
            } else {
                spec = settings.item("upgrade");
                raw.put("requirement", level >= next.requiredLevel() ? settings.message("menu-requirement-ok")
                        .replace("{level}", String.valueOf(next.requiredLevel()))
                        : settings.message("menu-requirement-missing").replace("{level}", String.valueOf(next.requiredLevel())));
                raw.put("afford", clan.bank() >= next.cost() ? settings.message("menu-can-afford")
                        : settings.message("menu-cannot-afford"));
                pairs = new String[]{"current", current,
                        "next", plugin.actions().formatUpgradeValue(type, next.value()),
                        "cost", settings.money(next.cost()),
                        "tier", String.valueOf(tier),
                        "max_tier", String.valueOf(settings.upgrades.maxTier(type)),
                        "bank", settings.money(clan.bank())};
            }
            set(SLOTS[index++], Items.glow(Items.of(Items.material(info.icon(), Material.PAPER), spec, raw, pairs), next == null),
                    (player, click) -> {
                        plugin.actions().upgrade(player, type);
                        if (plugin.clans().get(clan.id()) != null) {
                            redraw();
                        }
                    });
        }
        set(27, Items.of(settings.item("back"), null), (player, click) -> new MainMenu(plugin, player, clan).open());
        fill();
    }
}
