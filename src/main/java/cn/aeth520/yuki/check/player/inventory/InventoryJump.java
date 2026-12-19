package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.movement.validation.MovementValidation;
import cn.aeth520.yuki.check.player.inventory.InventoryMoveClick;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.data.movement.VehicleData;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PredictionComplete;

import java.util.StringJoiner;

@CheckData(
        name = "InventoryJump",
        configName = "InventoryJump",
        description = "Cursor slot jump that skips intermediate slots",
        decay = 0.25,
        setback = 10
)
public final class InventoryJump extends InventoryCheck {
    private int horseJumpVerbose;
    private long lastFlag;

    public InventoryJump(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) {
            return;
        }

        if (!player.hasInventoryOpen) {
            return;
        }

        if (shouldExempt()) {
            decayBufferOrViolations();
            return;
        }

        boolean inVehicle = player.inVehicle();
        boolean isJumping;

        if (inVehicle) {
            VehicleData vehicle = player.vehicleData;

            isJumping = vehicle.nextHorseJump > 0 && horseJumpVerbose++ >= 1;
        } else {
            isJumping = player.predictedVelocity.isJump();
        }

        if (!isJumping) {
            return;
        }

        StringJoiner joiner = new StringJoiner(" ");

        if (inVehicle) joiner.add(", isVehicle");

        if (time() - lastFlag < 400L) {
            return;
        }

        if (buffer++ > 2) {
            if (reportViolation("Type= isJumping" + joiner) && shouldModifyPackets()) {
                closeInventory();
                decayBufferOrViolations();
            }
            lastFlag = time();
        } else {
            decayBufferOrViolations();
        }
        horseJumpVerbose = 0;
    }

    private boolean shouldExempt() {
        boolean isFence = player.uncertaintyHandler.isSteppingOnFence;
        boolean isRiptid = player.isRiptidePose() || player.sinceRiptideSpinTick < 20 || player.packetStateData.tryingToRiptide;
        boolean serverSentVelocity = player.predictedVelocity.isKnockback() || player.predictedVelocity.isExplosion();
        boolean takingVelocity = player.checkManager.getCheck(InventoryMoveClick.class).getVerticalVelocity() < 0
                || player.checkManager.getCheck(InventoryMoveClick.class).getHorizontalVelocity() < 0 && player.checkManager.getCheck(MovementValidation.class).getOffset() < 0.005;
        boolean exempt = isExempt(ExemptType.FLYING, ExemptType.CLIMBING, ExemptType.BED, ExemptType.WAS_SWIMMING, ExemptType.SWIMMING, ExemptType.LIQUID, ExemptType.ELYTRA_FLYING);

        return isFence || exempt || isRiptid || serverSentVelocity || takingVelocity;
    }
}
