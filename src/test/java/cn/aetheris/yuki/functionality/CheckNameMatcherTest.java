package cn.aetheris.yuki.functionality;

import cn.aetheris.yuki.api.AbstractCheck;
import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.api.enums.MitigationStrategy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks down the {@code checks:} matching syntax documented at the top of
 * {@code src/main/resources/punishments/*.yml}.
 *
 * <p>A regression here is completely silent at runtime: the punishment group simply stops matching
 * and the check stops alerting, with no error in console. Hence the table-driven coverage.</p>
 */
class CheckNameMatcherTest {

    /** Minimal {@link AbstractCheck} stand-in: only the three accessors the matcher touches matter. */
    private static AbstractCheck check(String configName, String displayName) {
        return check(configName, displayName, false);
    }

    private static AbstractCheck check(String configName, String displayName, boolean utility) {
        return new AbstractCheck() {
            @Override public String getCheckName() { return displayName; }
            @Override public String getDescription() { return ""; }
            @Override public String getConfigName() { return configName; }
            @Override public CheckType getCheckType() { return CheckType.NONE; }
            @Override public double getViolations() { return 0; }
            @Override public void setViolations(double violations) { }
            @Override public int getMaxVL() { return 0; }
            @Override public double getDecay() { return 0; }
            @Override public double getSetbackVL() { return 0; }
            @Override public double getBuffer() { return 0; }
            @Override public boolean isEnabled() { return true; }
            @Override public void setEnabled(boolean enabled) { }
            @Override public void reload() { }
            @Override public boolean getExperimental() { return false; }
            @Override public double getMaxTps() { return 20; }
            @Override public void setMaxTps(double maxTps) { }
            @Override public double getMaxMspt() { return 0; }
            @Override public void setMaxMspt(double maxMspt) { }
            @Override public boolean isUtilityClass() { return utility; }
            @Override public MitigationStrategy getMitigationStrategy() { return MitigationStrategy.CAREFUL; }
            @Override public void setMitigationStrategy(MitigationStrategy strategy) { }
        };
    }

    @Test
    @DisplayName("bare name is a case-insensitive prefix match")
    void bareNameIsPrefixMatch() {
        List<String> tokens = List.of("KillAura");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("KillAuraC", "KillAuraC")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("killaura", "killaura")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("AimA", "AimA")));
    }

    @Test
    @DisplayName("$ forces an exact match")
    void dollarIsExactMatch() {
        List<String> tokens = List.of("$KillAuraC");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("KillAuraC", "KillAuraC")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("killaurac", "killaurac")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("KillAuraCPlus", "KillAuraCPlus")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("KillAura", "KillAura")));
    }

    @Test
    @DisplayName("trailing * is a prefix match, same as no marker")
    void starIsPrefixMatch() {
        List<String> tokens = List.of("Aim*");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("AimY", "AimY")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("Aim", "Aim")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("KillAura", "KillAura")));
    }

    @Test
    @DisplayName("! removes what earlier tokens added")
    void negationRemoves() {
        List<String> tokens = List.of("KillAura", "!KillAuraB");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("KillAuraA", "KillAuraA")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("KillAuraB", "KillAuraB")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("KillAuraB2", "KillAuraB2")));
    }

    @Test
    @DisplayName("!$ removes exactly one name and leaves its siblings")
    void negationExactRemoves() {
        List<String> tokens = List.of("Aim*", "!$AimY");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("AimX", "AimX")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("AimY", "AimY")));
    }

    @Test
    @DisplayName("order matters: a later ! wins, a later positive re-adds")
    void orderMatters() {
        assertFalse(CheckNameMatcher.isIncluded(List.of("KillAura", "!KillAuraB"), check("KillAuraB", "KillAuraB")));
        assertTrue(CheckNameMatcher.isIncluded(List.of("!KillAuraB", "KillAura"), check("KillAuraB", "KillAuraB")));
    }

    @Test
    @DisplayName("display name is matched too, not just config name")
    void displayNameIsMatched() {
        List<String> tokens = List.of("TimerA (Balance)");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("TimerA", "TimerA (Balance)")));
    }

    @Test
    @DisplayName("utility classes never match, even by explicit name")
    void utilityClassesNeverMatch() {
        assertFalse(CheckNameMatcher.isIncluded(List.of("GhostBlockDetector"), check("GhostBlockDetector", "GhostBlockDetector", true)));
    }

    @Test
    @DisplayName("blank tokens and empty lists match nothing")
    void blanksMatchNothing() {
        assertFalse(CheckNameMatcher.isIncluded(List.of(""), check("AimA", "AimA")));
        assertFalse(CheckNameMatcher.isIncluded(List.of("!", "$"), check("AimA", "AimA")));
        assertFalse(CheckNameMatcher.isIncluded(List.of(), check("AimA", "AimA")));
        assertFalse(CheckNameMatcher.Token.parse("$").matches(check("AimA", "AimA")));
    }

    @Test
    @DisplayName("name-only variant agrees with the instance variant")
    void nameOnlyVariantAgrees() {
        List<String> tokens = List.of("Aim*", "!$AimY");
        assertTrue(CheckNameMatcher.isIncludedName(tokens, "AimX", "AimX"));
        assertFalse(CheckNameMatcher.isIncludedName(tokens, "AimY", "AimY"));
        assertFalse(CheckNameMatcher.isIncludedName(tokens, null, null));
    }

    @Test
    @DisplayName("whitespace inside a token is tolerated")
    void whitespaceTolerated() {
        List<String> tokens = List.of("  $ AimY  ");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("AimY", "AimY")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("AimYz", "AimYz")));
    }
}
