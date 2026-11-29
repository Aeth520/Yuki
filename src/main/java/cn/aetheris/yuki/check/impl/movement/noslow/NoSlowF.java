package cn.aetheris.yuki.check.impl.movement.noslow;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.check.util.exempts.types.ExemptType;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;

import java.util.Collections;
import java.util.OptionalInt;

@CheckData(name = "NoSlowF", type = CheckType.NOSLOW, configName = "NoSlowF", description = "Extra noslow exploit fixer", decay = 0.5)
public final class NoSlowF extends Check implements PostPredictionCheck {

    int velocityTick = 0;
    double desyncedTick = 0;
    int webTick;
    int startUsingTick = 0;
    double airTick = 0;
    int speedSpikeTick = 0;

    long lastFlag1;
    long lastFlag2;

    public NoSlowF(PlayerData player) {
        super(player);
    }

    public double tryPlayerMove(double strafe, double forward, double friction) {
        double f = strafe * strafe + forward * forward;
        if (f >= 1.0E-4F) {
            f = Math.sqrt(f);
            if (f < 1.0F) {
                f = 1.0F;
            }

            f = friction / f;
            strafe *= f;
            forward *= f;
            return Math.sqrt(strafe * strafe + forward * forward);
        }
        return 0;
    }

    private float applyPotionEffects(PlayerData profile) {
        float speedBoost = 1;

        OptionalInt speed = profile.getCompensatedEntities().getPotionLevelForPlayer(PotionTypes.SPEED);
        if (speed.isPresent()) {
            speedBoost *= 1.0f + 0.2f * (speed.getAsInt() + 1);
        }

        OptionalInt slowness = profile.getCompensatedEntities().getPotionLevelForPlayer(PotionTypes.SLOWNESS);
        if (slowness.isPresent()) {
            speedBoost *= 1.0f - 0.15f * (slowness.getAsInt() + 1);
        }

        return speedBoost;
    }

    @Override
    public void onPacketSend(final PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_VELOCITY) {
            WrapperPlayServerEntityVelocity velocity = new WrapperPlayServerEntityVelocity(event);
            if (velocity.getEntityId() != player.getEntityID()) return;

            player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get(), () -> {
                velocityTick = 0;
            });
        }
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) return;

        velocityTick++;
        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.NEXT_SLIME,
                ExemptType.BREWERRY_PUSH,
                ExemptType.NEXT_HONEY,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.LIQUID,
                ExemptType.SWIMMING,
                ExemptType.SLIGHTLY_TOUCHING_LIQUID,
                ExemptType.FLYING,
                ExemptType.WAS_SWIMMING,
                ExemptType.SEEM_WATER,
                ExemptType.VEHICLE_DIED,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE,
                ExemptType.MOVE_LAGGING
        )) {
            return;
        }


        
        if (Collections.max(player.uncertaintyHandler.pistonX) != 0
                || Collections.max(player.uncertaintyHandler.pistonY) != 0
                || Collections.max(player.uncertaintyHandler.pistonZ) != 0) {
            return;
        }

        if (player.predictedVelocity.isKnockback()
                || player.predictedVelocity.isExplosion()) {
            return;
        }

        if (!player.isMoving()) {
            return;
        }

        if (!player.onGround) {
            airTick++;
        } else {
            airTick = 0;
        }
        
        if (player.packetStateData.isSlowedByUsingItem()) {
            startUsingTick++;
        } else {
            startUsingTick = 0;
        }


        double moveSpeed;

        
        boolean sprintStatus = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_19_4);

        
        if (player.lastOnGround) {
            moveSpeed = player.getSpeed() * (0.16277136F / (player.getFriction() * player.getFriction() * player.getFriction()));
        } else {
            boolean sprinting = sprintStatus ? player.isSprinting() : player.isLastSprinting();
            moveSpeed = sprinting ? 0.026 : 0.02;
        }

        
        moveSpeed *= applyPotionEffects(player);
        if (player.isSprinting()) {
            moveSpeed *= 1.3;
        }

        double actuallyMoveSpeed = player.getDeltaXZ();

        double move = player.packetStateData.isSlowedByUsingItem() ? 0.2 : 1;
        double inputSpeed = tryPlayerMove(move, move, moveSpeed);

        double expectedMoveSpeed;
        if (player.inWeb) {
            // vanilla 网中物理: 水平速度 = (惯性×摩擦 + 输入) × 0.25, 输入项也必须乘 0.25;
            // 原模型只给惯性乘 0.25 而漏了输入项, expected 系统性高估约 0.75×输入,
            // 导致正常玩家 actual 恒低于 expected(moreSpeed=0), 正向检测失效
            expectedMoveSpeed = (player.getLastDeltaXZ() * player.getFriction() + inputSpeed) * 0.25;
        } else {
            expectedMoveSpeed = player.getLastDeltaXZ() * player.getFriction() + inputSpeed;
        }

        // 网中跳跃被压制, 不做跳跃加速补偿
        if (player.isLastOnGround() && !player.onGround && !player.inWeb)
            expectedMoveSpeed += 0.2;


        double moreSpeed = Math.max(actuallyMoveSpeed - expectedMoveSpeed, 0);


        webTick = player.inWeb ? webTick + 1 : 0;
        if (player.inWeb) {
            // 网中 NoSlow 的速度增益 ≈ 0.8×输入×0.25 ≈ 0.02, 阈值须低于此值才能检测;
            // 正常玩家(模型修正后)偏差只剩浮点误差(<0.01), 0.02 阈值 + desyncedTick 连续 6 tick 累积防偶发
            if (moreSpeed > (webTick <= 10 ? 0.2 : 0.02) && player.getDeltaY() < 0.00001 && velocityTick >= 10) {
                if (time() - lastFlag1 < 200L) {
                    return;
                }
                final NoSlowG check = player.getCheckManager().getCheck(NoSlowG.class);
                if (check == null) {
                    return;
                }
                if (!check.shouldModifyPackets()) {
                    return;
                }
                if (desyncedTick++ > 5) {
                    if (check.flagAndAlert(String.format("(MathLine)\ne= %.3f\na= %.3f\ndiff= %.3f\nj= %s\nms= %.3f\ndy= %.3f\ndxz= %.3f\nvt= %d\nwt= %d", expectedMoveSpeed, actuallyMoveSpeed, Math.abs(actuallyMoveSpeed - expectedMoveSpeed), player.getPredictedVelocity().isJump(), moreSpeed, player.getDeltaY(), player.getDeltaXZ(), velocityTick, webTick))) {
                        player.getSetbackTeleportUtil().executeViolationSetback();
                    }
                    lastFlag1 = time();
                }
            } else {
                desyncedTick = Math.max(desyncedTick - 0.85, 0);
            }
        } else if (startUsingTick != 0) {
            if (moreSpeed > 0.075 && velocityTick > 10) {
                speedSpikeTick++;
                if (time() - lastFlag2 < 300L) {
                    return;
                }
                if (speedSpikeTick >= 3) {
                    desyncedTick += 2.0;
                } else if (speedSpikeTick >= 2) {
                    desyncedTick += 1.0;
                } else {
                    desyncedTick += 0.5;
                }
                if (desyncedTick > 3) {
                    if (flagAndAlert(String.format("(Limitation)\ne= %.5f\na= %.5f", expectedMoveSpeed, actuallyMoveSpeed))) {
                        resetPlayerUseItem(player.getBukkitPlayer());
                    }
                    lastFlag2 = time();
                    speedSpikeTick = 0;
                    desyncedTick = 0;
                }
            } else {
                desyncedTick = Math.max(desyncedTick - 1.0, 0);
                speedSpikeTick = Math.max(0, speedSpikeTick - 1);
            }
        }
    }
}