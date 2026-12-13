package cn.aeth520.yuki.check.impl.player.scaffold.invalid;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.BlockPlace;
import com.github.retrooper.packetevents.manager.server.ServerVersion;

@CheckData(name = "ScaffoldK (Invalid)",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldK")
public final class ScaffoldK extends BlockPlaceCheck {

    public ScaffoldK(PlayerData player) {
        super(player);
    }

    @Override
    public void onBlockPlace(final BlockPlace place) {
        if (place.getFaceId() == 255 && Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8)) {
            return;
        }

        if (place.getFaceId() < 0 || place.getFaceId() > 5) {

            if (flagAndAlert("direction= " + place.getFaceId()) && shouldCancel()) {
                place.resync();
            }
        }
    }
}
