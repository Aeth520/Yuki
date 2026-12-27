package cn.aeth520.yuki.check.movement.phase;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.util.ghostblock.GhostBlocks;
import cn.aeth520.yuki.util.time.Timestamps;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase —— 移动预测后，玩家碰撞箱与实心方块新产生的相交（穿墙 / NoClip）。
 *
 * <p>判据是双向的：本 tick 的新箱子与某个方块相交，<b>且</b>上一 tick 的旧箱子与同一方块不相交。
 * 只判前者会把所有"本来就贴着方块"的正常站姿（站在半砖、台阶、雪层、水面贴边）算成作弊——
 * 旧箱子不相交才是"刚刚穿进去"的语义。</p>
 *
 * <p>本检查不看速度偏移量：穿墙时预测往往是自洽的，{@code offset} 为 0，偏移类检查抓不到。</p>
 *
 * <p>1.8 及以下客户端在铁砧 / 箱子附近有已知的碰撞箱不同步，Grim 同样放行，见 {@link #isGlitchyBlock}。</p>
 */
@CheckData(
        name = "Phase",
        configName = "Phase",
        type = CheckType.PHASE,
        description = "Moved into a solid block during movement prediction",
        decay = 0.005,
        setback = 1,
        // 新检查尚未经过真实客户端 / 服务端版本组合验证：先默认关闭，用 experimental-checks 单项放行测试
        experimental = true
)
public class Phase extends Check implements PostPredictionCheck {

    /** 复用的收集容器，避免每 tick 每玩家分配一个列表。 */
    private final List<CuboidShape> boxes = new ArrayList<>();

    private @NotNull CuboidShape oldBB;

    private boolean ignoreGhostBlock;
    private boolean ignoreVehicle;
    private int joinWaitTime;

    public Phase(PlayerSession player) {
        super(player);
        this.oldBB = player.boundingBox.copy();
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        final CuboidShape newBB = player.boundingBox;

        if (shouldCheck(predictionComplete)) {
            if (!scan(newBB, predictionComplete.getOffset())) {
                decayViolations();
            }
        }

        // 无论走哪条分支，oldBB 都必须跟到本 tick 的最终箱子。
        // 漏刷新会让 oldBB 停留在若干 tick 前，把之后每一次正常移动都判成穿墙。
        this.oldBB = newBB.copy();
    }

    private boolean shouldCheck(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked() || !shouldModifyPackets()) {
            return false;
        }

        if (!Timestamps.hasExpired(player.joinTime, joinWaitTime)) {
            return false;
        }

        if (predictionComplete.getData() == null || predictionComplete.getData().isTeleport()) {
            return false;
        }

        // Grim 的 blockOffsets 早退在 Yuki 里没有等价位置（MotionRunner 只把 offset 清零，
        // 派发照常进行），所以这里必须自己判，否则回退传送的落点会被当成穿墙。
        if (player.getSetbackTeleports().blockOffsets) {
            return false;
        }

        // 未加载区块：碰撞数据本身不可信。
        if (player.getSetbackTeleports().insideUnloadedChunk()) {
            return false;
        }

        // 维度切换 / 世界切换：位置包与新世界的方块表不同步。
        if (player.isWorldChange()
                && Yuki.getInstance().getPacketEngine().getServerVersion()
                        .isNewerThanOrEquals(ServerVersion.V_1_20)) {
            return false;
        }

        // 幽灵方块：服务端方块与客户端镜像不一致，会产生不存在的相交。
        if (!ignoreGhostBlock && GhostBlocks.isGhostBlock(player)) {
            return false;
        }

        // 载具会把玩家挤进方块（船卡岸边、矿车穿拐角）。
        return !ignoreVehicle || !player.inVehicle();
    }

    /** @return 是否已 flag */
    private boolean scan(CuboidShape newBB, double offset) {
        boxes.clear();
        Collisions.getCollisionBoxes(player, newBB, boxes, false);

        for (CuboidShape box : boxes) {
            // 严格相交：贴边（站在方块顶上，minY == maxY）不算穿进去。
            if (!newBB.isIntersected(box)) {
                continue;
            }

            if (oldBB.isIntersected(box)) {
                continue;
            }

            if (isGlitchyBlock(box)) {
                continue;
            }

            reportAndSetback(verbose(box, newBB, offset));
            return true;
        }

        return false;
    }

    /**
     * 1.8 及以下的铁砧 / 箱子碰撞箱与服务端不同步，Grim 原版同样放行。
     * 先用 Yuki 每 tick 预算好的 native 标记省一次取方块，再逐箱精确判定。
     */
    private boolean isGlitchyBlock(CuboidShape box) {
        if (player.getClientVersion().isNewerThan(ClientVersion.V_1_8)) {
            return false;
        }

        if (player.uncertaintyWindow.isOrWasNearGlitchyBlock) {
            return true;
        }

        final WrappedBlockState state = blockAt(box);
        return BlockTags.ANVIL.contains(state.getType())
                || state.getType() == StateTypes.CHEST
                || state.getType() == StateTypes.TRAPPED_CHEST;
    }

    private WrappedBlockState blockAt(CuboidShape box) {
        return player.clientWorld.getBlock(
                (box.minX + box.maxX) / 2.0D,
                (box.minY + box.maxY) / 2.0D,
                (box.minZ + box.maxZ) / 2.0D);
    }

    private String verbose(CuboidShape box, CuboidShape newBB, double offset) {
        return "\nbox= " + formatPoint(box.minX, box.minY, box.minZ)
                + "\nbb= " + formatPoint(newBB.minX, newBB.minY, newBB.minZ)
                + "\nblock= " + blockAt(box).getType()
                + "\noffset= " + formatOffset(offset);
    }

    private static String formatPoint(double x, double y, double z) {
        return String.format("%.3f, %.3f, %.3f", x, y, z);
    }

    @Override
    public void reload() {
        super.reload();
        this.ignoreGhostBlock = getConfig().getBooleanElse(getConfigName() + ".ignore-ghost-block", false);
        this.ignoreVehicle = getConfig().getBooleanElse(getConfigName() + ".ignore-vehicle", true);
        this.joinWaitTime = getConfig().getIntElse(getConfigName() + ".join-wait-time", 3);
    }
}
