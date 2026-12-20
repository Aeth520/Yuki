package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.state.player.FreezeRegistry;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;

public final class Freeze extends AbstractCommand {
    public Freeze() {
        super("freeze", "yuki.commands.freeze", false);
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.freeze.usage"));
            return;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-found").replace("%player%", args[0]));
            return;
        }

        if (target == sender) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-my-self"));
            return;
        }

        if (FreezeRegistry.isFrozen(target)) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.freeze.already-frozen"));
            return;
        }

        FreezeRegistry.setFrozen(target, true);

        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            if (target.getVehicle() != null) target.leaveVehicle();
        });

        sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.freeze.message"));
        target.sendMessage(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("commands.freeze.target-side"));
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
