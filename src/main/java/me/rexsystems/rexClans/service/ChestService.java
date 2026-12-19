package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.util.ItemCodec;
import me.rexsystems.rexClans.util.SchedulerUtils;
import me.rexsystems.rexClans.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The shared clan chest. On Paper several members can use it at once (it is one
 * inventory). On Folia members can be on different threads, so only one may have it
 * open at a time. Contents are written back to the clan when the last viewer closes.
 */
public final class ChestService {

    public static final class ChestHolder implements InventoryHolder {
        private final UUID clanId;
        private Inventory inventory;

        ChestHolder(UUID clanId) {
            this.clanId = clanId;
        }

        public UUID clanId() {
            return clanId;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    private final RexClans plugin;
    private final Map<UUID, Inventory> live = new ConcurrentHashMap<>();

    public ChestService(RexClans plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, Clan clan) {
        Inventory inventory;
        synchronized (live) {
            inventory = live.get(clan.id());
            if (inventory != null && SchedulerUtils.isFolia() && !inventory.getViewers().isEmpty()) {
                String user = inventory.getViewers().get(0).getName();
                plugin.messages().send(player, "chest-in-use", "player", user);
                return;
            }
            if (inventory == null) {
                int size = plugin.clans().chestRows(clan) * 9;
                ChestHolder holder = new ChestHolder(clan.id());
                inventory = Bukkit.createInventory(holder, size,
                        TextParser.parse(plugin.settings().chestTitle.replace("{clan}", TextParser.escapeValue(clan.name()))));
                holder.inventory = inventory;
                inventory.setContents(ItemCodec.decode(clan.chest(), size, plugin.getLogger()));
                live.put(clan.id(), inventory);
            }
        }
        player.openInventory(inventory);
    }

    /** Called from the close listener. Saves when nobody else is looking. */
    public void closed(HumanEntity player, Inventory inventory) {
        if (!(inventory.getHolder() instanceof ChestHolder holder)) {
            return;
        }
        Clan clan = plugin.clans().get(holder.clanId());
        synchronized (live) {
            Inventory current = live.get(holder.clanId());
            if (current != null && current != inventory) {
                return; // an old chest closing after a newer one was opened: its contents were saved already
            }
            boolean othersLooking = inventory.getViewers().stream().anyMatch(viewer -> !viewer.equals(player));
            if (clan != null) {
                clan.chest(ItemCodec.encode(inventory.getContents()));
            }
            if (!othersLooking) {
                live.remove(holder.clanId(), inventory);
            }
        }
    }

    /** Copies open chests into their clans so a periodic save includes them. Paper only. */
    public void snapshot() {
        if (SchedulerUtils.isFolia()) {
            return;
        }
        for (Map.Entry<UUID, Inventory> entry : live.entrySet()) {
            Clan clan = plugin.clans().get(entry.getKey());
            if (clan != null) {
                clan.chest(ItemCodec.encode(entry.getValue().getContents()));
            }
        }
    }

    /** True when someone has the chest open. */
    public boolean inUse(Clan clan) {
        Inventory inventory = live.get(clan.id());
        return inventory != null && !inventory.getViewers().isEmpty();
    }

    /**
     * Closes the chest for everyone (for example before an upgrade changes its size or a
     * disband empties it). On Paper the viewers are closed right away, on this thread, so
     * nobody can move items after the snapshot. On Folia callers check {@link #inUse} first.
     */
    public void closeAll(Clan clan) {
        Inventory inventory;
        synchronized (live) {
            inventory = live.remove(clan.id());
        }
        if (inventory == null) {
            return;
        }
        clan.chest(ItemCodec.encode(inventory.getContents()));
        for (HumanEntity viewer : new ArrayList<>(inventory.getViewers())) {
            if (!SchedulerUtils.isFolia()) {
                viewer.closeInventory();
            } else if (viewer instanceof Player player) {
                SchedulerUtils.runForPlayer(plugin, player, player::closeInventory);
            }
        }
    }

    /** Closes the chest for one player, for example after they were kicked. */
    public void closeFor(Player player, Clan clan) {
        Inventory inventory = live.get(clan.id());
        if (inventory != null && inventory.getViewers().contains(player)) {
            SchedulerUtils.runForPlayer(plugin, player, player::closeInventory);
        }
    }

    /** Takes everything out of the chest, used when a clan is disbanded. */
    public List<ItemStack> empty(Clan clan) {
        closeAll(clan);
        List<ItemStack> items = new ArrayList<>();
        int size = Math.max(54, plugin.clans().chestRows(clan) * 9);
        for (ItemStack item : ItemCodec.decode(clan.chest(), size, plugin.getLogger())) {
            if (item != null && !item.getType().isAir()) {
                items.add(item);
            }
        }
        clan.chest(Map.of());
        return items;
    }

    public void shutdown() {
        for (Map.Entry<UUID, Inventory> entry : live.entrySet()) {
            Clan clan = plugin.clans().get(entry.getKey());
            if (clan != null) {
                clan.chest(ItemCodec.encode(entry.getValue().getContents()));
            }
            for (HumanEntity viewer : new ArrayList<>(entry.getValue().getViewers())) {
                try {
                    viewer.closeInventory();
                } catch (RuntimeException ignored) {
                }
            }
        }
        live.clear();
    }
}
