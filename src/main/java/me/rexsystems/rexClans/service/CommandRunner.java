package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Runs reward commands from the console. A line starting with "[once]" runs a single
 * time for the clan, every other line runs once per online member with {player}.
 */
public final class CommandRunner {

    private final RexClans plugin;

    public CommandRunner(RexClans plugin) {
        this.plugin = plugin;
    }

    public void runForMembers(Clan clan, List<String> commands, int level) {
        if (commands == null || commands.isEmpty()) {
            return;
        }
        List<Player> online = plugin.clans().online(clan);
        SchedulerUtils.runSync(plugin, () -> {
            for (String line : commands) {
                if (line == null || line.isBlank()) {
                    continue;
                }
                String command = line.trim();
                if (command.regionMatches(true, 0, "[once]", 0, 6)) {
                    dispatch(fill(command.substring(6).trim(), clan, null, level));
                    continue;
                }
                for (Player player : online) {
                    dispatch(fill(command, clan, player, level));
                }
            }
        });
    }

    private String fill(String command, Clan clan, Player player, int level) {
        String value = command
                .replace("{clan}", clan.name())
                .replace("{tag}", TagRules.plain(clan.tag()))
                .replace("{level}", String.valueOf(level));
        if (player != null) {
            value = value.replace("{player}", player.getName()).replace("{uuid}", player.getUniqueId().toString());
        }
        return value.startsWith("/") ? value.substring(1) : value;
    }

    private void dispatch(String command) {
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        } catch (RuntimeException failure) {
            plugin.getLogger().warning("Reward command failed: " + command + " (" + failure.getMessage() + ")");
        }
    }
}
