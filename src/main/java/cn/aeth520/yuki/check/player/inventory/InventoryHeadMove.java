package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.enums.InventoryDesyncStatus;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

@CheckData(
        name = "InventoryHeadMove",
        type = CheckType.INVENTORY,
        configName = "InventoryHeadMove",
        description = "Invalid head movement when player open inventory",
        decay = 0.44,
        experimental = true
)
public final class InventoryHeadMove extends InventoryCheck {
    int ticks;

    public InventoryHeadMove(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);

            boolean exempt = !isExempt(ExemptType.TELEPORT, ExemptType.VEHICLE, ExemptType.MOVE_LAGGING, ExemptType.LAGGING);

            if (player.hasInventoryOpen && player.inventoryDesyncStatus != InventoryDesyncStatus.NETHER_PORTAL) {
                ticks++;
            } else ticks = 0;
            if (flying.hasRotationChanged() && exempt) {
                float deltaYaw = player.getRotationTracker().getDeltaYaw();
                float deltaPitch = player.getRotationTracker().getDeltaPitch();

                boolean headMovement = deltaPitch > 2.5f || deltaYaw > 0.95f;

                if ((long) ticks > player.getTransactionPing() / 50 + 5 && headMovement) {
                    if (reportViolation("dy= " + deltaYaw + "\ndp= " + deltaPitch + "\nt= " + ticks)) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
