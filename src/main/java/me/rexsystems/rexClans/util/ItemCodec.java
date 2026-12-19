package me.rexsystems.rexClans.util;

import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/** Stores items with Paper's own format, which upgrades old items when the game updates. */
public final class ItemCodec {

    private ItemCodec() {
    }

    public static Map<Integer, String> encode(ItemStack[] contents) {
        Map<Integer, String> map = new HashMap<>();
        if (contents == null) {
            return map;
        }
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType().isAir() || item.getAmount() <= 0) {
                continue;
            }
            map.put(slot, Base64.getEncoder().encodeToString(item.serializeAsBytes()));
        }
        return map;
    }

    public static ItemStack[] decode(Map<Integer, String> data, int size, Logger logger) {
        ItemStack[] contents = new ItemStack[size];
        for (Map.Entry<Integer, String> entry : data.entrySet()) {
            int slot = entry.getKey();
            try {
                ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(entry.getValue()));
                if (slot >= 0 && slot < size) {
                    contents[slot] = item;
                } else {
                    // slot outside the chest (should not happen, chests never shrink): keep the item anyway
                    for (int free = 0; free < size; free++) {
                        if (contents[free] == null && !data.containsKey(free)) {
                            contents[free] = item;
                            break;
                        }
                    }
                }
            } catch (RuntimeException failure) {
                logger.warning("Could not read a clan chest item in slot " + slot + ": " + failure.getMessage());
            }
        }
        return contents;
    }
}
