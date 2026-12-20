package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import org.bukkit.Bukkit;

/**
 * Check for no swing.
 */
@CheckData(
        name = "AttackNoSwing",
        type = CheckType.KILLAURA,
        configName = "AttackNoSwing",
        description = "check for no swing",
        decay = 0.85,
        experimental = true
)
public final class AttackNoSwing extends Check implements PacketCheck {
    private final boolean isViaRewind = Bukkit.getPluginManager().getPlugin("ViaRewind") != null;
    private boolean swung;
    private int attacks;
    private int swings;

    public AttackNoSwing(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8) && !isViaRewind) {
            if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
                WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
                if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                    if (!swung) {
                        if (reportViolation("(1.8)")) {
                            event.setCancelled(true);
                            player.mitigateDamage();
                            player.onPacketCancel();
                        }
                    }
                }
            } else if (isFlying(event.getPacketType())) {
                swung = false;
            } else if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
                swung = true;
            }
        } else {
            if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
                WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);
                if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                    attacks++;
                }
            } else if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
                swings++;
            } else if (isFlying(event.getPacketType())) {

                if (attacks > swings) {
                    if (reportViolation("(1.9+)\na= " + attacks + "\ns= " + swings)) {
                        event.setCancelled(true);
                        player.mitigateDamage();
                        player.onPacketCancel();
                    }
                }
                attacks = 0;
                swings = 0;
            }
        }
    }
}
