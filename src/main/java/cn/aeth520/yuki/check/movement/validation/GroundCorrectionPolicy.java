package cn.aeth520.yuki.check.movement.validation;

/**
 * Decides whether MovementValidation should send its extra ground-spoof correction.
 *
 * <p>{@link cn.aeth520.yuki.runtime.SetbackTeleports#executeTeleport} sends a raw teleport to the
 * supplied location without registering it in {@code pendingTeleports}. Sending that ground
 * correction after a violation setback would immediately move the player back to the rejected
 * position (plus 0.5 blocks), overriding the rewind that was just sent.</p>
 */
final class GroundCorrectionPolicy {
    private GroundCorrectionPolicy() {
    }

    static boolean shouldSend(boolean violationSetbackSent, boolean silent,
                              double currentOffset, boolean clientClaimsOnGround,
                              boolean serverOnGround, String strictness) {
        return !violationSetbackSent && !silent && currentOffset > 0.0845
                && !clientClaimsOnGround && !serverOnGround
                && !strictness.contains("chaos") && !strictness.contains("lenient");
    }
}
