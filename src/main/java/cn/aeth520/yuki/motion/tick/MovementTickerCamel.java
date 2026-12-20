package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.entity.TrackedEntityCamel;
import cn.aeth520.yuki.player.PlayerSession;

public final class MovementTickerCamel extends MovementTickerHorse {
    public MovementTickerCamel(PlayerSession player) {
        super(player);
    }

    @Override
    public float getExtraSpeed() {
        TrackedEntityCamel camel = (TrackedEntityCamel) player.clientEntities.getSelf().getRiding();

        final boolean wantsToJump = player.vehicleFrame.horseJump > 0.0F && !player.vehicleFrame.horseJumping && player.lastOnGround;
        if (wantsToJump) return 0;
        return player.isSprinting && player.vehicleFrame.camelDashCooldown <= 0 && !camel.dashing ? 0.1f : 0.0f;
    }
}
