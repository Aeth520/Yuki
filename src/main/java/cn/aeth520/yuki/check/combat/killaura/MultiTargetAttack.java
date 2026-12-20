package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Multi Aura.
 */
@CheckData(
        name = "MultiTargetAttack",
        type = CheckType.KILLAURA,
        configName = "MultiTargetAttack",
        description = "Multi Aura",
        decay = 0.65
)
public final class MultiTargetAttack extends Check implements PacketCheck {
    private int targetAmount;
    private int lastEntity;
    private int cps;

    public MultiTargetAttack(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        final boolean isSentPing = isTransaction(event.getPacketType());
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interactType = new WrapperPlayClientInteractEntity(event);

            cps = player.getCps();

            boolean attacking = interactType.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK;

            int currentTarget = interactType.getEntityId();

            if (currentTarget != lastEntity && attacking) {
                targetAmount++;
            }

            lastEntity = currentTarget;
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            reset();
            return;
        } else if (isExempt(ExemptType.TELEPORT, ExemptType.MYTHIC_ITEM_ATTACK)) {
            reset();
            return;
        }

        if (targetAmount > 1) {
            if (buffer++ > 3) {
                if (!isExempt(ExemptType.CLIENT_VERSION)) {
                    if (reportViolation("(Normal)\nt= " + targetAmount + "\nc= " + cps)) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                        player.mitigateDamage();
                    }
                }
                reset();
            } else if (isSentPing && isExempt(ExemptType.CLIENT_VERSION)) {
                if (this.targetAmount > 1) {
                    if (buffer++ > 2) {
                        if (reportViolation("(1.9+)\nt= " + targetAmount + "\nc= " + cps)) {
                            event.setCancelled(true);
                            player.onPacketCancel();
                            player.mitigateDamage();
                        }
                    }
                }
                reset();
            }
        }
    }

    private void reset() {
        targetAmount = 0;
        decayBufferOrViolations();
    }
}
