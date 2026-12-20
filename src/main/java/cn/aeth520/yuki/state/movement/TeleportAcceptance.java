package cn.aeth520.yuki.state.movement;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TeleportAcceptance {
    private boolean isTeleport;
    private SetbackRecord setback;
    private TeleportSnapshot teleportSnapshot;
}
