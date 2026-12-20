package cn.aeth520.yuki.util.inventory.menu;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.Inventory;

import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;

public final class NotImplementedMenu extends AbstractContainerMenu {
    public NotImplementedMenu(PlayerSession player, Inventory playerInventory) {
        super(player, playerInventory);
        player.getInventory().isPacketInventoryActive = false;
        player.getInventory().requiresRefresh = true;
    }

    @Override
    public void doClick(int button, int slotID, WrapperPlayClientClickWindow.WindowClickType clickType) {
    }
}
