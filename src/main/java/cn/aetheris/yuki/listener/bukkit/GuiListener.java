package cn.aetheris.yuki.listener.bukkit;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.gui.GuiManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * 反作弊面板的点击路由。
 *
 * <p>只在 {@link GuiManager} 自己创建的容器上拦截事件，其它容器不受影响；拦截后立即取消，
 * 防止把面板物品取出。</p>
 */
public final class GuiListener implements Listener {

    private GuiManager guiManager;

    private GuiManager gui() {
        if (guiManager == null) {
            guiManager = PluginLoader.INSTANCE.getGuiManager();
        }
        return guiManager;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(@NotNull InventoryClickEvent event) {
        GuiManager manager = gui();
        if (manager == null) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder == null || !manager.isGuiInventory(holder)) {
            return;
        }
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // 只处理顶部容器里的点击，避免玩家背包区域误触。
        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(event.getInventory())) {
            return;
        }

        boolean rightClick = event.isRightClick();
        manager.handleClick(player, holder, event.getRawSlot(), rightClick);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrag(@NotNull InventoryDragEvent event) {
        GuiManager manager = gui();
        if (manager == null) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder == null || !manager.isGuiInventory(holder)) {
            return;
        }
        event.setCancelled(true);
    }
}
