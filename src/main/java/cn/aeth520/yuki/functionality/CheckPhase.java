package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.type.PositionCheck;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.type.VehicleCheck;

/**
 * The processing phase a check instance is dispatched from.
 * <p>
 * A phase owns one bucket in {@link CheckManager} and one interface its members must implement.
 * The interface is what the phase's dispatch method actually calls, so declaring a check in a
 * phase it cannot serve is a startup error rather than a silently skipped callback.
 */
public enum CheckPhase {
    /** Every inbound packet, before any prediction work. */
    PACKET(PacketCheck.class),
    /** Inbound packets handled by the pre-Via listener. */
    PRE_VIA_PACKET(PacketCheck.class),
    /** Packets that must run before the player's prediction tick. */
    PRE_PREDICTION(PacketCheck.class),
    /** Position updates. */
    POSITION(PositionCheck.class),
    /** Rotation updates. */
    ROTATION(RotationCheck.class),
    /** Vehicle movement updates. */
    VEHICLE(VehicleCheck.class),
    /** Prediction completion handled by the pre-Via listener. */
    PRE_VIA_POST_PREDICTION(PostPredictionCheck.class),
    /** Prediction completion. */
    POST_PREDICTION(PostPredictionCheck.class),
    /** Block placement, both pre- and post-flight. */
    BLOCK_PLACE(BlockPlaceCheck.class),
    /** Block breaking, both pre- and post-flight. */
    BLOCK_BREAK(BlockBreakCheck.class);

    private final Class<? extends AbstractCheck> requiredType;

    CheckPhase(Class<? extends AbstractCheck> requiredType) {
        this.requiredType = requiredType;
    }

    /**
     * The interface every check declared in this phase must implement.
     *
     * @return the required check interface
     */
    public Class<? extends AbstractCheck> requiredType() {
        return requiredType;
    }
}
