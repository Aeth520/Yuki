package cn.aetheris.yuki.command.sub;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.command.AbstractCommand;
import cn.aetheris.yuki.gui.GuiManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * 打开反作弊面板。
 *
 * <p>面板只做展示与开关，不改变任何检测逻辑，因此对权限的要求与其它管理命令一致。</p>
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
