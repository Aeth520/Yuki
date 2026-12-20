package cn.aeth520.yuki.data.util;

import cn.aeth520.yuki.player.PlayerData;

public final class InstanceStamp {
    int instanceStamp = 100;

    public InstanceStamp(PlayerData player) {
        player.lastInstanceManager.addInstance(this);
    }

    public boolean hasOccurredSince(int time) {
        return instanceStamp <= time;
    }

    public void reset() {
        instanceStamp = 0;
    }

    public void tick() {

        if (instanceStamp == Integer.MAX_VALUE) instanceStamp = 100;
        instanceStamp++;
    }
}
