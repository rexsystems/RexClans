package me.rexsystems.rexClans.model;

/** A saved clan home. Kept free of Bukkit types so it can be stored and tested anywhere. */
public record Home(String name, String world, double x, double y, double z, float yaw, float pitch,
                   long createdAt, String createdBy) {
}
