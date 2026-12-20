package cn.aeth520.yuki.check.util.rotation;

import cn.aeth520.yuki.player.PlayerSession;

public interface RotationDetectionStrategy {
    void detect(PlayerSession profile, DetectionContext context);

    String getCheckName();

    void changeTarget();

    void reset();
}
