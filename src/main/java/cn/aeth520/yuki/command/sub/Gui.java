package cn.aeth520.yuki.command.sub;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.command.AbstractCommand;
import cn.aeth520.yuki.gui.GuiManager;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * Opens the anticheat panel.
 *
 * <p>The panel only displays state and toggles options without altering any detection logic, so
 * its permission requirement matches the other administrative commands.</p>
 */
public final class Gui extends AbstractCommand {
    public Gui() {
        super("Open the anticheat panel", "yuki.commands.gui", true);
    }

    @Override
    public void execute(@NotNull Player player, @NotNull String label, @NotNull String[] args) {
        GuiManager manager = PluginLoader.INSTANCE.getGuiManager();
        if (manager == null) {
            return;
        }

        if (args.length == 0) {
            manager.openMain(player);
            return;
        }

        String category = args[0].toLowerCase(Locale.ROOT);
        int page = 0;
        if (args.length > 1) {
            try {
                page = Integer.parseInt(args[1]) - 1;
            } catch (NumberFormatException ignored) {
                page = 0;
            }
        }
        manager.openCategory(player, category, Math.max(0, page));
    }

    @Override
    public List<String> tabCompleter(@NotNull org.bukkit.command.CommandSender sender, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("movement", "combat", "player", "misc");
        }
        return List.of();
    }
}
