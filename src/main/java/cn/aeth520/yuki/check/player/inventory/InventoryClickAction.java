package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

@CheckData(
        name = "InventoryClickAction",
        type = CheckType.INVENTORY,
        configName = "InventoryClickAction",
        description = "Inventory click action inconsistent with the window state",
        decay = 0.55,
        setback = 7,
        experimental = true
)
public final class InventoryClickAction extends InventoryCheck {
    boolean exempt = false;
    long lastFlag;
    int sprintTick;
    int sneakTick;

    public InventoryClickAction(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.TELEPORT, ExemptType.FLYING, ExemptType.LIQUID, ExemptType.SWIMMING))
                return;

            if (player.uncertaintyWindow.isSteppingNearScaffolding || player.packetState.lastPacketWasOnePointSeventeenDuplicate)
                return;

            if (exempt) return;

            boolean isSprint = player.isSprinting;
            boolean isSneak = player.isSneaking;

            sprintTick = isSprint ? ++sprintTick : 0;
            sneakTick = isSneak ? ++sneakTick : 0;

            boolean invalidTick = sneakTick > 3 || sprintTick > 3;
            boolean moving = player.moving;
            boolean invalid = invalidTick && player.getClientVersion().isOlderThan(ClientVersion.V_1_16);
            boolean V1_13Invalid = invalidTick && moving && player.getClientVersion().isNewerThan(ClientVersion.V_1_16);

            if (player.hasInventoryOpen) {
                if (V1_13Invalid || invalid) {
                    if (time() - lastFlag < 600L) {
                        return;
                    }
                    if (buffer++ > 5) {
                        if (reportAndSetback("b= " + buffer + "\ns= " + sneakTick + "\np= " + sprintTick + "\nm= " + moving)) {
                            closeInventory();
                            event.setCancelled(true);
                            player.onPacketCancel();
                            buffer = 0.0;
                        }
                        lastFlag = time();
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
        } else if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION) {
            WrapperPlayClientEntityAction wrapper = new WrapperPlayClientEntityAction(event);
            WrapperPlayClientEntityAction.Action action = wrapper.getAction();

            if (action == WrapperPlayClientEntityAction.Action.STOP_SNEAKING
                    || action == WrapperPlayClientEntityAction.Action.STOP_SPRINTING) {
                exempt = true;
            }
        } else if (isTransaction(event.getPacketType())) {
            exempt = false;
        }
    }
}
