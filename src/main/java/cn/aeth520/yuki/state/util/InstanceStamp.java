package cn.aeth520.yuki.state.util;

import cn.aeth520.yuki.player.PlayerSession;

public final class InstanceStamp {
    int instanceStamp = 100;

    public InstanceStamp(PlayerSession player) {
        player.lastInstances.addInstance(this);
    }

    public boolean hasOccurredSince(int time) {
        return instanceStamp <= time;
    }

    public void reset() {
        instanceStamp = 0;
    }

    public void clear() {
        instanceStamp = 100;
    }

    public void tick() {

        if (instanceStamp == Integer.MAX_VALUE) instanceStamp = 100;
        instanceStamp++;
    }
}
