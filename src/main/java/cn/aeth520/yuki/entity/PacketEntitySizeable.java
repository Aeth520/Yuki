package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.player.PlayerData;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;

import java.util.UUID;

public final class PacketEntitySizeable extends PacketEntity {
    public int size = 1; 


    public PacketEntitySizeable(PlayerData player, UUID uuid, EntityType type, double x, double y, double z) {
        super(player, uuid, type, x, y, z);
    }
}
