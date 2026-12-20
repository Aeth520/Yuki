package cn.aeth520.yuki.util.update;

import cn.aeth520.yuki.state.movement.SetbackRecord;
import cn.aeth520.yuki.state.movement.TeleportSnapshot;

import com.github.retrooper.packetevents.util.Vector3d;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
@Getter
@Setter
public final class PositionUpdate {
    private final Vector3d from, to;
    private final boolean onGround;
    private final SetbackRecord setback;
    private final TeleportSnapshot teleportSnapshot;
    private boolean isTeleport;

}
