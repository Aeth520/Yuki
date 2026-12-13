package cn.aeth520.yuki.check.type;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.util.update.PositionUpdate;

public interface PositionCheck extends AbstractCheck {

    default void onPositionUpdate(final PositionUpdate positionUpdate) {
    }
}
