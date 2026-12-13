package cn.aeth520.yuki.core.database.interfaces;

import cn.aeth520.yuki.player.PlayerData;
import org.bukkit.OfflinePlayer;

import java.util.Map;

public interface ViolationManager {

    
    void logAlertSync(OfflinePlayer offlinePlayer, PlayerData player, Map<String, Double> violations);

    
    Map<String, Integer> getViolations(OfflinePlayer player);

}
