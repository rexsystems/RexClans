package me.rexsystems.rexClans.logic;

import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleTableTest {

    private final RoleTable table = new RoleTable(List.of(
            new RoleSpec("member", "Member", 10, EnumSet.of(ClanPermission.DEPOSIT)),
            new RoleSpec("officer", "Officer", 50, EnumSet.of(ClanPermission.INVITE, ClanPermission.KICK)),
            new RoleSpec("recruit", "Recruit", 1, EnumSet.noneOf(ClanPermission.class))
    ), "member");

    @Test
    void ladderIsSortedWithLeaderOnTop() {
        List<RoleSpec> ordered = table.ordered();
        assertEquals("recruit", ordered.get(0).id());
        assertEquals(RoleTable.LEADER, ordered.get(ordered.size() - 1).id());
        assertEquals("member", table.defaultRole());
        assertEquals("officer", table.above("member").id());
        assertNull(table.above("officer"));
        assertEquals("recruit", table.below("member").id());
        assertNull(table.below("recruit"));
    }

    @Test
    void permissionsAndOverrides() {
        UUID ownerId = UUID.randomUUID();
        Clan clan = new Clan(UUID.randomUUID(), "Test", "T", ownerId, 0L);
        ClanMember owner = new ClanMember(ownerId, "Owner", RoleTable.LEADER, 0L);
        ClanMember officer = new ClanMember(UUID.randomUUID(), "Off", "officer", 0L);
        ClanMember member = new ClanMember(UUID.randomUUID(), "Mem", "member", 0L);
        clan.addMember(owner);
        clan.addMember(officer);
        clan.addMember(member);

        assertTrue(table.has(clan, owner, ClanPermission.WAR));
        assertTrue(table.has(clan, officer, ClanPermission.KICK));
        assertFalse(table.has(clan, member, ClanPermission.KICK));

        clan.roleOverride("member", EnumSet.of(ClanPermission.KICK));
        assertTrue(table.has(clan, member, ClanPermission.KICK));
        assertFalse(table.has(clan, member, ClanPermission.DEPOSIT));
        clan.roleOverride("member", null);
        assertTrue(table.has(clan, member, ClanPermission.DEPOSIT));

        assertTrue(table.outranks(clan, owner, officer));
        assertTrue(table.outranks(clan, officer, member));
        assertFalse(table.outranks(clan, member, officer));
        assertFalse(table.outranks(clan, officer, owner));
    }

    @Test
    void unknownRoleFallsBackToDefault() {
        assertEquals("member", table.get("ghost").id());
        RoleTable empty = new RoleTable(List.of(), "nope");
        assertEquals("member", empty.defaultRole());
    }
}
