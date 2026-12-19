package me.rexsystems.rexClans.listener;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.logic.War;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.Relation;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;

import java.util.UUID;

/** Friendly fire protection, kill stats, clan XP from kills and war scoring. */
public final class CombatListener implements Listener {

    private final RexClans plugin;

    public CombatListener(RexClans plugin) {
        this.plugin = plugin;
    }

    /** The player behind any kind of damage: arrows, tridents, potions, TNT and tamed pets. */
    static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            return shooter instanceof Player player ? player : null;
        }
        if (damager instanceof TNTPrimed tnt) {
            return tnt.getSource() instanceof Player player ? player : null;
        }
        if (damager instanceof AreaEffectCloud cloud) {
            return cloud.getSource() instanceof Player player ? player : null;
        }
        if (damager instanceof Tameable pet && pet.isTamed() && pet.getOwner() instanceof Player owner) {
            return owner;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = attacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        if (plugin.protection().isProtected(attacker, victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent event) {
        ThrownPotion potion = event.getPotion();
        if (!(potion.getShooter() instanceof Player attacker) || !harmful(potion)) {
            return;
        }
        for (LivingEntity entity : event.getAffectedEntities()) {
            if (entity instanceof Player victim && !victim.equals(attacker)
                    && plugin.protection().isProtected(attacker, victim)) {
                event.setIntensity(entity, 0D);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCloud(AreaEffectCloudApplyEvent event) {
        AreaEffectCloud cloud = event.getEntity();
        if (!(cloud.getSource() instanceof Player attacker)) {
            return;
        }
        boolean harmful = cloud.getCustomEffects().stream().anyMatch(CombatListener::harmful)
                || (cloud.getBasePotionType() != null && cloud.getBasePotionType().getPotionEffects().stream()
                .anyMatch(CombatListener::harmful));
        if (!harmful) {
            return;
        }
        event.getAffectedEntities().removeIf(entity -> entity instanceof Player victim && !victim.equals(attacker)
                && plugin.protection().isProtected(attacker, victim));
    }

    private static boolean harmful(ThrownPotion potion) {
        return potion.getEffects().stream().anyMatch(CombatListener::harmful);
    }

    private static boolean harmful(PotionEffect effect) {
        return effect.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && plugin.settings().homeCancelOnDamage
                && plugin.homes().waiting(player.getUniqueId())) {
            plugin.homes().cancel(player.getUniqueId(), true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }
        Settings settings = plugin.settings();
        Clan killerClan = plugin.clans().clanOf(killer);
        Clan victimClan = plugin.clans().clanOf(victim);
        Relation relation = plugin.clans().relation(killerClan, victimClan);
        if (relation == Relation.MEMBER) {
            return; // team kills (friendly fire on) never count
        }
        if (killerClan != null) {
            ClanMember member = killerClan.member(killer.getUniqueId());
            if (member != null) {
                member.kills(member.kills() + 1);
            }
            killerClan.kills(killerClan.kills() + 1);
        }
        if (victimClan != null) {
            ClanMember member = victimClan.member(victim.getUniqueId());
            if (member != null) {
                member.deaths(member.deaths() + 1);
            }
            victimClan.deaths(victimClan.deaths() + 1);
        }
        boolean warKill = plugin.wars().onKill(killerClan, victimClan);
        if (warKill) {
            War war = plugin.wars().warOf(killerClan.id());
            if (war != null) {
                String score = war.score(killerClan.id()) + " - " + war.score(victimClan.id());
                plugin.messages().send(plugin.clans().online(killerClan), "war-kill", null, "player", killer.getName(),
                        "victim", victim.getName(), "score", score);
                String enemyScore = war.score(victimClan.id()) + " - " + war.score(killerClan.id());
                plugin.messages().send(plugin.clans().online(victimClan), "war-death", null, "player", killer.getName(),
                        "victim", victim.getName(), "score", enemyScore);
            }
        }
        if (killerClan == null || relation == Relation.ALLY) {
            return;
        }
        if (victimClan == null && settings.xpIgnoreClanless) {
            return;
        }
        UUID killerId = killer.getUniqueId();
        if (!plugin.killTracker().reward(killerId, victim.getUniqueId(), System.currentTimeMillis())) {
            return;
        }
        long xp = settings.xpPlayerKill;
        if (relation == Relation.ENEMY) {
            xp += settings.xpEnemyBonus;
        }
        if (warKill) {
            xp += settings.xpWarKillBonus;
        }
        plugin.xp().add(killerClan, xp, true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMobDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Player || plugin.settings().xpMobKill <= 0L) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        Clan clan = plugin.clans().clanOf(killer);
        if (clan != null) {
            plugin.xp().add(clan, plugin.settings().xpMobKill, true);
        }
    }
}
