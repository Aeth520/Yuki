package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityStrider;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.PlayerBaseTick;
import cn.aeth520.yuki.motion.engine.PredictionEngine;
import cn.aeth520.yuki.motion.engine.PredictionEngineElytra;
import cn.aeth520.yuki.protocol.nms.*;
import cn.aeth520.yuki.util.team.EntityPredicates;
import cn.aeth520.yuki.util.team.EntityTeam;
import cn.aeth520.yuki.util.team.TeamRegistry;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.viaversion.viaversion.api.Via;

public class MovementTicker {
    public final PlayerSession player;

    public MovementTicker(PlayerSession player) {
        this.player = player;
    }

    public static void handleEntityCollisions(PlayerSession player) {
        final boolean serverSupported = Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9);
        boolean hasEntityPushing = !(player.getClientVersion().isOlderThan(ClientVersion.V_1_9)

                || (!serverSupported
                && (!HookInit.getViaPluginHook().isEnabled() || Via.getConfig().isPreventCollision())));

        int possibleCollidingEntities = 0;
        int possibleRiptideEntities = 0;

        if (!player.inVehicle() && player.gamemode != GameMode.SPECTATOR) {
            CuboidShape playerBox = GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.lastX, player.lastY, player.lastZ, 0.6f, 1.8f);
            playerBox.encompass(GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.x, player.y, player.z, 0.6f, 1.8f).expand(player.getMovementThreshold()));
            playerBox.expand(0.2);

            final TeamRegistry teamRegistry = player.checkIndex.getPacketCheck(TeamRegistry.class);
            final EntityTeam playerTeam = teamRegistry != null ? teamRegistry.getPlayerTeam() : null;
            for (TrackedEntity entity : player.clientEntities.entityMap.values()) {
                CuboidShape entityBox = entity.getPossibleCollisionBoxes();
                if (!playerBox.isCollided(entityBox)) continue;

                possibleRiptideEntities++;

                if (!hasEntityPushing || !entity.isPushable())
                    continue;

                if (serverSupported) {
                    final EntityTeam entityTeam = teamRegistry != null ? teamRegistry.getEntityTeam(entity) : null;
                    if (!EntityPredicates.canBePushedBy(entityTeam, playerTeam)) continue;
                }

                possibleCollidingEntities++;
            }
        }

        if (player.isGliding && possibleCollidingEntities > 0) {

            player.uncertaintyWindow.yNegativeUncertainty -= 0.05;
            player.uncertaintyWindow.yPositiveUncertainty += 0.05;
        }

        player.uncertaintyWindow.riptideEntities.add(possibleRiptideEntities);
        player.uncertaintyWindow.collidingEntities.add(possibleCollidingEntities);
    }

    private boolean isHorizontalCollisionSoft(Vec3d collide) {
        double horizontalLengthSquared = collide.getX() * collide.getX() + collide.getZ() * collide.getZ();
        if (horizontalLengthSquared < 1E-5F) return false;

        float xxa = (float) player.predictedVelocity.input.getX();
        float zza = (float) player.predictedVelocity.input.getZ();

        float yawInRadians = player.yaw * (float) (Math.PI / 180.0);
        double sin = player.trig.sin(yawInRadians);
        double cos = player.trig.cos(yawInRadians);
        double g = xxa * cos - zza * sin;
        double h = zza * cos + xxa * sin;
        double i = g * g + h * h;
        return i >= 1E-5F && Math.acos((g * collide.getX() + h * collide.getZ()) / Math.sqrt(i * horizontalLengthSquared)) < 0.13962634F;
    }

    public void move(Vec3d inputVel, Vec3d collide) {
        if (player.stuckSpeedMultiplier.getX() < 0.99) {
            player.clientVelocity = new Vec3d();
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_18_2)) {
            boolean xAxis = !Maths.equal(inputVel.getX(), collide.getX());
            boolean zAxis = !Maths.equal(inputVel.getZ(), collide.getZ());

            if (xAxis) {
                player.clientVelocity.setX(0);
            }

            if (zAxis) {
                player.clientVelocity.setZ(0);
            }

            player.horizontalCollision = xAxis || zAxis;
            player.softHorizontalCollision = player.horizontalCollision && isHorizontalCollisionSoft(collide);
        } else {
            if (inputVel.getX() != collide.getX()) {
                player.clientVelocity.setX(0);
            }

            if (inputVel.getZ() != collide.getZ()) {
                player.clientVelocity.setZ(0);
            }

            player.horizontalCollision = inputVel.getX() != collide.getX() || inputVel.getZ() != collide.getZ();
        }

        player.verticalCollision = inputVel.getY() != collide.getY();

        boolean calculatedOnGround = (player.verticalCollision && inputVel.getY() < 0.0D);

        if (inputVel.getY() == -CuboidShape.COLLISION_EPSILON && collide.getY() > -CuboidShape.COLLISION_EPSILON && collide.getY() <= 0 && !player.inVehicle())
            calculatedOnGround = player.onGround;
        player.clientClaimsLastOnGround = player.onGround;

        if (player.inVehicle() && player.clientControlledVerticalCollision && player.uncertaintyWindow.isStepMovement &&
                (inputVel.getY() <= 0 || player.predictedVelocity.isSwimHop())) {
            calculatedOnGround = true;
        }

        if (player.inVehicle() || !player.exemptOnGround()) {
            player.onGround = calculatedOnGround;
        }

        player.boundingBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.x, player.y, player.z);

        final TrackedEntity riding = player.clientEntities.self.getRiding();

        if (player.getClientVersion() != ClientVersion.V_1_21_4 && (!player.wasTouchingWater && (riding == null || (!riding.isBoat && !riding.isHappyGhast)))) {
            PlayerBaseTick.updateInWaterStateAndDoWaterCurrentPushing(player);
        }

        if (!player.onGround && collide.getY() < 0) {
            player.vehicleFrame.lastYd = collide.getY();
        }
        Collisions.updateFallDistance(player, collide.getY());

        if (riding instanceof TrackedEntityStrider) {
            Collisions.handleInsideBlocks(player);
        }

        player.supportBlock = MainSupportingBlockPosFinder.findMainSupportingBlockPos(player, player.supportBlock, new Vector3d(collide.getX(), collide.getY(), collide.getZ()), player.boundingBox, player.onGround);
        StateType onBlock = BlockProperties.getOnPos(player, player.supportBlock, new Vector3d(player.x, player.y, player.z));

        if (inputVel.getY() != collide.getY()) {

            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8)
                    && (onBlock == StateTypes.SLIME_BLOCK || (onBlock == StateTypes.HONEY_BLOCK && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_14_4)))) {
                if (player.isSneaking) {
                    player.clientVelocity.setY(0);
                } else {
                    if (player.clientVelocity.getY() < 0.0) {
                        player.clientVelocity.setY(-player.clientVelocity.getY() *
                                (riding != null && !riding.isLivingEntity ? 0.8 : 1.0));
                    }
                }
            } else if (BlockTags.BEDS.contains(onBlock) && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_12)) {
                if (player.clientVelocity.getY() < 0.0) {
                    player.clientVelocity.setY(-player.clientVelocity.getY() * 0.6600000262260437 *
                            (riding != null && !riding.isLivingEntity ? 0.8 : 1.0));
                }
            } else {
                player.clientVelocity.setY(0);
            }
        }

        collide = PredictionEngine.clampMovementToHardBorder(collide);

        if (collide.lengthSquared() <= 1e-7

                && (player.getClientVersion().isOlderThan(ClientVersion.V_1_21_2) || inputVel.lengthSquared() - collide.lengthSquared() >= 1e-7)) {
            collide = new Vec3d();
        } else if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)) {
            Vector3d from = new Vector3d(player.lastX, player.lastY, player.lastZ);
            Vector3d to = new Vector3d(player.x, player.y, player.z);

            player.addMovementThisTick(new PlayerSession.Movement(from, to, true));
        }

        player.predictedVelocity = new MovementFrame(collide.clone(), player.predictedVelocity.lastVector, player.predictedVelocity.frameKind);

        float f = BlockProperties.getBlockSpeedFactor(player, player.supportBlock, new Vector3d(player.x, player.y, player.z));
        player.clientVelocity.multiply(new Vec3d(f, 1, f));

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_2)) {
            return;
        }

        if (player.stuckSpeedMultiplier.getX() < 0.99) {
            player.uncertaintyWindow.lastStuckSpeedMultiplier.reset();
        }

        player.stuckSpeedMultiplier = new Vec3d(1, 1, 1);

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_16))
            player.wasTouchingLava = false;

        Collisions.handleInsideBlocks(player);

        if (player.stuckSpeedMultiplier.getX() < 0.9) {
            player.fallDistance = 0;
        }

        if (player.isFlying) {
            player.stuckSpeedMultiplier = new Vec3d(1, 1, 1);
        }
    }

    public void livingEntityAIStep() {
        handleEntityCollisions(player);

        CuboidShape oldBB = player.boundingBox.copy();

        if (!player.inVehicle()) {
            playerEntityTravel();
        } else {
            livingEntityTravel();
        }

        player.uncertaintyWindow.xNegativeUncertainty = 0;
        player.uncertaintyWindow.xPositiveUncertainty = 0;
        player.uncertaintyWindow.yNegativeUncertainty = 0;
        player.uncertaintyWindow.yPositiveUncertainty = 0;
        player.uncertaintyWindow.zNegativeUncertainty = 0;
        player.uncertaintyWindow.zPositiveUncertainty = 0;

        if (player.uncertaintyWindow.lastTeleportTicks.hasOccurredSince(0)) {
            player.uncertaintyWindow.yNegativeUncertainty -= 0.02;
        }

        if (player.isFlying) {
            CuboidShape playerBox = GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ);
            if (!Collisions.isEmpty(player, playerBox.copy().offset(0, 0.1, 0))) {
                player.uncertaintyWindow.yPositiveUncertainty = player.flySpeed * 5;
            }

            if (!Collisions.isEmpty(player, playerBox.copy().offset(0, -0.1, 0))) {
                player.uncertaintyWindow.yNegativeUncertainty = player.flySpeed * -5;
            }
        }

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14) || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_18_2))
            return;

        oldBB.expand(-CuboidShape.COLLISION_EPSILON);

        double posX = Math.max(0, player.predictedVelocity.vector.getX()) + CuboidShape.COLLISION_EPSILON;
        double negX = Math.min(0, player.predictedVelocity.vector.getX()) - CuboidShape.COLLISION_EPSILON;
        double posZ = Math.max(0, player.predictedVelocity.vector.getZ()) + CuboidShape.COLLISION_EPSILON;
        double negZ = Math.min(0, player.predictedVelocity.vector.getZ()) - CuboidShape.COLLISION_EPSILON;

        boolean xAxisCollision = !Collisions.isEmpty(player, oldBB.expandMin(negX, 0, 0).expandMax(posX, 0, 0));
        boolean zAxisCollision = !Collisions.isEmpty(player, oldBB.expandMin(0, 0, negZ).expandMax(0, 0, posZ));

        zAxisCollision = zAxisCollision || player.actualMovement.getZ() == 0;

        if (zAxisCollision && xAxisCollision) {
            double playerSpeed = player.speed;

            if (player.wasTouchingWater) {
                float swimSpeed = 0.02F;
                if (player.depthStriderLevel > 0.0F) {
                    swimSpeed += (player.speed - swimSpeed) * player.depthStriderLevel / 3.0F;
                }
                playerSpeed = swimSpeed;
            } else if (player.wasTouchingLava) {
                playerSpeed = 0.02F;
            } else if (player.isGliding) {
                playerSpeed = 0.4;

                player.uncertaintyWindow.yNegativeUncertainty -= 0.05;
                player.uncertaintyWindow.yPositiveUncertainty += 0.05;
            }

            player.uncertaintyWindow.xNegativeUncertainty -= playerSpeed * 3;
            player.uncertaintyWindow.xPositiveUncertainty += playerSpeed * 3;
        }
    }

    public void playerEntityTravel() {
        if (player.isFlying && !player.inVehicle()) {
            double oldY = player.clientVelocity.getY();
            double oldYJumping = oldY + player.flySpeed * 3;
            livingEntityTravel();

            if (player.predictedVelocity.isKnockback() || player.predictedVelocity.isTrident()
                    || player.uncertaintyWindow.yPositiveUncertainty != 0 || player.uncertaintyWindow.yNegativeUncertainty != 0 || player.isGliding) {
                player.clientVelocity.setY(player.actualMovement.getY() * 0.6);
            } else if (Math.abs(oldY - player.actualMovement.getY()) < (oldYJumping - player.actualMovement.getY())) {
                player.clientVelocity.setY(oldY * 0.6);
            } else {
                player.clientVelocity.setY(oldYJumping * 0.6);
            }

        } else {
            livingEntityTravel();
        }
    }

    public void doWaterMove(float swimSpeed, boolean isFalling, float swimFriction) {
    }

    public void doLavaMove() {
    }

    public void doNormalMove(float blockFriction) {
    }

    public void livingEntityTravel() {
        double playerGravity = !player.inVehicle()
                ? player.clientEntities.self.getAttributeValue(Attributes.GRAVITY)
                : player.clientEntities.self.getRiding().getAttributeValue(Attributes.GRAVITY);

        boolean isFalling = player.actualMovement.getY() <= 0.0;
        if (isFalling && player.clientEntities.getSlowFallingAmplifier().isPresent()) {
            playerGravity = player.getClientVersion().isOlderThan(ClientVersion.V_1_20_5) ? 0.01 : Math.min(playerGravity, 0.01);

            player.fallDistance = 0;
        }

        player.gravity = playerGravity;

        float swimFriction;

        double lavaLevel = 0;
        if (canStandOnLava())
            lavaLevel = player.clientWorld.getLavaFluidLevelAt(Maths.floor(player.lastX), Maths.floor(player.lastY), Maths.floor(player.lastZ));

        if (player.wasTouchingWater && !player.isFlying) {

            boolean isSkeletonHorse = player.inVehicle() && player.clientEntities.self.getRiding().type == EntityTypes.SKELETON_HORSE && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13);
            swimFriction = player.isSprinting && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) ? 0.9F : (isSkeletonHorse ? 0.96F : 0.8F);
            float swimSpeed = 0.02F;

            if (player.getClientVersion().isOlderThan(ClientVersion.V_1_21) && player.depthStriderLevel > 3.0F) {
                player.depthStriderLevel = 3.0F;
            }

            if (!player.lastOnGround) {
                player.depthStriderLevel *= 0.5F;
            }

            if (player.depthStriderLevel > 0.0F) {
                final float divisor = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21) ? 1.0F : 3.0F;
                swimFriction += (0.54600006F - swimFriction) * player.depthStriderLevel / divisor;
                swimSpeed += (float) ((player.speed - swimSpeed) * player.depthStriderLevel / divisor);
            }

            if (player.clientEntities.getPotionLevelForPlayer(PotionTypes.DOLPHINS_GRACE).isPresent()) {
                swimFriction = 0.96F;
            }

            player.friction = swimFriction;
            doWaterMove(swimSpeed, isFalling, swimFriction);
            isFalling = player.preMoveY <= 0;
            playerGravity = BlockProperties.getEffectiveGravity(player, player.preMoveY);

            player.isClimbing = Collisions.onClimbable(player, player.x, player.y, player.z);

            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) && player.isClimbing) {
                player.lastWasClimbing = FluidFallingAdjustedMovement.getFluidFallingAdjustedMovement(player, playerGravity, isFalling, player.clientVelocity.clone().setY(0.2D * 0.8F)).getY();
            }

        } else {
            if (player.wasTouchingLava && !player.isFlying && !(lavaLevel > 0 && canStandOnLava())) {
                player.friction = 0.5F;

                doLavaMove();
                isFalling = player.preMoveY <= 0;
                playerGravity = BlockProperties.getEffectiveGravity(player, player.preMoveY);

                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16) && player.slightlyTouchingLava) {
                    player.clientVelocity = player.clientVelocity.multiply(new Vec3d(0.5D, 0.800000011920929D, 0.5D));
                    player.clientVelocity = FluidFallingAdjustedMovement.getFluidFallingAdjustedMovement(player, playerGravity, isFalling, player.clientVelocity);
                } else {
                    player.clientVelocity.multiply(0.5D);
                }

                if (player.hasGravity)
                    player.clientVelocity.add(new Vec3d(0.0D, -playerGravity / 4.0D, 0.0D));

            } else if (player.isGliding) {
                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5) && Collisions.onClimbable(player, player.lastX, player.lastY, player.lastZ)) {
                    float blockFriction = BlockProperties.getFriction(player, player.supportBlock, new Vector3d(player.lastX, player.lastY, player.lastZ));
                    player.friction = player.lastOnGround ? blockFriction * 0.91f : 0.91f;

                    doNormalMove(blockFriction);

                    player.isGliding = false;
                    player.pointThreeEstimator.updatePlayerGliding();
                } else {
                    player.friction = 0.99F;

                    if (player.clientVelocity.getY() > -0.5) {
                        player.fallDistance = 1;
                    }

                    new PredictionEngineElytra().guessBestMovement(0, player);
                }
            } else {
                float blockFriction = BlockProperties.getFriction(player, player.supportBlock, new Vector3d(player.lastX, player.lastY, player.lastZ));
                player.friction = player.lastOnGround ? blockFriction * 0.91f : 0.91f;

                doNormalMove(blockFriction);
            }
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_2)) {
            if (player.stuckSpeedMultiplier.getX() < 0.99) {
                player.uncertaintyWindow.lastStuckSpeedMultiplier.reset();
            }

            player.stuckSpeedMultiplier = new Vec3d(1, 1, 1);
            player.finalMovementsThisTick.clear();

            Vector3d from = new Vector3d(player.lastX, player.lastY, player.lastZ);
            Vector3d to = new Vector3d(player.x, player.y, player.z);

            ClientVersion clientVersion = player.getClientVersion();
            if (clientVersion.isOlderThan(ClientVersion.V_1_21_5)) {
                player.finalMovementsThisTick.add(new PlayerSession.Movement(from, to, false));
            } else if (clientVersion.isNewerThanOrEquals(ClientVersion.V_1_21_5)) {
                player.finalMovementsThisTick.addAll(player.movementThisTick);
                player.movementThisTick.clear();

                if (player.finalMovementsThisTick.isEmpty()) {
                    player.finalMovementsThisTick.add(new PlayerSession.Movement(from, to, false));
                } else if (player.finalMovementsThisTick.get(player.finalMovementsThisTick.size() - 1).to().distanceSquared(to) > 9.9999994E-11F) {
                    player.finalMovementsThisTick.add(new PlayerSession.Movement(player.finalMovementsThisTick.get(player.finalMovementsThisTick.size() - 1).to(), to, false));
                }
            }

            Collisions.applyEffectsFromBlocks(player);

            if (player.stuckSpeedMultiplier.getX() < 0.9) {
                player.fallDistance = 0;
            }

            if (player.isFlying) {
                player.stuckSpeedMultiplier = new Vec3d(1, 1, 1);
            }
        }
    }

    public boolean canStandOnLava() {
        return false;
    }
}
