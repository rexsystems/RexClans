package me.rexsystems.rexClans.logic;

import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The role ladder. The leader role always exists, always ranks highest and always has
 * every permission. Other roles come from config.
 */
public final class RoleTable {

    public static final String LEADER = "leader";

    private final Map<String, RoleSpec> roles = new LinkedHashMap<>();
    private final List<RoleSpec> ordered;
    private final String defaultRole;

    public RoleTable(List<RoleSpec> specs, String defaultRole) {
        List<RoleSpec> list = new ArrayList<>();
        RoleSpec leader = null;
        int maxWeight = 0;
        for (RoleSpec spec : specs) {
            if (spec == null || spec.id() == null) {
                continue;
            }
            String id = spec.id().toLowerCase(Locale.ROOT);
            if (roles.containsKey(id)) {
                continue;
            }
            RoleSpec normalized = new RoleSpec(id, spec.display(), spec.weight(), spec.permissions());
            if (id.equals(LEADER)) {
                leader = normalized;
                continue;
            }
            maxWeight = Math.max(maxWeight, spec.weight());
            roles.put(id, normalized);
            list.add(normalized);
        }
        if (list.isEmpty()) {
            RoleSpec member = new RoleSpec("member", "<gray>Member", 10,
                    EnumSet.of(ClanPermission.DEPOSIT, ClanPermission.HOME, ClanPermission.CHEST));
            roles.put(member.id(), member);
            list.add(member);
            maxWeight = member.weight();
        }
        int leaderWeight = Math.max(maxWeight + 1, leader == null ? 0 : leader.weight());
        RoleSpec leaderSpec = new RoleSpec(LEADER, leader == null ? "<gold>Leader" : leader.display(),
                leaderWeight, ClanPermission.all());
        roles.put(LEADER, leaderSpec);
        list.add(leaderSpec);
        list.sort(Comparator.comparingInt(RoleSpec::weight));
        this.ordered = Collections.unmodifiableList(list);
        String wanted = defaultRole == null ? "" : defaultRole.toLowerCase(Locale.ROOT);
        this.defaultRole = roles.containsKey(wanted) && !wanted.equals(LEADER) ? wanted : list.get(0).id();
    }

    /** Lowest rank first, leader last. */
    public List<RoleSpec> ordered() {
        return ordered;
    }

    public RoleSpec get(String id) {
        if (id == null) {
            return roles.get(defaultRole);
        }
        RoleSpec spec = roles.get(id.toLowerCase(Locale.ROOT));
        return spec == null ? roles.get(defaultRole) : spec;
    }

    public boolean exists(String id) {
        return id != null && roles.containsKey(id.toLowerCase(Locale.ROOT));
    }

    public String defaultRole() {
        return defaultRole;
    }

    public int weight(String id) {
        return get(id).weight();
    }

    /** The next role up, never the leader (leadership moves with /clan transfer). */
    public RoleSpec above(String id) {
        int index = ordered.indexOf(get(id));
        if (index < 0 || index + 1 >= ordered.size()) {
            return null;
        }
        RoleSpec next = ordered.get(index + 1);
        return next.id().equals(LEADER) ? null : next;
    }

    public RoleSpec below(String id) {
        int index = ordered.indexOf(get(id));
        if (index <= 0) {
            return null;
        }
        return ordered.get(index - 1);
    }

    public Set<ClanPermission> permissions(Clan clan, String role) {
        RoleSpec spec = get(role);
        if (spec.id().equals(LEADER)) {
            return ClanPermission.all();
        }
        Set<ClanPermission> override = clan == null ? null : clan.roleOverride(spec.id());
        return override == null ? spec.permissions() : override;
    }

    public boolean has(Clan clan, ClanMember member, ClanPermission permission) {
        if (clan == null || member == null) {
            return false;
        }
        if (member.uuid().equals(clan.owner())) {
            return true;
        }
        return permissions(clan, member.role()).contains(permission);
    }

    /** True when {@code actor} ranks strictly above {@code target}. */
    public boolean outranks(Clan clan, ClanMember actor, ClanMember target) {
        if (actor == null || target == null) {
            return false;
        }
        if (actor.uuid().equals(clan.owner())) {
            return !target.uuid().equals(clan.owner());
        }
        if (target.uuid().equals(clan.owner())) {
            return false;
        }
        return weight(actor.role()) > weight(target.role());
    }
}
