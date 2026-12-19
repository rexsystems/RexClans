package me.rexsystems.rexClans.service;

import me.rexsystems.rexClans.RexClans;
import me.rexsystems.rexClans.logic.TagRules;
import me.rexsystems.rexClans.model.Clan;
import me.rexsystems.rexClans.model.ClanMember;
import me.rexsystems.rexClans.util.TextParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Shared text helpers: how tags, roles and money look everywhere. */
public final class Format {

    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.builder()
            .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private final RexClans plugin;

    public Format(RexClans plugin) {
        this.plugin = plugin;
    }

    /** The tag as MiniMessage, with the default color when the clan picked none. */
    public String tag(Clan clan) {
        if (clan == null) {
            return "";
        }
        String raw = clan.tag();
        return TagRules.hasFormatting(raw) ? raw + "<reset>" : plugin.settings().tagDefaultColor + raw + "<reset>";
    }

    /** The tag inside the configured brackets. */
    public String bracketTag(Clan clan) {
        if (clan == null) {
            return "";
        }
        return plugin.settings().tagFormat.replace("{tag}", tag(clan));
    }

    public String plainTag(Clan clan) {
        return clan == null ? "" : TagRules.plain(clan.tag());
    }

    public String roleDisplay(Clan clan, ClanMember member) {
        if (member == null) {
            return "";
        }
        if (clan != null && member.uuid().equals(clan.owner())) {
            return plugin.settings().roles.get("leader").display();
        }
        return plugin.settings().roles.get(member.role()).display();
    }

    public String roleDisplay(String role) {
        return plugin.settings().roles.get(role).display();
    }

    public String money(double amount) {
        return plugin.settings().money(amount);
    }

    public static String legacy(String miniMessage) {
        return SECTION.serialize(TextParser.parse(miniMessage));
    }

    public static String plain(String miniMessage) {
        return PlainTextComponentSerializer.plainText().serialize(TextParser.parse(miniMessage));
    }

    public static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
