package cn.aetheris.yuki.functionality;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks down {@code commands:} entry parsing in {@code punishments/*.yml}.
 *
 * <p>Every failure mode here degrades silently at runtime: a malformed entry is dropped with a
 * console warning nobody reads, and the punishment simply never fires.</p>
 */
class PunishmentCommandParserTest {

    private final List<String> warnings = new ArrayList<>();

    private PunishmentCommandParser.ParsedCommand parse(String raw) {
        return PunishmentCommandParser.parse(raw, warnings::add);
    }

    @Test
    @DisplayName("well-formed entry splits into threshold / interval / payload")
    void parsesWellFormedEntry() {
        PunishmentCommandParser.ParsedCommand parsed =
                parse("20:10 [alert] &f%player% &3Movement Incorrect");

        assertNotNull(parsed);
        assertEquals(20, parsed.threshold());
        assertEquals(10, parsed.interval());
        assertEquals("[alert] &f%player% &3Movement Incorrect", parsed.command());
        assertTrue(warnings.isEmpty(), "no warning expected for a valid entry");
    }

    @Test
    @DisplayName("interval 0 is legal and means \"fire once\"")
    void intervalZeroIsLegal() {
        PunishmentCommandParser.ParsedCommand parsed = parse("5:0 [save]");
        assertNotNull(parsed);
        assertEquals(5, parsed.threshold());
        assertEquals(0, parsed.interval());
        assertEquals("[save]", parsed.command());
    }

    @Test
    @DisplayName("threshold 0 is legal")
    void thresholdZeroIsLegal() {
        PunishmentCommandParser.ParsedCommand parsed = parse("0:1 [alert] hi");
        assertNotNull(parsed);
        assertEquals(0, parsed.threshold());
        assertEquals(1, parsed.interval());
    }

    @Test
    @DisplayName("surrounding whitespace is trimmed away")
    void trimsSurroundingWhitespace() {
        PunishmentCommandParser.ParsedCommand parsed = parse("   12:3    yuki delay 1 kick %player%   ");
        assertNotNull(parsed);
        assertEquals(12, parsed.threshold());
        assertEquals(3, parsed.interval());
        assertEquals("yuki delay 1 kick %player%", parsed.command());
    }

    @Test
    @DisplayName("payload keeps its internal spaces and placeholders intact")
    void payloadKeepsInternalSpacing() {
        PunishmentCommandParser.ParsedCommand parsed =
                parse("90:0 yuki delay %random_int% kick %player% %anticheat% &7> Unfair Advantage");
        assertNotNull(parsed);
        assertEquals("yuki delay %random_int% kick %player% %anticheat% &7> Unfair Advantage", parsed.command());
    }

    @Test
    @DisplayName("null entry is ignored without a warning")
    void nullIsIgnored() {
        assertNull(parse(null));
        assertTrue(warnings.isEmpty());
    }

    @Test
    @DisplayName("entry without any space is rejected")
    void missingPayloadIsRejected() {
        assertNull(parse("20:10"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("missing payload"), warnings.get(0));
    }

    @Test
    @DisplayName("empty / blank entry is rejected")
    void blankIsRejected() {
        assertNull(parse(""));
        assertNull(parse("   "));
        assertEquals(2, warnings.size());
    }

    @Test
    @DisplayName("entry without the threshold:interval prefix is rejected")
    void missingPrefixIsRejected() {
        assertNull(parse("say hello"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("threshold:interval"), warnings.get(0));
    }

    @Test
    @DisplayName("a trailing colon is rejected, not silently read as interval 0")
    void trailingColonIsRejected() {
        assertNull(parse("20: [alert] hi"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("threshold:interval"), warnings.get(0));
    }

    @Test
    @DisplayName("non-numeric threshold or interval is rejected")
    void nonNumericIsRejected() {
        assertNull(parse("abc:10 [alert] hi"));
        assertNull(parse("20:x [alert] hi"));
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0).contains("non-numeric"), warnings.get(0));
    }

    @Test
    @DisplayName("negative threshold or interval is rejected")
    void negativeIsRejected() {
        assertNull(parse("-1:10 [alert] hi"));
        assertNull(parse("20:-5 [alert] hi"));
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0).contains("negative"), warnings.get(0));
    }

    @Test
    @DisplayName("a null warning sink stays silent instead of throwing")
    void nullSinkIsSafe() {
        assertNull(PunishmentCommandParser.parse("broken", null));
        assertNull(PunishmentCommandParser.parse(null, null));
    }

    // --- stripActionTag ---

    @Test
    @DisplayName("[kick] / [ban] tags are stripped so they do not leak into the reason")
    void stripsActionTag() {
        assertEquals("You were kicked", PunishmentCommandParser.stripActionTag("[kick] You were kicked", "[kick]"));
        assertEquals("reason here", PunishmentCommandParser.stripActionTag("[ban] reason here", "[ban]"));
        assertEquals("", PunishmentCommandParser.stripActionTag("[kick]", "[kick]"));
    }

    @Test
    @DisplayName("tag matching is case-insensitive")
    void stripsActionTagCaseInsensitively() {
        assertEquals("x", PunishmentCommandParser.stripActionTag("[KICK] x", "[kick]"));
    }

    @Test
    @DisplayName("[proxy] markers are dropped wherever they appear")
    void dropsProxyMarker() {
        assertEquals("reason", PunishmentCommandParser.stripActionTag("[kick] [proxy] reason", "[kick]"));
        assertEquals("[kick] reason", PunishmentCommandParser.stripActionTag("[proxy] [kick] reason", "[kick]"));
    }

    @Test
    @DisplayName("a command that does not start with the tag is left alone")
    void leavesForeignCommandAlone() {
        assertEquals("yuki kick %player% x", PunishmentCommandParser.stripActionTag("yuki kick %player% x", "[kick]"));
    }

    @Test
    @DisplayName("null command yields an empty string")
    void nullCommandIsEmpty() {
        assertEquals("", PunishmentCommandParser.stripActionTag(null, "[kick]"));
    }

    // --- firstToken ---

    @Test
    @DisplayName("firstToken isolates the built-in action tag")
    void firstTokenIsolatesActionTag() {
        assertEquals("[alert]", PunishmentCommandParser.firstToken("[alert] &f%player% &3Movement Incorrect"));
        assertEquals("[save]", PunishmentCommandParser.firstToken("[save]"));
        assertEquals("[alert]", PunishmentCommandParser.firstToken("   [alert]   spaced   "));
    }

    @Test
    @DisplayName("firstToken returns the whole command when there is no space")
    void firstTokenWithoutSpace() {
        assertEquals("yuki", PunishmentCommandParser.firstToken("yuki"));
    }

    @Test
    @DisplayName("firstToken of null is empty, never null")
    void firstTokenOfNull() {
        assertEquals("", PunishmentCommandParser.firstToken(null));
        assertEquals("", PunishmentCommandParser.firstToken("   "));
    }
}
