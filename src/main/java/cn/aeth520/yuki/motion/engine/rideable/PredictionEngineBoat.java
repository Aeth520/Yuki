package cn.aeth520.yuki.motion.engine.rideable;

import cn.aeth520.yuki.block.collision.BlockShapes;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngine;
import cn.aeth520.yuki.protocol.nms.BlockProperties;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.GetBoundingBox;
import cn.aeth520.yuki.util.enums.BoatEntityStatus;

import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Movement model for players riding a boat. Each tick the boat is classified as in water,
 * under water, under flowing water, on land or in air, and that classification selects the
 * friction and buoyancy applied to the rider's velocity.
 */
public class PredictionEngineBoat extends PredictionEngine {

    public PredictionEngineBoat(PlayerSession player) {
        player.uncertaintyWindow.collidingEntities.add(0);
        player.vehicleFrame.midTickY = 0;

        player.vehicleFrame.oldStatus = player.vehicleFrame.status;
        player.vehicleFrame.status = classifyStatus(player);
    }

    private static BoatEntityStatus classifyStatus(PlayerSession player) {
        BoatEntityStatus status = findSubmergedStatus(player);
        if (status != null) {
            player.vehicleFrame.waterLevel = player.boundingBox.maxY;
            return status;
        }
        if (checkInWater(player)) {
            return BoatEntityStatus.IN_WATER;
        }

        float friction = getGroundFriction(player);
        if (friction > 0.0F) {
            player.vehicleFrame.landFriction = friction;
            return BoatEntityStatus.ON_LAND;
        }
        return BoatEntityStatus.IN_AIR;
    }

    private static @Nullable BoatEntityStatus findSubmergedStatus(@NotNull PlayerSession player) {
        CuboidShape boatBox = player.boundingBox;
        double waterTop = boatBox.maxY + 0.001D;

        int xMin = MathUtil.floor(boatBox.minX);
        int xMax = MathUtil.ceil(boatBox.maxX);
        int yMin = MathUtil.floor(boatBox.maxY);
        int yMax = MathUtil.ceil(waterTop);
        int zMin = MathUtil.floor(boatBox.minZ);
        int zMax = MathUtil.ceil(boatBox.maxZ);

        boolean submerged = false;

        for (int x = xMin; x < xMax; x++) {
            for (int y = yMin; y < yMax; y++) {
                for (int z = zMin; z < zMax; z++) {
                    double level = player.clientWorld.getWaterFluidLevelAt(x, y, z);
                    if (waterTop < y + level) {
                        if (!player.clientWorld.isWaterSourceBlock(x, y, z)) {
                            return BoatEntityStatus.UNDER_FLOWING_WATER;
                        }
                        submerged = true;
                    }
                }
            }
        }

        return submerged ? BoatEntityStatus.UNDER_WATER : null;
    }

    private static boolean checkInWater(PlayerSession player) {
        CuboidShape boatBox = player.boundingBox;

        int xMin = MathUtil.floor(boatBox.minX);
        int xMax = MathUtil.ceil(boatBox.maxX);
        int yMin = MathUtil.floor(boatBox.minY);
        int yMax = MathUtil.ceil(boatBox.minY + 0.001D);
        int zMin = MathUtil.floor(boatBox.minZ);
        int zMax = MathUtil.ceil(boatBox.maxZ);

        boolean touchesWater = false;
        player.vehicleFrame.waterLevel = -Double.MAX_VALUE;

        for (int x = xMin; x < xMax; x++) {
            for (int y = yMin; y < yMax; y++) {
                for (int z = zMin; z < zMax; z++) {
                    double level = player.clientWorld.getWaterFluidLevelAt(x, y, z);
                    if (level > 0) {
                        float surface = (float) (y + level);
                        player.vehicleFrame.waterLevel = Math.max(surface, player.vehicleFrame.waterLevel);
                        touchesWater |= boatBox.minY < (double) surface;
                    }
                }
            }
        }

        return touchesWater;
    }

    public static float getGroundFriction(PlayerSession player) {
        CuboidShape boatBox = player.boundingBox;
        CuboidShape probe = new CuboidShape(boatBox.minX, boatBox.minY - 0.001D, boatBox.minZ,
                boatBox.maxX, boatBox.minY, boatBox.maxZ, false);

        int xMin = (int) (Math.floor(probe.minX) - 1);
        int xMax = (int) (Math.ceil(probe.maxX) + 1);
        int yMin = (int) (Math.floor(probe.minY) - 1);
        int yMax = (int) (Math.ceil(probe.maxY) + 1);
        int zMin = (int) (Math.floor(probe.minZ) - 1);
        int zMax = (int) (Math.ceil(probe.maxZ) + 1);

        float frictionSum = 0.0F;
        int frictionBlocks = 0;

        for (int x = xMin; x < xMax; x++) {
            for (int z = zMin; z < zMax; z++) {
                // Count how many of the two horizontal axes sit on the outer edge of the probe.
                int edges = (x != xMin && x != xMax - 1 ? 0 : 1) + (z != zMin && z != zMax - 1 ? 0 : 1);
                if (edges == 2) continue;

                for (int y = yMin; y < yMax; y++) {
                    if (edges <= 0 || y != yMin && y != yMax - 1) {
                        WrappedBlockState blockData = player.clientWorld.getBlock(x, y, z);
                        StateType blockMaterial = blockData.getType();

                        boolean collides = BlockShapes.getData(blockMaterial)
                                .getMovementCollisionBox(player, player.getClientVersion(), blockData, x, y, z)
                                .isIntersected(probe);
                        if (blockMaterial != StateTypes.LILY_PAD && collides) {
                            frictionSum += BlockProperties.getMaterialFriction(player, blockMaterial);
                            frictionBlocks++;
                        }
                    }
                }
            }
        }

        return frictionSum / (float) frictionBlocks;
    }

    @Override
    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        List<MovementFrame> vectors = new ArrayList<>();

        for (MovementFrame data : possibleVectors) {
            data.input = new Vec3d(player.vehicleFrame.vehicleForward, 0, player.vehicleFrame.vehicleHorizontal);

            for (int stuckPass = 1; stuckPass >= 0; stuckPass--) {
                if (stuckPass == 0 && player.isForceStuckSpeed()) break;

                if (player.vehicleFrame.vehicleForward == 0) {
                    Vec3d sideways = data.vector.clone();
                    steer(player, sideways, true);
                    if (stuckPass != 0) sideways.multiply(player.stuckSpeedMultiplier);
                    vectors.add(data.returnNewModified(sideways, MovementFrame.FrameKind.InputResult));
                }

                steer(player, data.vector, false);
                if (stuckPass != 0) data.vector.multiply(player.stuckSpeedMultiplier);
                vectors.add(data);
            }
        }

        return vectors;
    }

    @Override
    public Set<MovementFrame> fetchPossibleStartTickVectors(PlayerSession player) {
        Set<MovementFrame> vectors = player.getPossibleVelocities();
        addFluidPushingToStartingVectors(player, vectors);

        for (MovementFrame data : vectors) {
            floatBoat(player, data.vector);
        }

        return vectors;
    }

    @Override
    public void endOfTick(PlayerSession player, double d) {
        super.endOfTick(player, d);
        Collisions.handleInsideBlocks(player);
    }

    @Override
    public boolean canSwimHop(PlayerSession player) {
        return false;
    }

    private void floatBoat(PlayerSession player, Vec3d vector) {
        double gravity = player.hasGravity ? -0.04f : 0;
        double buoyancy = 0.0D;
        float friction = 0.05F;

        boolean justEnteredWater = player.vehicleFrame.oldStatus == BoatEntityStatus.IN_AIR
                && player.vehicleFrame.status != BoatEntityStatus.IN_AIR
                && player.vehicleFrame.status != BoatEntityStatus.ON_LAND;

        if (justEnteredWater) {
            player.vehicleFrame.waterLevel = player.lastY + player.boundingBox.maxY - player.boundingBox.minY;

            player.lastY = getWaterLevelAbove(player) - 0.5625F + 0.101D;
            player.boundingBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ);
            player.actualMovement = new Vec3d(player.x - player.lastX, player.y - player.lastY, player.z - player.lastZ);
            vector.setY(0);

            player.vehicleFrame.lastYd = 0.0D;
            player.vehicleFrame.status = BoatEntityStatus.IN_WATER;
            return;
        }

        if (player.vehicleFrame.status == BoatEntityStatus.IN_WATER) {
            buoyancy = (player.vehicleFrame.waterLevel - player.lastY) / (player.boundingBox.maxY - player.boundingBox.minY);
            friction = 0.9F;
        } else if (player.vehicleFrame.status == BoatEntityStatus.UNDER_FLOWING_WATER) {
            gravity = -7.0E-4D;
            friction = 0.9F;
        } else if (player.vehicleFrame.status == BoatEntityStatus.UNDER_WATER) {
            buoyancy = 0.01F;
            friction = 0.45F;
        } else if (player.vehicleFrame.status == BoatEntityStatus.IN_AIR) {
            friction = 0.9F;
        } else if (player.vehicleFrame.status == BoatEntityStatus.ON_LAND) {
            friction = player.vehicleFrame.landFriction;
            player.vehicleFrame.landFriction /= 2.0F;
        }

        vector.setX(vector.getX() * friction);
        vector.setY(vector.getY() + gravity);
        vector.setZ(vector.getZ() * friction);

        if (buoyancy > 0.0D) {
            double yVel = vector.getY();
            vector.setY((yVel + buoyancy * 0.06153846016296973D) * 0.75D);
        }
    }

    public float getWaterLevelAbove(PlayerSession player) {
        CuboidShape boatBox = player.boundingBox;

        int xMin = (int) Math.floor(boatBox.minX);
        int xMax = (int) Math.ceil(boatBox.maxX);
        int yMin = (int) Math.floor(boatBox.maxY);
        int yMax = (int) Math.ceil(boatBox.maxY - player.vehicleFrame.lastYd);
        int zMin = (int) Math.floor(boatBox.minZ);
        int zMax = (int) Math.ceil(boatBox.maxZ);

        for (int y = yMin; y < yMax; y++) {
            float highest = 0.0F;

            for (int x = xMin; x < xMax; x++) {
                for (int z = zMin; z < zMax; z++) {
                    highest = (float) Math.max(highest, player.clientWorld.getWaterFluidLevelAt(x, y, z));
                    if (highest >= 1.0F) {
                        // This layer is a full water block, keep looking one layer up.
                        break;
                    }
                }
                if (highest >= 1.0F) break;
            }

            if (highest < 1.0F) {
                return (float) y + highest;
            }
        }

        return (float) (yMax + 1);
    }

    private void steer(PlayerSession player, Vec3d vector, boolean intermediate) {
        float push = 0.0F;
        if (player.vehicleFrame.vehicleHorizontal != 0 && (!intermediate && player.vehicleFrame.vehicleForward == 0)) {
            push += 0.005F;
        }

        if (intermediate || player.vehicleFrame.vehicleForward > 0.1) {
            push += 0.04F;
        }

        if (intermediate || player.vehicleFrame.vehicleForward < -0.01) {
            push -= 0.005F;
        }

        float yawRadians = player.yaw * ((float) Math.PI / 180F);
        vector.add(new Vec3d(player.trigHandler.sin(-yawRadians) * push, 0, (double) (player.trigHandler.cos(yawRadians) * push)));
    }
}
