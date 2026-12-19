package me.rexsystems.rexClans.menu;

import com.destroystokyo.paper.profile.PlayerProfile;
import me.rexsystems.rexClans.config.Settings;
import me.rexsystems.rexClans.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class Items {

    private Items() {
    }

    public static Material material(String name, Material fallback) {
        if (name == null) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return material == null || !material.isItem() || material.isAir() ? fallback : material;
    }

    public static ItemStack filler(String material) {
        if (material == null || material.isBlank() || material.equalsIgnoreCase("none")) {
            return null;
        }
        ItemStack item = new ItemStack(material(material, Material.GRAY_STAINED_GLASS_PANE));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.empty());
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    /** Builds a menu item from config, filling placeholders. Pairs are escaped, raw values are not. */
    public static ItemStack of(Settings.ItemSpec spec, Messages.Raw raw, String... pairs) {
        return of(material(spec.material(), Material.PAPER), spec, raw, pairs);
    }

    public static ItemStack of(Material material, Settings.ItemSpec spec, Messages.Raw raw, String... pairs) {
        ItemStack item = new ItemStack(material);
        decorate(item, spec, raw, pairs);
        return item;
    }

    public static ItemStack decorate(ItemStack item, Settings.ItemSpec spec, Messages.Raw raw, String... pairs) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(noItalic(Messages.format(spec.name(), raw, pairs)));
        List<Component> lore = new ArrayList<>();
        for (String line : spec.lore()) {
            String withRaw = raw == null ? line : raw.apply(line);
            for (String part : withRaw.split("\n", -1)) {
                lore.add(noItalic(Messages.format(part, null, pairs)));
            }
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack head(UUID uuid, String name) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        if (item.getItemMeta() instanceof SkullMeta meta) {
            Player online = Bukkit.getPlayer(uuid);
            PlayerProfile profile = online != null ? online.getPlayerProfile() : Bukkit.createProfile(uuid, name);
            meta.setPlayerProfile(profile);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static Component noItalic(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static ItemStack glow(ItemStack item, boolean glow) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && glow) {
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
        return item;
    }
}
