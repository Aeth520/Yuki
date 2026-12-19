package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.api.enums.MitigationStrategy;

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
            @Override public double getSetbackThreshold() { return 0; }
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
        List<String> tokens = List.of("Reach");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("ReachEntity", "ReachEntity")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("reach", "reach")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("RotationAngleStall", "RotationAngleStall")));
    }

    @Test
    @DisplayName("$ forces an exact match")
    void dollarIsExactMatch() {
        List<String> tokens = List.of("$ReachEntity");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("ReachEntity", "ReachEntity")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("reachentity", "reachentity")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("ReachEntityRange", "ReachEntityRange")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("Reach", "Reach")));
    }

    @Test
    @DisplayName("trailing * is a prefix match, same as no marker")
    void starIsPrefixMatch() {
        List<String> tokens = List.of("Rotation*");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("RotationGcdRatio", "RotationGcdRatio")));
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("Rotation", "Rotation")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("TimerBalance", "TimerBalance")));
    }

    @Test
    @DisplayName("! removes what earlier tokens added")
    void negationRemoves() {
        List<String> tokens = List.of("Rotation", "!RotationYawOnly");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("RotationSnapLock", "RotationSnapLock")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("RotationYawOnly", "RotationYawOnly")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("TimerBalance", "TimerBalance")));
    }

    @Test
    @DisplayName("!$ removes exactly one name and leaves its siblings")
    void negationExactRemoves() {
        List<String> tokens = List.of("Rotation*", "!$RotationYawOnly");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("RotationGcdRatio", "RotationGcdRatio")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("RotationYawOnly", "RotationYawOnly")));
    }

    @Test
    @DisplayName("order matters: a later ! wins, a later positive re-adds")
    void orderMatters() {
        assertFalse(CheckNameMatcher.isIncluded(List.of("Rotation", "!RotationYawOnly"), check("RotationYawOnly", "RotationYawOnly")));
        assertTrue(CheckNameMatcher.isIncluded(List.of("!RotationYawOnly", "Rotation"), check("RotationYawOnly", "RotationYawOnly")));
    }

    @Test
    @DisplayName("display name is matched too, not just config name")
    void displayNameIsMatched() {
        List<String> tokens = List.of("TimerExploit (Exploit)");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("TimerExploit", "TimerExploit (Exploit)")));
    }

    @Test
    @DisplayName("utility classes never match, even by explicit name")
    void utilityClassesNeverMatch() {
        assertFalse(CheckNameMatcher.isIncluded(List.of("GhostBlockDetector"), check("GhostBlockDetector", "GhostBlockDetector", true)));
    }

    @Test
    @DisplayName("blank tokens and empty lists match nothing")
    void blanksMatchNothing() {
        assertFalse(CheckNameMatcher.isIncluded(List.of(""), check("RotationAngleStall", "RotationAngleStall")));
        assertFalse(CheckNameMatcher.isIncluded(List.of("!", "$"), check("RotationAngleStall", "RotationAngleStall")));
        assertFalse(CheckNameMatcher.isIncluded(List.of(), check("RotationAngleStall", "RotationAngleStall")));
        assertFalse(CheckNameMatcher.Token.parse("$").matches(check("RotationAngleStall", "RotationAngleStall")));
    }

    @Test
    @DisplayName("name-only variant agrees with the instance variant")
    void nameOnlyVariantAgrees() {
        List<String> tokens = List.of("Rotation*", "!$RotationYawOnly");
        assertTrue(CheckNameMatcher.isIncludedName(tokens, "RotationGcdRatio", "RotationGcdRatio"));
        assertFalse(CheckNameMatcher.isIncludedName(tokens, "RotationYawOnly", "RotationYawOnly"));
        assertFalse(CheckNameMatcher.isIncludedName(tokens, null, null));
    }

    @Test
    @DisplayName("whitespace inside a token is tolerated")
    void whitespaceTolerated() {
        List<String> tokens = List.of("  $ RotationYawOnly  ");
        assertTrue(CheckNameMatcher.isIncluded(tokens, check("RotationYawOnly", "RotationYawOnly")));
        assertFalse(CheckNameMatcher.isIncluded(tokens, check("RotationYawOnlyPlus", "RotationYawOnlyPlus")));
    }
}
