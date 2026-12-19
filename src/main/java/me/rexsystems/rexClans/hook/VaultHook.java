package me.rexsystems.rexClans.hook;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Optional Vault economy. Every method is safe to call when Vault is missing. */
public final class VaultHook {

    private Economy economy;

    public boolean setup() {
        economy = null;
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (registration == null) {
            return false;
        }
        economy = registration.getProvider();
        return economy != null;
    }

    public boolean enabled() {
        return economy != null;
    }

    public double balance(OfflinePlayer player) {
        return economy == null ? 0D : economy.getBalance(player);
    }

    public boolean has(OfflinePlayer player, double amount) {
        return amount <= 0D || (economy != null && economy.has(player, amount));
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        if (amount <= 0D) {
            return true;
        }
        if (economy == null) {
            return false;
        }
        EconomyResponse response = economy.withdrawPlayer(player, amount);
        return response != null && response.transactionSuccess();
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        if (amount <= 0D) {
            return true;
        }
        if (economy == null) {
            return false;
        }
        EconomyResponse response = economy.depositPlayer(player, amount);
        return response != null && response.transactionSuccess();
    }
}
