package cn.aeth520.yuki.block.collision.behaviour.connecting;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.*;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.materials.Materials;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;

public class DynamicConnecting {
    public static VoxelShape[] makeShapes(float armWidth, float armDepth, float postHeight, float armMinY, float armMaxY, boolean includeCenter, int additionalMaxIndex) {
        float middleMin = 8.0F - armWidth;
        float middleMax = 8.0F + armWidth;
        float armMin = 8.0F - armDepth;
        float armMax = 8.0F + armDepth;
        CuboidShape post = new SixteenthShape(middleMin, 0.0D, middleMin, middleMax, postHeight, middleMax);
        CuboidShape northArm = new SixteenthShape(armMin, armMinY, 0.0D, armMax, armMaxY, armMax);
        CuboidShape southArm = new SixteenthShape(armMin, armMinY, armMin, armMax, armMaxY, 16.0D);
        CuboidShape westArm = new SixteenthShape(0.0D, armMinY, armMin, armMax, armMaxY, armMax);
        CuboidShape eastArm = new SixteenthShape(armMin, armMinY, armMin, 16.0D, armMaxY, armMax);

        CompositeShape northEastArms = new CompositeShape(2 + additionalMaxIndex, northArm, eastArm);
        CompositeShape southWestArms = new CompositeShape(2 + additionalMaxIndex, southArm, westArm);

        VoxelShape[] shapes = new VoxelShape[]{
                EmptyShape.INSTANCE, southArm, westArm, southWestArms, northArm,
                new CompositeShape(2 + additionalMaxIndex, southArm, northArm), new CompositeShape(2 + additionalMaxIndex, westArm, northArm),
                new CompositeShape(3 + additionalMaxIndex, southArm, westArm, northArm), eastArm,
                new CompositeShape(2 + additionalMaxIndex, southArm, eastArm), new CompositeShape(2 + additionalMaxIndex, westArm, eastArm),
                new CompositeShape(3 + additionalMaxIndex, southArm, westArm, eastArm), northEastArms,
                new CompositeShape(3 + additionalMaxIndex, southArm, northArm, eastArm), new CompositeShape(3 + additionalMaxIndex, westArm, northArm, eastArm),
                new CompositeShape(4 + additionalMaxIndex, northArm, southArm, westArm, eastArm)};

        if (includeCenter) {
            for (int i = 0; i < 16; ++i) {
                shapes[i] = shapes[i].union(post);
            }
        }

        return shapes;
    }

    public boolean connectsTo(PlayerSession player, ClientVersion v, int currX, int currY, int currZ, BlockFace direction) {
        WrappedBlockState targetBlock = player.clientWorld.getBlock(currX + direction.getModX(), currY + direction.getModY(), currZ + direction.getModZ());
        WrappedBlockState currBlock = player.clientWorld.getBlock(currX, currY, currZ);
        StateType target = targetBlock.getType();
        StateType fence = currBlock.getType();

        if (!BlockTags.FENCES.contains(target) && isBlacklisted(target, fence, v))
            return false;

        if (target == StateTypes.TNT)
            return v.isNewerThanOrEquals(ClientVersion.V_1_12);

        if (target == StateTypes.BARRIER)
            return player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10) ||
                    player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9) &&
                            player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_11_1);

        if (BlockTags.STAIRS.contains(target)) {

            if (v.isOlderThan(ClientVersion.V_1_12) || (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_11) && v.isNewerThanOrEquals(ClientVersion.V_1_13)))
                return false;
            return targetBlock.getFacing().getOppositeFace() == direction;
        } else if (canConnectToGate(fence) && BlockTags.FENCE_GATES.contains(target)) {

            if (v.isOlderThanOrEquals(ClientVersion.V_1_11_1)) return true;

            BlockFace facing = targetBlock.getFacing();
            BlockFace opposite = facing.getOppositeFace();
            return direction != facing && direction != opposite;
        } else {
            if (fence == target) return true;

            return checkCanConnect(player, targetBlock, target, fence, direction);
        }
    }

    boolean isBlacklisted(StateType m, StateType fence, ClientVersion clientVersion) {
        if (BlockTags.LEAVES.contains(m))
            return clientVersion.isNewerThan(ClientVersion.V_1_8) || !Materials.isGlassPane(fence);
        if (BlockTags.SHULKER_BOXES.contains(m)) return true;
        if (BlockTags.TRAPDOORS.contains(m)) return true;
        if (BlockTags.STAIRS.contains(fence)) return true;

        return m == StateTypes.ENCHANTING_TABLE || m == StateTypes.FARMLAND || m == StateTypes.HONEY_BLOCK || m == StateTypes.CARVED_PUMPKIN || m == StateTypes.JACK_O_LANTERN || m == StateTypes.PUMPKIN || m == StateTypes.MELON ||
                m == StateTypes.BEACON || BlockTags.CAULDRONS.contains(m) || m == StateTypes.GLOWSTONE || m == StateTypes.SEA_LANTERN || m == StateTypes.ICE
                || m == StateTypes.PISTON || m == StateTypes.STICKY_PISTON || m == StateTypes.PISTON_HEAD || (!canConnectToGlassBlock()
                && BlockTags.GLASS_BLOCKS.contains(m));
    }

    protected int getAABBIndex(boolean north, boolean east, boolean south, boolean west) {
        int i = 0;

        if (north) {
            i |= 1 << 2;
        }

        if (east) {
            i |= 1 << 3;
        }

        if (south) {
            i |= 1;
        }

        if (west) {
            i |= 1 << 1;
        }

        return i;
    }

    public boolean checkCanConnect(PlayerSession player, WrappedBlockState state, StateType one, StateType two, BlockFace direction) {
        return false;
    }

    public boolean canConnectToGlassBlock() {
        return false;
    }

    public boolean canConnectToGate(StateType fence) {
        return !Materials.isGlassPane(fence);
    }
}
