package cn.aeth520.yuki.check.impl.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;

@CheckData(name = "ImpossibleB (HELD)", configName = "ImpossibleB", description = "Invalid Slot", type = CheckType.IMPOSSIBLE)
public final class ImpossibleB extends Check implements PacketCheck {
    public ImpossibleB(PlayerData player) {
        super(player);
    }

    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {

            int slot = new WrapperPlayClientHeldItemChange(event).getSlot();

            if (slot < 0) {
                if (flagAndAlert("slot= " + slot) && shouldModifyPackets()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }
        }
    }
}