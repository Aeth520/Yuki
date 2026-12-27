package cn.aeth520.yuki.runtime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Locks down how the built-in alert marker is rendered in chat and console output.
 */
class AlertCommandsRenderingTest {
    private static final String ALERT = "Yuki » ⚠ Alex failed MovementValidation (VL: 20/90)";

    @Test
    @DisplayName("custom alert wording starts on its own line")
    void movesCustomAlertWordingToNewLine() {
        String rendered = AlertCommands.splitAlertDetail(
                "[alert] &f%player% &3Movement Incorrect", ALERT);

        assertEquals(ALERT + "\n&f%player% &3Movement Incorrect", rendered);
    }

    @Test
    @DisplayName("a bare alert marker has no trailing newline")
    void bareAlertMarkerHasNoTrailingNewline() {
        assertEquals(ALERT, AlertCommands.splitAlertDetail("[alert]", ALERT));
        assertEquals(ALERT, AlertCommands.splitAlertDetail("[alert]   ", ALERT));
    }

    @Test
    @DisplayName("proxy marker uses the same detail-line layout")
    void proxyMarkerAlsoUsesDetailLine() {
        assertEquals(ALERT + "\n&3Movement Incorrect",
                AlertCommands.splitAlertDetail("[proxy] &3Movement Incorrect", ALERT));
    }

    @Test
    @DisplayName("templates without an alert marker are untouched")
    void leavesOtherCommandsUntouched() {
        String command = "yuki mitigate %player% damage";
        assertEquals(command, AlertCommands.splitAlertDetail(command, ALERT));
    }
}
