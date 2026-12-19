package cn.aeth520.yuki.check.combat.velocity;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.math.OptifineFastMath;
import cn.aeth520.yuki.math.VanillaMath;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;

/**
 * Horizontal knockback that ignores the server velocity.
 */
@CheckData(
        name = "VelocityHorizontal",
        configName = "VelocityHorizontal",
        description = "Horizontal knockback that ignores the server velocity",
        decay = 0.85,
        experimental = true
)
public class VelocityHorizontal extends Check implements PostPredictionCheck {
    public static final List<float[]> KEY_COMBOS = Collections.synchronizedList(
            Arrays.asList(
                    new float[]{1.0F, -1.0F},
                    new float[]{1.0F, 0.0F},
                    new float[]{1.0F, 1.0F},
                    new float[]{0.0F, -1.0F},
                    new float[]{0.0F, 0.0F},
                    new float[]{0.0F, 1.0F},
                    new float[]{-1.0F, -1.0F},
                    new float[]{-1.0F, 0.0F},
                    new float[]{-1.0F, 1.0F}
            )
    );
    private static final boolean[] BOOL_OPTIONS = {true, false};
    private boolean attack;
    private double kbZ = 0;
    private double kbX = 0;
    private int ticks;

    private boolean allowJumpReset;
    private double minVelocity;

    public VelocityHorizontal(@NotNull PlayerData player) {
        super(player);
    }

    public static float sin(float a, boolean f) {
        if (f) {
            return OptifineFastMath.sin(a);
        }
        return VanillaMath.sin(a);
    }

    public static float cos(float a, boolean f) {
        if (f) {
            return OptifineFastMath.cos(a);
        }
        return VanillaMath.cos(a);
    }

    public float getAttributeSpeed(PlayerData data) {
        double attributeSpeed = data.getCompensatedEntities().getSelf().getAttributeValue(Attributes.MOVEMENT_SPEED);
        OptionalInt speed = data.getCompensatedEntities().getPotionLevelForPlayer(PotionTypes.SPEED);
        if (speed.isPresent()) {
            attributeSpeed *= 1.0f + 0.2f * (speed.getAsInt() + 1);
        }

        OptionalInt slowness = data.getCompensatedEntities().getPotionLevelForPlayer(PotionTypes.SLOWNESS);
        if (slowness.isPresent()) {
            attributeSpeed *= 1.0f - 0.15f * (slowness.getAsInt() + 1);
        }
        return (float) attributeSpeed;
    }

    private void resetState() {
        kbX = 0.0;
        kbZ = 0.0;
        ticks = 0;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (player.getTarget() != null && !player.getTarget().isDead && player.getTarget().getType() == EntityTypes.PLAYER) {
                    attack = true;
                }
            }
        }

        if (isFlying(event.getPacketType())) {
            player.velocitySinceTick++;
            if (player.velocitySinceTick == 1 && player.getLikelyKB() != null) {
                kbX = player.getLikelyKB().vector.getX();
                kbZ = player.getLikelyKB().vector.getZ();

            }
            if (isExempt(ExemptType.LIQUID,
                    ExemptType.WEB,
                    ExemptType.TELEPORT,
                    ExemptType.ELYTRA_FLYING,
                    ExemptType.VEHICLE,
                    ExemptType.VEHICLE_SWITCH,
                    ExemptType.FLYING) ||
                    player.getCompensatedEntities().hasPotionEffect(PotionTypes.LEVITATION)) {
                resetState();
            }
            if (!(kbX == 0 || kbZ == 0)) {
                double clientKB = player.getDeltaXZ();
                double deltaX = player.getDeltaX();
                double deltaZ = player.getDeltaZ();
                boolean ground = player.isLastOnGround();
                double X = kbX, Z = kbZ;
                double friction = player.getFriction();
                Double min = null;
                for (boolean sprint : BOOL_OPTIONS) {
                    for (boolean jump : BOOL_OPTIONS) {
                        for (boolean using : BOOL_OPTIONS) {
                            for (boolean sneaking : BOOL_OPTIONS) {
                                for (float[] sff : KEY_COMBOS) {
                                    float strafe = sff[0];
                                    float forward = sff[1];
                                    double predictedX = X;
                                    double predictedZ = Z;

                                    if (sprint && forward != 1.0F) {
                                        continue;
                                    }

                                    if (attack) {
                                        if (time() - player.lastAttack > 100L) continue;
                                        predictedX *= 0.6;
                                        predictedZ *= 0.6;
                                    }
                                    if (using) {
                                        strafe *= 0.2F;
                                        forward *= 0.2F;
                                    }
                                    if (sneaking) {
                                        strafe *= 0.3F;
                                        forward *= 0.3F;
                                    }

                                    if (jump && sprint && ground && allowJumpReset) {
                                        float radians = player.getYaw() * ((float) Math.PI / 180);
                                        predictedX -= sin(radians, false) * 0.2F;
                                        predictedZ += cos(radians, false) * 0.2F;
                                    }

                                    float speed = sprint ? (getAttributeSpeed(player) * 1.3f) : getAttributeSpeed(player);
                                    if (ground) {
                                        float groundFriction = (float) friction;
                                        speed *= 0.16277136f / (groundFriction * groundFriction * groundFriction);
                                    } else {
                                        speed = sprint ? 0.026f : 0.02f;
                                    }

                                    strafe *= 0.98f;
                                    forward *= 0.98f;
                                    double[] predicts = moveFlying(predictedX, predictedZ, strafe, forward, speed, player.getYaw(), !player.isVanillaMath());

                                    predictedX = predicts[0];
                                    predictedZ = predicts[1];

                                    double offsetX = deltaX - predictedX;
                                    double offsetZ = deltaZ - predictedZ;
                                    double offsetH = Math.hypot(offsetX, offsetZ);

                                    if (min == null || offsetH < min) {
                                        min = offsetH;
                                        kbX = predictedX;
                                        kbZ = predictedZ;
                                    }
                                }
                            }
                        }
                    }
                }

                double dKbX = deltaX / kbX;
                double dKbZ = deltaZ / kbZ;
                double kbH = Math.hypot(kbX, kbZ);
                double ptc = clientKB / kbH * 100;

                double diff = Math.abs(kbH - clientKB);
                boolean exempt = isExempt(ExemptType.TELEPORT) || player.horizontalCollision;

                boolean rev = dKbZ < -0.1 || dKbX < -0.1;

                double allowed = 0.002 + (player.getTotalMovePacketsSent() <= 2 ? 0.03 : 0);
                if (!exempt && ((ptc < minVelocity && diff > allowed) || (ptc >= 300)
                        || (rev && diff > allowed))) {
                    if (buffer++ > 8) {
                        if (reportAndSetback(String.format("ptc= %.5f\ndiff= %.5f\na= %s\nr= %s", ptc, diff, attack, rev))) {
                            resetState();
                            buffer *= 0.85;
                            if (attack) player.mitigateDamage();
                            if (ptc < 40) player.getSetbackTeleportUtil().executeViolationSetback();
                            if (ptc == 0) {
                                player.getSetbackTeleportUtil().executeForceResync();
                            }
                            return;
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }

                kbX *= ground ? friction : 0.91f;
                kbZ *= ground ? friction : 0.91f;

                if (kbX == 0 || kbZ == 0 || Math.abs(kbX) < 0.005 || Math.abs(kbZ) < 0.005 || ++ticks > 6) {
                    resetState();
                    return;
                }
                if (exempt) {
                    resetState();
                }
            }
            attack = false;
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_VELOCITY) {
            WrapperPlayServerEntityVelocity velocity = new WrapperPlayServerEntityVelocity(event);
            if (velocity.getEntityId() != player.getEntityID()) return;
            player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get(), () -> player.velocitySinceTick = 0);
        }

    }

    public double[] moveFlying(double motionX, double motionZ, float strafe, float forward, float friction,
                               float yaw, boolean fastMath) {
        float inputMagnitude = strafe * strafe + forward * forward;

        if (inputMagnitude >= 1.0E-4F) {
            inputMagnitude = MathUtil.sqrt(inputMagnitude);

            if (inputMagnitude < 1.0F) {
                inputMagnitude = 1.0F;
            }

            float scaling = friction / inputMagnitude;
            strafe = strafe * scaling;
            forward = forward * scaling;
            float sinYaw = sin(yaw * (float) Math.PI / 180.0F, fastMath);
            float cosYaw = cos(yaw * (float) Math.PI / 180.0F, fastMath);
            motionX += strafe * cosYaw - forward * sinYaw;
            motionZ += forward * cosYaw + strafe * sinYaw;
        }

        return new double[]{motionX, motionZ};
    }

    @Override
    public void reload() {
        super.reload();
        allowJumpReset = getConfig().getBooleanElse(getConfigName() + ".allowed-jump-reset", true);
        minVelocity = getConfig().getDoubleElse(getConfigName() + ".min-velocity", 90);
    }
}
