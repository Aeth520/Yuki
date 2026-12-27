package cn.aeth520.yuki.check.movement.validation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementValidationGroundCorrectionTest {

    @Test
    void violationSetbackMustNotBeOverwrittenByGroundCorrection() {
        assertFalse(GroundCorrectionPolicy.shouldSend(
                true, false, 1.0, false, false, "balanced"));
    }

    @Test
    void groundCorrectionStillRunsWhenNoViolationSetbackWasSent() {
        assertTrue(GroundCorrectionPolicy.shouldSend(
                false, false, 0.1, false, false, "balanced"));
        assertFalse(GroundCorrectionPolicy.shouldSend(
                false, true, 0.1, false, false, "balanced"));
        assertFalse(GroundCorrectionPolicy.shouldSend(
                false, false, 0.05, false, false, "balanced"));
        assertFalse(GroundCorrectionPolicy.shouldSend(
                false, false, 0.1, true, false, "balanced"));
        assertFalse(GroundCorrectionPolicy.shouldSend(
                false, false, 0.1, false, false, "lenient"));
    }
}
