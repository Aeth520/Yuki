package cn.aeth520.yuki.block.collision.behaviour;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.VoxelShape;
import cn.aeth520.yuki.block.collision.shape.ShapeSource;
import cn.aeth520.yuki.block.collision.shape.SixteenthShape;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.enums.Type;

public final class DynamicChest implements ShapeSource {
    public VoxelShape fetch(PlayerSession player, ClientVersion version, WrappedBlockState chest, int x, int y, int z) {
        if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13)
                && version.isNewerThanOrEquals(ClientVersion.V_1_13)) {
            if (chest.getTypeData() == Type.SINGLE) {
                return new SixteenthShape(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);
            }

            if (chest.getFacing() == BlockFace.SOUTH && chest.getTypeData() == Type.RIGHT || chest.getFacing() == BlockFace.NORTH && chest.getTypeData() == Type.LEFT) {
                return new SixteenthShape(1.0D, 0.0D, 1.0D, 16.0D, 14.0D, 15.0D);
            } else if (chest.getFacing() == BlockFace.SOUTH && chest.getTypeData() == Type.LEFT || chest.getFacing() == BlockFace.NORTH && chest.getTypeData() == Type.RIGHT) {
                return new SixteenthShape(0.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);
            } else if (chest.getFacing() == BlockFace.WEST && chest.getTypeData() == Type.RIGHT || chest.getFacing() == BlockFace.EAST && chest.getTypeData() == Type.LEFT) {
                return new SixteenthShape(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 16.0D);
            } else {
                return new SixteenthShape(1.0D, 0.0D, 0.0D, 15.0D, 14.0D, 15.0D);
            }
        }

        // 旧客户端只有两个朝向布局，朝向属性不足以判断连接方向
        if (player.clientWorld.getBlockType(x, y, z - 1) == chest.getType()) {
            return new SixteenthShape(1.0D, 0.0D, 0.0D, 15.0D, 14.0D, 15.0D);
        }
        if (player.clientWorld.getBlockType(x, y, z + 1) == chest.getType()) {
            return new SixteenthShape(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 16.0D);
        }
        if (player.clientWorld.getBlockType(x - 1, y, z) == chest.getType()) {
            return new SixteenthShape(0.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);
        }
        if (player.clientWorld.getBlockType(x + 1, y, z) == chest.getType()) {
            return new SixteenthShape(1.0D, 0.0D, 1.0D, 16.0D, 14.0D, 15.0D);
        }

        return new SixteenthShape(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);
    }
}
