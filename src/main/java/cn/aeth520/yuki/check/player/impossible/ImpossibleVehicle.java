package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSteerVehicle;

/**
 * Checks for a common exploit in disabler modules.
 */
@CheckData(
        name = "ImpossibleVehicle",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleVehicle",
        description = "Checks for a common exploit in disabler modules.",
        experimental = true
)
public final class ImpossibleVehicle extends Check implements PacketCheck {
    private static final float MOVEMENT_THRESHOLD = 0.98f;
    private long lastFlag;
    private long lastVehicleFlag;

    public ImpossibleVehicle(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.STEER_VEHICLE) {
            final WrapperPlayClientSteerVehicle packet = new WrapperPlayClientSteerVehicle(event);

            if (player.getBukkitPlayer() != null
                    && player.getBukkitPlayer().getVehicle() != null
                    && player.getBukkitPlayer().getVehicle().getType().name().contains("LLAMA")) {
                return;
            }

            if (!player.inVehicle()) {
                if (time() - lastFlag < 800L) {
                    return;
                }

                if (buffer++ > 4) {
                    if (reportViolation("client= true"
                            + "\nserver= " + player.inVehicle())) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                    lastFlag = time();
                }
            }

            float forwardMovement = Math.abs(packet.getForward());
            float sidewaysMovement = Math.abs(packet.getSideways());

            if (forwardMovement > MOVEMENT_THRESHOLD || sidewaysMovement > MOVEMENT_THRESHOLD) {
                if (time() - lastVehicleFlag < 800L) {
                    return;
                }
                if (reportViolation("forwards= " + packet.getForward() + "\nsideways= " + packet.getSideways())
                ) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    lastVehicleFlag = time();
                }
            }
        }
    }
}
