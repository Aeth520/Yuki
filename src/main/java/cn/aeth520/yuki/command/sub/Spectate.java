package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.PaperSupport;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedList;
import java.util.List;

import static net.kyori.adventure.text.event.ClickEvent.Action.RUN_COMMAND;
import static net.kyori.adventure.text.event.ClickEvent.clickEvent;
import static net.kyori.adventure.text.event.HoverEvent.showText;

public final class Spectate extends AbstractCommand {
    public Spectate() {
        super("Spectate a player", "yuki.commands.spectate", true);
    }

    @Override
    public void execute(@NotNull Player player, @NotNull String label, @NotNull String[] args) {
        if (args.length < 1) {
            player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("commands.spectate.usage"));
            return;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-found").replace("%player%", args[1]));
            return;
        }

        if (target == player) {
            player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n("not-my-self"));
            return;
        }

        if (PluginLoader.INSTANCE.getSpectateSessions().enable(player)) {
            PlayerSession playerSession = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(player);
            if (playerSession == null) {
                player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "not-data-user"));
                return;
            }

            Component formattedMessage = Component.text(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.spectate.return"))
                    .clickEvent(clickEvent(RUN_COMMAND, "/yuki stopspectating"))
                    .hoverEvent(showText(Component.text("/yuki stopspectating")));
            playerSession.getUser().sendMessage(formattedMessage);
            player.sendMessage(PluginLoader.INSTANCE.getTranslations().i18n(target, "commands.spectate.message"));
        }

        player.setGameMode(GameMode.SPECTATOR);
        PaperSupport.teleport(player, target.getLocation());
    }

    @Override
    public List<String> tabCompleter(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> list = new LinkedList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.equals(sender)) {
                    String name = p.getName();
                    if (name.toLowerCase().startsWith(args[0].toLowerCase())) {
                        list.add(name);
                    }
                }
            }
            return list;
        }
        return List.of();
    }
}
