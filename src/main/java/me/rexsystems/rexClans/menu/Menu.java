package me.rexsystems.rexClans.menu;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** A chest menu. Each slot can hold an action that runs when the viewer clicks it. */
public abstract class Menu implements InventoryHolder {

    protected final RexClans plugin;
    protected final Player viewer;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
    private Inventory inventory;

    protected Menu(RexClans plugin, Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    protected abstract String title();

    protected abstract int rows();

    /** Fills the inventory. Called on open and on refresh. */
    protected abstract void draw();

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void open() {
        inventory = Bukkit.createInventory(this, Math.max(1, Math.min(6, rows())) * 9, TextParser.parse(title()));
        redraw();
        viewer.openInventory(inventory);
    }

    public void redraw() {
        actions.clear();
        inventory.clear();
        draw();
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, null);
    }

    protected void set(int slot, ItemStack item, BiConsumer<Player, ClickType> action) {
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        } else {
            actions.remove(slot);
        }
    }

    protected void fill() {
        ItemStack filler = Items.filler(plugin.settings().fillerMaterial);
        if (filler == null) {
            return;
        }
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, filler);
            }
        }
    }

    protected void close() {
        viewer.closeInventory();
    }

    void click(Player player, int slot, ClickType type) {
        BiConsumer<Player, ClickType> action = actions.get(slot);
        if (action != null) {
            action.accept(player, type);
        }
    }
}
