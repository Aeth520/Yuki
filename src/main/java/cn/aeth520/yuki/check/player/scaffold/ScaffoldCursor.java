package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.util.Vector3f;

/**
 * Invalid Placement.
 */
@CheckData(
        name = "ScaffoldCursor",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldCursor",
        description = "Invalid Placement",
        setback = 1
)
public final class ScaffoldCursor extends BlockPlaceCheck {
    public ScaffoldCursor(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        Vector3f cursor = place.getCursor();
        if (cursor == null) return;

        if (!Float.isFinite(cursor.getX())
                || !Float.isFinite(cursor.getY())
                || !Float.isFinite(cursor.getZ())) {
            String result = "X=" + cursor.getX()
                    + "\nY= " + cursor.getY()
                    + "\nZ= " + cursor.getZ();

            if (reportWithSetback()
                    && shouldCancel()) {
                place.resync();
                alert(result);
            }
        }
    }
}
