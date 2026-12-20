package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class Help extends AbstractCommand {
    public Help() {
        super(
                "Show help",
                "yuki.commands.help",
                false);
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("commands.help.message"));
    }
}
