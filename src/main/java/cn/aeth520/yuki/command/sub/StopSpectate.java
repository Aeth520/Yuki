package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class StopSpectate extends AbstractCommand {
    public StopSpectate() {
        super(
                "Stop spectating",
                "yuki.commands.stopspectating",
                true);
    }

    @Override
    public void execute(@NotNull Player player, @NotNull String label, @NotNull String[] args) {
        String locationArg = args.length > 0 ? args[0] : "none";
        boolean teleportBack = locationArg.equals("none") || !locationArg.equalsIgnoreCase("here") || !player.hasPermission("yuki.commands.stopspectating.here");
        PluginLoader.INSTANCE.getSpectateSessions().disable(player.getUniqueId(), teleportBack);
        player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.spectate.stop"));
    }
}
