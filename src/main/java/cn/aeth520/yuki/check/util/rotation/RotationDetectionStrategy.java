package cn.aeth520.yuki.check.util.rotation;

import cn.aeth520.yuki.player.PlayerData;

public interface RotationDetectionStrategy {
    void detect(PlayerData profile, DetectionContext context);

    String getCheckName();

    void changeTarget();

    void reset();
}
