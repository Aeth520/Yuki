package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.gui.GuiManager;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Click routing for the anti-cheat panel.
 *
 * <p>Events are intercepted only on containers {@link GuiManager} created itself; other containers
 * are untouched. An intercepted event is cancelled at once so panel items cannot be taken out.</p>
 */
public final class GuiClickRouter implements Listener {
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
        // Handle only clicks in the top container so stray clicks in the player inventory are ignored.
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
