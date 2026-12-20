package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Placed multiple blocks in a tick.
 */
@CheckData(
        name = "ScaffoldMultiPlace",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldMultiPlace",
        description = "Placed multiple blocks in a tick",
        decay = 0.65
)
public final class ScaffoldMultiPlace extends BlockPlaceCheck {
    private final List<String> flags = new ArrayList<>();
    private boolean hasPlaced;
    private BlockFace lastFace;
    private Vector3f lastCursor;
    private Vector3i lastPos;

    public ScaffoldMultiPlace(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (!place.isBlock()) {
            buffer = 0.0;
            return;
        }

        if (isExempt(ExemptType.TELEPORT, ExemptType.CLIENT_ANTICHEAT, ExemptType.INVALID_GAMEMODE)) {
            buffer = 0.0;
            return;
        }

        final BlockFace face = place.getFace();
        final Vector3f cursor = place.getCursor();
        final Vector3i pos = place.position;

        if (hasPlaced && (face != lastFace || !cursor.equals(lastCursor) || !pos.equals(lastPos))) {
            final String verbose = "face= " + face + "\nlastFace= " + lastFace
                    + "\ncursor= " + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(cursor) + "\nlastCursor= " + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(lastCursor)
                    + "\npos= " + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(pos) + "\nlastPos= " + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(lastPos);
            if (!player.canSkipTicks()) {
                if (buffer++ > 3) {
                    if (reportViolation(verbose) && shouldCancel()) {
                        place.resync();
                    }
                }
            } else {
                decayBufferOrViolations();
                flags.add(verbose);
            }
        }

        lastFace = face;
        lastCursor = cursor;
        lastPos = pos;
        hasPlaced = true;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isExempt(ExemptType.INVALID_GAMEMODE) || isTickPacket(event.getPacketType())) {
            hasPlaced = false;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicks()) return;

        if (player.isTickingReliablyFor(3)) {
            for (String verbose : flags) {
                reportViolation(verbose);
            }
        }

        flags.clear();
    }
}
