package me.rexsystems.rexClans.logic;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks clan names and tags. Tags may carry colors when the player has the color
 * permission, but only plain color and decoration tags: anything that could click,
 * hover, change fonts or read data is refused.
 */
public final class TagRules {

    public enum Result {
        OK,
        TOO_SHORT,
        TOO_LONG,
        INVALID_CHARACTERS,
        FORMATTING_NOT_ALLOWED,
        BAD_FORMATTING,
        BANNED_WORD
    }

    private static final Pattern MINI_TAG = Pattern.compile("<([^<>]*)>");
    private static final Pattern LEGACY = Pattern.compile("[&§](#[0-9A-Fa-f]{6}|[0-9A-Fa-fK-Ok-oRr])");
    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");
    private static final Set<String> COLORS = Set.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red",
            "dark_purple", "gold", "gray", "grey", "dark_gray", "dark_grey", "blue", "green", "aqua", "red",
            "light_purple", "yellow", "white");
    private static final Set<String> DECORATIONS = Set.of("bold", "b", "italic", "i", "em", "underlined", "u",
            "strikethrough", "st", "obfuscated", "obf", "reset");

    private final int minLength;
    private final int maxLength;
    private final Pattern allowed;
    private final List<String> bannedWords;

    public TagRules(int minLength, int maxLength, String allowedRegex, List<String> bannedWords) {
        this.minLength = Math.max(1, minLength);
        this.maxLength = Math.max(this.minLength, maxLength);
        this.allowed = Pattern.compile(allowedRegex == null || allowedRegex.isBlank() ? "[A-Za-z0-9]+" : allowedRegex);
        this.bannedWords = bannedWords == null ? List.of()
                : bannedWords.stream().filter(word -> word != null && !word.isBlank())
                .map(word -> word.toLowerCase(Locale.ROOT)).toList();
    }

    public int minLength() {
        return minLength;
    }

    public int maxLength() {
        return maxLength;
    }

    public Result check(String raw, boolean allowFormatting) {
        if (raw == null || raw.isBlank()) {
            return Result.TOO_SHORT;
        }
        boolean formatted = hasFormatting(raw);
        if (formatted && !allowFormatting) {
            return Result.FORMATTING_NOT_ALLOWED;
        }
        if (formatted && !formattingIsSafe(raw)) {
            return Result.BAD_FORMATTING;
        }
        String plain = plain(raw);
        int length = plain.codePointCount(0, plain.length());
        if (length < minLength) {
            return Result.TOO_SHORT;
        }
        if (length > maxLength) {
            return Result.TOO_LONG;
        }
        if (!allowed.matcher(plain).matches()) {
            return Result.INVALID_CHARACTERS;
        }
        String lower = plain.toLowerCase(Locale.ROOT);
        for (String word : bannedWords) {
            if (lower.contains(word)) {
                return Result.BANNED_WORD;
            }
        }
        return Result.OK;
    }

    public static boolean hasFormatting(String raw) {
        return raw != null && (MINI_TAG.matcher(raw).find() || LEGACY.matcher(raw).find());
    }

    /** The text a player sees, without color codes. */
    public static String plain(String raw) {
        if (raw == null) {
            return "";
        }
        String withoutLegacy = LEGACY.matcher(raw).replaceAll("");
        return MINI_TAG.matcher(withoutLegacy).replaceAll("");
    }

    static boolean formattingIsSafe(String raw) {
        Matcher matcher = MINI_TAG.matcher(raw);
        while (matcher.find()) {
            if (!safeTag(matcher.group(1))) {
                return false;
            }
        }
        return true;
    }

    private static boolean safeTag(String body) {
        String value = body.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("/")) {
            value = value.substring(1);
        }
        if (value.startsWith("!")) {
            value = value.substring(1);
        }
        if (value.isEmpty()) {
            return false;
        }
        if (COLORS.contains(value) || DECORATIONS.contains(value) || HEX.matcher(value).matches()) {
            return true;
        }
        String[] parts = value.split(":");
        String name = parts[0];
        if (name.equals("color") || name.equals("colour") || name.equals("c")) {
            return parts.length == 2 && isColor(parts[1]);
        }
        if (name.equals("gradient") || name.equals("rainbow") || name.equals("transition")) {
            for (int i = 1; i < parts.length; i++) {
                String argument = parts[i];
                if (!isColor(argument) && !argument.matches("!?-?[0-9.]+")) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean isColor(String value) {
        return COLORS.contains(value) || HEX.matcher(value).matches();
    }
}
