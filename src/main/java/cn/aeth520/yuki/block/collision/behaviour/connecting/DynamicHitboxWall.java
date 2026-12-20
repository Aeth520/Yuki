package cn.aeth520.yuki.block.collision.behaviour.connecting;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.BlockShapes;
import cn.aeth520.yuki.block.collision.shape.*;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.enums.East;
import com.github.retrooper.packetevents.protocol.world.states.enums.North;
import com.github.retrooper.packetevents.protocol.world.states.enums.South;
import com.github.retrooper.packetevents.protocol.world.states.enums.West;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;

public final class DynamicHitboxWall extends DynamicConnecting implements HitboxResolver {
    @Override
    public VoxelShape fetch(PlayerSession player, StateType heldItem, ClientVersion version, WrappedBlockState state, boolean isTargetBlock, int x, int y, int z) {
        int[] connections = getConnections(player, version, state, x, y, z);
        int north = connections[0], south = connections[1], west = connections[2], east = connections[3], up = connections[4];

        if (version.isNewerThanOrEquals(ClientVersion.V_1_13)) {
            return getModernHitBox(north, south, west, east, up);
        } else {
            return getLegacyHitBox(north, south, west, east);
        }
    }

    private int[] getConnections(PlayerSession player, ClientVersion version, WrappedBlockState state, int x, int y, int z) {
        int north;
        int south;
        int west;
        int east;
        int up;

        if (isModernServer()) {
            boolean sixteen = Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_16);
            north = getConnectionValue(state.getNorth(), sixteen);
            east = getConnectionValue(state.getEast(), sixteen);
            south = getConnectionValue(state.getSouth(), sixteen);
            west = getConnectionValue(state.getWest(), sixteen);
            up = state.isUp() ? 1 : 0;
        } else {
            north = connectsTo(player, version, x, y, z, BlockFace.NORTH) ? 1 : 0;
            south = connectsTo(player, version, x, y, z, BlockFace.SOUTH) ? 1 : 0;
            west = connectsTo(player, version, x, y, z, BlockFace.WEST) ? 1 : 0;
            east = connectsTo(player, version, x, y, z, BlockFace.EAST) ? 1 : 0;
            up = 1;
        }

        return new int[]{north, south, west, east, up};
    }

    private boolean isModernServer() {
        return Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_12_2);
    }

    private int getConnectionValue(Enum<?> direction, boolean sixteen) {
        if (direction == North.NONE || direction == East.NONE || direction == South.NONE || direction == West.NONE) {
            return 0;
        }
        return (direction == North.LOW || direction == East.LOW || direction == South.LOW || direction == West.LOW || sixteen) ? 1 : 2;
    }

    private VoxelShape getModernHitBox(int north, int south, int west, int east, int up) {
        CompositeShape box = new CompositeShape(5);
        if (up == 1) {
            box.add(new SixteenthShape(4, 0, 4, 12, 16, 12));
        }

        addDirectionalBox(box, north, 5, 0.0D, 11, 14, 11);
        addDirectionalBox(box, south, 5, 5, 11, 14, 16);
        addDirectionalBox(box, west, 0, 5, 11, 14, 11);
        addDirectionalBox(box, east, 5, 5, 16, 14, 11);

        return box;
    }

    private void addDirectionalBox(CompositeShape box, int direction, double minX, double minZ, double maxX, double maxY, double maxZ) {
        if (direction == 1) {
            box.add(new SixteenthShape(minX, 0, minZ, maxX, maxY, maxZ));
        } else if (direction == 2) {
            box.add(new SixteenthShape(minX, 0, minZ, maxX, 16, maxZ));
        }
    }

    private VoxelShape getLegacyHitBox(int north, int south, int west, int east) {
        float minX = 0.25F, maxX = 0.75F, minZ = 0.25F, maxZ = 0.75F;
        float maxY = 1.0F;

        if (north == 1) minZ = 0.0F;
        if (south == 1) maxZ = 1.0F;
        if (west == 1) minX = 0.0F;
        if (east == 1) maxX = 1.0F;

        if (north == 1 && south == 1 && west == 0 && east == 0) {
            maxY = 0.8125F;
            minX = 0.3125F;
            maxX = 0.6875F;
        } else if (west == 1 && east == 1 && north == 0 && south == 0) {
            maxY = 0.8125F;
            minZ = 0.3125F;
            maxZ = 0.6875F;
        }

        return new CuboidShape(minX, 0.0F, minZ, maxX, maxY, maxZ);
    }

    @Override
    public boolean checkCanConnect(PlayerSession player, WrappedBlockState state, StateType one, StateType two, BlockFace direction) {
        return BlockTags.WALLS.contains(one) ||
                BlockShapes.getData(one).getMovementCollisionBox(player, player.getClientVersion(), state, 0, 0, 0).isSideFullBlock(direction);
    }
}
