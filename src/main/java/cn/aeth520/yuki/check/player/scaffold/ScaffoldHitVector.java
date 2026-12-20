package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3f;

/**
 * Block placement hit vector outside the face plane.
 */
@CheckData(
        name = "ScaffoldHitVector",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldHitVector",
        description = "Block placement hit vector outside the face plane",
        decay = 0.25,
        experimental = true
)
public final class ScaffoldHitVector extends BlockPlaceCheck {
    public ScaffoldHitVector(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_12)) return;

        final Vector3f cursor = place.getCursor();

        int face = place.getPlayerFacing().getFaceValue();

        double blockX = cursor.getX();
        double blockY = cursor.getY();
        double blockZ = cursor.getZ();

        boolean invalidX = blockX > 1.0 || blockX < 0.0;
        boolean invalidY = blockY > 1.0 || blockY < 0.0;
        boolean invalidZ = blockZ > 1.0 || blockZ < 0.0;

        if (invalidX || invalidY || invalidZ) {
            if (reportViolation("f= " + face + "\ns= " + (blockX + blockY + blockZ))) {
                place.resync();
                player.onPacketCancel();
            }
        } else {
            decayViolations();
        }
    }
}
