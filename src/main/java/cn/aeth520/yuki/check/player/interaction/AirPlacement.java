package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.change.BlockModification;
import cn.aeth520.yuki.util.materials.Materials;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.util.Vector3i;

/**
 * Air Placement.
 */
@CheckData(
        name = "AirPlacement",
        type = CheckType.AIRPLACE,
        configName = "AirPlacement",
        description = "Air Placement",
        decay = 0.558
)
public final class AirPlacement extends BlockPlaceCheck {
    private long lastFlag;

    public AirPlacement(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (!place.isBlock()) {
            return;
        }

        if (isExempt(ExemptType.TELEPORT, ExemptType.CLIENT_ANTICHEAT)) return;

        if (Materials.isGlassPane(place.getMaterial())
                || Materials.isGate(place.getMaterial())
                || Materials.isStairs(place.getMaterial())
                || Materials.isSlab(place.getMaterial())
                || Materials.isWall(place.getMaterial())) {
            return;
        }

        if (place.isCancelled()) {
            buffer = 0.0;
            return;
        }

        Vector3i blockPos = place.position;
        StateType placeAgainst = player.clientWorld.getBlockType(blockPos.getX(), blockPos.getY(), blockPos.getZ());

        int currentTick = PluginLoader.INSTANCE.getTickManager().currentTick;
        Iterable<BlockModification> blockModifications = player.blockHistory.getRecentModifications((blockModification) -> currentTick - blockModification.tick() < 2
                && blockPos.equals(blockModification.location())
                && (blockModification.cause() == BlockModification.Cause.START_DIGGING || blockModification.cause() == BlockModification.Cause.HANDLE_NETTY_SYNC_TRANSACTION));

        for (BlockModification blockModification : blockModifications) {
            StateType stateType = blockModification.oldBlockContents().getType();
            if (!(stateType.isAir() || Materials.isNoPlaceLiquid(stateType))) {
                return;
            }
        }

        if (placeAgainst.isAir() || Materials.isNoPlaceLiquid(placeAgainst)) {
            if (time() - lastFlag < 500L) {
                return;
            }

            if (buffer++ > 3) {
                if (reportViolation("m= " + place.getMaterial().getName()
                        + "\ntick= " + PluginLoader.INSTANCE.getTickManager().currentTick) && shouldCancel()) {
                    place.resync();
                    player.mitigateDamage();
                    lastFlag = time();
                }
            }
        }
    }

    @Override
    public void reload() {
        super.reload();
        this.cancelVL = getConfig().getIntElse(getConfigName() + ".cancelVL", 0);
    }
}
