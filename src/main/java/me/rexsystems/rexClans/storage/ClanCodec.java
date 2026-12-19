package me.rexsystems.rexClans.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.rexsystems.rexClans.model.BankEntry;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.model.ClanPermission;
import me.rexsystems.rexClans.model.Home;
import me.rexsystems.rexClans.model.JoinMode;
import me.rexsystems.rexClans.model.UpgradeType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Turns a clan into JSON and back. Unknown or missing fields fall back to defaults, so
 * older data keeps loading after updates.
 */
public final class ClanCodec {

    public static final int FORMAT = 1;

    private ClanCodec() {
    }

    public static String encode(Clan clan) {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("id", clan.id().toString());
        root.addProperty("name", clan.name());
        root.addProperty("tag", clan.tag());
        root.addProperty("description", clan.description());
        root.addProperty("motd", clan.motd());
        root.addProperty("created", clan.createdAt());
        root.addProperty("owner", clan.owner().toString());
        root.addProperty("bank", clan.bank());
        root.addProperty("escrow", clan.escrow());
        root.addProperty("xp", clan.xp());
        root.addProperty("rewardedLevel", clan.rewardedLevel());
        root.addProperty("joinMode", clan.joinMode().name());
        root.addProperty("friendlyFire", clan.friendlyFire());
        root.addProperty("allyFriendlyFire", clan.allyFriendlyFire());
        root.addProperty("kills", clan.kills());
        root.addProperty("deaths", clan.deaths());
        root.addProperty("warWins", clan.warWins());
        root.addProperty("warLosses", clan.warLosses());
        root.addProperty("warDraws", clan.warDraws());

        JsonArray members = new JsonArray();
        for (ClanMember member : clan.members()) {
            JsonObject object = new JsonObject();
            object.addProperty("uuid", member.uuid().toString());
            object.addProperty("name", member.name());
            object.addProperty("role", member.role());
            object.addProperty("joined", member.joinedAt());
            object.addProperty("kills", member.kills());
            object.addProperty("deaths", member.deaths());
            object.addProperty("deposited", member.deposited());
            object.addProperty("lastSeen", member.lastSeen());
            members.add(object);
        }
        root.add("members", members);
        root.add("allies", uuids(clan.allies()));
        root.add("enemies", uuids(clan.enemies()));

        JsonArray homes = new JsonArray();
        for (Home home : clan.homes().values()) {
            JsonObject object = new JsonObject();
            object.addProperty("name", home.name());
            object.addProperty("world", home.world());
            object.addProperty("x", home.x());
            object.addProperty("y", home.y());
            object.addProperty("z", home.z());
            object.addProperty("yaw", home.yaw());
            object.addProperty("pitch", home.pitch());
            object.addProperty("created", home.createdAt());
            object.addProperty("by", home.createdBy());
            homes.add(object);
        }
        root.add("homes", homes);

        JsonObject overrides = new JsonObject();
        for (Map.Entry<String, Set<ClanPermission>> entry : clan.roleOverrides().entrySet()) {
            JsonArray array = new JsonArray();
            synchronized (entry.getValue()) {
                for (ClanPermission permission : entry.getValue()) {
                    array.add(permission.name());
                }
            }
            overrides.add(entry.getKey(), array);
        }
        root.add("roleOverrides", overrides);

        JsonObject upgrades = new JsonObject();
        for (Map.Entry<UpgradeType, Integer> entry : clan.upgrades().entrySet()) {
            upgrades.addProperty(entry.getKey().key(), entry.getValue());
        }
        root.add("upgrades", upgrades);

        JsonArray log = new JsonArray();
        for (BankEntry entry : clan.bankLog()) {
            JsonObject object = new JsonObject();
            object.addProperty("time", entry.time());
            object.addProperty("actor", entry.actor());
            object.addProperty("type", entry.type());
            object.addProperty("amount", entry.amount());
            object.addProperty("after", entry.balanceAfter());
            log.add(object);
        }
        root.add("bankLog", log);

        JsonObject chest = new JsonObject();
        for (Map.Entry<Integer, String> entry : clan.chest().entrySet()) {
            chest.addProperty(String.valueOf(entry.getKey()), entry.getValue());
        }
        root.add("chest", chest);
        return root.toString();
    }

    public static Clan decode(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        UUID id = UUID.fromString(root.get("id").getAsString());
        UUID owner = UUID.fromString(root.get("owner").getAsString());
        Clan clan = new Clan(id, string(root, "name", "clan"), string(root, "tag", "?"), owner,
                longValue(root, "created", System.currentTimeMillis()));
        clan.description(string(root, "description", ""));
        clan.motd(string(root, "motd", ""));
        clan.bank(doubleValue(root, "bank", 0D));
        clan.escrow(doubleValue(root, "escrow", 0D));
        clan.xp(longValue(root, "xp", 0L));
        clan.rewardedLevel((int) longValue(root, "rewardedLevel", 1L));
        clan.joinMode(JoinMode.parse(string(root, "joinMode", "INVITE"), JoinMode.INVITE));
        clan.friendlyFire(bool(root, "friendlyFire"));
        clan.allyFriendlyFire(bool(root, "allyFriendlyFire"));
        clan.kills((int) longValue(root, "kills", 0L));
        clan.deaths((int) longValue(root, "deaths", 0L));
        clan.warWins((int) longValue(root, "warWins", 0L));
        clan.warLosses((int) longValue(root, "warLosses", 0L));
        clan.warDraws((int) longValue(root, "warDraws", 0L));

        for (JsonElement element : array(root, "members")) {
            JsonObject object = element.getAsJsonObject();
            ClanMember member = new ClanMember(UUID.fromString(object.get("uuid").getAsString()),
                    string(object, "name", "?"), string(object, "role", "member"),
                    longValue(object, "joined", clan.createdAt()));
            member.kills((int) longValue(object, "kills", 0L));
            member.deaths((int) longValue(object, "deaths", 0L));
            member.deposited(doubleValue(object, "deposited", 0D));
            member.lastSeen(longValue(object, "lastSeen", member.joinedAt()));
            clan.addMember(member);
        }
        for (JsonElement element : array(root, "allies")) {
            clan.addAlly(UUID.fromString(element.getAsString()));
        }
        for (JsonElement element : array(root, "enemies")) {
            clan.addEnemy(UUID.fromString(element.getAsString()));
        }
        for (JsonElement element : array(root, "homes")) {
            JsonObject object = element.getAsJsonObject();
            clan.putHome(new Home(string(object, "name", "home"), string(object, "world", "world"),
                    doubleValue(object, "x", 0D), doubleValue(object, "y", 64D), doubleValue(object, "z", 0D),
                    (float) doubleValue(object, "yaw", 0D), (float) doubleValue(object, "pitch", 0D),
                    longValue(object, "created", 0L), string(object, "by", "")));
        }
        if (root.has("roleOverrides") && root.get("roleOverrides").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("roleOverrides").entrySet()) {
                Set<ClanPermission> set = EnumSet.noneOf(ClanPermission.class);
                if (entry.getValue().isJsonArray()) {
                    for (JsonElement value : entry.getValue().getAsJsonArray()) {
                        ClanPermission permission = ClanPermission.parse(value.getAsString());
                        if (permission != null) {
                            set.add(permission);
                        }
                    }
                }
                clan.roleOverride(entry.getKey(), set);
            }
        }
        if (root.has("upgrades") && root.get("upgrades").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("upgrades").entrySet()) {
                UpgradeType type = UpgradeType.parse(entry.getKey());
                if (type != null) {
                    clan.upgrade(type, entry.getValue().getAsInt());
                }
            }
        }
        List<BankEntry> log = new ArrayList<>();
        for (JsonElement element : array(root, "bankLog")) {
            JsonObject object = element.getAsJsonObject();
            log.add(new BankEntry(longValue(object, "time", 0L), string(object, "actor", "?"),
                    string(object, "type", "?"), doubleValue(object, "amount", 0D), doubleValue(object, "after", 0D)));
        }
        for (int i = log.size() - 1; i >= 0; i--) {
            clan.log(log.get(i));
        }
        if (root.has("chest") && root.get("chest").isJsonObject()) {
            Map<Integer, String> chest = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("chest").entrySet()) {
                try {
                    chest.put(Integer.parseInt(entry.getKey()), entry.getValue().getAsString());
                } catch (NumberFormatException ignored) {
                }
            }
            clan.chest(chest);
        }
        clan.clearDirty();
        return clan;
    }

    private static JsonArray uuids(Set<UUID> set) {
        JsonArray array = new JsonArray();
        for (UUID uuid : set) {
            array.add(uuid.toString());
        }
        return array;
    }

    private static JsonArray array(JsonObject root, String key) {
        JsonElement element = root.get(key);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
    }

    private static String string(JsonObject root, String key, String fallback) {
        JsonElement element = root.get(key);
        return element == null || element.isJsonNull() ? fallback : element.getAsString();
    }

    private static long longValue(JsonObject root, String key, long fallback) {
        JsonElement element = root.get(key);
        try {
            return element == null || element.isJsonNull() ? fallback : element.getAsLong();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static double doubleValue(JsonObject root, String key, double fallback) {
        JsonElement element = root.get(key);
        try {
            return element == null || element.isJsonNull() ? fallback : element.getAsDouble();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static boolean bool(JsonObject root, String key) {
        JsonElement element = root.get(key);
        return element != null && !element.isJsonNull() && element.getAsBoolean();
    }
}
