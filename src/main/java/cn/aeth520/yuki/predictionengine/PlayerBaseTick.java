package cn.aeth520.yuki.predictionengine;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.datatypes.SimpleCollisionBox;
import cn.aeth520.yuki.entity.PacketEntity;
import cn.aeth520.yuki.entity.attribute.ValuedAttribute;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.protocol.nms.*;
import cn.aeth520.yuki.util.enums.FluidTag;
import cn.aeth520.yuki.util.enums.Pose;
import cn.aeth520.yuki.util.latency.CompensatedEntities;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import lombok.experimental.UtilityClass;

import java.util.Optional;

@UtilityClass
public final class PlayerBaseTick {
    public static boolean canEnterPose(PlayerData player, Pose pose, double x, double y, double z) {
        return Collisions.isEmpty(player, getBoundingBoxForPose(player, pose, x, y, z).expand(-1.0E-7D));
    }

    private static SimpleCollisionBox getBoundingBoxForPose(PlayerData player, Pose pose, double x, double y, double z) {
        final float scale = (float) player.compensatedEntities.self.getAttributeValue(Attributes.SCALE);
        final float width = pose.width * scale;
        final float height = pose.height * scale;
        float radius = width / 2.0F;
        return new SimpleCollisionBox(x - radius, y, z - radius, x + radius, y + height, z + radius, false);
    }

    public static void doBaseTick(PlayerData player) {
        player.baseTickAddition = new Vector3dm();
        player.baseTickWaterPushing = new Vector3dm();

        if (player.isFlying && player.isSneaking && !player.inVehicle()) {
            Vector3dm flyingShift = new Vector3dm(0, player.flySpeed * -3, 0);
            player.baseTickAddVector(flyingShift);
            player.trackBaseTickAddition(flyingShift);
        }

        updateInWaterStateAndDoFluidPushing(player);
        updateFluidOnEyes(player);
        updateSwimming(player);

        if (player.wasTouchingLava)
            player.fallDistance *= 0.5;

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && player.wasTouchingWater && player.isSneaking && !player.isFlying && !player.inVehicle()) {
            Vector3dm waterPushVector = new Vector3dm(0, -0.04f, 0);
            player.baseTickAddVector(waterPushVector);
            player.trackBaseTickAddition(waterPushVector);
        }

        player.lastPose = player.pose;

        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_13_2)) {
            player.isSlowMovement = player.isSneaking;
        } else {
            player.isSlowMovement =
                    !player.wasFlying && !player.isSwimming && canEnterPose(player, Pose.CROUCHING, player.lastX, player.lastY, player.lastZ)
                            && (player.wasSneaking || !player.isInBed && !canEnterPose(player, Pose.STANDING, player.lastX, player.lastY, player.lastZ)) ||

                            ((player.pose == Pose.SWIMMING || (!player.isGliding && player.pose == Pose.FALL_FLYING)) && !player.wasTouchingWater);

            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_14_4)) {
                player.isSlowMovement |= player.isSneaking;
            }
        }

        if (player.inVehicle()) player.isSlowMovement = false;

        if (!player.inVehicle()) {
            moveTowardsClosestSpace(player, player.lastX - (player.boundingBox.maxX - player.boundingBox.minX) * 0.35, player.lastZ + (player.boundingBox.maxZ - player.boundingBox.minZ) * 0.35);
            moveTowardsClosestSpace(player, player.lastX - (player.boundingBox.maxX - player.boundingBox.minX) * 0.35, player.lastZ - (player.boundingBox.maxZ - player.boundingBox.minZ) * 0.35);
            moveTowardsClosestSpace(player, player.lastX + (player.boundingBox.maxX - player.boundingBox.minX) * 0.35, player.lastZ - (player.boundingBox.maxZ - player.boundingBox.minZ) * 0.35);
            moveTowardsClosestSpace(player, player.lastX + (player.boundingBox.maxX - player.boundingBox.minX) * 0.35, player.lastZ + (player.boundingBox.maxZ - player.boundingBox.minZ) * 0.35);
        }

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14)) {
            updatePlayerSize(player);
        }
    }

    private static void updateFluidOnEyes(PlayerData player) {
        player.wasEyeInWater = player.isEyeInFluid(FluidTag.WATER);
        player.fluidOnEyes = null;

        double eyeY = player.lastY + player.getEyeHeight() - 0.1111111119389534D;

        final PacketEntity riding = player.compensatedEntities.self.getRiding();
        if (riding != null && riding.isBoat && !player.vehicleData.boatUnderwater && player.boundingBox.maxY >= eyeY && player.boundingBox.minY <= eyeY) {
            return;
        }

        double fluidSurface = (float) Math.floor(eyeY) + player.compensatedWorld.getWaterFluidLevelAt(player.lastX, eyeY, player.lastZ);
        if (fluidSurface > eyeY) {
            player.fluidOnEyes = FluidTag.WATER;
            if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_15_2))
                player.wasEyeInWater = true;
            return;
        }

        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_15_2))
            player.wasEyeInWater = false;

        fluidSurface = (float) Math.floor(eyeY) + player.compensatedWorld.getWaterFluidLevelAt(player.lastX, eyeY, player.lastZ);
        if (fluidSurface > eyeY) {
            player.fluidOnEyes = FluidTag.LAVA;
        }
    }

    private static void updateInWaterStateAndDoFluidPushing(PlayerData player) {
        updateInWaterStateAndDoWaterCurrentPushing(player);
        final double multiplier = player.dimensionType.isUltraWarm() ? 0.007 : 0.0023333333333333335;

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16))
            player.wasTouchingLava = updateFluidHeightAndDoFluidPushing(player, FluidTag.LAVA, multiplier);

        else if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14)) {
            SimpleCollisionBox playerBox = player.boundingBox.copy().expand(-0.1F, -0.4F, -0.1F);
            player.wasTouchingLava = player.compensatedWorld.containsLava(playerBox);
        }
    }

    public static void updatePowderSnow(PlayerData player) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_16_4)) return;

        final ValuedAttribute playerSpeed = player.compensatedEntities.self.getAttribute(Attributes.MOVEMENT_SPEED).orElseThrow();

        final Optional<WrapperPlayServerUpdateAttributes.Property> property = playerSpeed.property();
        if (property.isEmpty()) return;

        property.get().getModifiers().removeIf(modifier -> modifier.getUUID().equals(CompensatedEntities.SNOW_MODIFIER_UUID) || modifier.getName().getKey().equals("powder_snow"));
        playerSpeed.recalculate();

        StateType type = BlockProperties.getOnPos(player, player.mainSupportingBlockData, new Vector3d(player.x, player.y, player.z));

        if (!type.isAir()) {
            int i = player.powderSnowFrozenTicks;
            if (i > 0) {
                int ticksToFreeze = 140;

                float percentFrozen = (float) Math.min(i, ticksToFreeze) / (float) ticksToFreeze;
                float percentFrozenReducedToSpeed = -0.05F * percentFrozen;

                property.get().getModifiers().add(new WrapperPlayServerUpdateAttributes.PropertyModifier(CompensatedEntities.SNOW_MODIFIER_UUID, percentFrozenReducedToSpeed, WrapperPlayServerUpdateAttributes.PropertyModifier.Operation.ADDITION));
                playerSpeed.recalculate();
            }
        }
    }

    public static void updatePlayerPose(PlayerData player) {
        if (canEnterPose(player, Pose.SWIMMING, player.x, player.y, player.z)) {
            Pose pose;
            if (player.isGliding) {
                pose = Pose.FALL_FLYING;
            } else if (player.isInBed) {
                pose = Pose.SLEEPING;
            } else if (player.isSwimming) {
                pose = Pose.SWIMMING;
            } else if (player.isRiptidePose) {
                pose = Pose.SPIN_ATTACK;
            } else if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) && player.getClientVersion().isOlderThan(ClientVersion.V_1_14) && player.isSneaking) {
                pose = Pose.NINE_CROUCHING;
            } else if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) && player.isSneaking && !player.isFlying) {
                pose = Pose.CROUCHING;
            } else {
                pose = Pose.STANDING;
            }

            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) &&
                    !player.inVehicle() && !canEnterPose(player, pose, player.x, player.y, player.z)) {
                if (canEnterPose(player, Pose.CROUCHING, player.x, player.y, player.z)) {
                    pose = Pose.CROUCHING;
                } else {
                    pose = Pose.SWIMMING;
                }
            }

            player.pose = pose;
            player.boundingBox = getBoundingBoxForPose(player, player.pose, player.x, player.y, player.z);
        }
    }

    private static void updatePlayerSize(PlayerData player) {
        Pose pose;
        if (player.isGliding) {
            pose = Pose.FALL_FLYING;
        } else if (player.isInBed) {
            pose = Pose.SLEEPING;
        } else if (!player.isSwimming && !player.isRiptidePose) {
            if (player.isSneaking && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
                pose = Pose.NINE_CROUCHING;
            } else {
                pose = Pose.STANDING;
            }
        } else {
            pose = Pose.SWIMMING;
        }

        if (pose != player.pose) {
            Pose oldPose = player.pose;
            player.pose = pose;

            SimpleCollisionBox box = GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ);
            boolean collides = !Collisions.isEmpty(player, box);

            if (collides) {
                player.pose = oldPose;
                return;
            }
        }

        player.boundingBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ);
    }

    private static void updateSwimming(PlayerData player) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_12_2)) {
            player.isSwimming = false;
        } else if (player.isFlying) {
            player.isSwimming = false;
        } else {
            if (player.inVehicle()) {
                player.isSwimming = false;
            } else if (player.isSwimming) {
                player.isSwimming = player.lastSprinting && player.wasTouchingWater;
            } else {

                boolean feetInWater = player.getClientVersion().isOlderThan(ClientVersion.V_1_17)
                        || player.compensatedWorld.getWaterFluidLevelAt(player.lastX, player.lastY, player.lastZ) > 0;
                player.isSwimming = player.lastSprinting && player.wasEyeInWater && player.wasTouchingWater && feetInWater;
            }
        }
    }

    private static void moveTowardsClosestSpace(PlayerData player, double xPosition, double zPosition) {
        double movementThreshold = player.getMovementThreshold();
        player.boundingBox = player.boundingBox.expand(movementThreshold, 0, movementThreshold);
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14)) {
            moveTowardsClosestSpaceModern(player, xPosition, zPosition);
        } else {
            moveTowardsClosestSpaceLegacy(player, xPosition, zPosition);
        }
        player.boundingBox = player.boundingBox.expand(-movementThreshold, 0, -movementThreshold);
    }

    private static void moveTowardsClosestSpaceLegacy(PlayerData player, double x, double z) {
        int floorX = MathUtil.floor(x);
        int floorZ = MathUtil.floor(z);
        int floorY = MathUtil.floor(player.lastY + 0.5);

        double offsetX = x - floorX;
        double offsetZ = z - floorZ;

        boolean suffocates;

        if (player.isSwimming) {
            SimpleCollisionBox blockPos = new SimpleCollisionBox(floorX, floorY, floorZ, floorX + 1.0, floorY + 1, floorZ + 1.0, false).expand(-1.0E-7);
            suffocates = Collisions.suffocatesAt(player, blockPos);
        } else {
            suffocates = !clearAbove(player, floorX, floorY, floorZ);
        }

        if (suffocates) {
            int i = -1;
            double closestOffset = 9999.0D;
            if (clearAbove(player, floorX - 1, floorY, floorZ) && offsetX < closestOffset) {
                closestOffset = offsetX;
                i = 0;
            }

            if (clearAbove(player, floorX + 1, floorY, floorZ) && 1.0D - offsetX < closestOffset) {
                closestOffset = 1.0D - offsetX;
                i = 1;
            }

            if (clearAbove(player, floorX, floorY, floorZ - 1) && offsetZ < closestOffset) {
                closestOffset = offsetZ;
                i = 4;
            }

            if (clearAbove(player, floorX, floorY, floorZ + 1) && 1.0D - offsetZ < closestOffset) {
                i = 5;
            }

            double pushUncertainty = Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8_8) ? 0.17 : 0.1;

            if (i == 0) {
                player.uncertaintyHandler.xNegativeUncertainty -= pushUncertainty;
                player.uncertaintyHandler.xPositiveUncertainty += pushUncertainty;
                player.pointThreeEstimator.setPushing(true);
            }

            if (i == 1) {
                player.uncertaintyHandler.xNegativeUncertainty -= pushUncertainty;
                player.uncertaintyHandler.xPositiveUncertainty += pushUncertainty;
                player.pointThreeEstimator.setPushing(true);
            }

            if (i == 4) {
                player.uncertaintyHandler.zNegativeUncertainty -= pushUncertainty;
                player.uncertaintyHandler.zPositiveUncertainty += pushUncertainty;
                player.pointThreeEstimator.setPushing(true);
            }

            if (i == 5) {
                player.uncertaintyHandler.zNegativeUncertainty -= pushUncertainty;
                player.uncertaintyHandler.zPositiveUncertainty += pushUncertainty;
                player.pointThreeEstimator.setPushing(true);
            }
        }
    }

    private static void moveTowardsClosestSpaceModern(PlayerData player, double xPosition, double zPosition) {
        int blockX = (int) Math.floor(xPosition);
        int blockZ = (int) Math.floor(zPosition);

        if (!suffocatesAt(player, blockX, blockZ)) {
            return;
        }

        double relativeXMovement = xPosition - blockX;
        double relativeZMovement = zPosition - blockZ;
        BlockFace direction = null;
        double lowestValue = Double.MAX_VALUE;
        for (BlockFace probeDirection : new BlockFace[]{BlockFace.WEST, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH}) {
            double candidateOffset;
            double axisOffset = probeDirection == BlockFace.WEST || probeDirection == BlockFace.EAST ? relativeXMovement : relativeZMovement;
            candidateOffset = probeDirection == BlockFace.EAST || probeDirection == BlockFace.SOUTH ? 1.0 - axisOffset : axisOffset;

            boolean doesSuffocate = switch (probeDirection) {
                case EAST -> suffocatesAt(player, blockX + 1, blockZ);
                case WEST -> suffocatesAt(player, blockX - 1, blockZ);
                case NORTH -> suffocatesAt(player, blockX, blockZ - 1);
                default -> suffocatesAt(player, blockX, blockZ + 1);
            };

            if (candidateOffset >= lowestValue || doesSuffocate) continue;
            lowestValue = candidateOffset;
            direction = probeDirection;
        }
        if (direction != null) {
            if (direction == BlockFace.WEST || direction == BlockFace.EAST) {
                player.uncertaintyHandler.xPositiveUncertainty += 0.15;
                player.uncertaintyHandler.xNegativeUncertainty -= 0.15;
                player.pointThreeEstimator.setPushing(true);
            } else {
                player.uncertaintyHandler.zPositiveUncertainty += 0.15;
                player.uncertaintyHandler.zNegativeUncertainty -= 0.15;
                player.pointThreeEstimator.setPushing(true);
            }
        }
    }

    public static void updateInWaterStateAndDoWaterCurrentPushing(PlayerData player) {
        final PacketEntity riding = player.compensatedEntities.self.getRiding();
        player.wasWasTouchingWater = player.wasTouchingWater;
        player.wasTouchingWater = updateFluidHeightAndDoFluidPushing(player, FluidTag.WATER, 0.014) && !(riding != null && riding.isBoat);
        if (player.wasTouchingWater)
            player.fallDistance = 0;
    }

    private static boolean updateFluidHeightAndDoFluidPushing(PlayerData player, FluidTag tag, double multiplier) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)) {
            return updateFluidHeightAndDoFluidPushingModern(player, tag, multiplier);
        }

        return updateFluidHeightAndDoFluidPushingLegacy(player, tag, multiplier);
    }

    private static boolean updateFluidHeightAndDoFluidPushingLegacy(PlayerData player, FluidTag tag, double multiplier) {
        SimpleCollisionBox aABB = player.boundingBox.copy().expand(0, -0.4, 0).expand(-0.001);
        int floorX = MathUtil.floor(aABB.minX);
        int ceilX = MathUtil.ceil(aABB.maxX);
        int floorY = MathUtil.floor(aABB.minY);
        int ceilY = MathUtil.ceil(aABB.maxY);
        int floorZ = MathUtil.floor(aABB.minZ);
        int ceilZ = MathUtil.ceil(aABB.maxZ);
        if (CheckIfChunksLoaded.isChunksUnloadedAt(player, floorX, floorY, floorZ, ceilX, ceilY, ceilZ)) {
            return false;
        }

        boolean hasPushed = false;
        Vector3dm flowVector = new Vector3dm();

        for (int x = floorX; x < ceilX; ++x) {
            for (int y = floorY; y < ceilY; ++y) {
                for (int z = floorZ; z < ceilZ; ++z) {
                    double fluidHeight;
                    if (tag == FluidTag.WATER) {
                        fluidHeight = player.compensatedWorld.getWaterFluidLevelAt(x, y, z);
                    } else {
                        fluidHeight = player.compensatedWorld.getLavaFluidLevelAt(x, y, z);
                    }

                    if (fluidHeight == 0)
                        continue;

                    double fluidTop = (float) (y + 1) - fluidHeight;

                    if (!player.isFlying && ceilY >= fluidTop) {
                        hasPushed = true;
                        flowVector.add(FluidTypeFlowing.getFlow(player, x, y, z));
                    }
                }
            }
        }

        if (tag == FluidTag.WATER && flowVector.lengthSquared() > 0.0) {
            flowVector.normalize();
            flowVector.multiply(multiplier);
            player.baseTickAddWaterPushing(flowVector);
            player.baseTickAddVector(flowVector);
        }

        return hasPushed;
    }

    private static boolean updateFluidHeightAndDoFluidPushingModern(PlayerData player, FluidTag tag, double multiplier) {
        SimpleCollisionBox aABB = player.boundingBox.copy().expand(-0.001);

        int floorX = MathUtil.floor(aABB.minX);
        int ceilX = MathUtil.ceil(aABB.maxX);
        int floorY = MathUtil.floor(aABB.minY);
        int ceilY = MathUtil.ceil(aABB.maxY);
        int floorZ = MathUtil.floor(aABB.minZ);
        int ceilZ = MathUtil.ceil(aABB.maxZ);
        if (CheckIfChunksLoaded.isChunksUnloadedAt(player, floorX, floorY, floorZ, ceilX, ceilY, ceilZ)) {
            return false;
        }
        double fluidHeight = 0.0;
        boolean hasTouched = false;
        Vector3dm flowVector = new Vector3dm();
        int fluidSamples = 0;

        for (int x = floorX; x < ceilX; ++x) {
            for (int y = floorY; y < ceilY; ++y) {
                for (int z = floorZ; z < ceilZ; ++z) {
                    double fluidHeightToWorld;

                    double sampleLevel;
                    if (tag == FluidTag.WATER) {
                        sampleLevel = player.compensatedWorld.getWaterFluidLevelAt(x, y, z);
                    } else {
                        sampleLevel = player.compensatedWorld.getLavaFluidLevelAt(x, y, z);
                    }

                    if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14))
                        sampleLevel = Math.min(sampleLevel, 8 / 9D);

                    if (sampleLevel == 0 || (fluidHeightToWorld = y + sampleLevel) < aABB.minY)
                        continue;

                    hasTouched = true;
                    fluidHeight = Math.max(fluidHeightToWorld - aABB.minY, fluidHeight);

                    if (!player.isFlying) {
                        Vector3dm sampledFlow = FluidTypeFlowing.getFlow(player, x, y, z);
                        if (fluidHeight < 0.4) {
                            sampledFlow = sampledFlow.multiply(fluidHeight);
                        }
                        flowVector = flowVector.add(sampledFlow);
                        ++fluidSamples;
                    }
                }
            }
        }

        if (flowVector.lengthSquared() > 0.0) {
            if (fluidSamples > 0) {
                flowVector = flowVector.multiply(1.0 / fluidSamples);
            }

            if (player.inVehicle()) {
                flowVector = flowVector.normalize();
            }

            if (tag != FluidTag.LAVA || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16)) {
                flowVector = flowVector.multiply(multiplier);

                player.baseTickAddWaterPushing(flowVector);
                if (Math.abs(player.clientVelocity.getX()) < 0.003 && Math.abs(player.clientVelocity.getZ()) < 0.003 && flowVector.length() < 0.0045000000000000005D) {
                    flowVector = flowVector.normalize().multiply(0.0045000000000000005);
                }

                player.baseTickAddVector(flowVector);
            }
        }

        if (tag == FluidTag.LAVA) {
            player.slightlyTouchingLava = hasTouched && fluidHeight <= 0.4D;
        }

        if (tag == FluidTag.WATER) {
            player.slightlyTouchingWater = hasTouched && fluidHeight <= 0.4D;
        }

        return hasTouched;
    }

    private static boolean suffocatesAt(PlayerData player, int x, int z) {
        SimpleCollisionBox axisAlignedBB = new SimpleCollisionBox(x, player.boundingBox.minY, z, x + 1.0, player.boundingBox.maxY, z + 1.0, false).expand(-1.0E-7);
        return Collisions.suffocatesAt(player, axisAlignedBB);
    }

    private static boolean clearAbove(PlayerData player, int x, int y, int z) {
        return !Collisions.doesBlockSuffocate(player, x, y, z) && !Collisions.doesBlockSuffocate(player, x, y + 1, z);
    }
}
