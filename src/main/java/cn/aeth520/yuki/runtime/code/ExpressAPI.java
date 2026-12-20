package cn.aeth520.yuki.runtime.code;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.fake.FakeBrands;

import lombok.AllArgsConstructor;
import org.bukkit.Bukkit;

@AllArgsConstructor
public class ExpressAPI {
    private PlayerSession playerSession;
    private String original;
    int vl;
    private Check check;
    private String alertString;
    private String verbose;

    public void executeCommand(String command) {
        String cmd = playerSession.penalties.replaceAlertPlaceholders(command, vl, check, alertString, verbose);

        String randomKey = FakeBrands.getRandomName();
        String colorCode = FakeBrands.getColorCode(randomKey);
        String antiCheatName = FakeBrands.getName(randomKey);
        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd
                .replace("%anticheat_color%", colorCode)
                .replace("%anticheat%", antiCheatName))
        );
    }

    public boolean hasPermission(String permission) {
        if (playerSession.getBukkitPlayer() != null) {
            return playerSession.getBukkitPlayer().hasPermission(permission);
        }
        return false;
    }
}
