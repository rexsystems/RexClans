package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.api.event.ClanLevelUpEvent;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.Messages;
import me.rexsystems.rexClans.util.SchedulerUtils;
import me.rexsystems.rexClans.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

/** Clan XP, level ups and level rewards. */
public final class XpService {

    private final RexClans plugin;

    public XpService(RexClans plugin) {
        this.plugin = plugin;
    }

    /**
     * Adds XP. {@code boosted} applies the clan's XP boost upgrade (kills, playtime),
     * admin grants are added as given.
     */
    public long add(Clan clan, long amount, boolean boosted) {
        if (clan == null || amount <= 0L) {
            return 0L;
        }
        long gained = amount;
        if (boosted) {
            double boost = plugin.clans().xpBoostPercent(clan);
            if (boost > 0D) {
                gained = Math.round(amount * (1D + boost / 100D));
            }
        }
        int before;
        synchronized (clan) {
            before = plugin.clans().level(clan);
            clan.xp(clan.xp() + gained);
        }
        checkLevel(clan, before);
        return gained;
    }

    public void set(Clan clan, long xp) {
        int before;
        synchronized (clan) {
            before = plugin.clans().level(clan);
            clan.xp(Math.max(0L, xp));
        }
        checkLevel(clan, before);
    }

    /** Fires level up effects for every level gained, and rewards once per level ever reached. */
    private void checkLevel(Clan clan, int before) {
        int after = plugin.clans().level(clan);
        if (after <= before) {
            return;
        }
        Settings settings = plugin.settings();
        int rewardFrom;
        synchronized (clan) {
            rewardFrom = clan.rewardedLevel() + 1;
            if (after > clan.rewardedLevel()) {
                clan.rewardedLevel(after);
            }
        }
        int newLevel = after;
        int firstReward = rewardFrom;
        SchedulerUtils.runSync(plugin, () -> {
            Bukkit.getPluginManager().callEvent(new ClanLevelUpEvent(clan, before, newLevel));
            List<Player> online = plugin.clans().online(clan);
            Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(clan));
            if (settings.announceLevelUp) {
                plugin.messages().broadcast("level-up-broadcast", raw, "clan", clan.name(),
                        "level", String.valueOf(newLevel));
            }
            plugin.messages().send(online, "level-up", raw, "clan", clan.name(), "level", String.valueOf(newLevel));
            for (Player player : online) {
                SchedulerUtils.runForPlayer(plugin, player, () -> Sounds.play(player, settings, "level-up"));
            }
            for (int level = Math.max(2, firstReward); level <= newLevel; level++) {
                List<String> commands = settings.levelRewards.get(level);
                if (commands == null || commands.isEmpty()) {
                    continue;
                }
                plugin.commands().runForMembers(clan, commands, level);
            }
        });
    }
}
