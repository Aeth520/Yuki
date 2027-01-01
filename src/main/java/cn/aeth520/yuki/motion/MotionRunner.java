package cn.aeth520.yuki.motion;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.movement.ground.GroundNoFall;
import cn.aeth520.yuki.check.movement.validation.MovementValidation;
import cn.aeth520.yuki.check.movement.vehicle.VehicleSaddleState;
import cn.aeth520.yuki.check.type.PositionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.TeleportSnapshot;
import cn.aeth520.yuki.entity.*;
import cn.aeth520.yuki.runtime.SetbackTeleports;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.VectorBounds;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.tick.*;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;
import cn.aeth520.yuki.motion.engine.rideable.PredictionEngineBoat;
import cn.aeth520.yuki.protocol.nms.BoundingBoxSize;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.GetBoundingBox;
import cn.aeth520.yuki.protocol.nms.Riptide;
import cn.aeth520.yuki.util.enums.Pose;
import cn.aeth520.yuki.util.message.Logs;
import cn.aeth520.yuki.util.update.PositionUpdate;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;

public class MotionRunner extends Check implements PositionCheck {
    public static double predictionNanos = 0.3 * 1e6;

    public static double longPredictionNanos = 0.3 * 1e6;

    // Tick-local state (overwritten each check() call, safe because check() is sequential per player)
    private TrackedEntity riding;
    private boolean wasChecked;
    private double offset;
    private boolean clientClaimsRiptide;
    private boolean oldFlying;
    private boolean oldGliding;
    private boolean oldSprinting;
    private boolean oldSneaking;

    public MotionRunner(PlayerSession player) {
        super(player);
    }

    public void processAndCheckMovementPacket(PositionUpdate data) {

        if (player.getSetbackTeleports().insideUnloadedChunk()) {
            final boolean invalidVehicle = player.inVehicle() &&
                    (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_9) ||
                            player.getClientVersion().isOlderThan(ClientVersion.V_1_9));

            if (!invalidVehicle && !data.isTeleport()) {
                player.getSetbackTeleports().executeForceResync();
            }
        }

        long start = System.nanoTime();
        check(data);
        long length = System.nanoTime() - start;

        if (!player.bypass) {
            predictionNanos = (predictionNanos * 499 / 500d) + (length / 500d);
            longPredictionNanos = (longPredictionNanos * 19999 / 20000d) + (length / 20000d);
        }
    }

    private void handleTeleport(PositionUpdate update) {
        player.lastX = player.x;
        player.lastY = player.y;
        player.lastZ = player.z;

        if (!player.inVehicle()) {
            if (update.getTeleportSnapshot() == null) {
                player.clientVelocity.setX(0);
                player.clientVelocity.setY(0);
                player.clientVelocity.setZ(0);
                player.lastWasClimbing = 0;
                player.canSwimHop = false;
            } else {
                update.getTeleportSnapshot().modifyVector(player, player.clientVelocity);
            }
        }

        TeleportSnapshot snapshot = update.getTeleportSnapshot();
        boolean resetX = update.getSetback() != null || snapshot == null || !snapshot.keepsVelocityX(player);
        boolean resetY = update.getSetback() != null || snapshot == null || !snapshot.keepsVelocityY(player);
        boolean resetZ = update.getSetback() != null || snapshot == null || !snapshot.keepsVelocityZ(player);
        player.checkIndex.getPostPredictionCheck(SneakingEstimator.class).onVelocityReset(resetX, resetZ);
        if (resetY) {
            player.uncertaintyWindow.onGroundUncertain = false;
            player.uncertaintyWindow.lastPacketWasGroundPacket = false;
        }
        if (resetX && resetY && resetZ) {
            player.uncertaintyWindow.lastHardCollidingLerpingEntity.clear();
        }

        player.uncertaintyWindow.lastTeleportTicks.reset();

        player.checkIndex.getExplosion().forceExempt();
        player.checkIndex.getKnockback().forceExempt();

        player.boundingBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.x, player.y, player.z);

        PredictionComplete predictionComplete = new PredictionComplete(0, update, true);
        player.getSetbackTeleports().onPredictionComplete(predictionComplete);
        player.uncertaintyWindow.lastHorizontalOffset = 0;
        player.uncertaintyWindow.lastVerticalOffset = 0;
    }

    private void check(PositionUpdate update) {
        if (update.isTeleport()) {
            handleTeleport(update);
            return;
        }

        player.movementPackets++;
        player.onGround = update.isOnGround();

        handleEdgeStuckDetection();

        player.clientWorld.tickPlayerInPistonPushingArea();
        player.clientEntities.tick();

        if (handleVehicleSwitch(update)) return;

        if (player.isInBed != player.lastInBed) {
            update.setTeleport(true);
        }
        player.lastInBed = player.isInBed;
        if (player.isInBed) return;

        setupPreMovementState();
        calculateAndValidateMovement(update);
        trackStateChanges();
        handleRiptide();
        scanBlockMaterialsAndUncertainty();
        runPredictionEngine();
        handleOffsetAndSetbackValidation(update);
        handlePostPredictionCleanup();
        handleEndOfTickUpdates();
    }

    private void handleEdgeStuckDetection() {
        if (!player.isFlying && player.isSneaking && Collisions.isAboveGround(player)) {
            double posX = Math.max(0.05, Maths.clamp(player.actualMovement.getX(), -16, 16) + 0.05);
            double posZ = Math.max(0.05, Maths.clamp(player.actualMovement.getZ(), -16, 16) + 0.05);
            double negX = Math.min(-0.05, Maths.clamp(player.actualMovement.getX(), -16, 16) - 0.05);
            double negZ = Math.min(-0.05, Maths.clamp(player.actualMovement.getZ(), -16, 16) - 0.05);

            Vec3d NE = Collisions.maybeBackOffFromEdge(new Vec3d(posX, 0, negZ), player, true);
            Vec3d NW = Collisions.maybeBackOffFromEdge(new Vec3d(negX, 0, negZ), player, true);
            Vec3d SE = Collisions.maybeBackOffFromEdge(new Vec3d(posX, 0, posZ), player, true);
            Vec3d SW = Collisions.maybeBackOffFromEdge(new Vec3d(negX, 0, posZ), player, true);

            // 栅栏与墙之间只有 0.025 宽的缝，0.05 的探测会直接跨过去
            boolean isEast = NE.getX() != posX || SE.getX() != posX || isEdge(posX - 0.025, 0);
            boolean isWest = NW.getX() != negX || SW.getX() != negX || isEdge(negX + 0.025, 0);
            boolean isNorth = NE.getZ() != negZ || NW.getZ() != negZ || isEdge(0, negZ + 0.025);
            boolean isSouth = SE.getZ() != posZ || SW.getZ() != posZ || isEdge(0, posZ - 0.025);

            if (isEast) player.uncertaintyWindow.lastStuckEast.reset();
            if (isWest) player.uncertaintyWindow.lastStuckWest.reset();
            if (isNorth) player.uncertaintyWindow.lastStuckNorth.reset();
            if (isSouth) player.uncertaintyWindow.lastStuckSouth.reset();

            if (isEast || isWest || isSouth || isNorth) {
                player.uncertaintyWindow.stuckOnEdge.reset();
            }
        }
    }

    private boolean isEdge(double x, double z) {
        Vec3d movement = new Vec3d(x, 0, z);
        return !Collisions.maybeBackOffFromEdge(movement, player, true).equals(movement);
    }

    private boolean handleVehicleSwitch(PositionUpdate update) {
        if (player.vehicleFrame.wasVehicleSwitch || player.vehicleFrame.lastDummy) {
            player.uncertaintyWindow.lastVehicleSwitch.reset();
        }

        if (player.vehicleFrame.lastDummy) {
            player.clientVelocity.multiply(0.98);
        }

        this.riding = player.clientEntities.self.getRiding();
        if (player.vehicleFrame.wasVehicleSwitch || player.vehicleFrame.lastDummy) {
            update.setTeleport(true);

            player.vehicleFrame.lastDummy = false;
            player.vehicleFrame.wasVehicleSwitch = false;

            if (this.riding != null) {
                Vec3d pos = new Vec3d(player.x, player.y, player.z);
                CuboidShape interTruePositions = this.riding.getPossibleCollisionBoxes();

                final float scale = (float) this.riding.getAttributeValue(Attributes.SCALE);
                float width = BoundingBoxSize.getWidth(player, this.riding) * scale;
                float height = BoundingBoxSize.getHeight(player, this.riding) * scale;
                interTruePositions.expand(-width, 0, -width);
                interTruePositions.expandMax(0, -height, 0);

                Vec3d cutTo = VectorBounds.cutBoxToVector(pos, interTruePositions);

                player.lastX = cutTo.getX();
                player.lastY = cutTo.getY();
                player.lastZ = cutTo.getZ();

                player.boundingBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ);
            } else {
                if (new Vec3d(player.lastX, player.lastY, player.lastZ).distance(new Vec3d(player.x, player.y, player.z)) > 3) {
                    player.getSetbackTeleports().executeForceResync();
                }

                handleTeleport(update);

                if (player.isClimbing) {
                    Vec3d ladder = player.clientVelocity.clone().setY(0.2);
                    PredictionEngineNormal.staticVectorEndOfTick(player, ladder);
                    player.lastWasClimbing = ladder.getY();
                }
                return true;
            }
        }
        return false;
    }

    private void setupPreMovementState() {
        if (!player.inVehicle()) {
            if (player.hasGravity != player.playerEntityHasGravity) {
                player.pointThreeEstimator.updatePlayerGravity();
            }
            player.hasGravity = player.playerEntityHasGravity;
        }

        if (player.inVehicle()) {
            player.checkIndex.getExplosion().forceExempt();

            this.riding.setPositionRaw(player, new CuboidShape(player.x, player.y, player.z, player.x, player.y, player.z));

            if (this.riding instanceof TrackedEntityTrackYaw boat) {
                boat.packetYaw = player.yaw;
                boat.interpYaw = player.yaw;
                boat.steps = 0;
            }

            if (player.hasGravity != this.riding.hasGravity) {
                player.pointThreeEstimator.updatePlayerGravity();
            }
            player.hasGravity = this.riding.hasGravity;

            if (this.riding instanceof TrackedEntityRideable) {
                VehicleSaddleState control = player.checkIndex.getCheck(VehicleSaddleState.class);

                ItemType requiredItem = this.riding.type == EntityTypes.PIG ? ItemTypes.CARROT_ON_A_STICK : ItemTypes.WARPED_FUNGUS_ON_A_STICK;
                ItemStack mainHand = player.getInventory().getHeldItem();
                ItemStack offHand = player.getInventory().getOffHand();

                boolean correctMainHand = mainHand.getType() == requiredItem;
                boolean correctOffhand = offHand.getType() == requiredItem;

                if (!correctMainHand && !correctOffhand) {
                    control.reportViolation();
                } else {
                    control.rewardPlayer();
                }
            }
        }

        if (player.isFlying) {
            player.fallDistance = 0;
            player.uncertaintyWindow.lastFlyingTicks.reset();
        }
    }

    private void calculateAndValidateMovement(PositionUpdate update) {
        player.isClimbing = Collisions.onClimbable(player, player.lastX, player.lastY, player.lastZ);

        player.clientControlledVerticalCollision = Math.abs(player.y % (1 / 64D)) < 0.00001;

        player.actualMovement = new Vec3d(player.x - player.lastX, player.y - player.lastY, player.z - player.lastZ);

        final double deltaX = player.x - player.lastX;
        final double deltaY = player.y - player.lastY;
        final double deltaZ = player.z - player.lastZ;

        Vector3d moveVector = update.getFrom().subtract(update.getTo());
        double distanceSquared = moveVector.lengthSquared();

        if (distanceSquared > 400.0) {
            final MovementValidation check = player.getCheckIndex().getCheck(MovementValidation.class);
            final GroundNoFall groundCheck = player.getCheckIndex().getCheck(GroundNoFall.class);
            if (check != null) {
                check.reportViolation("ds= " + Math.sqrt(distanceSquared) + "\ndx= " + deltaX + "\ndy= " + deltaY + "\ndz= " + deltaZ);
                // Do not send a raw teleport on top of the proper setback: it would overwrite
                // the confirmed pending setback with a position derived from the rejected move.
                if (player.getSetbackTeleports().executeViolationSetback() && groundCheck != null) {
                    groundCheck.flipPlayerGroundStatus = true;
                }
            }
        }
    }

    private void trackStateChanges() {
        player.clientEntities.tickSprintingAttribute();

        player.lastJumping = player.isJumping;
        player.isJumping = player.packetState.inputSnapshot.jump();

        this.oldFlying = player.isFlying;
        this.oldGliding = player.isGliding;
        this.oldSprinting = player.isSprinting;
        this.oldSneaking = player.isSneaking;

        if (player.inVehicle()) {
            player.isFlying = false;
            player.isGliding = false;
            player.isSprinting &= this.riding instanceof TrackedEntityCamel;
            player.isSneaking = false;

            if (this.riding.type != EntityTypes.PIG && this.riding.type != EntityTypes.STRIDER) {
                player.isClimbing = false;
            }
        }

        // 速度属性不再每 tick 被强制重置，属性更新和客户端自行冲刺的先后歧义由 ClientEntities 跟踪
        if (!player.inVehicle()) {
            player.speed = player.clientEntities.getPlayerSpeed(player.clientEntities.hasSprintingAttributeEnabled);
        }
    }

    private void handleRiptide() {
        this.clientClaimsRiptide = player.packetState.tryingToRiptide;
        if (player.packetState.tryingToRiptide) {
            long currentTime = System.currentTimeMillis();
            boolean isInWater = player.isInWaterOrRain();

            if (currentTime - player.packetState.lastRiptide < 450 || !isInWater) {
                player.packetState.tryingToRiptide = false;
            }

            player.packetState.lastRiptide = currentTime;
        }
    }

    private void scanBlockMaterialsAndUncertainty() {
        CuboidShape steppingOnBB = GetBoundingBox.getCollisionBoxForPlayer(player, player.x, player.y, player.z).copy().expand(player.getMovementThreshold()).offset(0, -1, 0);
        CuboidShape fixedSteppingOnBB = GetBoundingBox.getCollisionBoxForPlayer(player, player.x, player.y, player.z).copy().expand(player.getMovementThreshold() + 0.15).offset(0, -1, 0);
        Collisions.hasMaterial(player, fixedSteppingOnBB, (pair) -> {
            WrappedBlockState data = pair.first();
            if (data.getType() == StateTypes.SLIME_BLOCK && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)) {
                player.uncertaintyWindow.isSteppingOnSlime = true;
                player.uncertaintyWindow.isSteppingOnBouncyBlock = true;
            }
            if (data.getType() == StateTypes.HONEY_BLOCK) {
                if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_14)
                        && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)) {
                    player.uncertaintyWindow.isSteppingOnBouncyBlock = true;
                }
                player.uncertaintyWindow.isSteppingOnHoney = true;
            }
            return false;
        });

        Collisions.hasMaterial(player, steppingOnBB, (pair) -> {
            WrappedBlockState data = pair.first();
            if (BlockTags.BEDS.contains(data.getType()) && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_12)) {
                player.uncertaintyWindow.isSteppingOnBouncyBlock = true;
            }
            if (BlockTags.ICE.contains(data.getType())) {
                player.uncertaintyWindow.isSteppingOnIce = true;
            }
            if (data.getType() == StateTypes.BUBBLE_COLUMN && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)) {
                player.uncertaintyWindow.isSteppingNearBubbleColumn = true;
            }
            if (data.getType() == StateTypes.SCAFFOLDING) {
                player.uncertaintyWindow.isSteppingNearScaffolding = true;
            }
            return false;
        });

        player.uncertaintyWindow.thisTickSlimeBlockUncertainty = player.uncertaintyWindow.nextTickSlimeBlockUncertainty;
        player.uncertaintyWindow.nextTickSlimeBlockUncertainty = 0;

        CuboidShape expandedBB = GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.lastX, player.lastY, player.lastZ, 0.001f, 0.001f);

        if (player.actualMovement.lengthSquared() < 2500)
            expandedBB.expandToAbsoluteCoordinates(player.x, player.y, player.z);

        expandedBB.expand(Pose.STANDING.width / 2, 0, Pose.STANDING.width / 2);
        expandedBB.expandMax(0, Pose.STANDING.height, 0);

        boolean isGlitchy = player.uncertaintyWindow.isNearGlitchyBlock;

        player.uncertaintyWindow.isNearGlitchyBlock = player.getClientVersion().isOlderThan(ClientVersion.V_1_9)
                && Collisions.hasMaterial(player, expandedBB.copy().expand(0.2),
                checkData -> BlockTags.ANVIL.contains(checkData.first().getType())
                        || checkData.first().getType() == StateTypes.CHEST || checkData.first().getType() == StateTypes.TRAPPED_CHEST);

        player.uncertaintyWindow.isOrWasNearGlitchyBlock = isGlitchy || player.uncertaintyWindow.isNearGlitchyBlock;
        player.uncertaintyWindow.checkForHardCollision();

        if (player.isFlying != player.wasFlying)
            player.uncertaintyWindow.lastFlyingStatusChange.reset();

        if (!player.inVehicle() && (Math.abs(player.x) == 2.9999999E7D || Math.abs(player.z) == 2.9999999E7D)) {
            player.uncertaintyWindow.lastThirtyMillionHardBorder.reset();
        }

        if (player.isFlying && player.getClientVersion().isOlderThan(ClientVersion.V_1_13) && player.clientWorld.containsLiquid(player.boundingBox)) {
            player.uncertaintyWindow.lastUnderwaterFlyingHack.reset();
        }

        boolean couldBeStuckSpeed = Collisions.checkStuckSpeed(player, player.getMovementThreshold());
        boolean couldLeaveStuckSpeed = player.isPointThree() && Collisions.checkStuckSpeed(player, -player.getMovementThreshold());
        player.uncertaintyWindow.claimingLeftStuckSpeed = !player.inVehicle() && player.stuckSpeedMultiplier.getX() < 1 && !couldLeaveStuckSpeed;

        if (couldBeStuckSpeed) {
            player.uncertaintyWindow.lastStuckSpeedMultiplier.reset();
        }
    }

    private void runPredictionEngine() {
        player.startTickClientVel = player.clientVelocity;

        this.wasChecked = false;

        if (player.clientEntities.self.isDead || (this.riding != null && this.riding.isDead)) {
            player.predictedVelocity = new MovementFrame(new Vec3d(), MovementFrame.FrameKind.Dead);
            player.clientVelocity = new Vec3d();

        } else if (player.bypass || (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_8) && player.gamemode == GameMode.SPECTATOR) || player.isFlying) {
            player.predictedVelocity = new MovementFrame(player.actualMovement, MovementFrame.FrameKind.Spectator);
            player.clientVelocity = player.actualMovement.clone();
            player.gravity = 0;
            player.friction = 0.91f;
            PredictionEngineNormal.staticVectorEndOfTick(player, player.clientVelocity);
            // 飞行分支不经过常规移动碰撞，落地前需要同步姿势和碰撞箱
            if (this.riding == null) {
                PlayerBaseTick.updatePlayerPose(player);
            }
        } else if (this.riding == null) {
            this.wasChecked = true;

            player.depthStriderLevel = (float) player.clientEntities.self.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY);
            player.sneakingSpeedMultiplier = (float) player.clientEntities.self.getAttributeValue(Attributes.SNEAKING_SPEED);

            player.verticalCollision = false;

            if (player.lastOnGround && player.packetState.tryingToRiptide && !player.inVehicle()) {
                Vec3d pushingMovement = Collisions.collide(player, 0, 1.1999999F, 0);
                player.verticalCollision = pushingMovement.getY() != 1.1999999F;
                double currentY = player.clientVelocity.getY();

                if (likelyGroundRiptide(pushingMovement)) {
                    player.uncertaintyWindow.thisTickSlimeBlockUncertainty = Math.abs(Riptide.getRiptideVelocity(player).getY()) + (currentY > 0 ? currentY : 0);
                    player.uncertaintyWindow.nextTickSlimeBlockUncertainty = Math.abs(Riptide.getRiptideVelocity(player).getY()) + (currentY > 0 ? currentY : 0);

                    player.lastOnGround = false;
                    player.lastY += pushingMovement.getY();
                    PlayerBaseTick.updatePlayerPose(player);
                    player.boundingBox = GetBoundingBox.getPlayerBoundingBox(player, player.lastX, player.lastY, player.lastZ);
                    player.actualMovement = new Vec3d(player.x - player.lastX, player.y - player.lastY, player.z - player.lastZ);

                    player.couldSkipTick = true;

                    Collisions.handleInsideBlocks(player);
                }
            }

            PlayerBaseTick.doBaseTick(player);
            new MovementTickerPlayer(player).livingEntityAIStep();
            PlayerBaseTick.updatePowderSnow(player);
            PlayerBaseTick.updatePlayerPose(player);
        } else if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9) && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
            this.wasChecked = true;

            if (this.riding.isBoat) {
                PlayerBaseTick.doBaseTick(player);
                new PredictionEngineBoat(player).guessBestMovement(0.1f, player);
            } else if (this.riding instanceof TrackedEntityCamel) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerCamel(player).livingEntityAIStep();
            } else if (this.riding instanceof TrackedEntityHappyGhast) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerHappyGhast(player).livingEntityAIStep();
            } else if (this.riding instanceof TrackedEntityHorse) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerHorse(player).livingEntityAIStep();
            } else if (this.riding.type == EntityTypes.PIG) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerPig(player).livingEntityAIStep();
            } else if (this.riding.type == EntityTypes.STRIDER) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerStrider(player).livingEntityAIStep();
                MovementTickerStrider.floatStrider(player);
                Collisions.handleInsideBlocks(player);
            } else if (player.wasTouchingWater) {
                PlayerBaseTick.doBaseTick(player);
                new MovementTickerNautilus(player).livingEntityAIStep();
            } else {
                this.wasChecked = false;
            }
        }
    }

    private void handleOffsetAndSetbackValidation(PositionUpdate update) {
        this.offset = player.predictedVelocity.vector.distance(player.actualMovement);
        this.offset = player.uncertaintyWindow.reduceOffset(this.offset);

        if (player.packetState.tryingToRiptide != this.clientClaimsRiptide && !player.isSwimming && !player.isGliding && PluginLoader.INSTANCE.getPluginSettings().isMitigateTridentRiptiding()) {
            player.getSetbackTeleports().executeForceResync();
            Logs.sync("&b" + player.getName() + "&7 ForceResync for use riptide into invalid ground");
        }

        if (player.getSetbackTeleports().getRequiredSetBack() != null && player.getSetbackTeleports().getRequiredSetBack().getTicksComplete() == 1) {
            Vec3d setbackVel = player.getSetbackTeleports().getRequiredSetBack().getVelocity();

            if (player.predictedVelocity.isJump()
                    && !player.wasTouchingLava && !player.wasTouchingWater
                    && ((setbackVel != null && setbackVel.getY() >= 0) || !Collisions.slowCouldPointThreeHitGround(player, player.lastX, player.lastY, player.lastZ))) {
                if (PluginLoader.INSTANCE.getPluginSettings().isMitigateVelocityJump()) {
                    player.getSetbackTeleports().executeForceResync();
                    Logs.sync("&b" + player.getName() + "&7 ForceResync for invalid jump velocity motion");
                }
            }
            if (PluginLoader.INSTANCE.getPluginSettings().isMitigateVelocityInvalid()) {
                boolean exempt = player.getExemptions().isExempt(ExemptType.WEAPON_SHOOT);
                boolean lavaBugFix = player.wasTouchingLava && player.predictedVelocity.isJump() &&
                        player.predictedVelocity.vector.getY() < 0.06 && player.predictedVelocity.vector.getY() > -0.02;

                if (!player.predictedVelocity.isKnockback() && !exempt && !lavaBugFix && player.getSetbackTeleports().getRequiredSetBack().getVelocity() != null) {
                    player.getSetbackTeleports().executeForceResync();
                    Logs.sync("&b" + player.getName() + "&7 ForceResync for invalid velocity motion");
                }
            }
        }

        if (player.getSetbackTeleports().blockOffsets) this.offset = 0;

        // When this tick's knockback is a rebound the plugin issued itself, the client may already
        // have moved at its original velocity before receiving it. The 0.03 uncertainty must not be
        // kept here, or 1.9-1.21.1 falsely fires Post on the tick before the rebound lands.
        final boolean hiddenBeforeKnockback = this.wasChecked && player.couldSkipTick
                && player.predictedVelocity.isKnockback() && !player.predictedVelocity.isSetbackKb(player);

        if (player.skippedTickInActualMovement || !this.wasChecked || hiddenBeforeKnockback)
            player.uncertaintyWindow.lastPointThree.reset();

        player.checkIndex.onPredictionFinish(new PredictionComplete(this.offset, update, this.wasChecked));

        player.wasLastPredictionCompleteChecked = this.wasChecked;

        if (player.bukkitPlayer != null && player.isGliding && player.predictedVelocity.isJump() && player.isSprinting
                && PluginLoader.INSTANCE.getPluginSettings().isMitigateElytraSprint()) {
            SetbackTeleports.SetbackPosWithVector lastKnownGoodPosition = player.getSetbackTeleports().lastKnownGoodPosition;
            lastKnownGoodPosition.setVector(lastKnownGoodPosition.getVector().multiply(new Vec3d(0.6 * 0.91, 1, 0.6 * 0.91)));
            player.getSetbackTeleports().executeNonSimulatingSetback();
            Logs.sync("&b" + player.getName() + "&7 ForceResync for invalid eltra motion");
        }
    }

    private void handlePostPredictionCleanup() {
        if (!this.wasChecked) {
            player.checkIndex.getExplosion().forceExempt();
            player.checkIndex.getKnockback().forceExempt();
        }

        player.lastOnGround = player.onGround;
        player.lastSprinting = player.isSprinting;
        player.lastSprintingForSpeed = player.isSprinting;
        player.wasFlying = player.isFlying;
        player.wasGliding = player.isGliding;
        player.wasSwimming = player.isSwimming;
        player.wasSneaking = player.isSneaking;
        player.packetState.tryingToRiptide = false;

        if (player.inVehicle()) {
            player.isFlying = this.oldFlying;
            player.isGliding = this.oldGliding;
            player.isSprinting = this.oldSprinting;
            player.isSneaking = this.oldSneaking;
        }
    }

    private void handleEndOfTickUpdates() {
        player.riptideSpinAttackTicks--;
        if (player.predictedVelocity.isTrident())
            player.riptideSpinAttackTicks = 20;

        player.uncertaintyWindow.lastMovementWasZeroPointZeroThree = !player.inVehicle() && player.skippedTickInActualMovement;
        player.uncertaintyWindow.lastMovementWasUnknown003VectorReset = !player.inVehicle() && player.couldSkipTick && player.predictedVelocity.isKnockback();
        player.couldSkipTick = false;

        player.uncertaintyWindow.wasZeroPointThreeVertically = !player.inVehicle() &&
                ((player.uncertaintyWindow.lastMovementWasZeroPointZeroThree && player.pointThreeEstimator.controlsVerticalMovement())
                        || !player.pointThreeEstimator.canPredictNextVerticalMovement() || !player.pointThreeEstimator.isWasAlwaysCertain());

        player.uncertaintyWindow.lastPacketWasGroundPacket = player.uncertaintyWindow.onGroundUncertain;
        player.uncertaintyWindow.onGroundUncertain = false;

        player.vehicleFrame.vehicleForward = (float) Math.min(0.98, Math.max(-0.98, player.vehicleFrame.nextVehicleForward));
        player.vehicleFrame.vehicleHorizontal = (float) Math.min(0.98, Math.max(-0.98, player.vehicleFrame.nextVehicleHorizontal));
        if (player.onGround) {
            player.vehicleFrame.horseJump = player.vehicleFrame.nextHorseJump;
            player.vehicleFrame.nextHorseJump = 0;
        }

        player.vehicleFrame.camelDashCooldown = Math.max(0, player.vehicleFrame.camelDashCooldown - 1);

        player.minAttackSlow = 0;
        player.maxAttackSlow = 0;

        player.likelyKB = null;
        player.firstBreadKB = null;
        player.firstBreadExplosion = null;
        player.likelyExplosions = null;

        player.trig.setOffset(this.offset);
        player.pointThreeEstimator.endOfTickTick();
    }

    private boolean likelyGroundRiptide(Vec3d pushingMovement) {
        double riptideYResult = Riptide.getRiptideVelocity(player).getY();

        double riptideDiffToBase = Math.abs(player.actualMovement.getY() - riptideYResult);
        double riptideDiffToGround = Math.abs(player.actualMovement.getY() - riptideYResult - pushingMovement.getY());

        return riptideDiffToGround < riptideDiffToBase;
    }
}
