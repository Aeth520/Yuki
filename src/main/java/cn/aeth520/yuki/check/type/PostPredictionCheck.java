package cn.aeth520.yuki.check.type;

import cn.aeth520.yuki.util.update.PredictionComplete;

public interface PostPredictionCheck extends PacketCheck {

    default void onPredictionComplete(final PredictionComplete predictionComplete) {
    }
}
