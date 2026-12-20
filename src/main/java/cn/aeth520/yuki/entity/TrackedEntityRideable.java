package cn.aeth520.yuki.entity;

import cn.aeth520.yuki.entity.attribute.ValuedAttribute;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;

import java.util.UUID;

public class TrackedEntityRideable extends TrackedEntity {
    public boolean hasSaddle = false;
    public int boostTimeMax = 0;
    public int currentBoostTime = 0;

    public TrackedEntityRideable(PlayerSession player, UUID uuid, EntityType type, double x, double y, double z) {
        super(player, uuid, type, x, y, z);
        setAttribute(Attributes.STEP_HEIGHT, 1.0f);
        trackAttribute(ValuedAttribute.ranged(Attributes.MOVEMENT_SPEED, 0.1f, 0, 1024));
    }
}
