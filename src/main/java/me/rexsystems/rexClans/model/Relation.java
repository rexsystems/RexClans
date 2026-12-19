package me.rexsystems.rexClans.model;

import java.util.Locale;

/** How two players (or their clans) relate to each other. */
public enum Relation {
    SELF,
    MEMBER,
    ALLY,
    NEUTRAL,
    ENEMY,
    WAR,
    NONE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
