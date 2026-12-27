package cn.aeth520.yuki.core.plugin.hooks;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.runtime.AbstractHook;
import cn.aeth520.yuki.util.message.Logs;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.chat.ChatTypes;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.concurrent.Executors;

public final class PacketEventsHook extends AbstractHook {

    @Override
    public void hook() {
        preloadClasses();
        checkConflictPlugins();
        super.enabled = true;

        final String type = PluginLoader.INSTANCE.getPluginSettings().getConfig().getString("function.click-listener.mode");
        if (type.isEmpty()) {
            return;
        }
        if (type.equalsIgnoreCase("bukkit") && Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThan(ServerVersion.V_1_17)) {
            Logs.consolePrefixed("&c检查到您的服务器低于 &b1.17 &c而您使用了 &bBukkit &c的动作收包 这很可能造成一些错误或者误判!!!");
        }
        if (type.equalsIgnoreCase("packet") && Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_17)) {
            Logs.consolePrefixed("&c检查到您的服务器高于 &b1.17 &c而您使用了 &bPacket &c的动作收包 这很可能造成一些错误或者误判!!!");
        }
    }

    private void preloadClasses() {
        Executors.defaultThreadFactory().newThread(() -> {
            StateTypes.AIR.getName();
            ItemTypes.AIR.getName();
            EntityTypes.PLAYER.getParent();
            EntityDataTypes.BOOLEAN.getName();
            ChatTypes.CHAT.getName();
            EnchantmentTypes.ALL_DAMAGE_PROTECTION.getName();
            ParticleTypes.DUST.getName();
        }).start();
    }

    private void checkConflictPlugins() {
        for (String conflictName : PluginConflictRegistry.loadedConflicts()) {
            Logs.consolePrefixed("&c检测到同时安装的 &b" + conflictName
                    + " &c也在处理数据包，两者可能重复判定，建议只保留一个。");
        }
    }

    @Override
    public void unhook() {
        Logs.consolePrefixed("&f✦ PacketEvent is folding its wings and heading home...");

        if (Bukkit.getOnlinePlayers().isEmpty()) {
            terminatePacketEvents();

            if (PacketEvents.getAPI().isTerminated()) {
                super.enabled = false;
            }
        }
    }

    private void terminatePacketEvents() {
        PacketEvents.getAPI().terminate();

    }

    public User getUser(Player player) {
        if (player == null) {
            return null;
        }
        if (!isEnabled()) {
            return null;
        }
        return PacketEvents.getAPI().getPlayerManager().getUser(player);
    }

    public void sendPacket(User user, PacketWrapper<?> packet) {
        if (isEnabled()) {
            user.sendPacket(packet);
        }
    }

    public void sendPacket(Player player, PacketWrapper<?> packet) {
        if (isEnabled()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
        }
    }

    public void sendPacketSilently(User user, PacketWrapper<?> packet) {
        if (isEnabled()) {
            user.sendPacketSilently(packet);
        }
    }

    public void sendPacketSilently(Player player, PacketWrapper<?> packet) {
        if (isEnabled()) {
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(player, packet);
        }
    }
}
