package me.rexsystems.rexClans;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexClans.api.RexClansAPI;
import me.rexsystems.rexClans.command.ClanAdminCommand;
import me.rexsystems.rexClans.command.ClanChatCommand;
import me.rexsystems.rexClans.command.ClanCommand;
import me.rexsystems.rexClans.config.ConfigAutoUpdater;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.hook.ClanExpansion;
import me.rexsystems.rexClans.hook.VaultHook;
import me.rexsystems.rexClans.listener.ChatListener;
import me.rexsystems.rexClans.listener.CombatListener;
import me.rexsystems.rexClans.listener.PlayerListener;
import me.rexsystems.rexClans.logic.KillTracker;
import me.rexsystems.rexClans.menu.Menu;
import me.rexsystems.rexClans.menu.MenuListener;
import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.Relation;
import me.rexsystems.rexClans.service.ChatService;
import me.rexsystems.rexClans.service.ChestService;
import me.rexsystems.rexClans.service.ClanActions;
import me.rexsystems.rexClans.service.ClanService;
import me.rexsystems.rexClans.service.CommandRunner;
import me.rexsystems.rexClans.service.Format;
import me.rexsystems.rexClans.service.HomeService;
import me.rexsystems.rexClans.service.LeaderboardService;
import me.rexsystems.rexClans.service.PerkService;
import me.rexsystems.rexClans.service.ProtectionService;
import me.rexsystems.rexClans.service.StorageService;
import me.rexsystems.rexClans.service.WarService;
import me.rexsystems.rexClans.service.XpService;
import me.rexsystems.rexClans.util.Messages;
import me.rexsystems.rexClans.util.SchedulerUtils;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public final class RexClans extends JavaPlugin {

    /** Register the plugin on bstats.org and put its id here. 0 keeps metrics off. */
    private static final int BSTATS_PLUGIN_ID = 36150;

    private volatile Settings settings;
    private Messages messages;
    private Format format;
    private VaultHook vault;
    private ClanService clans;
    private StorageService storage;
    private ClanActions actions;
    private XpService xp;
    private WarService wars;
    private ChatService chat;
    private HomeService homes;
    private ChestService chests;
    private LeaderboardService leaderboard;
    private PerkService perks;
    private ProtectionService protection;
    private CommandRunner commands;
    private KillTracker killTracker;
    private ClanExpansion expansion;
    private final List<ScheduledTask> tasks = new ArrayList<>();
    private boolean loaded;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadConfig();
        new ConfigAutoUpdater(this).update();
        reloadConfig();
        settings = new Settings(getConfig(), getLogger());

        messages = new Messages(this::settings);
        format = new Format(this);
        vault = new VaultHook();
        clans = new ClanService(this);
        storage = new StorageService(this);
        actions = new ClanActions(this);
        xp = new XpService(this);
        wars = new WarService(this);
        chat = new ChatService(this);
        homes = new HomeService(this);
        chests = new ChestService(this);
        leaderboard = new LeaderboardService(this);
        perks = new PerkService(this);
        protection = new ProtectionService(this);
        commands = new CommandRunner(this);
        killTracker = new KillTracker(settings.killCooldownMillis);

        try {
            List<Clan> loadedClans = storage.open();
            clans.load(loadedClans);
            refundEscrow();
            getLogger().info("Loaded " + clans.count() + " clan(s) from " + storage.backend() + ".");
        } catch (Exception failure) {
            getLogger().log(Level.SEVERE, "Could not open the clan database. RexClans is turning off so no clan data "
                    + "is overwritten. Check the storage section of config.yml.", failure);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        loaded = true;

        hookVault();
        protection.refresh();

        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ChatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MenuListener(this), this);

        register("clan", new ClanCommand(this));
        register("clanadmin", new ClanAdminCommand(this));
        register("clanchat", new ClanChatCommand(this, ChatService.Channel.CLAN));
        register("allychat", new ClanChatCommand(this, ChatService.Channel.ALLY));

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            expansion = new ClanExpansion(this);
            expansion.register();
            getLogger().info("PlaceholderAPI found: %rexclans_...% placeholders are ready.");
        }
        Bukkit.getServicesManager().register(RexClansAPI.class, new Api(), this, ServicePriority.Normal);

        if (BSTATS_PLUGIN_ID > 0) {
            try {
                new Metrics(this, BSTATS_PLUGIN_ID);
            } catch (Throwable failure) {
                getLogger().fine("bStats could not start: " + failure.getMessage());
            }
        }

        leaderboard.rebuild();
        startTasks();
    }

    @Override
    public void onDisable() {
        for (ScheduledTask task : tasks) {
            task.cancel();
        }
        tasks.clear();
        if (!loaded) {
            return;
        }
        try {
            wars.shutdown();
        } catch (RuntimeException failure) {
            getLogger().log(Level.WARNING, "Could not end running wars cleanly.", failure);
        }
        try {
            chests.shutdown();
        } catch (RuntimeException failure) {
            getLogger().log(Level.WARNING, "Could not close open clan chests cleanly.", failure);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                try {
                    player.closeInventory();
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (expansion != null) {
            expansion.unregister();
        }
        Bukkit.getServicesManager().unregisterAll(this);
        storage.shutdown();
    }

    public void reload() {
        reloadConfig();
        new ConfigAutoUpdater(this).update();
        reloadConfig();
        settings = new Settings(getConfig(), getLogger());
        killTracker.cooldownMillis(settings.killCooldownMillis);
        hookVault();
        protection.refresh();
        if (expansion != null) {
            expansion.clearCache();
        }
        leaderboard.rebuild();
    }

    private void hookVault() {
        if (vault.setup()) {
            getLogger().info("Vault economy found: clan bank and costs are on.");
        } else {
            getLogger().info("No Vault economy found: the clan bank, costs and war wagers are off.");
        }
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command /" + name + " is missing from plugin.yml.");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    /** Wager money held for a war when the server stopped goes back to the clan bank. */
    private void refundEscrow() {
        long now = System.currentTimeMillis();
        for (Clan clan : clans.all()) {
            if (clan.escrow() > 0D) {
                double amount = clan.escrow();
                clan.escrow(0D);
                clan.bank(clan.bank() + amount);
                clan.log(new BankEntry(now, "war", "war-refund", amount, clan.bank()));
                getLogger().info("Returned " + amount + " of war wager to clan " + clan.name() + ".");
            }
        }
    }

    private void startTasks() {
        tasks.add(SchedulerUtils.runSyncTimer(this, wars::tick, 20L, 20L));
        long saveTicks = settings.saveIntervalSeconds * 20L;
        tasks.add(SchedulerUtils.runSyncTimer(this, () -> {
            chests.snapshot();
            storage.saveDirty();
        }, saveTicks, saveTicks));
        long boardTicks = settings.leaderboardRefreshSeconds * 20L;
        tasks.add(SchedulerUtils.runSyncTimer(this, leaderboard::rebuild, boardTicks, boardTicks));
        tasks.add(SchedulerUtils.runSyncTimer(this, () -> {
            long now = System.currentTimeMillis();
            clans.purge(now);
            killTracker.purge(now);
        }, 1200L, 1200L));
        long playtimeTicks = settings.xpPlaytimeMinutes * 1200L;
        tasks.add(SchedulerUtils.runSyncTimer(this, this::playtimeXp, playtimeTicks, playtimeTicks));
        long perkTicks = settings.perksIntervalSeconds * 20L;
        tasks.add(SchedulerUtils.runSyncTimer(this, perks::tick, perkTicks, perkTicks));
    }

    private void playtimeXp() {
        long amount = settings.xpPlaytimeAmount;
        if (amount <= 0L) {
            return;
        }
        for (Clan clan : clans.all()) {
            int online = clans.onlineCount(clan);
            if (online > 0) {
                xp.add(clan, amount * online, true);
            }
        }
    }

    // ---- accessors ----

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public Format format() {
        return format;
    }

    public VaultHook vault() {
        return vault;
    }

    public ClanService clans() {
        return clans;
    }

    public StorageService storage() {
        return storage;
    }

    public ClanActions actions() {
        return actions;
    }

    public XpService xp() {
        return xp;
    }

    public WarService wars() {
        return wars;
    }

    public ChatService chat() {
        return chat;
    }

    public HomeService homes() {
        return homes;
    }

    public ChestService chests() {
        return chests;
    }

    public LeaderboardService leaderboard() {
        return leaderboard;
    }

    public ProtectionService protection() {
        return protection;
    }

    public CommandRunner commands() {
        return commands;
    }

    public KillTracker killTracker() {
        return killTracker;
    }

    private final class Api implements RexClansAPI {

        @Override
        public Clan getClan(UUID player) {
            return clans.clanOf(player);
        }

        @Override
        public Clan getClanByName(String name) {
            return clans.byName(name);
        }

        @Override
        public Collection<Clan> getClans() {
            return clans.all();
        }

        @Override
        public Relation getRelation(UUID playerA, UUID playerB) {
            return clans.relation(playerA, playerB);
        }

        @Override
        public boolean isProtected(UUID attacker, UUID victim) {
            return protection.isProtected(attacker, victim);
        }

        @Override
        public int getLevel(Clan clan) {
            return clans.level(clan);
        }

        @Override
        public void addXp(Clan clan, long amount) {
            xp.add(clan, amount, false);
        }

        @Override
        public boolean isAtWar(Clan clan) {
            return clan != null && wars.warOf(clan.id()) != null;
        }
    }
}
