package me.rexsystems.rexClans.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TagRulesTest {

    private final TagRules rules = new TagRules(2, 5, "[A-Za-z0-9]+", List.of("admin"));

    @Test
    void acceptsPlainTag() {
        assertEquals(TagRules.Result.OK, rules.check("REX", false));
    }

    @Test
    void lengthIsCountedWithoutColors() {
        assertEquals(TagRules.Result.OK, rules.check("<gradient:#ff0000:#00ff00>ABCDE</gradient>", true));
        assertEquals(TagRules.Result.TOO_LONG, rules.check("<red>ABCDEF", true));
        assertEquals(TagRules.Result.TOO_SHORT, rules.check("&cA", true));
    }

    @Test
    void formattingNeedsPermission() {
        assertEquals(TagRules.Result.FORMATTING_NOT_ALLOWED, rules.check("<red>REX", false));
        assertEquals(TagRules.Result.FORMATTING_NOT_ALLOWED, rules.check("&cREX", false));
        assertEquals(TagRules.Result.OK, rules.check("&cREX", true));
        assertEquals(TagRules.Result.OK, rules.check("&#ff8800REX", true));
    }

    @Test
    void refusesDangerousTags() {
        assertEquals(TagRules.Result.BAD_FORMATTING, rules.check("<click:run_command:/op me>REX", true));
        assertEquals(TagRules.Result.BAD_FORMATTING, rules.check("<hover:show_text:'x'>REX", true));
        assertEquals(TagRules.Result.BAD_FORMATTING, rules.check("<font:uniform>REX", true));
        assertEquals(TagRules.Result.BAD_FORMATTING, rules.check("<newline>RE", true));
        assertEquals(TagRules.Result.OK, rules.check("<bold><#123abc>REX</bold>", true));
        assertEquals(TagRules.Result.OK, rules.check("<rainbow:2>REX", true));
    }

    @Test
    void refusesBadCharactersAndWords() {
        assertEquals(TagRules.Result.INVALID_CHARACTERS, rules.check("R X", false));
        assertEquals(TagRules.Result.INVALID_CHARACTERS, rules.check("R<X", false));
        assertEquals(TagRules.Result.BANNED_WORD, rules.check("ADMIN", false));
    }

    @Test
    void plainStripsEverything() {
        assertEquals("REX", TagRules.plain("<red>&lR&#00ff00E</red>X"));
        assertTrue(TagRules.hasFormatting("&aX"));
        assertFalse(TagRules.hasFormatting("X&Y"));
    }
}
