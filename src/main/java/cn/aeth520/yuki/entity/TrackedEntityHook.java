package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;

import java.util.UUID;

public class TrackedEntityHook extends TrackedEntityUnHittable {
    public int owner;
    public int attached = -1;

    public TrackedEntityHook(PlayerSession player, UUID uuid, EntityType type, double x, double y, double z, int owner) {
        super(player, uuid, type, x, y, z);
        this.owner = owner;
    }
}
