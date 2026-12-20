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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@CheckData(
        name = "TotemSwapPattern",
        type = CheckType.AUTOTOTEM,
        configName = "TotemSwapPattern",
        description = "Totem swap pattern matching a known auto-totem macro",
        decay = 0.54,
        experimental = true
)
public class TotemSwapPattern extends InventoryCheck {
    private final List<Long> timeIntervals = new ArrayList<>();
    private long lastSwitchTime = 0;

    public TotemSwapPattern(@NotNull PlayerSession player) {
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
                    long currentTime = time();

                    // Timestamps and intervals must stay in separate fields: mixing them would feed a
                    // timestamp into the interval baseline and make the comparison permanently false.
                    if (lastSwitchTime != 0) {
                        timeIntervals.add(currentTime - lastSwitchTime);
                    }
                    lastSwitchTime = currentTime;

                    if (timeIntervals.size() >= 3) {
                        if (isPattern(timeIntervals)) {
                            if (reportViolation("(Pattern)\ntimes= " + Arrays.toString(timeIntervals.toArray()))) {
                                event.setCancelled(true);
                                closeInventory();
                                player.onPacketCancel();
                                player.getInventory().requiresRefresh = true;
                            }
                        }
                        // The sampling window ends here; restart it so the list cannot grow without bound.
                        timeIntervals.clear();
                        lastSwitchTime = 0;
                    }
                }
            }
        }
    }

    private boolean isPattern(List<Long> timeIntervals) {
        long firstInterval = timeIntervals.get(0);
        for (int i = 1; i < timeIntervals.size(); i++) {
            if (Math.abs(timeIntervals.get(i) - firstInterval) > 100) {
                return false;
            }
        }
        return true;
    }
}
