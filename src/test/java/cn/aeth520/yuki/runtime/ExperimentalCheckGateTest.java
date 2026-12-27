package cn.aeth520.yuki.runtime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks down the {@code function.experimental-checks} gate: an allowlist entry must match the
 * whole check name (not a prefix like {@link CheckNameMatcher}), and the global experimental
 * switch must stay a backward-compatible bypass.
 */
class ExperimentalCheckGateTest {

    @Test
    @DisplayName("global experimental switch enables every experimental check")
    void globalSwitchAllowsEverything() {
        assertTrue(PluginSettings.isExperimentalCheckAllowed(true, Set.of(), "Phase", "Phase"));
    }

    @Test
    @DisplayName("an empty or missing allowlist keeps experimental checks off")
    void emptyAllowlistBlocksEverything() {
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, Set.of(), "Phase", "Phase"));
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, null, "Phase", "Phase"));
    }

    @Test
    @DisplayName("allowlist matches the @CheckData name or configName, case-insensitively")
    void allowlistMatchesNameOrConfigName() {
        Set<String> allowlist = Set.of("phase", "rotationmodelinference");
        assertTrue(PluginSettings.isExperimentalCheckAllowed(false, allowlist, "Phase", "PHASE_CFG"));
        assertTrue(PluginSettings.isExperimentalCheckAllowed(false, allowlist, "PHASE", "other"));
        assertTrue(PluginSettings.isExperimentalCheckAllowed(false, allowlist, "other", "RotationModelInference"));
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, allowlist, "Rotation", "Rotation"));
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, allowlist, null, null));
    }

    @Test
    @DisplayName("allowlist is an exact match, not a prefix match")
    void allowlistIsNotAPrefixMatch() {
        Set<String> allowlist = Set.of("pha");
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, allowlist, "Phase", "Phase"));
        assertFalse(PluginSettings.isExperimentalCheckAllowed(false, Set.of("rotation*"), "RotationModelInference", "RotationModelInference"));
    }

    @Test
    @DisplayName("config entries are trimmed, lower-cased and blank entries ignored")
    void normalizationTrimsAndIgnoresBlanks() {
        Set<String> normalized = PluginSettings.normalizeExperimentalCheckAllowlist(
                Arrays.asList(" Phase ", "phase", "RotationModelInference", "", "   ", null));
        assertEquals(Set.of("phase", "rotationmodelinference"), normalized);
        assertEquals(Set.of(), PluginSettings.normalizeExperimentalCheckAllowlist(List.of()));
        assertEquals(Set.of(), PluginSettings.normalizeExperimentalCheckAllowlist(null));
    }
}
