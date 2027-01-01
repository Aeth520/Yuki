package cn.aeth520.yuki.motion;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import lombok.Getter;

import com.github.retrooper.packetevents.util.Vector3d;

import java.util.LinkedList;
import java.util.List;

/**
 * Estimates the server-side sneaking state from packet order.
 */
@CheckData(
        utilityClass = true,
        description = "Estimates the server-side sneaking state from packet order"
)
public final class SneakingEstimator extends Check implements PostPredictionCheck {
    @Getter
    private CuboidShape sneakingPotentialHiddenVelocity = new CuboidShape();
    private List<MovementFrame> possible = new LinkedList<>();
    private float speed;

    public SneakingEstimator(PlayerSession player) {
        super(player);
    }

    public void storePossibleVelocities(List<MovementFrame> possible, float speed) {
        this.possible = possible;
        this.speed = speed;
    }

    public void onVelocityReset(boolean resetX, boolean resetZ) {
        if (resetX) {
            sneakingPotentialHiddenVelocity.minX = 0;
            sneakingPotentialHiddenVelocity.maxX = 0;
        }
        if (resetZ) {
            sneakingPotentialHiddenVelocity.minZ = 0;
            sneakingPotentialHiddenVelocity.maxZ = 0;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) return;

        double trueFriction = player.lastOnGround ? player.friction * 0.91 : 0.91;
        if (player.wasTouchingLava) trueFriction = 0.5;
        if (player.wasTouchingWater) trueFriction = 0.96;
        if (player.isGliding) trueFriction = 1;
        trueFriction *= getBlockSpeedFactor();

        if (!player.uncertaintyWindow.stuckOnEdge.hasOccurredSince(0)) {
            sneakingPotentialHiddenVelocity = new CuboidShape();
            return;
        }

        for (MovementFrame data : possible) {
            if (data.isJump() == player.predictedVelocity.isJump() && data.isKnockback() == player.predictedVelocity.isKnockback() && data.isExplosion() == player.predictedVelocity.isExplosion()) {
                if (player.uncertaintyWindow.lastStuckWest.hasOccurredSince(0) || player.uncertaintyWindow.lastStuckNorth.hasOccurredSince(0)) {
                    sneakingPotentialHiddenVelocity.minX = Math.min(sneakingPotentialHiddenVelocity.minX, data.vector.getX());
                    sneakingPotentialHiddenVelocity.minZ = Math.min(sneakingPotentialHiddenVelocity.minZ, data.vector.getZ());
                }

                if (player.uncertaintyWindow.lastStuckEast.hasOccurredSince(0) || player.uncertaintyWindow.lastStuckSouth.hasOccurredSince(0)) {
                    sneakingPotentialHiddenVelocity.maxX = Math.max(sneakingPotentialHiddenVelocity.maxX, data.vector.getX());
                    sneakingPotentialHiddenVelocity.maxZ = Math.max(sneakingPotentialHiddenVelocity.maxZ, data.vector.getZ());
                }
            }
        }

        sneakingPotentialHiddenVelocity.minX *= trueFriction;
        sneakingPotentialHiddenVelocity.minZ *= trueFriction;
        sneakingPotentialHiddenVelocity.maxX *= trueFriction;
        sneakingPotentialHiddenVelocity.maxZ *= trueFriction;

        // 顶着边缘时按键输入会累积速度，直到摩擦抵消；迅捷潜行/速度/冰面可让它超过 0.15
        double heldSpeed = Math.max(0.15, getMaxHeldSpeed());
        sneakingPotentialHiddenVelocity.minX = Math.min(-heldSpeed, sneakingPotentialHiddenVelocity.minX);
        sneakingPotentialHiddenVelocity.minZ = Math.min(-heldSpeed, sneakingPotentialHiddenVelocity.minZ);
        sneakingPotentialHiddenVelocity.maxX = Math.max(heldSpeed, sneakingPotentialHiddenVelocity.maxX);
        sneakingPotentialHiddenVelocity.maxZ = Math.max(heldSpeed, sneakingPotentialHiddenVelocity.maxZ);

        if (!player.uncertaintyWindow.lastStuckEast.hasOccurredSince(0)) {
            sneakingPotentialHiddenVelocity.maxX = 0;
        }
        if (!player.uncertaintyWindow.lastStuckWest.hasOccurredSince(0)) {
            sneakingPotentialHiddenVelocity.minX = 0;
        }
        if (!player.uncertaintyWindow.lastStuckNorth.hasOccurredSince(0)) {
            sneakingPotentialHiddenVelocity.minZ = 0;
        }
        if (!player.uncertaintyWindow.lastStuckSouth.hasOccurredSince(0)) {
            sneakingPotentialHiddenVelocity.maxZ = 0;
        }
    }

    private double getMaxHeldSpeed() {
        if (!player.lastOnGround || player.wasTouchingWater || player.wasTouchingLava || player.isGliding) return 0;

        // 斜向两个按键都按满，总输入长度最多为 1
        double input = Math.min(1, 0.98 * Math.sqrt(2) * player.sneakingSpeedMultiplier);
        // 蓝冰为 0.9，属性可能把摩擦降到 0
        double friction = Math.min(0.91, player.friction) * getBlockSpeedFactor();
        return speed * input * friction / (1 - friction);
    }

    private float getBlockSpeedFactor() {
        // 灵魂沙和蜂蜜块也会降低边缘能积攒的速度
        return BlockProperties.getBlockSpeedFactor(player, player.supportBlock, new Vector3d(player.x, player.y, player.z));
    }
}
