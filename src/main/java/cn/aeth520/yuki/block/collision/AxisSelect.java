package cn.aeth520.yuki.block.collision;

import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;

import com.github.retrooper.packetevents.protocol.world.BlockFace;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public enum AxisSelect {
    EAST {
        public CuboidShape modify(CuboidShape box) {
            box.maxX = 1;
            return box;
        }
    },
    WEST {
        public CuboidShape modify(CuboidShape box) {
            box.minX = 0;
            return box;
        }
    },
    NORTH {
        public CuboidShape modify(CuboidShape box) {
            box.minZ = 0;
            return box;
        }
    },
    SOUTH {
        public CuboidShape modify(CuboidShape box) {
            box.maxZ = 1;
            return box;
        }
    },
    UP {
        public CuboidShape modify(CuboidShape box) {
            box.minY = 0;
            return box;
        }
    },
    DOWN {
        public CuboidShape modify(CuboidShape box) {
            box.maxY = 1;
            return box;
        }
    };

    @Contract(pure = true)
    public static AxisSelect byFace(@NotNull BlockFace face) {
        return switch (face) {
            case EAST -> EAST;
            case WEST -> WEST;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case UP -> UP;
            default -> DOWN;
        };
    }

    public abstract CuboidShape modify(CuboidShape box);
}
