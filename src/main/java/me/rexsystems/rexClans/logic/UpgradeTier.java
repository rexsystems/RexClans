package me.rexsystems.rexClans.logic;

/** One step of an upgrade: what it gives, what it costs from the bank and the clan level it needs. */
public record UpgradeTier(double value, double cost, int requiredLevel) {
}
