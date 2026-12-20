package cn.aeth520.yuki.block.collision.behaviour;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.collision.shape.*;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.materials.Materials;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.enums.Half;
import com.github.retrooper.packetevents.protocol.world.states.enums.Shape;

import java.util.stream.IntStream;

public final class DynamicStair implements ShapeFactory {
    private static final CuboidShape TOP_AABB = new SixteenthShape(0, 8, 0, 16, 16, 16);
    private static final CuboidShape BOTTOM_AABB = new SixteenthShape(0, 0, 0, 16, 8, 16);
    private static final CuboidShape OCTET_NNN = new SixteenthShape(0.0D, 0.0D, 0.0D, 8.0D, 8.0D, 8.0D);
    private static final CuboidShape OCTET_NNP = new SixteenthShape(0.0D, 0.0D, 8.0D, 8.0D, 8.0D, 16.0D);
    private static final CuboidShape OCTET_NPN = new SixteenthShape(0.0D, 8.0D, 0.0D, 8.0D, 16.0D, 8.0D);
    private static final CuboidShape OCTET_NPP = new SixteenthShape(0.0D, 8.0D, 8.0D, 8.0D, 16.0D, 16.0D);
    private static final CuboidShape OCTET_PNN = new SixteenthShape(8.0D, 0.0D, 0.0D, 16.0D, 8.0D, 8.0D);
    private static final CuboidShape OCTET_PNP = new SixteenthShape(8.0D, 0.0D, 8.0D, 16.0D, 8.0D, 16.0D);
    private static final CuboidShape OCTET_PPN = new SixteenthShape(8.0D, 8.0D, 0.0D, 16.0D, 16.0D, 8.0D);
    private static final CuboidShape OCTET_PPP = new SixteenthShape(8.0D, 8.0D, 8.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape[] TOP_SHAPES = makeShapes(TOP_AABB, OCTET_NNN, OCTET_PNN, OCTET_NNP, OCTET_PNP);
    private static final VoxelShape[] BOTTOM_SHAPES = makeShapes(BOTTOM_AABB, OCTET_NPN, OCTET_PPN, OCTET_NPP, OCTET_PPP);
    private static final int[] SHAPE_BY_STATE = new int[]{12, 5, 3, 10, 14, 13, 7, 11, 13, 7, 11, 14, 8, 4, 1, 2, 4, 1, 2, 8};

    public static EnumShape getStairsShape(PlayerSession player, WrappedBlockState originalStairs, int x, int y, int z) {
        BlockFace facing = originalStairs.getFacing();
        WrappedBlockState offsetOne = player.clientWorld.getBlock(x + facing.getModX(), y + facing.getModY(), z + facing.getModZ());

        if (Materials.isStairs(offsetOne.getType()) && originalStairs.getHalf() == offsetOne.getHalf()) {
            BlockFace clockwiseFacing = offsetOne.getFacing();

            if (isDifferentAxis(facing, clockwiseFacing) && canTakeShape(player, originalStairs, x + clockwiseFacing.getOppositeFace().getModX(), y + clockwiseFacing.getOppositeFace().getModY(), z + clockwiseFacing.getOppositeFace().getModZ())) {
                if (clockwiseFacing == rotateYCCW(facing)) {
                    return EnumShape.OUTER_LEFT;
                }

                return EnumShape.OUTER_RIGHT;
            }
        }

        WrappedBlockState offsetTwo = player.clientWorld.getBlock(x + facing.getOppositeFace().getModX(), y + facing.getOppositeFace().getModY(), z + facing.getOppositeFace().getModZ());

        if (Materials.isStairs(offsetTwo.getType()) && originalStairs.getHalf() == offsetTwo.getHalf()) {
            BlockFace counterClockwiseFacing = offsetTwo.getFacing();

            if (isDifferentAxis(facing, counterClockwiseFacing) && canTakeShape(player, originalStairs, x + counterClockwiseFacing.getModX(), y + counterClockwiseFacing.getModY(), z + counterClockwiseFacing.getModZ())) {
                if (counterClockwiseFacing == rotateYCCW(facing)) {
                    return EnumShape.INNER_LEFT;
                }

                return EnumShape.INNER_RIGHT;
            }
        }

        return EnumShape.STRAIGHT;
    }

    private static boolean canTakeShape(PlayerSession player, WrappedBlockState stairOne, int x, int y, int z) {
        WrappedBlockState otherStair = player.clientWorld.getBlock(x, y, z);
        return !(BlockTags.STAIRS.contains(otherStair.getType())) ||
                (stairOne.getFacing() != otherStair.getFacing() ||
                        stairOne.getHalf() != otherStair.getHalf());
    }

    private static boolean isDifferentAxis(BlockFace faceOne, BlockFace faceTwo) {
        return faceOne.getOppositeFace() != faceTwo && faceOne != faceTwo;
    }

    private static BlockFace rotateYCCW(BlockFace face) {
        return switch (face) {
            case EAST -> BlockFace.NORTH;
            case SOUTH -> BlockFace.EAST;
            case WEST -> BlockFace.SOUTH;
            default -> BlockFace.WEST;
        };
    }

    private static VoxelShape[] makeShapes(CuboidShape bottom, CuboidShape northEast, CuboidShape southWest, CuboidShape southEast, CuboidShape northWest) {
        return IntStream.range(0, 16).mapToObj((mask) -> makeStairShape(mask, bottom, northEast, southWest, southEast, northWest)).toArray(VoxelShape[]::new);
    }

    private static VoxelShape makeStairShape(int mask, CuboidShape bottom, CuboidShape northEast, CuboidShape southWest, CuboidShape southEast, CuboidShape northWest) {
        CompositeShape shape = new CompositeShape(5, bottom);
        if ((mask & 1) != 0) {
            shape.add(northEast);
        }

        if ((mask & 2) != 0) {
            shape.add(southWest);
        }

        if ((mask & 4) != 0) {
            shape.add(southEast);
        }

        if ((mask & 8) != 0) {
            shape.add(northWest);
        }

        return shape;
    }

    @Override
    public VoxelShape fetch(PlayerSession player, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
        int shapeOrdinal;

        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13)
                && version.isNewerThanOrEquals(ClientVersion.V_1_13)) {
            shapeOrdinal = toEnumShape(block.getShape()).ordinal();
        } else {
            EnumShape shape = getStairsShape(player, block, x, y, z);
            shapeOrdinal = shape.ordinal();
        }
        return (block.getHalf() == Half.BOTTOM ? BOTTOM_SHAPES : TOP_SHAPES)[SHAPE_BY_STATE[getShapeIndex(block, shapeOrdinal)]].copy();
    }

    private int getShapeIndex(WrappedBlockState state, int shapeOrdinal) {
        return shapeOrdinal * 4 + directionToValue(state.getFacing());
    }

    private int directionToValue(BlockFace face) {
        return switch (face) {
            case NORTH -> 2;
            case SOUTH -> 0;
            case WEST -> 1;
            case EAST -> 3;
            default -> -1;
        };
    }

    private EnumShape toEnumShape(Shape shape) {
        return switch (shape) {
            case INNER_LEFT -> EnumShape.INNER_LEFT;
            case INNER_RIGHT -> EnumShape.INNER_RIGHT;
            case OUTER_LEFT -> EnumShape.OUTER_LEFT;
            case OUTER_RIGHT -> EnumShape.OUTER_RIGHT;
            default -> EnumShape.STRAIGHT;
        };
    }

    enum EnumShape {
        STRAIGHT,
        INNER_LEFT,
        INNER_RIGHT,
        OUTER_LEFT,
        OUTER_RIGHT
    }
}
