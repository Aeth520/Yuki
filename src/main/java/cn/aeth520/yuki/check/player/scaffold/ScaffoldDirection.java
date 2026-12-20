package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.manager.server.ServerVersion;

/**
 * Block placed against a face the client never looked at.
 */
@CheckData(
        name = "ScaffoldDirection",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldDirection",
        description = "Block placed against a face the client never looked at"
)
public final class ScaffoldDirection extends BlockPlaceCheck {
    public ScaffoldDirection(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (place.getFaceId() == 255 && Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8)) {
            return;
        }

        if (place.getFaceId() < 0 || place.getFaceId() > 5) {
            if (reportViolation("direction= " + place.getFaceId()) && shouldCancel()) {
                place.resync();
            }
        }
    }
}
