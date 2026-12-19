package me.rexsystems.rexClans.config;

import me.rexsystems.rexClans.logic.LevelTable;
import me.rexsystems.rexClans.logic.RoleSpec;
import me.rexsystems.rexClans.logic.RoleTable;
import me.rexsystems.rexClans.logic.ScoreFormula;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.logic.UpgradeTable;
import me.rexsystems.rexClans.logic.UpgradeTier;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.model.JoinMode;
import me.rexsystems.rexClans.model.Relation;
import me.rexsystems.rexClans.model.UpgradeType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/** Everything read from config.yml, parsed once per load. */
public final class Settings {

    public record Perk(String id, int level, String effect, int amplifier, List<String> worlds) {
    }

    public record UpgradeInfo(String display, String icon, String description) {
    }

    public record SoundSpec(boolean enabled, String sound, float volume, float pitch) {
    }

    public record ItemSpec(String material, String name, List<String> lore) {
    }

    public final String prefix;

    // storage
    public final String storageType;
    public final String tablePrefix;
    public final int saveIntervalSeconds;
    public final String mysqlHost;
    public final int mysqlPort;
    public final String mysqlDatabase;
    public final String mysqlUser;
    public final String mysqlPassword;
    public final boolean mysqlSsl;
    public final String mysqlParameters;

    // clans
    public final double createCost;
    public final double renameCost;
    public final double tagChangeCost;
    public final TagRules nameRules;
    public final TagRules tagRules;
    public final int descriptionMax;
    public final int motdMax;
    public final JoinMode defaultJoinMode;
    public final int inviteExpireSeconds;
    public final int requestExpireSeconds;
    public final int rejoinCooldownSeconds;
    public final int confirmSeconds;
    public final String tagFormat;
    public final String tagDefaultColor;
    public final boolean broadcastCreate;
    public final boolean broadcastDisband;
    public final boolean disbandRefundBank;
    public final String dateFormat;
    public final String dateTimeFormat;

    public final RoleTable roles;
    public final LevelTable levels;
    public final Map<Integer, List<String>> levelRewards;
    public final boolean announceLevelUp;

    // xp
    public final long xpPlayerKill;
    public final long xpEnemyBonus;
    public final long xpWarKillBonus;
    public final long killCooldownMillis;
    public final boolean xpIgnoreClanless;
    public final long xpPlaytimeAmount;
    public final int xpPlaytimeMinutes;
    public final long xpWarWin;
    public final long xpMobKill;

    public final UpgradeTable upgrades;
    public final Map<UpgradeType, UpgradeInfo> upgradeInfo;

    // friendly fire
    public final boolean allowFriendlyFireToggle;
    public final boolean protectAllies;
    public final List<String> bypassPlaceholders;
    public final List<String> bypassWorlds;

    public final int allyRequestSeconds;

    // chat
    public final String clanChatFormat;
    public final String allyChatFormat;
    public final String spyFormat;
    public final String clanChatPrefix;
    public final String allyChatPrefix;
    public final boolean chatLogToConsole;

    // bank
    public final double minDeposit;
    public final boolean compactMoney;
    public final String currencyFormat;

    // homes
    public final int homeWarmupSeconds;
    public final int homeCooldownSeconds;
    public final boolean homeCancelOnMove;
    public final boolean homeCancelOnDamage;
    public final List<String> homeDisabledWorlds;

    public final boolean chestEnabled;
    public final String chestTitle;

    // wars
    public final boolean warsEnabled;
    public final War.Mode warMode;
    public final int warKillTarget;
    public final int warDurationMinutes;
    public final int warPreparationSeconds;
    public final int warMinOnline;
    public final double warMaxWager;
    public final double warTaxPercent;
    public final int warCooldownMinutes;
    public final int warRequestSeconds;
    public final List<String> warWinnerCommands;
    public final boolean warBossbar;
    public final String warBossbarColor;
    public final String warBossbarPreparing;
    public final String warBossbarActive;

    public final int leaderboardRefreshSeconds;
    public final ScoreFormula score;

    public final boolean perksEnabled;
    public final int perksIntervalSeconds;
    public final List<Perk> perks;

    public final String noClanText;
    public final Map<Relation, String> relationColors;

    public final Map<String, SoundSpec> sounds;
    public final Map<String, String> menuTitles;
    public final Map<String, ItemSpec> menuItems;
    public final String fillerMaterial;
    public final Map<String, Object> rawMessages;

    private final Map<String, String> messages;

    public Settings(FileConfiguration config, Logger logger) {
        prefix = config.getString("prefix", "");

        storageType = config.getString("storage.type", "sqlite").toLowerCase(Locale.ROOT);
        tablePrefix = config.getString("storage.table-prefix", "rexclans_");
        saveIntervalSeconds = Math.max(5, config.getInt("storage.save-interval-seconds", 30));
        mysqlHost = config.getString("storage.mysql.host", "localhost");
        mysqlPort = config.getInt("storage.mysql.port", 3306);
        mysqlDatabase = config.getString("storage.mysql.database", "minecraft");
        mysqlUser = config.getString("storage.mysql.user", "root");
        mysqlPassword = config.getString("storage.mysql.password", "");
        mysqlSsl = config.getBoolean("storage.mysql.ssl", false);
        mysqlParameters = config.getString("storage.mysql.parameters", "");

        createCost = Math.max(0D, config.getDouble("clan.create-cost", 0D));
        renameCost = Math.max(0D, config.getDouble("clan.rename-cost", 0D));
        tagChangeCost = Math.max(0D, config.getDouble("clan.tag-change-cost", 0D));
        List<String> banned = config.getStringList("clan.banned-words");
        nameRules = new TagRules(config.getInt("clan.name.min-length", 3), config.getInt("clan.name.max-length", 16),
                config.getString("clan.name.allowed-characters", "[A-Za-z0-9_]+"), banned);
        tagRules = new TagRules(config.getInt("clan.tag.min-length", 2), config.getInt("clan.tag.max-length", 5),
                config.getString("clan.tag.allowed-characters", "[A-Za-z0-9]+"), banned);
        descriptionMax = Math.max(1, config.getInt("clan.description-max-length", 64));
        motdMax = Math.max(1, config.getInt("clan.motd-max-length", 120));
        defaultJoinMode = JoinMode.parse(config.getString("clan.default-join-mode"), JoinMode.INVITE);
        inviteExpireSeconds = Math.max(10, config.getInt("clan.invite-expire-seconds", 120));
        requestExpireSeconds = Math.max(10, config.getInt("clan.request-expire-seconds", 600));
        rejoinCooldownSeconds = Math.max(0, config.getInt("clan.rejoin-cooldown-seconds", 300));
        confirmSeconds = Math.max(5, config.getInt("clan.confirm-seconds", 30));
        tagFormat = config.getString("clan.tag-format", "<dark_gray>[</dark_gray>{tag}<dark_gray>]</dark_gray>");
        tagDefaultColor = config.getString("clan.tag-default-color", "<gray>");
        broadcastCreate = config.getBoolean("clan.broadcast-create", true);
        broadcastDisband = config.getBoolean("clan.broadcast-disband", true);
        disbandRefundBank = config.getBoolean("clan.disband-refund-bank", true);
        dateFormat = safeDate(config.getString("date-format", "yyyy-MM-dd"), "yyyy-MM-dd");
        dateTimeFormat = safeDate(config.getString("date-time-format", "MM-dd HH:mm"), "MM-dd HH:mm");

        roles = loadRoles(config, logger);
        levels = loadLevels(config);
        levelRewards = new HashMap<>();
        ConfigurationSection rewards = config.getConfigurationSection("levels.rewards");
        if (rewards != null) {
            for (String key : rewards.getKeys(false)) {
                try {
                    levelRewards.put(Integer.parseInt(key), rewards.getStringList(key));
                } catch (NumberFormatException ignored) {
                    logger.warning("levels.rewards." + key + " is not a level number; skipped.");
                }
            }
        }
        announceLevelUp = config.getBoolean("levels.announce", true);

        xpPlayerKill = Math.max(0L, config.getLong("xp.player-kill", 25L));
        xpEnemyBonus = Math.max(0L, config.getLong("xp.enemy-kill-bonus", 15L));
        xpWarKillBonus = Math.max(0L, config.getLong("xp.war-kill-bonus", 25L));
        killCooldownMillis = Math.max(0L, config.getLong("xp.kill-cooldown-minutes", 10L)) * 60_000L;
        xpIgnoreClanless = config.getBoolean("xp.ignore-clanless-victims", false);
        xpPlaytimeAmount = Math.max(0L, config.getLong("xp.playtime.amount", 5L));
        xpPlaytimeMinutes = Math.max(1, config.getInt("xp.playtime.every-minutes", 10));
        xpWarWin = Math.max(0L, config.getLong("xp.war-win", 500L));
        xpMobKill = Math.max(0L, config.getLong("xp.mob-kill", 0L));

        Map<UpgradeType, List<UpgradeTier>> tiers = new EnumMap<>(UpgradeType.class);
        upgradeInfo = new EnumMap<>(UpgradeType.class);
        for (UpgradeType type : UpgradeType.values()) {
            String path = "upgrades." + type.key();
            List<UpgradeTier> list = new ArrayList<>();
            for (Map<?, ?> map : config.getMapList(path + ".tiers")) {
                list.add(new UpgradeTier(number(map.get("value"), UpgradeTable.defaultValue(type)),
                        number(map.get("cost"), 0D), (int) number(map.get("level"), 1D)));
            }
            tiers.put(type, list);
            upgradeInfo.put(type, new UpgradeInfo(config.getString(path + ".display", type.key()),
                    config.getString(path + ".icon", "PAPER"), config.getString(path + ".description", "")));
        }
        upgrades = new UpgradeTable(tiers);

        allowFriendlyFireToggle = config.getBoolean("friendly-fire.allow-toggle", true);
        protectAllies = config.getBoolean("friendly-fire.protect-allies", true);
        bypassPlaceholders = config.getStringList("friendly-fire.bypass-placeholders");
        bypassWorlds = lower(config.getStringList("friendly-fire.bypass-worlds"));

        allyRequestSeconds = Math.max(10, config.getInt("relations.ally-request-expire-seconds", 120));

        clanChatFormat = config.getString("chat.clan-format", "<dark_aqua>[Clan] {role} <white>{player}</white><dark_gray>: <aqua>{message}");
        allyChatFormat = config.getString("chat.ally-format", "<dark_green>[Ally] <gray>[{tag}<gray>] <white>{player}</white><dark_gray>: <green>{message}");
        spyFormat = config.getString("chat.spy-format", "<dark_gray>[Spy] <gray>{channel} {clan} {player}: {message}");
        clanChatPrefix = config.getString("chat.clan-prefix", "@");
        allyChatPrefix = config.getString("chat.ally-prefix", "@@");
        chatLogToConsole = config.getBoolean("chat.log-to-console", true);

        minDeposit = Math.max(0.01D, config.getDouble("bank.min-deposit", 1D));
        compactMoney = config.getBoolean("bank.compact-numbers", false);
        currencyFormat = config.getString("bank.currency-format", "${amount}");

        homeWarmupSeconds = Math.max(0, config.getInt("home.warmup-seconds", 3));
        homeCooldownSeconds = Math.max(0, config.getInt("home.cooldown-seconds", 30));
        homeCancelOnMove = config.getBoolean("home.cancel-on-move", true);
        homeCancelOnDamage = config.getBoolean("home.cancel-on-damage", true);
        homeDisabledWorlds = lower(config.getStringList("home.disabled-worlds"));

        chestEnabled = config.getBoolean("chest.enabled", true);
        chestTitle = config.getString("chest.title", "<dark_gray>Clan chest");

        warsEnabled = config.getBoolean("war.enabled", true);
        warMode = "timed".equalsIgnoreCase(config.getString("war.mode", "kills")) ? War.Mode.TIMED : War.Mode.KILLS;
        warKillTarget = Math.max(1, config.getInt("war.kill-target", 25));
        warDurationMinutes = Math.max(1, config.getInt("war.duration-minutes", 20));
        warPreparationSeconds = Math.max(0, config.getInt("war.preparation-seconds", 60));
        warMinOnline = Math.max(1, config.getInt("war.min-online-members", 2));
        warMaxWager = Math.max(0D, config.getDouble("war.max-wager", 0D));
        warTaxPercent = Math.max(0D, Math.min(100D, config.getDouble("war.wager-tax-percent", 5D)));
        warCooldownMinutes = Math.max(0, config.getInt("war.cooldown-minutes", 60));
        warRequestSeconds = Math.max(10, config.getInt("war.request-expire-seconds", 120));
        warWinnerCommands = config.getStringList("war.winner-commands");
        warBossbar = config.getBoolean("war.bossbar.enabled", true);
        warBossbarColor = config.getString("war.bossbar.color", "RED");
        warBossbarPreparing = config.getString("war.bossbar.preparing", "<yellow>War vs <white>{enemy}</white> starts in <white>{time}");
        warBossbarActive = config.getString("war.bossbar.active", "<white>{clan} <red>{score}</red> <gray>-</gray> <red>{enemy_score}</red> {enemy} <dark_gray>| <gray>{time}");

        leaderboardRefreshSeconds = Math.max(10, config.getInt("leaderboard.refresh-seconds", 60));
        score = new ScoreFormula(config.getDouble("leaderboard.score.level", 100D),
                config.getDouble("leaderboard.score.kills", 2D), config.getDouble("leaderboard.score.deaths", 1D),
                config.getDouble("leaderboard.score.war-wins", 50D),
                config.getDouble("leaderboard.score.bank-per-1000", 1D),
                config.getDouble("leaderboard.score.members", 5D));

        perksEnabled = config.getBoolean("perks.enabled", false);
        perksIntervalSeconds = Math.max(2, config.getInt("perks.interval-seconds", 5));
        perks = new ArrayList<>();
        ConfigurationSection perkSection = config.getConfigurationSection("perks.list");
        if (perkSection != null) {
            for (String id : perkSection.getKeys(false)) {
                ConfigurationSection perk = perkSection.getConfigurationSection(id);
                if (perk == null) {
                    continue;
                }
                perks.add(new Perk(id, Math.max(1, perk.getInt("level", 1)), perk.getString("effect", id),
                        Math.max(0, perk.getInt("amplifier", 0)), lower(perk.getStringList("worlds"))));
            }
        }

        noClanText = config.getString("placeholders.no-clan", "");
        relationColors = new EnumMap<>(Relation.class);
        for (Relation relation : Relation.values()) {
            relationColors.put(relation, config.getString("placeholders.relation-colors." + relation.key(),
                    switch (relation) {
                        case SELF, MEMBER -> "<green>";
                        case ALLY -> "<aqua>";
                        case ENEMY -> "<red>";
                        case WAR -> "<dark_red>";
                        default -> "<white>";
                    }));
        }

        sounds = new HashMap<>();
        ConfigurationSection soundSection = config.getConfigurationSection("sounds");
        if (soundSection != null) {
            for (String key : soundSection.getKeys(false)) {
                ConfigurationSection sound = soundSection.getConfigurationSection(key);
                if (sound != null) {
                    sounds.put(key, new SoundSpec(sound.getBoolean("enabled", true), sound.getString("sound", ""),
                            (float) sound.getDouble("volume", 1D), (float) sound.getDouble("pitch", 1D)));
                }
            }
        }

        menuTitles = new HashMap<>();
        ConfigurationSection titles = config.getConfigurationSection("menus.titles");
        if (titles != null) {
            for (String key : titles.getKeys(false)) {
                menuTitles.put(key, titles.getString(key, key));
            }
        }

        menuItems = new HashMap<>();
        ConfigurationSection items = config.getConfigurationSection("menus.items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection item = items.getConfigurationSection(key);
                if (item != null) {
                    menuItems.put(key, new ItemSpec(item.getString("material", "PAPER"), item.getString("name", key),
                            item.getStringList("lore")));
                }
            }
        }
        fillerMaterial = config.getString("menus.filler", "GRAY_STAINED_GLASS_PANE");

        messages = new LinkedHashMap<>();
        rawMessages = new LinkedHashMap<>();
        ConfigurationSection messageSection = config.getConfigurationSection("messages");
        if (messageSection != null) {
            for (String key : messageSection.getKeys(true)) {
                if (messageSection.isConfigurationSection(key)) {
                    continue;
                }
                Object value = messageSection.get(key);
                rawMessages.put(key, value);
                if (value instanceof List<?> list) {
                    messages.put(key, String.join("\n", list.stream().map(String::valueOf).toList()));
                } else if (value != null) {
                    messages.put(key, String.valueOf(value));
                }
            }
        }
    }

    /** The message with the prefix where it holds {prefix}. Empty string turns a message off. */
    public String message(String key) {
        String value = messages.get(key);
        if (value == null) {
            return "<red>Missing message: " + key;
        }
        return value.replace("{prefix}", prefix);
    }

    public String menuTitle(String key, String fallback) {
        return menuTitles.getOrDefault(key, fallback);
    }

    public ItemSpec item(String key) {
        ItemSpec spec = menuItems.get(key);
        return spec == null ? new ItemSpec("PAPER", "<red>menus.items." + key + " is missing", List.of()) : spec;
    }

    public String money(double amount) {
        return currencyFormat.replace("{amount}", me.rexsystems.rexClans.logic.Money.format(amount, compactMoney));
    }

    private static RoleTable loadRoles(FileConfiguration config, Logger logger) {
        List<RoleSpec> specs = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection("roles");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection role = section.getConfigurationSection(id);
                if (role == null) {
                    continue;
                }
                Set<ClanPermission> permissions = EnumSet.noneOf(ClanPermission.class);
                for (String name : role.getStringList("permissions")) {
                    if (name.equals("*")) {
                        permissions.addAll(ClanPermission.all());
                        continue;
                    }
                    ClanPermission permission = ClanPermission.parse(name);
                    if (permission == null) {
                        logger.warning("roles." + id + ": unknown permission '" + name + "'.");
                    } else {
                        permissions.add(permission);
                    }
                }
                specs.add(new RoleSpec(id, role.getString("display", id), role.getInt("weight", 1), permissions));
            }
        }
        return new RoleTable(specs, config.getString("default-role", "recruit"));
    }

    private static LevelTable loadLevels(FileConfiguration config) {
        List<Long> required = config.getLongList("levels.required-xp");
        if (required.size() > 1) {
            return new LevelTable(required);
        }
        return LevelTable.curve(config.getInt("levels.curve.max-level", 10),
                config.getLong("levels.curve.base", 1000L), config.getDouble("levels.curve.growth", 1.5D));
    }

    private static String safeDate(String pattern, String fallback) {
        try {
            new java.text.SimpleDateFormat(pattern);
            return pattern;
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static double number(Object value, double fallback) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text) {
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }

    private static List<String> lower(List<String> list) {
        return list.stream().map(value -> value.toLowerCase(Locale.ROOT)).toList();
    }
}
