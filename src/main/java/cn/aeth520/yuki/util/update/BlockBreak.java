package cn.aeth520.yuki.util.update;

import cn.aeth520.yuki.block.collision.BlockHitboxes;
import cn.aeth520.yuki.block.collision.shape.VoxelShape;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.LogUtils;

import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

public final class BlockBreak {
    public final Vector3i position;
    public final BlockFace face;
    public final int faceId;
    public final DiggingAction action;
    public final int sequence;
    public final WrappedBlockState block;
    private final PlayerSession player;
    @Getter
    private boolean cancelled;

    public BlockBreak(PlayerSession player, Vector3i position, BlockFace face, int faceId, DiggingAction action, int sequence, WrappedBlockState block) {
        this.player = player;
        this.position = position;
        this.face = face;
        this.faceId = faceId;
        this.action = action;
        this.sequence = sequence;
        this.block = block;
    }

    public void cancel() {
        cancelled = true;
        LogUtils.cancel("&b" + player.getName() + "&7 Canceled DIG_BLOCK packet");
    }

    public CuboidShape getCombinedBox() {
        VoxelShape placedOn = BlockHitboxes.getBlockHitbox(player, player.getInventory().getHeldItem().getType().getPlacedType(), player.getClientVersion(), block, true, position.x, position.y, position.z);

        List<CuboidShape> boxes = new ArrayList<>();
        placedOn.downCast(boxes);

        CuboidShape combined = new CuboidShape(position.x, position.y, position.z);
        for (CuboidShape box : boxes) {
            double minX = Math.max(box.minX, combined.minX);
            double minY = Math.max(box.minY, combined.minY);
            double minZ = Math.max(box.minZ, combined.minZ);
            double maxX = Math.min(box.maxX, combined.maxX);
            double maxY = Math.min(box.maxY, combined.maxY);
            double maxZ = Math.min(box.maxZ, combined.maxZ);
            combined = new CuboidShape(minX, minY, minZ, maxX, maxY, maxZ);
        }

        return combined;
    }
}
