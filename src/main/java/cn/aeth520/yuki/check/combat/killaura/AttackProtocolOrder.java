package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Combat not following the vanilla protocol.
 */
@CheckData(
        name = "AttackProtocolOrder",
        type = CheckType.KILLAURA,
        configName = "AttackProtocolOrder",
        description = "combat not following the vanilla protocol",
        decay = 0.785,
        experimental = true
)
public final class AttackProtocolOrder extends Check implements PacketCheck {
    public long lastDoStuffTime;
    private float snapAngle;
    private long lastSnapTime;
    private double orderBuffer;
    private double burstBuffer;

    public AttackProtocolOrder(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);
            if (flying.hasRotationChanged()) {
                float angle = MathUtil.getDistanceBetweenAngles(player.getLastYaw(), player.getYaw());
                if (angle > 90f && Math.abs(flying.getLocation().getPitch()) <= 60) {
                    this.lastSnapTime = time();
                    this.snapAngle = angle;
                }
            }
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging digType = new WrapperPlayClientPlayerDigging(event);
            if (digType.getAction() == DiggingAction.FINISHED_DIGGING
                    || digType.getAction() == DiggingAction.CANCELLED_DIGGING) {
                lastDoStuffTime = time();
            }
        } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                final double stuffDiff = time() - lastDoStuffTime;
                if (stuffDiff <= 100) {
                    if (orderBuffer++ > 3) {
                        if (reportViolation("(Stuff)\ndiff= " + stuffDiff)) {
                            player.mitigateDamage();
                            orderBuffer -= getDecay();
                        }
                    } else {
                        orderBuffer -= getDecay();
                    }
                }
                final double snapDiff = time() - lastSnapTime;
                if (snapDiff <= 150L) {
                    if (burstBuffer++ > 2) {
                        if (reportViolation("(Snap)\ndiff= " + snapDiff + "\nangle= " + Math.round(snapAngle * 1000) / 1000F)) {
                            player.mitigateDamage();
                            burstBuffer -= getDecay();
                        }
                        lastSnapTime = 0L;
                    } else {
                        burstBuffer -= getDecay();
                    }
                }
            }
        }
    }
}
