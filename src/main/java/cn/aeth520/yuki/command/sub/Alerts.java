package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class Alerts extends AbstractCommand {
    public Alerts() {
        super(
                "Toggle alerts",
                "yuki.commands.alerts",
                true);
    }

    @Override
    public void execute(@NotNull Player player, @NotNull String label, @NotNull String[] args) {
        PluginLoader.INSTANCE.getAlertManager().toggleAlerts(player.getUniqueId());
    }
}
