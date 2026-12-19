package cn.aeth520.yuki.check.combat.velocity;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.datatypes.SimpleCollisionBox;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import org.bukkit.util.NumberConversions;
import org.jetbrains.annotations.NotNull;

/**
 * Velocity packet acknowledged but never applied to movement.
 */
@CheckData(
        name = "VelocitySpoof",
        type = CheckType.VELOCITY,
        configName = "VelocitySpoof",
        description = "Velocity packet acknowledged but never applied to movement",
        decay = 0.65,
        setback = 8,
        experimental = true
)
public class VelocitySpoof extends Check implements PostPredictionCheck {

    public VelocitySpoof(@NotNull PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) {
            return;
        }

        if (predictionComplete.getData().isTeleport()) {
            return;
        }

        if (!Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9)) {
            return;
        }

        if (isExempt(ExemptType.VOID,
                ExemptType.VEHICLE_SWITCH,
                ExemptType.VEHICLE,
                ExemptType.FLYING,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.RIPTIDE,
                ExemptType.RESPAWN,
                ExemptType.TELEPORT,
                ExemptType.ELYTRA_FLYING,
                ExemptType.SERVER_SENT_ROTATE)
                || player.getPredictedVelocity().isExplosion()
                || player.getPredictedVelocity().isKnockback()
                || player.getSetbackTeleportUtil().shouldBlockMovement()) {
            return;
        }

        final boolean onGround = player.isOnGround();
        final boolean lastOnGround = player.isLastOnGround();
        final double deltaY = player.getDeltaY();
        final boolean invalid = deltaY <= 1e-3;
        final boolean isVelocitySetBack = player.getLikelyKB() != null && player.getLikelyKB().isSetback;
        final boolean touchingWater = player.isWasTouchingWater();

        if (isVelocitySetBack) {
            return;
        }

        if (player.getPredictedVelocity().isKnockback()) {
            if (invalid
                    && touchingWater
                    && !player.isSwimming()) {
                if (reportAndSetback("(TypeA)")) {
                    player.mitigateDamage();
                }
            }
            if (onGround
                    && lastOnGround
                    && player.hasAttackedSince(5000)
                    && !touchingWater
                    && isUnderAir()
                    && deltaY > 1E-10) {
                if (reportAndSetback("(TypeB)")) {
                    player.mitigateDamage();
                }
            }
        }
    }

    public boolean isUnderAir() {
        final double margin = 0.1;
        final SimpleCollisionBox boundingBox = player.getBoundingBox().copy();
        final double minX = boundingBox.getMinX();
        final double minZ = boundingBox.getMinZ();
        final double maxY = boundingBox.getMaxY();

        final double expandedMaxY = maxY + margin;

        boolean isUnderAir = true;
        for (double yOffset = expandedMaxY; yOffset < expandedMaxY + 1.0; yOffset += 0.25) {
            WrappedBlockState blockAbove = player.getCompensatedWorld()
                    .getBlock(NumberConversions.floor(minX), NumberConversions.floor(yOffset), NumberConversions.floor(minZ));
            if (!blockAbove.getType().isAir()) {
                isUnderAir = false;
                break;
            }
        }

        return isUnderAir || player.getY() % 1 / 8 == 0;
    }

}
