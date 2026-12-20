package cn.aeth520.yuki.state.player;

import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class FreezeRegistry {
    private static final Set<UUID> frozenPlayers = new HashSet<>();

    public static void setFrozen(Player player, boolean frozen) {
        if (!frozen) {
            frozenPlayers.remove(player.getUniqueId());
            return;
        }
        if (isFrozen(player)) {
            return;
        }
        frozenPlayers.add(player.getUniqueId());
    }

    public static boolean isFrozen(Player player) {
        return frozenPlayers.contains(player.getUniqueId());
    }
}
