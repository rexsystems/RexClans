package me.rexsystems.rexClans.storage;

import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.model.Home;
import me.rexsystems.rexClans.model.JoinMode;
import me.rexsystems.rexClans.model.UpgradeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanStoreTest {

    @TempDir
    File folder;

    private Clan sample() {
        UUID owner = UUID.randomUUID();
        Clan clan = new Clan(UUID.randomUUID(), "Wolves", "<red>WLF", owner, 1234L);
        clan.addMember(new ClanMember(owner, "Alpha", "leader", 1234L));
        ClanMember member = new ClanMember(UUID.randomUUID(), "Beta", "member", 2000L);
        member.kills(7);
        member.deaths(2);
        member.deposited(150.5D);
        clan.addMember(member);
        clan.description("We hunt at night");
        clan.motd("War at 8");
        clan.bank(9999.99D);
        clan.escrow(500D);
        clan.xp(4200L);
        clan.rewardedLevel(3);
        clan.joinMode(JoinMode.REQUEST);
        clan.friendlyFire(true);
        clan.kills(10);
        clan.deaths(4);
        clan.warWins(2);
        clan.warLosses(1);
        clan.addAlly(UUID.randomUUID());
        clan.addEnemy(UUID.randomUUID());
        clan.putHome(new Home("Base", "world", 1.5, 64, -3.25, 90F, 10F, 5L, "Alpha"));
        clan.roleOverride("member", EnumSet.of(ClanPermission.CHEST, ClanPermission.WAR));
        clan.upgrade(UpgradeType.MEMBERS, 2);
        clan.log(new BankEntry(1L, "Alpha", "deposit", 100D, 100D));
        clan.log(new BankEntry(2L, "Beta", "withdraw", -50D, 50D));
        clan.chest(Map.of(0, "AAAA", 13, "BBBB"));
        return clan;
    }

    @Test
    void codecRoundTrip() {
        Clan original = sample();
        Clan copy = ClanCodec.decode(ClanCodec.encode(original));
        assertEquals(original.id(), copy.id());
        assertEquals("Wolves", copy.name());
        assertEquals("<red>WLF", copy.tag());
        assertEquals(2, copy.size());
        assertEquals(7, copy.memberByName("beta").kills());
        assertEquals(150.5D, copy.memberByName("Beta").deposited());
        assertEquals(9999.99D, copy.bank());
        assertEquals(500D, copy.escrow());
        assertEquals(4200L, copy.xp());
        assertEquals(3, copy.rewardedLevel());
        assertEquals(JoinMode.REQUEST, copy.joinMode());
        assertTrue(copy.friendlyFire());
        assertFalse(copy.allyFriendlyFire());
        assertEquals(original.allies(), copy.allies());
        assertEquals(original.enemies(), copy.enemies());
        assertEquals(-3.25D, copy.home("base").z());
        assertEquals(EnumSet.of(ClanPermission.CHEST, ClanPermission.WAR), copy.roleOverride("member"));
        assertEquals(2, copy.upgrade(UpgradeType.MEMBERS));
        List<BankEntry> log = copy.bankLog();
        assertEquals(2, log.size());
        assertEquals("Beta", log.get(0).actor());
        assertEquals("BBBB", copy.chest().get(13));
        assertFalse(copy.dirty());
    }

    @Test
    void brandNewClanSaves() {
        UUID owner = UUID.randomUUID();
        Clan clan = new Clan(UUID.randomUUID(), "Fresh", "FR", owner, 1L);
        clan.addMember(new ClanMember(owner, "Leader", "leader", 1L));
        assertTrue(clan.upgrades().isEmpty());
        Clan copy = ClanCodec.decode(ClanCodec.encode(clan));
        assertEquals("Fresh", copy.name());
        assertEquals(0, copy.upgrade(UpgradeType.MEMBERS));
        assertTrue(copy.roleOverrides().isEmpty());
        assertTrue(copy.homes().isEmpty());
        assertTrue(copy.chest().isEmpty());
        assertTrue(copy.bankLog().isEmpty());
        copy.roleOverride("member", EnumSet.noneOf(ClanPermission.class));
        assertTrue(ClanCodec.decode(ClanCodec.encode(copy)).roleOverride("member").isEmpty());
    }

    @Test
    void missingFieldsUseDefaults() {
        String json = "{\"id\":\"" + UUID.randomUUID() + "\",\"owner\":\"" + UUID.randomUUID()
                + "\",\"name\":\"Old\",\"unknownThing\":5}";
        Clan clan = ClanCodec.decode(json);
        assertEquals("Old", clan.name());
        assertEquals(JoinMode.INVITE, clan.joinMode());
        assertEquals(0, clan.size());
        assertEquals(1, clan.rewardedLevel());
    }

    @Test
    void sqliteSaveLoadDelete() throws Exception {
        ClanStore store = new ClanStore(Database.sqlite(new File(folder, "data.db")), "rexclans_",
                Logger.getLogger("test"));
        store.init();
        Clan clan = sample();
        store.save(clan.id().toString(), clan.name(), ClanCodec.encode(clan));
        clan.bank(1D);
        store.save(clan.id().toString(), clan.name(), ClanCodec.encode(clan));
        List<Clan> loaded = store.loadAll();
        assertEquals(1, loaded.size());
        assertEquals(1D, loaded.get(0).bank());
        store.delete(clan.id().toString());
        assertTrue(store.loadAll().isEmpty());
        store.close();
    }
}
