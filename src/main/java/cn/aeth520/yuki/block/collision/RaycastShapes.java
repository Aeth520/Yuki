package cn.aeth520.yuki.block.collision;

import cn.aeth520.yuki.block.collision.shape.*;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public enum RaycastShapes {
    HOPPER((player, item, version, data, isTarget, x, y, z) -> {
        SixteenthShape insideShape = new SixteenthShape(2.0, 11.0, 2.0, 14.0, 16.0, 14.0);
        switch (data.getFacing()) {
            case NORTH:
                new CompositeShape(insideShape, new SixteenthShape(6.0, 8.0, 0.0, 10.0, 10.0, 4.0));
            case SOUTH:
                new CompositeShape(insideShape, new SixteenthShape(6.0, 8.0, 12.0, 10.0, 10.0, 16.0));
            case WEST:
                new CompositeShape(insideShape, new SixteenthShape(0.0, 8.0, 6.0, 4.0, 10.0, 10.0));
            case EAST:
                new CompositeShape(insideShape, new SixteenthShape(12.0, 8.0, 6.0, 16.0, 10.0, 10.0));
            default:
                return insideShape;
        }
    }, StateTypes.HOPPER),

    CAULDRON((player, item, version, data, isTarget, x, y, z) -> {
        return new SixteenthShape(2.0, 4.0, 2.0, 14.0, 16.0, 14.0);
    }, BlockTags.CAULDRONS.getStates().toArray(new StateType[0])),

    FULL_BLOCK((player, item, version, data, isTarget, x, y, z) -> {
        return new CuboidShape(0, 0, 0, 1, 1, 1, true);
    }, StateTypes.COMPOSTER, StateTypes.SCAFFOLDING);

    public static final Map<StateType, RaycastShapes> lookup = new ConcurrentHashMap<>();

    public final StateType[] materials;
    public VoxelShape box;
    public HitboxResolver dynamic;

    RaycastShapes(VoxelShape box, StateType... materials) {
        this.box = box;
        Set<StateType> mList = new HashSet<>(Arrays.asList(materials));
        mList.remove(null);
        this.materials = mList.toArray(new StateType[0]);
    }

    RaycastShapes(HitboxResolver dynamic, StateType... materials) {
        this.dynamic = dynamic;
        Set<StateType> mList = new HashSet<>(Arrays.asList(materials));
        mList.remove(null);
        this.materials = mList.toArray(new StateType[0]);
    }

    public static RaycastShapes getData(StateType material) {
        return lookup.get(material);
    }

    @Nullable
    public static VoxelShape getBlockHitbox(PlayerSession player, StateType heldItem, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
        RaycastShapes data = getData(block.getType());

        if (data == null) {

            return EmptyShape.INSTANCE;
        }

        if (data.box != null)
            return data.box.copy().offset(x, y, z);

        HitboxResolver hitboxResolver = data.dynamic;
        VoxelShape collisionBox = hitboxResolver.fetch(player, heldItem, version, block, false, x, y, z);
        collisionBox.offset(x, y, z);
        return collisionBox;
    }

    public static void register() {
        for (RaycastShapes data : values()) {
            for (StateType type : data.materials) {
                lookup.put(type, data);
            }
        }
    }
}
