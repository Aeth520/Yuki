package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.player.PlayerSession;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;

public final class Profile extends AbstractCommand {
    public Profile() {
        super(
                "Show player profile",
                "yuki.commands.profile",
                false);
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.profile.usage"));
            return;
        }

        Player target = Bukkit.getPlayer(args[0]);

        if (target == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-found").replace("%player%", args[0]));
            return;
        }

        PlayerSession playerSession = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(target);
        if (playerSession == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "not-data-user"));
            return;
        }

        String profileMessage = PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("commands.profile.message");
        profileMessage = HookInit.getPlaceholderAPIHook().setPlaceholders(playerSession.getBukkitPlayer(), profileMessage);
        String formattedMessage = PluginLoader.INSTANCE.getExternalAPI().replaceVariables(playerSession, profileMessage, true);
        sender.sendMessage(formattedMessage);
    }

    @Override
    public List<String> tabCompleter(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> list = new LinkedList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                String name = player.getName();
                if (name.toLowerCase().startsWith(args[0].toLowerCase())) {
                    list.add(name);
                }
            }
            return list;
        }
        return List.of();
    }
}
