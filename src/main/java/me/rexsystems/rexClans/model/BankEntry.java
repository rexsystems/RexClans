package me.rexsystems.rexClans.model;

/** One line of the clan bank history. Amount is positive for money in, negative for money out. */
public record BankEntry(long time, String actor, String type, double amount, double balanceAfter) {
}
