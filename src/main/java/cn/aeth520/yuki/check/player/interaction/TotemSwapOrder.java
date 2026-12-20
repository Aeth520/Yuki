package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

@CheckData(
        name = "TotemSwapOrder",
        type = CheckType.AUTOTOTEM,
        configName = "TotemSwapOrder",
        description = "Totem swap without the matching inventory click sequence",
        decay = 0.54,
        experimental = true
)
public class TotemSwapOrder extends InventoryCheck {
    private final List<Integer> switchSlots = new LinkedList<>();

    public TotemSwapOrder(@NotNull PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow clickType = new WrapperPlayClientClickWindow(event);

            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_9)) {
                return;
            }

            final Player bukkitPlayer = event.getPlayer();

            if (clickType.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.PICKUP
                    || clickType.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.SWAP) {
                final boolean isTotemInMainHand = player.getInventory().getItemInHand(InteractionHand.MAIN_HAND).getType().getName().toString().contains("TOTEM");
                final boolean isTotemInOffHand = player.getInventory().getItemInHand(InteractionHand.OFF_HAND).getType().getName().toString().contains("TOTEM");

                if (bukkitPlayer == null) {
                    return;
                }

                if (bukkitPlayer.getOpenInventory().getType() != InventoryType.PLAYER) {
                    return;
                }

                if (!isTotemInMainHand && !isTotemInOffHand) {
                    return;
                }

                ItemStack cursor = bukkitPlayer.getItemOnCursor();
                if (cursor.getType().toString().contains("TOTEM")) {
                    int currentSlot = clickType.getSlot();

                    switchSlots.add(currentSlot);
                    if (switchSlots.size() >= 3) {
                        if (isMechanicalSwitch(switchSlots)) {
                            if (buffer++ > 5) {
                                if (reportViolation("(Auto)\ns= " + Arrays.toString(switchSlots.toArray()))) {
                                    event.setCancelled(true);
                                    closeInventory();
                                    player.onPacketCancel();
                                    player.getInventory().requiresRefresh = true;
                                }
                            } else {
                                decayBufferOrViolations();
                            }
                        }
                        switchSlots.clear();
                    }
                }

            }
        }
    }

    private boolean isMechanicalSwitch(List<Integer> slots) {
        for (int i = 0; i < slots.size() - 1; i++) {
            if (slots.get(i) + 1 != slots.get(i + 1)) {
                return false;
            }
        }
        return true;
    }
}
