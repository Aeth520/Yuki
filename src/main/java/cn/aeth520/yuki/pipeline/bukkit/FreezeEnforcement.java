package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.state.player.FreezeRegistry;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;
import cn.aeth520.yuki.util.message.ColorUtils;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;

public final class FreezeEnforcement extends SessionEventBridge {
    final String message;

    public FreezeEnforcement() {
        this.message = PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("commands.freeze.target-side");
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            player.eject();
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerBreakBlock(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerPlaceBlock(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            if (FreezeRegistry.isFrozen(player)) {
                event.setCancelled(true);
                player.sendMessage(message);
            }
        }
    }

    @EventHandler
    public void onPlayerFish(PlayerFishEvent event) {
        final Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event) {
        final Player player = event.getPlayer();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onPlayerCraftItem(CraftItemEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            if (FreezeRegistry.isFrozen(player)) {
                event.setCancelled(true);
                player.sendMessage(message);
            }
        }
    }

    @EventHandler
    public void onPlayerCraftItem(EnchantItemEvent event) {
        final Player player = event.getEnchanter();
        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
            player.sendMessage(message);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player player)) {
            return;
        }

        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player player)) {
            return;
        }

        if (FreezeRegistry.isFrozen(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        boolean enable = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBoolean("function.freeze.punish.enable");
        String command = PluginLoader.INSTANCE.getPluginSettings().getConfig().getString(ColorUtils.color("function.freeze.punish.command")
        );
        if (FreezeRegistry.isFrozen(player)) {
            FreezeRegistry.setFrozen(player, false);
            if (enable) {
                Bukkit.getScheduler().runTask(Yuki.getInstance(), () ->
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("%player%", player.getName())));
            }
        }
    }
}
