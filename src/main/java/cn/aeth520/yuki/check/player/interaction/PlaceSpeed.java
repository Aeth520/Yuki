package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

import java.util.HashMap;
import java.util.Map;

/**
 * Block placement faster than the client tick allows.
 */
@CheckData(
        name = "PlaceSpeed",
        type = CheckType.FASTPLACE,
        configName = "PlaceSpeed",
        description = "Block placement faster than the client tick allows",
        decay = 0.55
)
public class PlaceSpeed extends BlockPlaceCheck {
    private final Map<Integer, Long> placed;
    private int places;
    private int limit;
    private long needTime;

    public PlaceSpeed(PlayerSession player) {
        super(player);
        placed = new HashMap<>();
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (!place.isBlock()) {
            places = 0;
            buffer *= 0.85;
        }

        if (place.isCancelled()) {
            buffer = 0;
            return;
        }

        if (place.getMaterial().getName().contains("HOE")) {
            buffer *= 0.95;
            return;
        }

        if (place.getMaterial().getName().contains("SCAFFOLD")) {
            buffer *= 0.95;
            return;
        }

        if (isExempt(ExemptType.VEHICLE, ExemptType.VEHICLE_SWITCH)) {
            places = 0;
            return;
        }

        if (player.isDigging()) {
            return;
        }

        ++places;

        placed.put(places, time());

        if (time() - placed.get(1) > needTime) {
            if (placed.size() > limit) {
                if (buffer++ > 5) {
                    if (reportViolation("placed= " + placed.size())) {
                        place.setCancelled(true);
                        player.mitigateDamage();
                    }
                }
            }
            placed.clear();
            places = 0;
        }
    }

    @Override
    public void reload() {
        super.reload();
        limit = getConfig().getIntElse(getConfigName() + ".limit", 20);
        needTime = getConfig().getLongElse(getConfigName() + ".need-time", 1000L);
    }
}
