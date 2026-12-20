package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class Reload extends AbstractCommand {
    public Reload() {
        super("Reload the plugin", "yuki.commands.reload", false);
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        try {
            PluginLoader.INSTANCE.getExternalAPI().reload();
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.reload.success"));
        } catch (RuntimeException e) {
            sender.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.reload.fail")
                    .replace("%reason%", e.getMessage()));
        }
    }
}
