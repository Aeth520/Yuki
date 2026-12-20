package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.world.BlockFace;

import java.util.UUID;

public final class TrackedEntityShulker extends TrackedEntity {
    public BlockFace facing = BlockFace.DOWN;

    public TrackedEntityShulker(PlayerSession player, UUID uuid, EntityType type, double x, double y, double z) {
        super(player, uuid, type, x, y, z);
    }
}
