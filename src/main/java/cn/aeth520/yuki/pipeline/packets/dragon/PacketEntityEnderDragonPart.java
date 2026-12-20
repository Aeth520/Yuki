package cn.aeth520.yuki.pipeline.packets.dragon;

import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import lombok.Getter;

@Getter
public final class PacketEntityEnderDragonPart extends TrackedEntity {
    private final DragonPart part;
    private final float width, height;

    public PacketEntityEnderDragonPart(PlayerSession player, DragonPart part, double x, double y, double z, float width, float height) {
        super(player, null, EntityTypes.ENDER_DRAGON, x, y, z);
        this.part = part;
        this.width = width;
        this.height = height;
    }

}
