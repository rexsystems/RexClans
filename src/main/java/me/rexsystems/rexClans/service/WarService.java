package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.api.event.ClanWarEndEvent;
import me.rexsystems.rexClans.api.event.ClanWarStartEvent;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.TimeFormat;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.util.Messages;
import me.rexsystems.rexClans.util.SchedulerUtils;
import me.rexsystems.rexClans.util.Sounds;
import me.rexsystems.rexClans.util.TextParser;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Clan wars: requests, wagers held in escrow, scoring, boss bars and payouts. */
public final class WarService {

    private record PairKey(UUID a, UUID b) {
        static PairKey of(UUID x, UUID y) {
            return x.compareTo(y) < 0 ? new PairKey(x, y) : new PairKey(y, x);
        }
    }

    private record Bars(BossBar sideA, BossBar sideB, Set<UUID> viewersA, Set<UUID> viewersB) {
    }

    private final RexClans plugin;
    private final Map<UUID, War> byClan = new ConcurrentHashMap<>();
    private final Map<UUID, War> wars = new ConcurrentHashMap<>();
    private final Map<UUID, Bars> bars = new ConcurrentHashMap<>();
    /** declaring clan id + target clan id to wager, alongside clans().allyRequests style expiry. */
    private final Map<PairKey, Double> pendingWagers = new ConcurrentHashMap<>();
    private final Map<UUID, Map<UUID, Long>> requests = new ConcurrentHashMap<>();
    private final Map<PairKey, Long> cooldowns = new ConcurrentHashMap<>();

    public WarService(RexClans plugin) {
        this.plugin = plugin;
    }

    public War warOf(UUID clan) {
        return clan == null ? null : byClan.get(clan);
    }

    public boolean atWar(UUID a, UUID b) {
        War war = byClan.get(a);
        return war != null && war.involves(b) && war.state() != War.State.ENDED;
    }

    public Collection<War> active() {
        return Collections.unmodifiableCollection(wars.values());
    }

    // ---- commands ----

    public void declare(Player player, Clan clan, Clan target, double wager) {
        Settings settings = plugin.settings();
        Messages messages = plugin.messages();
        if (!settings.warsEnabled) {
            messages.send(player, "war-disabled");
            return;
        }
        if (target.id().equals(clan.id())) {
            messages.send(player, "war-self");
            return;
        }
        if (byClan.containsKey(clan.id())) {
            messages.send(player, "war-already");
            return;
        }
        if (byClan.containsKey(target.id())) {
            messages.send(player, "war-target-busy", "clan", target.name());
            return;
        }
        if (clan.isAlly(target.id())) {
            messages.send(player, "war-ally", "clan", target.name());
            return;
        }
        long cooldown = cooldownLeft(clan.id(), target.id());
        if (cooldown > 0) {
            messages.send(player, "war-cooldown", "time", TimeFormat.seconds(cooldown));
            return;
        }
        if (plugin.clans().onlineCount(clan) < settings.warMinOnline
                || plugin.clans().onlineCount(target) < settings.warMinOnline) {
            messages.send(player, "war-min-online", "amount", String.valueOf(settings.warMinOnline));
            return;
        }
        if (wager > 0D) {
            if (settings.warMaxWager > 0D && wager > settings.warMaxWager) {
                messages.send(player, "war-wager-max", "amount", settings.money(settings.warMaxWager));
                return;
            }
            if (clan.bank() < wager) {
                messages.send(player, "war-wager-bank", "amount", settings.money(wager));
                return;
            }
        }
        long now = System.currentTimeMillis();
        requests.computeIfAbsent(target.id(), key -> new ConcurrentHashMap<>())
                .put(clan.id(), now + settings.warRequestSeconds * 1000L);
        pendingWagers.put(PairKey.of(clan.id(), target.id()), Math.max(0D, wager));

        Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(clan));
        String mode = settings.warMode == War.Mode.KILLS
                ? settings.message("war-mode-kills").replace("{target}", String.valueOf(settings.warKillTarget))
                .replace("{time}", String.valueOf(settings.warDurationMinutes))
                : settings.message("war-mode-timed").replace("{time}", String.valueOf(settings.warDurationMinutes));
        raw.put("mode", mode);
        messages.send(player, "war-declared", "clan", target.name(), "wager", settings.money(wager));
        for (Player officer : withPermission(target, ClanPermission.WAR)) {
            messages.send(officer, "war-request", raw, "clan", clan.name(), "wager", settings.money(wager),
                    "seconds", String.valueOf(settings.warRequestSeconds));
            SchedulerUtils.runForPlayer(plugin, officer, () -> Sounds.play(officer, settings, "war-request"));
        }
    }

    public void accept(Player player, Clan clan, Clan from) {
        Settings settings = plugin.settings();
        Messages messages = plugin.messages();
        long now = System.currentTimeMillis();
        Map<UUID, Long> incoming = requests.get(clan.id());
        Long until = incoming == null ? null : incoming.remove(from.id());
        if (until == null || until < now) {
            messages.send(player, "war-no-request", "clan", from.name());
            return;
        }
        if (byClan.containsKey(clan.id()) || byClan.containsKey(from.id())) {
            messages.send(player, "war-target-busy", "clan", from.name());
            return;
        }
        if (clan.isAlly(from.id())) {
            messages.send(player, "war-ally", "clan", from.name());
            return;
        }
        Double wagerValue = pendingWagers.remove(PairKey.of(clan.id(), from.id()));
        double wager = wagerValue == null ? 0D : wagerValue;
        if (wager > 0D) {
            // take both stakes or none
            Clan first = clan.id().compareTo(from.id()) < 0 ? clan : from;
            Clan second = first == clan ? from : clan;
            synchronized (first) {
                synchronized (second) {
                    if (clan.bank() < wager) {
                        messages.send(player, "war-wager-bank", "amount", settings.money(wager));
                        return;
                    }
                    if (from.bank() < wager) {
                        messages.send(player, "war-wager-other-bank", "clan", from.name());
                        return;
                    }
                    for (Clan side : List.of(clan, from)) {
                        side.bank(side.bank() - wager);
                        side.escrow(side.escrow() + wager);
                        side.log(new BankEntry(now, "war", "war-wager", -wager, side.bank()));
                    }
                }
            }
        }
        long startsAt = now + settings.warPreparationSeconds * 1000L;
        long endsAt = startsAt + settings.warDurationMinutes * 60_000L;
        War war = new War(UUID.randomUUID(), from.id(), clan.id(), settings.warMode, settings.warKillTarget,
                startsAt, endsAt, wager);
        wars.put(war.id(), war);
        byClan.put(from.id(), war);
        byClan.put(clan.id(), war);
        if (settings.warBossbar) {
            bars.put(war.id(), new Bars(newBar(), newBar(), ConcurrentHashMap.newKeySet(), ConcurrentHashMap.newKeySet()));
        }
        plugin.storage().save(clan);
        plugin.storage().save(from);
        Bukkit.getPluginManager().callEvent(new ClanWarStartEvent(from, clan, war.wager()));
        Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(from)).put("enemy_tag", plugin.format().tag(clan));
        messages.broadcast("war-started-broadcast", raw, "clan", from.name(), "enemy", clan.name(),
                "wager", settings.money(wager), "seconds", String.valueOf(settings.warPreparationSeconds));
        tick();
    }

    public void deny(Player player, Clan clan, Clan from) {
        Map<UUID, Long> incoming = requests.get(clan.id());
        if (incoming == null || incoming.remove(from.id()) == null) {
            plugin.messages().send(player, "war-no-request", "clan", from.name());
            return;
        }
        pendingWagers.remove(PairKey.of(clan.id(), from.id()));
        plugin.messages().send(player, "war-denied", "clan", from.name());
        plugin.messages().send(withPermission(from, ClanPermission.WAR), "war-denied-other", null, "clan", clan.name());
    }

    public void surrender(Player player, Clan clan) {
        War war = byClan.get(clan.id());
        if (war == null) {
            plugin.messages().send(player, "war-none");
            return;
        }
        War.Outcome outcome = war.surrender(clan.id());
        if (outcome != null) {
            finish(war, outcome);
        }
    }

    public List<UUID> incoming(UUID clan) {
        Map<UUID, Long> incoming = requests.get(clan);
        if (incoming == null) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        List<UUID> list = new ArrayList<>();
        incoming.forEach((from, until) -> {
            if (until >= now && plugin.clans().get(from) != null) {
                list.add(from);
            }
        });
        return list;
    }

    // ---- scoring ----

    /** Called for every player kill. Returns true when it scored a war point. */
    public boolean onKill(Clan killerClan, Clan victimClan) {
        if (killerClan == null || victimClan == null) {
            return false;
        }
        War war = byClan.get(killerClan.id());
        if (war == null || !war.involves(victimClan.id())) {
            return false;
        }
        boolean scored = war.addKill(killerClan.id());
        if (scored) {
            War.Outcome outcome = war.check(System.currentTimeMillis());
            if (outcome != null) {
                SchedulerUtils.runSync(plugin, () -> finish(war, outcome));
            } else {
                updateBars(war);
            }
        }
        return scored;
    }

    /** Runs every second on the global thread. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (War war : List.copyOf(wars.values())) {
            if (war.tryStart(now)) {
                Clan a = plugin.clans().get(war.clanA());
                Clan b = plugin.clans().get(war.clanB());
                if (a != null && b != null) {
                    List<Player> players = new ArrayList<>(plugin.clans().online(a));
                    players.addAll(plugin.clans().online(b));
                    plugin.messages().send(players, "war-fight", null, "clan", a.name(), "enemy", b.name());
                    for (Player player : players) {
                        SchedulerUtils.runForPlayer(plugin, player, () -> Sounds.play(player, plugin.settings(), "war-start"));
                    }
                }
            }
            War.Outcome outcome = war.check(now);
            if (outcome != null) {
                finish(war, outcome);
            } else {
                updateBars(war);
            }
        }
        requests.values().forEach(map -> map.values().removeIf(until -> until < now));
        cooldowns.values().removeIf(until -> until < now);
    }

    // ---- ending ----

    /** A clan was disbanded: its war ends as a loss, or is cancelled if the war has not started. */
    public void clanRemoved(Clan clan) {
        requests.remove(clan.id());
        requests.values().forEach(map -> map.remove(clan.id()));
        pendingWagers.keySet().removeIf(key -> key.a().equals(clan.id()) || key.b().equals(clan.id()));
        War war = byClan.get(clan.id());
        if (war == null) {
            return;
        }
        War.Outcome outcome = war.state() == War.State.ACTIVE ? war.forfeit(clan.id(), "disband") : war.cancel("disband");
        if (outcome != null) {
            finish(war, outcome);
        }
    }

    public void cancel(War war, String reason) {
        War.Outcome outcome = war.cancel(reason);
        if (outcome != null) {
            finish(war, outcome);
        }
    }

    /** Server stop: every running war is cancelled and stakes go back to the banks. */
    public void shutdown() {
        for (War war : List.copyOf(wars.values())) {
            War.Outcome outcome = war.cancel("shutdown");
            if (outcome != null) {
                settle(war, outcome);
            }
            removeBars(war, true);
        }
        wars.clear();
        byClan.clear();
    }

    private void finish(War war, War.Outcome outcome) {
        if (wars.remove(war.id()) == null) {
            return;
        }
        byClan.remove(war.clanA(), war);
        byClan.remove(war.clanB(), war);
        removeBars(war, false);
        settle(war, outcome);
        cooldowns.put(PairKey.of(war.clanA(), war.clanB()),
                System.currentTimeMillis() + plugin.settings().warCooldownMinutes * 60_000L);

        Settings settings = plugin.settings();
        Clan a = plugin.clans().get(war.clanA());
        Clan b = plugin.clans().get(war.clanB());
        String nameA = a == null ? "?" : a.name();
        String nameB = b == null ? "?" : b.name();
        String score = war.scoreA() + " - " + war.scoreB();
        if (outcome.cancelled()) {
            List<Player> players = new ArrayList<>(plugin.clans().online(a));
            players.addAll(plugin.clans().online(b));
            plugin.messages().send(players, "war-cancelled", null, "clan", nameA, "enemy", nameB);
        } else if (outcome.draw()) {
            plugin.messages().broadcast("war-draw-broadcast", null, "clan", nameA, "enemy", nameB, "score", score);
        } else {
            Clan winner = plugin.clans().get(outcome.winner());
            Clan loser = plugin.clans().get(outcome.loser());
            String winnerName = winner == null ? "?" : winner.name();
            String loserName = loser == null ? "?" : loser.name();
            double pot = war.wager() * 2D * (1D - settings.warTaxPercent / 100D);
            String key = switch (outcome.reason()) {
                case "surrender" -> "war-surrender-broadcast";
                case "disband" -> "war-forfeit-broadcast";
                default -> "war-won-broadcast";
            };
            Messages.Raw raw = Messages.raw().put("tag", plugin.format().tag(winner));
            plugin.messages().broadcast(key, raw, "winner", winnerName, "loser", loserName, "score", score,
                    "prize", settings.money(war.wager() > 0D ? pot : 0D));
            if (winner != null) {
                plugin.xp().add(winner, settings.xpWarWin, false);
                plugin.commands().runForMembers(winner, settings.warWinnerCommands, plugin.clans().level(winner));
                for (Player player : plugin.clans().online(winner)) {
                    SchedulerUtils.runForPlayer(plugin, player, () -> Sounds.play(player, settings, "war-win"));
                }
            }
        }
        Bukkit.getPluginManager().callEvent(new ClanWarEndEvent(a, b,
                outcome.winner() == null ? null : plugin.clans().get(outcome.winner()),
                outcome.draw(), outcome.cancelled(), war.scoreA(), war.scoreB()));
        if (a != null) {
            plugin.storage().save(a);
        }
        if (b != null) {
            plugin.storage().save(b);
        }
    }

    /** Moves the stakes out of escrow and updates win/loss stats. */
    private void settle(War war, War.Outcome outcome) {
        Settings settings = plugin.settings();
        Clan a = plugin.clans().get(war.clanA());
        Clan b = plugin.clans().get(war.clanB());
        double wager = war.wager();
        long now = System.currentTimeMillis();
        if (outcome.cancelled() || outcome.draw()) {
            for (Clan side : new Clan[]{a, b}) {
                if (side == null || wager <= 0D) {
                    continue;
                }
                synchronized (side) {
                    double back = Math.min(wager, side.escrow());
                    side.escrow(side.escrow() - back);
                    side.bank(side.bank() + back);
                    side.log(new BankEntry(now, "war", "war-refund", back, side.bank()));
                }
            }
            if (outcome.draw()) {
                if (a != null) {
                    a.warDraws(a.warDraws() + 1);
                }
                if (b != null) {
                    b.warDraws(b.warDraws() + 1);
                }
            }
            return;
        }
        Clan winner = outcome.winner().equals(war.clanA()) ? a : b;
        Clan loser = winner == a ? b : a;
        double pot = 0D;
        for (Clan side : new Clan[]{a, b}) {
            if (side == null || wager <= 0D) {
                continue;
            }
            synchronized (side) {
                double taken = Math.min(wager, side.escrow());
                side.escrow(side.escrow() - taken);
                pot += taken;
            }
        }
        if (winner != null) {
            winner.warWins(winner.warWins() + 1);
            if (pot > 0D) {
                double prize = Clan.round(pot * (1D - settings.warTaxPercent / 100D));
                synchronized (winner) {
                    winner.bank(winner.bank() + prize);
                    winner.log(new BankEntry(now, "war", "war-prize", prize, winner.bank()));
                }
            }
        }
        if (loser != null) {
            loser.warLosses(loser.warLosses() + 1);
        }
    }

    // ---- boss bars ----

    private BossBar newBar() {
        BossBar.Color color;
        try {
            color = BossBar.Color.valueOf(plugin.settings().warBossbarColor.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            color = BossBar.Color.RED;
        }
        return BossBar.bossBar(net.kyori.adventure.text.Component.empty(), 1F, color, BossBar.Overlay.PROGRESS);
    }

    private void updateBars(War war) {
        Bars set = bars.get(war.id());
        if (set == null) {
            return;
        }
        Clan a = plugin.clans().get(war.clanA());
        Clan b = plugin.clans().get(war.clanB());
        if (a == null || b == null) {
            return;
        }
        long now = System.currentTimeMillis();
        update(set.sideA(), set.viewersA(), war, a, b, now);
        update(set.sideB(), set.viewersB(), war, b, a, now);
    }

    private void update(BossBar bar, Set<UUID> viewers, War war, Clan own, Clan enemy, long now) {
        Settings settings = plugin.settings();
        boolean preparing = war.state() == War.State.PREPARING;
        long secondsLeft = Math.max(0L, ((preparing ? war.startsAt() : war.endsAt()) - now + 999L) / 1000L);
        String format = preparing ? settings.warBossbarPreparing : settings.warBossbarActive;
        String text = format
                .replace("{clan}", TextParser.escapeValue(own.name()))
                .replace("{enemy}", TextParser.escapeValue(enemy.name()))
                .replace("{tag}", plugin.format().tag(own))
                .replace("{enemy_tag}", plugin.format().tag(enemy))
                .replace("{score}", String.valueOf(war.score(own.id())))
                .replace("{enemy_score}", String.valueOf(war.score(enemy.id())))
                .replace("{target}", String.valueOf(war.killTarget()))
                .replace("{time}", TimeFormat.clock(secondsLeft));
        bar.name(TextParser.parse(text));
        float progress;
        if (preparing) {
            long total = Math.max(1L, war.startsAt() - (war.startsAt() - settings.warPreparationSeconds * 1000L));
            progress = Math.min(1F, Math.max(0F, (war.startsAt() - now) / (float) total));
        } else if (war.mode() == War.Mode.KILLS) {
            progress = Math.min(1F, Math.max(0F, war.score(own.id()) / (float) war.killTarget()));
        } else {
            long total = Math.max(1L, war.endsAt() - war.startsAt());
            progress = Math.min(1F, Math.max(0F, (war.endsAt() - now) / (float) total));
        }
        bar.progress(progress);
        for (ClanMember member : own.members()) {
            Player player = Bukkit.getPlayer(member.uuid());
            if (player != null && player.isOnline() && viewers.add(player.getUniqueId())) {
                SchedulerUtils.runForPlayer(plugin, player, () -> player.showBossBar(bar));
            }
        }
        viewers.removeIf(uuid -> Bukkit.getPlayer(uuid) == null);
    }

    private void removeBars(War war, boolean direct) {
        Bars set = bars.remove(war.id());
        if (set == null) {
            return;
        }
        hide(set.sideA(), set.viewersA(), direct);
        hide(set.sideB(), set.viewersB(), direct);
    }

    private void hide(BossBar bar, Set<UUID> viewers, boolean direct) {
        for (UUID uuid : viewers) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                continue;
            }
            if (direct) {
                player.hideBossBar(bar);
            } else {
                SchedulerUtils.runForPlayer(plugin, player, () -> player.hideBossBar(bar));
            }
        }
        viewers.clear();
    }

    /** A rejoining player sees the bar again on the next tick. */
    public void forgetViewer(UUID player) {
        for (Bars set : bars.values()) {
            set.viewersA().remove(player);
            set.viewersB().remove(player);
        }
    }

    // ---- helpers ----

    private long cooldownLeft(UUID a, UUID b) {
        Long until = cooldowns.get(PairKey.of(a, b));
        if (until == null) {
            return 0L;
        }
        long left = until - System.currentTimeMillis();
        return left <= 0L ? 0L : (left + 999L) / 1000L;
    }

    private List<Player> withPermission(Clan clan, ClanPermission permission) {
        List<Player> list = new ArrayList<>();
        for (Player player : plugin.clans().online(clan)) {
            if (plugin.settings().roles.has(clan, clan.member(player.getUniqueId()), permission)) {
                list.add(player);
            }
        }
        return list;
    }
}
