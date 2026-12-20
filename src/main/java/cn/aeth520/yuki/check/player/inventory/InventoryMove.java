package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.inventory.InventoryMoveClick;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.VehicleFrame;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import java.util.StringJoiner;

@CheckData(
        name = "InventoryMove",
        configName = "InventoryMove",
        description = "Inventory movement while a container screen is open",
        decay = 0.85,
        setback = 10,
        experimental = true
)
public final class InventoryMove extends InventoryCheck {
    private long lastFlag;

    public InventoryMove(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) {
            return;
        }

        if (shouldExempt()) {
            decayBufferOrViolations();
            return;
        }

        if (player.hasInventoryOpen) {
            boolean inVehicle = player.inVehicle();
            boolean isMoving;

            if (inVehicle) {
                VehicleFrame vehicle = player.vehicleFrame;

                isMoving = vehicle.nextVehicleForward != 0 || vehicle.nextVehicleHorizontal != 0;
            } else {
                MovementFrame.MoveVectorData move = findMovement(player.predictedVelocity);

                if (move == null) {
                    return;
                }
                if (player.uncertaintyWindow.lastTeleportTicks.hasOccurredSince(1)) {
                    player.sendTransaction();
                    move.x = 0;
                    move.z = 0;
                    return;
                }

                isMoving = move.x != 0 || move.z != 0;
            }

            if (!isMoving) {
                decayBufferOrViolations();
                return;
            }

            StringJoiner joiner = new StringJoiner(" ");

            if (inVehicle) joiner.add(", isVehicle");

            if (time() - lastFlag < 500L) {
                return;
            }
            if (buffer++ > 5) {
                if (reportViolation("Type= isMoving" + joiner) && shouldModifyPackets()) {
                    closeInventory();
                    decayBufferOrViolations();
                }
                lastFlag = time();
            }
        } else {
            decayBufferOrViolations();
        }
    }

    private boolean shouldExempt() {
        boolean isFence = player.uncertaintyWindow.isSteppingOnFence;
        boolean isRiptid = player.packetState.tryingToRiptide || player.predictedVelocity.isTrident() || player.isRiptidePose;
        boolean serverSentVelocity = player.predictedVelocity.isKnockback() || player.predictedVelocity.isExplosion();
        boolean takingVelocity = player.checkManager.getCheck(InventoryMoveClick.class) != null && (player.checkManager.getCheck(InventoryMoveClick.class).getVerticalVelocity() < 0
                || player.checkManager.getCheck(InventoryMoveClick.class).getHorizontalVelocity() < 0);
        boolean isElytra = player.isGliding;
        boolean exempt = isExempt(ExemptType.FLYING, ExemptType.CLIMBING, ExemptType.BED, ExemptType.WAS_SWIMMING, ExemptType.SWIMMING, ExemptType.LIQUID);

        return isElytra || isFence || exempt || isRiptid | serverSentVelocity || takingVelocity;
    }
}
