package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;

import java.util.UUID;

public final class TrackedEntityStrider extends TrackedEntityRideable {
    public boolean isShaking = false;

    public TrackedEntityStrider(PlayerSession player, UUID uuid, EntityType type, double x, double y, double z) {
        super(player, uuid, type, x, y, z);
    }
}
