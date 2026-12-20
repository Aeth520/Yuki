package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

@CheckData(
        name = "InventoryAttack",
        type = CheckType.INVENTORY,
        configName = "InventoryAttack",
        description = "Open inventory while attack",
        setback = 7
)
public final class InventoryAttack extends InventoryCheck {

    public InventoryAttack(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);

            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (player.hasInventoryOpen || player.packetActionProcessor.isOpeningInventory()) {
                    if (buffer++ > 3) {
                        if (shouldModifyPackets() && reportViolation()) {
                            event.setCancelled(true);
                            closeInventory();
                            player.onPacketCancel();
                            player.getInventory().requiresRefresh = true;
                        }
                    }
                }
            } else {
                decayViolations();
            }
        }
    }
}
