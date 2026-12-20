package cn.aeth520.yuki.pipeline.bukkit;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.pipeline.bukkit.abstracts.SessionEventBridge;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

public final class CommandMask extends SessionEventBridge {
    @EventHandler()
    public void onCommand(PlayerCommandPreprocessEvent event) {
        final String command = event.getMessage().toLowerCase().replace("/", "");
        final Player player = event.getPlayer();

        boolean enabled = PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.command-blocker.command.enable", true);
        String message = PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringElse("command-blocker.message", "Unknown command. Type \"/help\" for help.");
        String anticheatName = PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringElse("function.command-blocker.plugin-name", "Yuki");
        List<String> fakePluginNames = PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringListElse("function.command-blocker.command.fake-plugins-add", new LinkedList<>());
        List<String> containsName = PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringListElse("function.command-blocker.command.blocks.contains", new LinkedList<>());
        List<String> equalsName = PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringListElse("function.command-blocker.command.blocks.equals", new LinkedList<>());

        if (!enabled || event.isCancelled()) {
            return;
        }

        if (player.hasPermission("yuki.antiplugin")) {
            return;
        }

        if (!player.hasPermission("bukkit.command.plugins")) {
            return;
        }

        if ((command.equalsIgnoreCase("plugins")
                || command.equalsIgnoreCase("pl")
                || command.equalsIgnoreCase("bukkit:plugins")
                || command.equalsIgnoreCase("bukkit:pl"))) {
            PluginManager pluginManager = Bukkit.getServer().getPluginManager();
            Set<String> pluginNames = new HashSet<>();
            for (Plugin plugin : pluginManager.getPlugins()) {
                String pluginName = null;

                if (plugin.getName().equalsIgnoreCase(Yuki.getInstance().getName())) {
                    // 自己的插件名按配置伪装
                    pluginName = anticheatName;
                } else if (!fakePluginNames.isEmpty()) {
                    // 其它插件统一替换成配置里的假插件名
                    pluginName = fakePluginNames.get(0);
                } else {
                    pluginName = plugin.getName();
                }

                pluginNames.add(pluginName);
            }

            StringBuilder pluginList = new StringBuilder();
            pluginList.append("§f").append("Plugins (").append(pluginNames.size()).append("): ");

            int i = 0;
            for (String pluginName : pluginNames) {
                if (i > 0) {
                    pluginList.append("§f").append(", ");
                }
                pluginList.append("§a").append(pluginName);
                i++;
            }

            player.sendMessage(pluginList.toString());
            event.setCancelled(true);
            return;
        }

        if (shouldBlock(command, containsName, equalsName)) {
            if (command.contains("plugman")) {
                return;
            }
            player.sendMessage(message);
            event.setCancelled(true);
        }
    }

    private boolean shouldBlock(String command, List<String> substringPatterns, List<String> exactCommands) {
        return substringPatterns.stream().anyMatch(command::contains) || exactCommands.stream().anyMatch(command::equalsIgnoreCase);
    }
}
