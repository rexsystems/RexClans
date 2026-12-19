package me.rexsystems.rexClans.model;

import java.util.UUID;

public final class ClanMember {

    private final UUID uuid;
    private String name;
    private String role;
    private final long joinedAt;
    private int kills;
    private int deaths;
    private double deposited;
    private long lastSeen;

    public ClanMember(UUID uuid, String name, String role, long joinedAt) {
        this.uuid = uuid;
        this.name = name == null ? "?" : name;
        this.role = role;
        this.joinedAt = joinedAt;
        this.lastSeen = joinedAt;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        if (name != null && !name.isBlank()) {
            this.name = name;
        }
    }

    public String role() {
        return role;
    }

    public void role(String role) {
        this.role = role;
    }

    public long joinedAt() {
        return joinedAt;
    }

    public int kills() {
        return kills;
    }

    public void kills(int kills) {
        this.kills = Math.max(0, kills);
    }

    public int deaths() {
        return deaths;
    }

    public void deaths(int deaths) {
        this.deaths = Math.max(0, deaths);
    }

    public double deposited() {
        return deposited;
    }

    public void deposited(double deposited) {
        this.deposited = deposited;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public void lastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    public double kdr() {
        return deaths == 0 ? kills : (double) kills / deaths;
    }
}
