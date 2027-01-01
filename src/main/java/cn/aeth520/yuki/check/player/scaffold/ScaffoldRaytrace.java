package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.core.plugin.hooks.PluginConflictRegistry;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Ray;
import cn.aeth520.yuki.protocol.nms.ReachGeometry;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * Block placement that the client raytrace cannot reach.
 */
@CheckData(
        name = "ScaffoldRaytrace",
        type = CheckType.SCAFFOLD,
        configName = "ScaffoldRaytrace",
        description = "Block placement that the client raytrace cannot reach",
        experimental = true
)
public final class ScaffoldRaytrace extends BlockPlaceCheck {
    long lastFlag;
    boolean ignorePost;
    boolean conflictWithOtherAc;

    public ScaffoldRaytrace(PlayerSession player) {
        super(player);
        lastFlag = 0L;
        ignorePost = false;
        conflictWithOtherAc = PluginConflictRegistry.anyLoaded()
                && Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_16);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (place.getMaterial() == StateTypes.SCAFFOLDING || place.getMaterial() == StateTypes.FIRE) return;

        if (conflictWithOtherAc) return;

        if (isExempt(ExemptType.TELEPORT, ExemptType.CLIENT_ANTICHEAT)) return;

        if (player.isDigging() || player.isBasicDigging() || player.isFinishDigging()) return;

        if (Collections.max(player.uncertaintyWindow.pistonX) != 0
                || Collections.max(player.uncertaintyWindow.pistonY) != 0
                || Collections.max(player.uncertaintyWindow.pistonZ) != 0) {
            return;
        }

        if (isExempt(ExemptType.TELEPORT)) return;

        if (player.gamemode == GameMode.SPECTATOR) return;

        if (buffer > 0 && !didRayTraceHit(place)) {
            ignorePost = true;

            if (reportViolation("(Pre)") && shouldCancel()) {
                place.resync();
                player.mitigateDamage();

            }
        }
    }

    @Override
    public void onPostFlyingBlockPlace(BlockPlace place) {
        if (place.getMaterial() == StateTypes.SCAFFOLDING || place.getMaterial() == StateTypes.FIRE || place.getMaterial() == StateTypes.PISTON || place.getMaterial() == StateTypes.PISTON_HEAD)
            return;
        if (player.inVehicle()) {
            return;
        }
        if (player.gamemode == GameMode.SPECTATOR) return;

        if (Collections.max(player.uncertaintyWindow.pistonX) != 0
                || Collections.max(player.uncertaintyWindow.pistonY) != 0
                || Collections.max(player.uncertaintyWindow.pistonZ) != 0) {
            return;
        }

        if (ignorePost) {
            ignorePost = false;
            return;
        }

        boolean hit = didRayTraceHit(place);

        if (!hit) {
            buffer = 1;
            if (reportViolation("(Post)")) {
                player.mitigateDamage();
            }
        } else {
            decayBufferOrViolations();
        }
    }

    private boolean didRayTraceHit(BlockPlace place) {
        CuboidShape box = new CuboidShape(place.position);
        // Up to 1.18.1 the client doesn't send movements under 0.03, so that's how far off its eyes can be
        box.expand(player.getMovementThreshold());

        List<Vector3f> possibleLookDirs = new LinkedList<>(Arrays.asList(
                new Vector3f(player.yaw, player.pitch, 0),
                new Vector3f(player.lastTickYaw, player.pitch, 0)
        ));

        final double[] possibleEyeHeights = player.getPossibleEyeHeights();

        double minEyeHeight = Double.MAX_VALUE;
        double maxEyeHeight = Double.MIN_VALUE;
        for (double height : possibleEyeHeights) {
            minEyeHeight = Math.min(minEyeHeight, height);
            maxEyeHeight = Math.max(maxEyeHeight, height);
        }

        CuboidShape eyePositions = new CuboidShape(player.x, player.y + minEyeHeight, player.z, player.x, player.y + maxEyeHeight, player.z);
        eyePositions.expand(player.getMovementThreshold());

        if (eyePositions.isIntersected(box)) {
            return true;
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) {
            possibleLookDirs.add(new Vector3f(player.lastTickYaw, player.lastTickPitch, 0));
        }

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_8)) {
            possibleLookDirs = Collections.singletonList(new Vector3f(player.yaw, player.pitch, 0));
        }

        final double distance = player.clientEntities.getSelf().getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        for (double d : possibleEyeHeights) {
            for (Vector3f lookDir : possibleLookDirs) {
                Vector3d starting = new Vector3d(player.x, player.y + d, player.z);

                Ray trace = new Ray(player, starting.getX(), starting.getY(), starting.getZ(), lookDir.getX(), lookDir.getY());
                Pair<Vec3d, BlockFace> intercept = ReachGeometry.calculateIntercept(box, trace.getOrigin(), trace.getPointAtDistance(distance));

                if (intercept.first() != null) return true;
            }
        }

        return false;
    }
}
