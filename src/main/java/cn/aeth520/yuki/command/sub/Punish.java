package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.fake.FakeAntiCheatUtils;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;

public class Punish extends AbstractCommand {
    public Punish() {
        super(
                "Punish a player",
                "yuki.commands.punish",
                false
        );
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.punish.usage"));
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

        PlayerSession data = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(target);
        if (data == null) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "not-data-user"));
            return;
        }

        if (data.isBypass()) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "not-data-user"));
            return;
        }

        String randomKey = FakeAntiCheatUtils.getRandomName();
        String colorCode = FakeAntiCheatUtils.getColorCode(randomKey);
        String antiCheatName = FakeAntiCheatUtils.getName(randomKey);
        final String command = PluginLoader.INSTANCE.getExternalAPI().replaceVariables(data,
                PluginLoader.INSTANCE.getPluginSettings().getConfig().getString("function.command-punish.command")
                        .replace("%anticheat%", antiCheatName)
                        .replace("%anticheat_color%", colorCode),
                false);

        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
            // A list value expanded from %yuki_placeholder_<key>% spans several lines; run each in order.
            for (String line : command.split("\n")) {
                String finalCmd = line.trim();
                if (!finalCmd.isEmpty()) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCmd);
                }
            }
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.punish.message"));
            target.getWorld().strikeLightningEffect(target.getLocation().clone());
        });
    }

    @Override
    public List<String> tabCompleter(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String partialName = args[0].toLowerCase();
            List<String> list = new LinkedList<>();
            for (Player player : Bukkit.getOnlinePlayers()) {
                String name = player.getName();
                if (name.toLowerCase().startsWith(partialName)) {
                    list.add(name);
                }
            }
            return list;
        }
        return List.of();
    }
}
