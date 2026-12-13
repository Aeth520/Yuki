package cn.aeth520.yuki.core.plugin.init;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.util.message.LogUtils;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ExemptInit implements Init {

    @Override
    public void init() {
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
            if (Bukkit.getOnlinePlayers().isEmpty()) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
                if (user != null) {
                    PluginLoader.INSTANCE.getPlayerDataManager().exemptUsers.add(user);
                    LogUtils.consolePrefixed("&f" + player.getName() + " exempt " + user.getName() + " &7(Online Player?)");
                }
            }
        });
    }
}
