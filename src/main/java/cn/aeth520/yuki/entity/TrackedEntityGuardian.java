package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;

import java.util.UUID;

public final class TrackedEntityGuardian extends TrackedEntity {

    public boolean isElder;

    public TrackedEntityGuardian(PlayerData player, UUID uuid, EntityType type, double x, double y, double z, boolean isElder) {
        super(player, uuid, type, x, y, z);
        this.isElder = isElder;
    }
}
