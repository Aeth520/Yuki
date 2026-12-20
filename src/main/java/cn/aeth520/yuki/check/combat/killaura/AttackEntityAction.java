package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Invalid Entity Action.
 */
@CheckData(
        name = "AttackEntityAction",
        type = CheckType.KILLAURA,
        configName = "AttackEntityAction",
        description = "Invalid Entity Action",
        decay = 0.25
)
public final class AttackEntityAction extends Check implements PacketCheck {
    private final boolean supportVersion;
    private boolean sent;

    public AttackEntityAction(PlayerSession player) {
        super(player);
        supportVersion = player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_12_2);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
            boolean attacking = interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
            if (attacking && sent && supportVersion) {
                if (reportViolation()) {
                    player.mitigateDamage();
                }
            } else {
                decayViolations();
            }
        } else if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION) {
            WrapperPlayClientEntityAction entityAction = new WrapperPlayClientEntityAction(event);
            switch (entityAction.getAction()) {
                case START_SPRINTING, STOP_SPRINTING, START_SNEAKING, STOP_SNEAKING -> sent = true;
            }
        } else if (isTickPacket(event.getPacketType())) {
            sent = false;
        }
    }
}
