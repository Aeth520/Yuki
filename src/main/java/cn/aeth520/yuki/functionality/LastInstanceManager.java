package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.data.util.LastInstance;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PredictionComplete;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracks the most recent instance of each tracked type.
 */
@CheckData(
        utilityClass = true,
        description = "Tracks the most recent instance of each tracked type"
)
public final class LastInstanceManager extends Check implements PostPredictionCheck {
    private final List<LastInstance> instances = new ArrayList<>();

    public LastInstanceManager(PlayerData player) {
        super(player);
    }

    public void addInstance(LastInstance instance) {
        instances.add(instance);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        for (LastInstance instance : instances) {
            instance.tick();
        }
    }
}
