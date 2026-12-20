package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.VectorUtils;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;

/**
 * Block break outside the reachable distance.
 */
@CheckData(
        name = "BreakReach",
        type = CheckType.BREAK,
        configName = "BreakReach",
        description = "Block break outside the reachable distance",
        decay = 0.5
)
public final class BreakReach extends Check implements BlockBreakCheck {
    public BreakReach(PlayerData player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (isExempt(ExemptType.TELEPORT, ExemptType.VEHICLE, ExemptType.DIED, ExemptType.FLYING, ExemptType.CLIENT_ANTICHEAT) || blockBreak.action == DiggingAction.CANCELLED_DIGGING)
            return;

        double min = Double.MAX_VALUE;
        final double[] possibleEyeHeights = player.getPossibleEyeHeights();
        for (double d : possibleEyeHeights) {
            CuboidShape box = new CuboidShape(blockBreak.position);
            Vec3d eyes = new Vec3d(player.x, player.y + d, player.z);
            Vec3d best = VectorUtils.cutBoxToVector(eyes, box);
            min = Math.min(min, eyes.distanceSquared(best));
        }

        double maxReach = player.clientEntities.getSelf().getAttributeValue(Attributes.PLAYER_BLOCK_INTERACTION_RANGE);
        double threshold = player.getMovementThreshold();
        maxReach += Math.hypot(threshold, threshold);

        if (player.packetStateData.didLastMovementIncludePosition || player.canSkipTicks()) {
            if (min > maxReach * maxReach) {
                if (reportViolation("d= " + Math.sqrt(min) + "\nm= " + maxReach) && shouldModifyPackets()) {
                    blockBreak.cancel();
                }
            }
        }
    }
}
