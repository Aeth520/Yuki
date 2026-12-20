package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.block.collision.BlockShapes;
import cn.aeth520.yuki.block.collision.BlockHitboxes;
import cn.aeth520.yuki.block.collision.shape.VoxelShape;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.player.BlockHit;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;

import java.util.LinkedList;
import java.util.List;
import java.util.function.BiFunction;

public class WorldRayTrace {
    public static BlockHit getNearestBlockHitResult(PlayerSession player, StateType heldItem, boolean sourcesHaveHitbox, boolean fluidPlacement, boolean itemUsePlacement) {
        Vector3d startingPos = new Vector3d(player.x, player.y + player.getEyeHeight(), player.z);
        Vec3d startingVec = new Vec3d(startingPos.getX(), startingPos.getY(), startingPos.getZ());
        Ray trace = new Ray(player, startingPos.getX(), startingPos.getY(), startingPos.getZ(), player.yaw, player.pitch);
        final double distance = itemUsePlacement && player.getClientVersion().isOlderThan(ClientVersion.V_1_20_5) ? 5 : player.clientEntities.self.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        Vec3d endVec = trace.getPointAtDistance(distance);
        Vector3d endPos = new Vector3d(endVec.getX(), endVec.getY(), endVec.getZ());

        return traverseBlocks(player, startingPos, endPos, (block, vector3i) -> {
            if (fluidPlacement && player.getClientVersion().isOlderThan(ClientVersion.V_1_13) && BlockShapes.getData(block.getType())
                    .getMovementCollisionBox(player, player.getClientVersion(), block, vector3i.getX(), vector3i.getY(), vector3i.getZ()).isNull()) {
                return null;
            }

            VoxelShape data = BlockHitboxes.getBlockHitbox(player, heldItem, player.getClientVersion(), block, false, vector3i.getX(), vector3i.getY(), vector3i.getZ());
            List<CuboidShape> boxes = new LinkedList<>();
            data.downCast(boxes);

            double bestHitResult = Double.MAX_VALUE;
            Vec3d bestHitLoc = null;
            BlockFace bestFace = null;

            for (CuboidShape box : boxes) {
                Pair<Vec3d, BlockFace> intercept = ReachUtils.calculateIntercept(box, trace.getOrigin(), trace.getPointAtDistance(distance));
                if (intercept.first() == null) continue;

                Vec3d hitLoc = intercept.first();

                if (hitLoc.distanceSquared(startingVec) < bestHitResult) {
                    bestHitResult = hitLoc.distanceSquared(startingVec);
                    bestHitLoc = hitLoc;
                    bestFace = intercept.second();
                }
            }
            if (bestHitLoc != null) {
                return new BlockHit(vector3i, bestHitLoc, bestFace, block);
            }

            if (sourcesHaveHitbox &&
                    (player.clientWorld.isWaterSourceBlock(vector3i.getX(), vector3i.getY(), vector3i.getZ())
                            || player.clientWorld.getLavaFluidLevelAt(vector3i.getX(), vector3i.getY(), vector3i.getZ()) == (8 / 9f))) {
                double waterHeight = player.getClientVersion().isOlderThan(ClientVersion.V_1_13) ? 1
                        : player.clientWorld.getFluidLevelAt(vector3i.getX(), vector3i.getY(), vector3i.getZ());
                CuboidShape box = new CuboidShape(vector3i.getX(), vector3i.getY(), vector3i.getZ(), vector3i.getX() + 1, vector3i.getY() + waterHeight, vector3i.getZ() + 1);

                Pair<Vec3d, BlockFace> intercept = ReachUtils.calculateIntercept(box, trace.getOrigin(), trace.getPointAtDistance(distance));

                if (intercept.first() != null) {
                    return new BlockHit(vector3i, intercept.first(), intercept.second(), block);
                }
            }

            return null;
        });
    }

    public static BlockHit traverseBlocks(PlayerSession player, Vector3d start, Vector3d end, BiFunction<WrappedBlockState, Vector3i, BlockHit> predicate) {
        double endX = MathUtil.lerp(-1.0E-7D, end.x, start.x);
        double endY = MathUtil.lerp(-1.0E-7D, end.y, start.y);
        double endZ = MathUtil.lerp(-1.0E-7D, end.z, start.z);
        double startX = MathUtil.lerp(-1.0E-7D, start.x, end.x);
        double startY = MathUtil.lerp(-1.0E-7D, start.y, end.y);
        double startZ = MathUtil.lerp(-1.0E-7D, start.z, end.z);
        int floorStartX = MathUtil.floor(startX);
        int floorStartY = MathUtil.floor(startY);
        int floorStartZ = MathUtil.floor(startZ);

        if (start.equals(end)) return null;

        WrappedBlockState state = player.clientWorld.getBlock(floorStartX, floorStartY, floorStartZ);
        BlockHit apply = predicate.apply(state, new Vector3i(floorStartX, floorStartY, floorStartZ));

        if (apply != null) {
            return apply;
        }

        double xDiff = endX - startX;
        double yDiff = endY - startY;
        double zDiff = endZ - startZ;
        double xSign = Math.signum(xDiff);
        double ySign = Math.signum(yDiff);
        double zSign = Math.signum(zDiff);

        double posXInverse = xSign == 0 ? Double.MAX_VALUE : xSign / xDiff;
        double posYInverse = ySign == 0 ? Double.MAX_VALUE : ySign / yDiff;
        double posZInverse = zSign == 0 ? Double.MAX_VALUE : zSign / zDiff;

        double xStep = posXInverse * (xSign > 0 ? 1.0D - MathUtil.frac(startX) : MathUtil.frac(startX));
        double yStep = posYInverse * (ySign > 0 ? 1.0D - MathUtil.frac(startY) : MathUtil.frac(startY));
        double zStep = posZInverse * (zSign > 0 ? 1.0D - MathUtil.frac(startZ) : MathUtil.frac(startZ));

        while (xStep <= 1.0D || yStep <= 1.0D || zStep <= 1.0D) {
            if (xStep < yStep) {
                if (xStep < zStep) {
                    floorStartX += xSign;
                    xStep += posXInverse;
                } else {
                    floorStartZ += zSign;
                    zStep += posZInverse;
                }
            } else if (yStep < zStep) {
                floorStartY += ySign;
                yStep += posYInverse;
            } else {
                floorStartZ += zSign;
                zStep += posZInverse;
            }

            state = player.clientWorld.getBlock(floorStartX, floorStartY, floorStartZ);
            apply = predicate.apply(state, new Vector3i(floorStartX, floorStartY, floorStartZ));

            if (apply != null) {
                return apply;
            }
        }

        return null;
    }
}
