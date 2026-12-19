package me.rexsystems.rexClans.logic;

import me.rexsystems.rexClans.model.ClanPermission;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** A clan role from config. A higher weight means a higher rank. */
public record RoleSpec(String id, String display, int weight, Set<ClanPermission> permissions) {

    public RoleSpec {
        permissions = permissions == null || permissions.isEmpty()
                ? Collections.unmodifiableSet(EnumSet.noneOf(ClanPermission.class))
                : Collections.unmodifiableSet(EnumSet.copyOf(permissions));
    }
}
