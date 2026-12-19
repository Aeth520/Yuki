package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.datatypes.SimpleCollisionBox;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.entity.PacketEntity;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.time.Watch;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientWindowConfirmation;

import java.util.List;

/**
 * Detects abnormal attack patterns through latency analysis.
 */
@CheckData(
        name = "AttackLatencyPattern",
        type = CheckType.KILLAURA,
        configName = "AttackLatencyPattern",
        description = "Detects abnormal attack patterns through latency analysis",
        decay = 0.645,
        experimental = true
)
public class AttackLatencyPattern extends Check implements PacketCheck {
    private final Watch checkPing = new Watch();
    private double pingOffsetBuffer;
    private int latencyJitterBuffer;

    private PacketEntity target;
    private boolean inited = false;
    private long avgPing;
    private long avgPingDistance = -1;
    private SimpleCollisionBox targetLastPos = null;

    private double pingOffset;
    private double bufferOffset;

    private long lastFlag;
    private long lastOffsetFlag;

    public AttackLatencyPattern(PlayerData player) {
        super(player);
    }

    @Override
    public void reload() {
        pingOffset = getConfig().getDouble(getConfigName() + ".ping-offset");
        bufferOffset = getConfig().getDouble(getConfigName() + ".buffer-multiplier");
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isTransaction(event.getPacketType())) {
            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_17) && event.getPacketType() == PacketType.Play.Client.WINDOW_CONFIRMATION && !new WrapperPlayClientWindowConfirmation(event).isAccepted()) {
                return;
            }

            while (player.getLongTermPingList().size() > 200) {
                player.getLongTermPingList().remove(0);
            }
            while (player.getPingList().size() > 10) {
                player.getPingList().remove(0);
            }

            if (player.getTranDelay() != -1 && player.getTranDelay() != 0) {
                long diff = Math.abs(time() - player.getTranDelay());
                player.getLongTermPingList().add(diff);
                player.getPingList().add(diff);
            }
            player.setTranDelay(time());

        }
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (checkPing.hasTimeElapsed(20000)) {
                latencyJitterBuffer--;
                if (latencyJitterBuffer < 0) latencyJitterBuffer = 0;
                checkPing.reset();
            }

            List<Long> longTermPings = player.getLongTermPingList();
            if (player.hasAttackedSince(1000L)) {
                if (longTermPings.size() > 100 && inited) {
                    long currentAvgPing = (long) MathUtil.getAverage(player.getPingList());
                    double maxOffsetPing = (5 + currentAvgPing / 7.0) * pingOffset;

                    long offset = currentAvgPing - avgPing;
                    if (offset >= maxOffsetPing) {
                        player.sendTransaction();
                        if (buffer++ > 30) {
                            buffer *= 0.85;
                            if (time() - lastFlag < 700L) {
                                if (latencyJitterBuffer++ > 4 * bufferOffset) {
                                    latencyJitterBuffer -= 2;
                                    if (reportViolation("(Offset)\no= " + offset)) {
                                        player.mitigateDamage();
                                        player.sendTransaction();
                                    }
                                    lastFlag = time();
                                }
                            }
                        }
                    } else {
                        buffer = 0;
                    }
                    if (target != player.getTarget()) {
                        target = player.getTarget();
                        buffer = 0;
                        avgPingDistance = -1;
                    }

                    if (target != null) {
                        if (target.isDead) {
                            return;
                        }

                        if (targetLastPos != null) {
                            double distanceNow = target.getPossibleCollisionBoxes().distance(player.getBoundingBox());
                            double distancePrev = targetLastPos.distance(player.getBoundingBox());
                            if (distancePrev > distanceNow) {
                                avgPingDistance = (long) MathUtil.getAverage(player.getPingList());
                            } else {
                                if (avgPingDistance != -1) {
                                    long secondaryOffset = (long) (MathUtil.getAverage(player.getPingList()) - avgPing);

                                    if (secondaryOffset > maxOffsetPing) {
                                        player.sendTransaction();
                                        if (time() - lastOffsetFlag < 1000L) {
                                            if ((pingOffsetBuffer++) + buffer * 0.2 > 30 * 0.85) {
                                                if (reportViolation("(Average)\no= " + secondaryOffset)) {
                                                    player.mitigateDamage();
                                                    player.sendTransaction();
                                                }
                                            }
                                            lastOffsetFlag = time();
                                        }
                                    } else {
                                        pingOffsetBuffer *= 0.93;
                                        if (pingOffsetBuffer < 0) pingOffsetBuffer = 0;
                                    }
                                }
                            }
                        }
                        targetLastPos = target.getPossibleCollisionBoxes();
                    } else {
                        targetLastPos = null;
                    }
                }
                return;
            }

            if (longTermPings.size() > 60) {
                inited = true;
                avgPing = (long) MathUtil.getAverage(longTermPings);
            }
        }
    }
}
